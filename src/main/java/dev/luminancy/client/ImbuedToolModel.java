package dev.luminancy.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.luminancy.*;
import java.util.*;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraft.client.resources.model.*;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
public final class ImbuedToolModel extends BakedModelWrapper<BakedModel> {
  private final Imbuement.Family family;
  private final Map<Imbuement,Mask> masks;
  private ImbuedToolModel(BakedModel base,Imbuement.Family family,Map<Imbuement,Mask> masks){
    super(base);this.family=family;this.masks=masks;
  }
  static ResourceLocation mask(Imbuement.Family family,Imbuement power){
    String folder=family==Imbuement.Family.PICKAXE?"":family.path()+"/";
    return Luminancy.id("item/imbuement/"+folder+power.path);
  }
  @SubscribeEvent public static void register(ModelEvent.RegisterAdditional event){
    for(var family:Imbuement.Family.values())for(var power:family.choices)event.register(mask(family,power));
  }
  @SubscribeEvent public static void bake(ModelEvent.ModifyBakingResult event){
    var models=event.getModels();
    var layers=new EnumMap<Imbuement.Family,Map<Imbuement,Mask>>(Imbuement.Family.class);
    for(var family:Imbuement.Family.values())layers.put(family,masks(models,family));
    wrap(models,layers);
  }
  private static Map<Imbuement,Mask> masks(Map<ResourceLocation,BakedModel> models,Imbuement.Family family){
    var masks=new EnumMap<Imbuement,Mask>(Imbuement.class);
    for(var power:family.choices){
      var model=models.get(mask(family,power));
      if(model!=null)masks.put(power,new Mask(model));
    }
    return masks;
  }
  private static void wrap(Map<ResourceLocation,BakedModel> models,Map<Imbuement.Family,Map<Imbuement,Mask>> layers){
    for(var entry:models.entrySet()){
      if(!(entry.getKey() instanceof ModelResourceLocation key) || !key.getVariant().equals("inventory"))continue;
      var base=entry.getValue();
      if(!(base instanceof SimpleBakedModel) || base.isGui3d() || base.isCustomRenderer())continue;
      var sprite=base.getParticleIcon().contents();
      if(sprite.width()!=16 || sprite.height()!=16)continue;
      var id=ResourceLocation.fromNamespaceAndPath(key.getNamespace(),key.getPath());
      var item=net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(id);
      if(item==null)continue;
      var family=Imbuement.family(new ItemStack(item));
      var masks=layers.get(family);
      if(masks==null)continue;
      // Resource packs can keep the vanilla name while changing the silhouette.
      var compatible=new EnumMap<Imbuement,Mask>(Imbuement.class);
      masks.forEach((power,model)->{
        var overlay=model.getParticleIcon().contents();
        if(overlay.width()!=16 || overlay.height()!=16)return;
        // Some reference masks use explicit per-pixel UV quads mapped onto the actual blade.
        if(model.faces.size()>2){
          for(var quad:model.faces){
            var vertices=quad.getVertices();
            int step=vertices.length/4;
            int px=(int)(8*(Float.intBitsToFloat(vertices[0])+Float.intBitsToFloat(vertices[2*step])));
            int py=15-(int)(8*(Float.intBitsToFloat(vertices[1])+Float.intBitsToFloat(vertices[2*step+1])));
            if(sprite.isTransparent(0,px,py))return;
          }
        }else for(int y=0;y<16;y++)for(int x=0;x<16;x++)
          if(!overlay.isTransparent(0,x,y) && sprite.isTransparent(0,x,y))return;
        compatible.put(power,model);
      });
      if(!compatible.isEmpty())entry.setValue(new ImbuedToolModel(base,family,compatible));
    }
  }
  // Resolve each stack independently. Include the masks in the base pass as
  // Creative inventory copies and item renderers may only use that pass.
  private final Map<BakedModel,Map<Integer,BakedModel>> variants=new IdentityHashMap<>();
  private final ItemOverrides overrides=new ItemOverrides(){
    @Override public BakedModel resolve(BakedModel model,ItemStack stack,
        net.minecraft.client.multiplayer.ClientLevel level,net.minecraft.world.entity.LivingEntity entity,int seed){
      BakedModel base=originalModel.getOverrides().resolve(originalModel,stack,level,entity,seed);
      if(base==null || !stack.hasTag() || base.isGui3d() || base.isCustomRenderer())return base;
      int enabled=0;
      for(var power:masks.keySet())if(power.enabled(stack))enabled|=power.bit(family);
      if(enabled==0)return base;
      var byMask=variants.computeIfAbsent(base,k->new HashMap<>());
      return byMask.computeIfAbsent(enabled,bits->compose(base,bits));
    }
  };
  @Override public ItemOverrides getOverrides(){return overrides;}

  private BakedModel compose(BakedModel base,int enabled){
    var quads=new ArrayList<>(base.getQuads(null,null,RandomSource.create(0)));
    masks.forEach((power,mask)->{if((power.bit(family)&enabled)!=0)quads.addAll(mask.faces);});
    var all=List.copyOf(quads);
    return new BakedModelWrapper<BakedModel>(base){
      @Override public BakedModel applyTransform(ItemDisplayContext context,PoseStack pose,boolean left){
        var model=super.applyTransform(context,pose,left);
        return model==originalModel?this:model;
      }
      @Override public List<BakedModel> getRenderPasses(ItemStack stack,boolean fabulous){return List.of(this);}
      @Override public List<BakedQuad> getQuads(BlockState state,Direction side,RandomSource random){
        return side==null?all:super.getQuads(state,side,random);
      }
      @Override public List<BakedQuad> getQuads(BlockState state,Direction side,RandomSource random,
          ModelData data,net.minecraft.client.renderer.RenderType type){
        return side==null?all:super.getQuads(state,side,random,data,type);
      }
    };
  }

  /** Paint just the two faces, with a small depth bias. No extruded side walls. */
  private static final class Mask extends BakedModelWrapper<BakedModel> {
    private final List<BakedQuad> faces=new ArrayList<>(2);
    Mask(BakedModel model){
      super(model);
      for(var quad:model.getQuads(null,null,RandomSource.create(0))){
        var side=quad.getDirection();
        if(side.getAxis()!=Direction.Axis.Z)continue;
        int[] vertices=quad.getVertices().clone();
        for(int i=2;i<vertices.length;i+=vertices.length/4)
          vertices[i]=Float.floatToIntBits(Float.intBitsToFloat(vertices[i])+side.getStepZ()*.003f);
        faces.add(new BakedQuad(vertices,-1,side,quad.getSprite(),quad.isShade(),quad.hasAmbientOcclusion()));
      }
    }
    @Override public List<BakedQuad> getQuads(BlockState state,Direction side,RandomSource random){
      return side==null?faces:List.of();
    }
  }
  @Mod.EventBusSubscriber(modid=Luminancy.MOD_ID,value=Dist.CLIENT)
  public static final class Tooltip {
    @SubscribeEvent public static void add(ItemTooltipEvent event){
      if(!event.getItemStack().hasTag() || !Imbuement.eligible(event.getItemStack()))return;
      for(var power:Imbuement.installedOn(event.getItemStack()))
        event.getToolTip().add(power.title().copy().withStyle(style->style.withColor(power.accent.rgb)));
    }
  }
}

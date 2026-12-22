package dev.luminancy.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.luminancy.*;
import java.util.*;
import net.minecraft.client.renderer.block.model.BakedQuad;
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
public final class ImbuedPickaxeModel extends BakedModelWrapper<BakedModel> {
  private final Map<Imbuement,BakedModel> masks;
  private ImbuedPickaxeModel(BakedModel base,Map<Imbuement,BakedModel> masks){
    super(base);this.masks=masks;
  }
  private static ResourceLocation mask(Imbuement power){return Luminancy.id("item/imbuement/"+power.path);}
  @SubscribeEvent public static void register(ModelEvent.RegisterAdditional event){
    for(var power:Imbuement.LEARNED)event.register(mask(power));
  }
  @SubscribeEvent public static void bake(ModelEvent.ModifyBakingResult event){
    var models=event.getModels();
    var masks=new EnumMap<Imbuement,BakedModel>(Imbuement.class);
    for(var power:Imbuement.LEARNED){
      var model=models.get(mask(power));
      if(model!=null)masks.put(power,new Mask(model));
    }
    for(var material:List.of("wooden","stone","iron","golden","diamond","netherite")){
      String path=material+"_pickaxe";
      var key=new ModelResourceLocation("minecraft",path,"inventory");
      var base=models.get(key);
      if(!(base instanceof SimpleBakedModel) || base.isGui3d() || base.isCustomRenderer())continue;
      var sprite=base.getParticleIcon().contents();
      if(!sprite.name().toString().equals("minecraft:item/"+path) || sprite.width()!=16 || sprite.height()!=16)continue;
      // Resource packs can keep the vanilla name while changing the silhouette.
      var compatible=new EnumMap<Imbuement,BakedModel>(Imbuement.class);
      masks.forEach((power,model)->{
        var overlay=model.getParticleIcon().contents();
        if(overlay.width()!=16 || overlay.height()!=16)return;
        for(int y=0;y<16;y++)for(int x=0;x<16;x++)
          if(!overlay.isTransparent(0,x,y) && sprite.isTransparent(0,x,y))return;
        compatible.put(power,model);
      });
      models.put(key,new ImbuedPickaxeModel(base,compatible));
    }
  }
  @Override public BakedModel applyTransform(ItemDisplayContext context,PoseStack pose,boolean left){
    var model=super.applyTransform(context,pose,left);
    return model==originalModel?this:model;
  }
  @Override public List<BakedModel> getRenderPasses(ItemStack stack,boolean fabulous){
    var base=super.getRenderPasses(stack,fabulous);
    if(!stack.hasTag())return base;
    var result=new ArrayList<>(base);
    masks.forEach((power,model)->{if(power.installed(stack))result.add(model);});
    return result;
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
          vertices[i]=Float.floatToIntBits(Float.intBitsToFloat(vertices[i])+side.getStepZ()*.001f);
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

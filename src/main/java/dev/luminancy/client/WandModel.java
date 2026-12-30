package dev.luminancy.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.luminancy.*;
import java.util.*;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.*;
import net.minecraft.client.resources.model.*;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** One set of shared part quads per resource reload, independent of rank and charge. */
@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
public final class WandModel extends BakedModelWrapper<BakedModel> {
  private static final List<String> TINT=List.of("crystal","runes","jewel");
  private final Map<String,List<BakedQuad>> layers=new HashMap<>();
  private final Map<Integer,BakedModel> cache=new HashMap<>();

  private static ResourceLocation id(String part){return Luminancy.id("item/wand/"+part);}
  @SubscribeEvent public static void register(ModelEvent.RegisterAdditional e){
    for(String name:WandParts.BODY)e.register(id(name));
    for(String name:TINT)e.register(id(name));
    e.register(id("glints"));
    for(var c:LibrumCatalog.COLORS)e.register(id(c.id()+"_wand_crystal"));
  }
  @SubscribeEvent public static void bake(ModelEvent.ModifyBakingResult e){
    var key=new ModelResourceLocation(Luminancy.id("luminance_wand"),"inventory");
    var models=e.getModels();
    var base=models.get(key);
    if(base!=null)models.put(key,new WandModel(base,models));
  }
  private static int tint(Optics.Color c){return c==Optics.Color.WHITE?0xdebaff:c.rgb;}
  @SubscribeEvent public static void colors(RegisterColorHandlersEvent.Item e){
    e.register((s,i)->i==0?tint(WandParts.of(s).color()):0xffffff,Luminancy.LUMINANCE_WAND.get());
  }
  private WandModel(BakedModel base,Map<ResourceLocation,BakedModel> models){
    super(base);
    for(String name:WandParts.BODY)layer(models,name,name.endsWith("_handle")?0:3);
    for(String name:TINT)layer(models,name,name.equals("crystal")?1:4);
    layer(models,"glints",2);
    for(var c:LibrumCatalog.COLORS)layer(models,c.id()+"_wand_crystal",1);
  }
  private void layer(Map<ResourceLocation,BakedModel> models,String name,int order){
    var quads=new ArrayList<BakedQuad>();
    for(var q:models.get(id(name)).getQuads(null,null,RandomSource.create(0))){
      var face=q.getDirection();
      if(face.getAxis()!=Direction.Axis.Z && (order==4 || order==2))continue;
      var vertices=q.getVertices().clone();
      for(int j=2;j<vertices.length;j+=vertices.length/4)
        vertices[j]=Float.floatToIntBits(Float.intBitsToFloat(vertices[j])+face.getStepZ()*.0012f*order);
      quads.add(new BakedQuad(vertices,TINT.contains(name)?0:-1,face,q.getSprite(),q.isShade(),q.hasAmbientOcclusion()));
    }
    layers.put(name,List.copyOf(quads));
  }
  private final ItemOverrides overrides=new ItemOverrides(){
    @Override public BakedModel resolve(BakedModel model,ItemStack stack,net.minecraft.client.multiplayer.ClientLevel level,
        net.minecraft.world.entity.LivingEntity entity,int seed){
      var p=WandParts.of(stack);
      int key=((p.color().ordinal()*8+p.housing())*8+p.handle())*8+p.cap();
      return cache.computeIfAbsent(key,k->compose(p));
    }
  };
  @Override public ItemOverrides getOverrides(){return overrides;}
  private BakedModel compose(WandParts p){
    var quads=new ArrayList<BakedQuad>();
    for(int i=1;i<=3;i++)quads.addAll(layers.get(WandParts.BODY[8*(i-1)+p.index(i)]));
    if(p.color()==Optics.Color.WHITE){
      quads.addAll(layers.get("crystal"));quads.addAll(layers.get("glints"));
    }else quads.addAll(layers.get(p.color().id()+"_wand_crystal"));
    if(p.handle()==6)quads.addAll(layers.get("runes"));
    if(p.cap()==5)quads.addAll(layers.get("jewel"));
    return new BakedModelWrapper<BakedModel>(originalModel){
      @Override public BakedModel applyTransform(ItemDisplayContext context,PoseStack pose,boolean left){
        var model=super.applyTransform(context,pose,left);
        return model==originalModel?this:model;
      }
      @Override public List<BakedModel> getRenderPasses(ItemStack stack,boolean fabulous){return List.of(this);}
      @Override public List<BakedQuad> getQuads(BlockState state,Direction side,RandomSource rng){return side==null?quads:List.of();}
      @Override public List<BakedQuad> getQuads(BlockState state,Direction side,RandomSource rng,ModelData data,RenderType type){
        return getQuads(state,side,rng);
      }
    };
  }
}

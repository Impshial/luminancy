package dev.luminancy.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import dev.luminancy.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.RenderShape;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
public final class RitualRenderer implements BlockEntityRenderer<RitualEntity> {
  private static final int SIDES=64, TUBE=8;
  private static final float[][] MESH={torus(23),torus(20),torus(17)};
  private static final float[] SPEED={45,-70,100};
  private static final float REST=9.04f/16, TOP=44f/16;
  public RitualRenderer(BlockEntityRendererProvider.Context context) {}
  @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e) {
    e.registerBlockEntityRenderer(Ritual.ENTITY.get(),RitualRenderer::new);
  }
  @SubscribeEvent public static void models(ModelEvent.RegisterAdditional e) {
    for(String name:new String[]{"pylon_body","pylon_cap","pylon"}) e.register(Luminancy.id("block/"+name));
  }
  private static float ease(float value) {float x=Mth.clamp(value,0,1); return x*x*(3-2*x);}
  static float lift(float t) {return ease((t-10)/20)*ease((150-t)/20);}
  static float cap(float t) {return .5f*ease(t/10)*ease((160-t)/10);}
  private static float angle(int ring,float t) {
    if(t<=30 || t>=130) return 0;
    float speed=SPEED[ring]/20;
    float spinning=Math.min(t-30,80);
    // Ease in for six ticks, then maintain the ring's own angular speed.
    float rotation=spinning<6 ? speed*spinning*spinning/12 : speed*(spinning-3);
    if(t<=110) return rotation;
    float u=(t-110)/20;
    float target=180*Math.round((rotation+speed*10)/180);
    return Mth.lerp(ease(u),rotation,target)+speed*20*u*(1-u)*(1-u);
  }
  private static float[] torus(float radius) {
    var result=new float[SIDES*TUBE*4*3]; int k=0;
    for(int a=0;a<SIDES;a++) for(int b=0;b<TUBE;b++) {
      for(int corner=0;corner<4;corner++) {
        double along=2*Math.PI*(a+(corner==2 || corner==3 ? 1 : 0))/SIDES;
        double around=2*Math.PI*(b+(corner==1 || corner==2 ? 1 : 0))/TUBE;
        double r=(radius+Math.cos(around))/16;
        result[k++]=(float)(r*Math.cos(along)); result[k++]=(float)(Math.sin(around)/16); result[k++]=(float)(r*Math.sin(along));
      }
    }
    return result;
  }
  private static float time(RitualAreas.State area,long now,float partial) {
    return area!=null && area.running(now) ? now-area.start()+partial : 0;
  }
  @Override public void render(RitualEntity entity,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay) {
    var mc=Minecraft.getInstance();
    var level=entity.getLevel();
    if(level==null) return;
    var pos=entity.getBlockPos();
    // The component itself is opaque. Sample the exposed space occupied by its model.
    light=LevelRenderer.getLightColor(level,pos.above());
    if(entity.getBlockState().is(Ritual.PYLON.get())) {
      float height=cap(time(RitualView.forPylon(pos),level.getGameTime(),partial));
      if(height<=0) model("pylon",entity,pose,buffers,light,overlay);
      else {
        model("pylon_body",entity,pose,buffers,light,overlay);
        pose.pushPose(); pose.translate(0,height,0);
        model("pylon_cap",entity,pose,buffers,light,overlay); pose.popPose();
      }
      return;
    }
    var area=RitualView.at(pos.below());
    float t=time(area,level.getGameTime(),partial), lift=lift(t);
    if(area!=null && area.formed()) {
      pose.pushPose(); pose.translate(.5,Mth.lerp(lift,REST,TOP),.5);
      var out=buffers.getBuffer(RenderType.entitySolid(Luminancy.id("textures/misc/lumina.png")));
      for(int i=0;i<3;i++) {
        pose.pushPose();
        // A different horizontal tilt axis for each ring; all share one fixed pivot.
        pose.mulPose(Axis.YP.rotationDegrees(i*60));
        pose.mulPose(Axis.XP.rotationDegrees(angle(i,t)));
        float[] mesh=MESH[i]; var matrix=pose.last().pose();
        for(int v=0;v<mesh.length;v+=3)
          out.vertex(matrix,mesh[v],mesh[v+1],mesh[v+2]).color(255,255,255,255).uv(.5f,.5f)
              .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(0,1,0).endVertex();
        pose.popPose();
      }
      pose.popPose();
    }
    var stack=entity.stack();
    if(stack.isEmpty()) return;
    light=LevelRenderer.getLightColor(level,pos.above(lift>.5f ? 2 : 1));
    boolean block=stack.getItem() instanceof BlockItem;
    pose.pushPose(); pose.translate(.5,Mth.lerp(lift,block ? 1.52f : 1.4f,TOP),.5);
    if(block && ((BlockItem)stack.getItem()).getBlock().defaultBlockState().getRenderShape()==RenderShape.MODEL) {
      pose.translate(-.5,-.5,-.5);
      mc.getBlockRenderer().renderSingleBlock(((BlockItem)stack.getItem()).getBlock().defaultBlockState(),pose,buffers,light,overlay);
    } else mc.getItemRenderer().renderStatic(stack,ItemDisplayContext.FIXED,light,overlay,pose,buffers,level,0);
    pose.popPose();
  }
  private static void model(String name,RitualEntity entity,PoseStack pose,MultiBufferSource buffers,int light,int overlay) {
    var mc=Minecraft.getInstance(); var m=mc.getModelManager().getModel(Luminancy.id("block/"+name));
    mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(),buffers.getBuffer(RenderType.entitySolid(InventoryMenu.BLOCK_ATLAS)),
        entity.getBlockState(),m,1,1,1,light,overlay);
  }
}

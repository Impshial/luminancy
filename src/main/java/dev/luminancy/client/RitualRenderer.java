package dev.luminancy.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import dev.luminancy.*;
import static dev.luminancy.client.RitualMotion.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.*;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
public final class RitualRenderer implements BlockEntityRenderer<RitualEntity> {
  private static final int SIDES=64, TUBE=10;
  private static final float[][] MESH={torus(0),torus(1),torus(2)};
  public RitualRenderer(BlockEntityRendererProvider.Context context) {}
  @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e) {
    e.registerBlockEntityRenderer(Ritual.ENTITY.get(),RitualRenderer::new);
  }
  @SubscribeEvent public static void models(ModelEvent.RegisterAdditional e) {
    for(String name:new String[]{"pylon_body","pylon_cap","pylon","pylon_glow","pylon_body_glow","pylon_cap_glow"}) e.register(Luminancy.id("block/"+name));
  }
  private static float[] torus(int ring) {
    var result=new float[SIDES*TUBE*4*7]; int k=0;
    for(int a=0;a<SIDES;a++) for(int b=0;b<TUBE;b++) {
      for(int corner=0;corner<4;corner++) {
        double along=2*Math.PI*(a+(corner==2 || corner==3 ? 1 : 0))/SIDES;
        double around=2*Math.PI*(b+(corner==1 || corner==2 ? 1 : 0))/TUBE;
        double cos=Math.cos(along),sin=Math.sin(along),radial=Math.cos(around),up=Math.sin(around);
        double r=ringRadius(ring)+RING_RADIUS*radial/16;
        result[k++]=(float)(r*cos); result[k++]=(float)(RING_RADIUS*up/16); result[k++]=(float)(r*sin);
        result[k++]=(float)cos; result[k++]=(float)sin; result[k++]=(float)radial; result[k++]=(float)up;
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
      var state=RitualView.forPylon(pos);
      int lane=state==null?0:state.lane(pos);
      float elapsed=lane!=0?time(state,level.getGameTime(),partial):0;
      float height=cap(elapsed);
      if(height<=0) model("pylon",entity,pose,buffers,light,overlay);
      else {
        model("pylon_body",entity,pose,buffers,light,overlay);
        pose.pushPose(); pose.translate(0,height,0);
        model("pylon_cap",entity,pose,buffers,light,overlay); pose.popPose();
      }
      var quote=RitualView.quote(state);
      int band=quote==null?(lane==0?0:lane<0?0xffbf32:0x58f597):
          quote.indicator(Ritual.OFFSETS.indexOf(pos.subtract(state.center())),level.getGameTime()%400+partial);
      RitualEffects.mount(entity,elapsed,partial,pose,buffers,light,overlay,lane,state!=null && state.paid(),band);
      return;
    }
    var area=RitualView.at(pos.below());
    float t=time(area,level.getGameTime(),partial), lift=lift(t);
    if(area!=null && area.formed()) {
      var quote=RitualView.quote(area);
      boolean ready=quote!=null && quote.ready();
      int rgb=area.start()>=0 || ready?0xffffff:quote==null?0x643785:0xffae34;
      float clock=level.getGameTime()%720+partial;
      pose.pushPose(); pose.translate(.5,Mth.lerp(lift,REST,TOP),.5);
      var out=buffers.getBuffer(SpectraBeamMaterial.RITUAL_RING);
      for(int i=0;i<3;i++) {
        pose.pushPose();
        // A different horizontal tilt axis for each ring; all share one fixed pivot.
        if(ready){
          pose.mulPose(Axis.YP.rotationDegrees(clock*(i==1?-.5f:.5f)));
          pose.translate(0,.028*Math.sin(clock*Math.PI/90+i*2),0);
        }
        pose.mulPose(Axis.YP.rotationDegrees(i*60));
        pose.mulPose(Axis.XP.rotationDegrees(angle(i,t)));
        float[] mesh=MESH[i]; var matrix=pose.last().pose();
        // Project the eye onto each radial cross-section. The white stripe then stays
        // centered even on the receding sides of a tilted ring.
        var eye=new org.joml.Matrix4f(matrix).invert();
        for(int v=0;v<mesh.length;v+=7){
          float x=eye.m30()*mesh[v+3]+eye.m32()*mesh[v+4]-ringRadius(i), y=eye.m31();
          float radial=mesh[v+5], up=mesh[v+6];
          out.vertex(matrix,mesh[v],mesh[v+1],mesh[v+2]).color(rgb>>16,rgb>>8&255,rgb&255,255)
              .uv(x*up-y*radial,x*radial+y*up).endVertex();
        }
        pose.popPose();
      }
      pose.popPose();
      if(t>=40&&t<125)RitualEffects.transfer(entity,t,partial,pose,buffers,area);
    }
    var stack=entity.stack();
    if(stack.isEmpty()) return;
    light=LevelRenderer.getLightColor(level,pos.above(lift>.5f ? 2 : 1));
    boolean block=stack.getItem() instanceof BlockItem;
    pose.pushPose(); pose.translate(.5,Mth.lerp(lift,block ? 1.52f : 1.4f,TOP),.5);
    pose.mulPose(Axis.YP.rotationDegrees(((level.getGameTime()%360)+partial)*2));
    if(block)pose.scale(1.45f,1.45f,1.45f);
    mc.getItemRenderer().renderStatic(stack,ItemDisplayContext.FIXED,Math.max(light,LightTexture.pack(10,0)),overlay,pose,buffers,level,0);
    pose.popPose();
  }
  private static void model(String name,RitualEntity entity,PoseStack pose,MultiBufferSource buffers,int light,int overlay) {
    var mc=Minecraft.getInstance(); var m=mc.getModelManager().getModel(Luminancy.id("block/"+name));
    mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(),buffers.getBuffer(RenderType.entitySolid(InventoryMenu.BLOCK_ATLAS)),
        entity.getBlockState(),m,1,1,1,light,overlay);
    var glow=mc.getModelManager().getModel(Luminancy.id("block/"+name+"_glow"));
    mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(),buffers.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS)),
        entity.getBlockState(),glow,1,1,1,LightTexture.FULL_BRIGHT,overlay);
  }
}

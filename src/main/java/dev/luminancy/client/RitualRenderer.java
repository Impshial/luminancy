package dev.luminancy.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import dev.luminancy.*;
import static dev.luminancy.client.RitualMotion.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
public final class RitualRenderer implements BlockEntityRenderer<RitualEntity> {
  private static final int SIDES=64, TUBE=10;
  private static final float[][] MESH={torus(0),torus(1),torus(2)};
  // The atlas solid sheet normally waits for the end of the block-entity pass.
  // Finish just this Pylon before the immediate Spectra batch can write depth.
  private final MultiBufferSource.BufferSource stone=MultiBufferSource.immediate(new BufferBuilder(4096));
  public RitualRenderer(BlockEntityRendererProvider.Context context) {}
  @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e) {
    e.registerBlockEntityRenderer(Ritual.ENTITY.get(),RitualRenderer::new);
  }
  @SubscribeEvent public static void models(ModelEvent.RegisterAdditional e) {
    for(String name:new String[]{"pylon_body","pylon_cap","pylon"}) e.register(Luminancy.id("block/"+name));
  }
  private static float[] torus(int ring) {
    var result=new float[SIDES*TUBE*4*8]; int k=0;
    for(int a=0;a<SIDES;a++) for(int b=0;b<TUBE;b++) {
      for(int corner=0;corner<4;corner++) {
        float turn=(a+(corner==2 || corner==3 ? 1 : 0))/(float)SIDES;
        double along=2*Math.PI*turn;
        double around=2*Math.PI*(b+(corner==1 || corner==2 ? 1 : 0))/TUBE;
        double cos=Math.cos(along),sin=Math.sin(along),radial=Math.cos(around),up=Math.sin(around);
        double r=ringRadius(ring)+RING_RADIUS*radial/16;
        result[k++]=(float)(r*cos); result[k++]=(float)(RING_RADIUS*up/16); result[k++]=(float)(r*sin);
        result[k++]=(float)cos; result[k++]=(float)sin; result[k++]=(float)radial; result[k++]=(float)up;
        result[k++]=turn;
      }
    }
    return result;
  }
  private static float time(RitualAreas.State area,long now,float partial) {
    return area==null?0:area.frame(now,partial);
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
      float elapsed=RitualView.mountFrame(state,pos,level.getGameTime(),partial);
      if(state!=null && state.running(level.getGameTime()))light=LightTexture.FULL_BRIGHT;
      var binding=BindingEffects.mount(pos);
      if(binding!=null){elapsed=binding.frame(partial);lane=binding.debit();light=LightTexture.FULL_BRIGHT;}
      float height=cap(elapsed);
      if(height<=0) model("pylon",entity,pose,stone,light,overlay);
      else {
        model("pylon_body",entity,pose,stone,light,overlay);
        pose.pushPose(); pose.translate(0,height,0);
        model("pylon_cap",entity,pose,stone,light,overlay); pose.popPose();
      }
      stone.endBatch();
      var quote=RitualView.quote(state);
      int band=quote==null?(lane==0?0:lane<0?0xffbf32:0x58f597):
          quote.indicator(Ritual.OFFSETS.indexOf(pos.subtract(state.center())),level.getGameTime()%400+partial);
      RitualEffects.mount(entity,elapsed,partial,pose,buffers,lane,band);
      return;
    }
    var area=RitualView.at(pos.below());
    float t=time(area,level.getGameTime(),partial), lift=lift(t);
    if(area!=null && area.formed()) {
      var quote=RitualView.quote(area);
      boolean ready=quote!=null && quote.ready();
      int rgb=area.start()>=0 || ready?0xffffff:quote==null?0x643785:0xffae34;
      rings(level,partial,pose,buffers,t,ready,rgb,pos.asLong()^area.start());
      if(area.running(level.getGameTime()))RitualEffects.catalystFlight(level,t,partial,pose,buffers,area);
      var burst=RitualView.burst(area.center(),level.getGameTime());
      if(burst!=null)RitualEffects.burst(pose.last().pose(),buffers,burst.center(),burst.progress(level.getGameTime(),partial));
    }
    var stack=entity.stack();
    if(stack.isEmpty()) return;
    light=area!=null && area.running(level.getGameTime())?LightTexture.FULL_BRIGHT
        :LevelRenderer.getLightColor(level,pos.above(lift>.5f ? 2 : 1));
    boolean block=stack.getItem() instanceof BlockItem;
    pose.pushPose(); pose.translate(.5,Mth.lerp(lift,block ? 1.52f : AltarTarget.HEIGHT,TOP),.5);
    pose.mulPose(Axis.YP.rotationDegrees(((level.getGameTime()%360)+partial)*2));
    var ability=displayedImbuement(entity,area,level.getGameTime());
    if(ability!=null)renderName(mc.font,ability,pose,buffers);
    if(block)pose.scale(1.45f,1.45f,1.45f);
    mc.getItemRenderer().renderStatic(stack,ItemDisplayContext.FIXED,Math.max(light,LightTexture.pack(10,0)),overlay,pose,buffers,level,0);
    pose.popPose();
  }
  static void rings(net.minecraft.world.level.Level level,float partial,PoseStack pose,MultiBufferSource buffers,
                    float t,boolean ready,int rgb,long seed){
      float lift=lift(t);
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
        var eye=new Matrix4f(matrix).invert();
        // The ring is self-lit. Use the second UV pair for scrolling Spectra and its atlas frame.
        long now=level.getGameTime();
        int frame=Math.round(ringFrame(i,now,partial)*256);
        for(int v=0;v<mesh.length;v+=8){
          float x=eye.m30()*mesh[v+3]+eye.m32()*mesh[v+4]-ringRadius(i), y=eye.m31();
          float radial=mesh[v+5], up=mesh[v+6];
          out.vertex(matrix,mesh[v],mesh[v+1],mesh[v+2]).color(rgb>>16,rgb>>8&255,rgb&255,255)
              .uv(x*up-y*radial,x*radial+y*up).overlayCoords(Math.round(ringU(i,mesh[v+7],now,partial)*1024),frame).endVertex();
        }
        pose.popPose();
      }
      pose.popPose();
      if(t>10&&t<Ritual.FRAMES)blur(buffers.getBuffer(SpectraBeamMaterial.GUIDE),pose.last().pose(),t);
      if(charge(t)>0)RitualLightning.rings(buffers.getBuffer(SpectraBeamMaterial.SAMPLE_GLOW),pose.last().pose(),
          seed,t);
  }
  static Imbuement displayedImbuement(RitualEntity altar,RitualAreas.State area,long now){
    // At impact the selection clears. Keep the installed name through spin-down and descent.
    if(area!=null && area.paid() && area.running(now))return Imbuement.lastInstalled(altar.stack());
    return altar.selected();
  }

  private static void renderName(Font font,Imbuement ability,PoseStack pose,MultiBufferSource buffers){
    var title=ability.title().getVisualOrderText();
    int width=font.width(title);
    if(width==0)return;
    float scale=Math.min(.023f,1.55f/width);
    pose.pushPose();
    pose.translate(0,.66,0);
    // Keep the item's plane of rotation. Read the opposite face after each half turn.
    if(nameFacesAway(pose.last().pose()))pose.mulPose(Axis.YP.rotationDegrees(180));
    pose.scale(scale,-scale,scale);
    font.drawInBatch(title,-width/2f,-font.lineHeight/2f,0xffffe3a0,true,pose.last().pose(),
        buffers,Font.DisplayMode.NORMAL,0,LightTexture.FULL_BRIGHT);
    pose.popPose();
  }

  // One translucent sweep per ring. Its near edge is hidden by the opaque ring,
  // and it narrows to nothing at the rotation axis. No previous-frame cache or screen blur.
  private static void blur(VertexConsumer out,Matrix4f matrix,float t){
    for(int ring=0;ring<3;ring++){
      Vec3 last=null,tail=null;
      int lastAlpha=0;
      for(int i=0;i<=SIDES;i++){
        double theta=i*2*Math.PI/SIDES;
        var p=ringCenterline(ring,t,theta);
        var delta=travel(ring,t,theta);
        double distance=delta.length();
        int alpha=Math.round(255*blurOpacity(distance));
        var end=distance<.001?p:p.subtract(delta.scale(1+RING_RADIUS/(16*distance)));
        if(i>0&&(alpha>0||lastAlpha>0)){
          RitualEffects.vertex(out,matrix,last,0xfff9ec,lastAlpha);
          RitualEffects.vertex(out,matrix,p,0xfff9ec,alpha);
          RitualEffects.vertex(out,matrix,end,0xffd783,0);
          RitualEffects.vertex(out,matrix,tail,0xffd783,0);
        }
        last=p;tail=end;lastAlpha=alpha;
      }
    }
  }
  private static void model(String name,RitualEntity entity,PoseStack pose,MultiBufferSource buffers,int light,int overlay) {
    var mc=Minecraft.getInstance(); var m=mc.getModelManager().getModel(Luminancy.id("block/"+name));
    mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(),buffers.getBuffer(RenderType.entitySolid(InventoryMenu.BLOCK_ATLAS)),
        entity.getBlockState(),m,1,1,1,light,overlay);
  }
}

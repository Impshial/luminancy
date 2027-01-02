package dev.luminancy.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import dev.luminancy.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import static dev.luminancy.client.RitualMotion.*;

/** All short-lived effects are local meshes derived from the synchronized start tick. */
final class RitualEffects {
  private static final Vec3 UP=new Vec3(0,1,0), X=new Vec3(1,0,0);
  private static final double TAU=Math.PI*2;
  static int density(){
    return switch(Minecraft.getInstance().options.particles().get()){
      case MINIMAL->1;
      case DECREASED->2;
      default->4;
    };
  }
  static void mount(RitualEntity be,float t,float partial,PoseStack pose,MultiBufferSource buffers,int debit,int band){
    var stack=be.stack();
    float y=1+cap(t);
    if(y>1.001)RitualLightning.gap(buffers.getBuffer(SpectraBeamMaterial.SAMPLE_GLOW),pose.last().pose(),
        be.getBlockPos().asLong(),t,y-1);
    if(band!=0){
      var out=buffers.getBuffer(SpectraBeamMaterial.PYLON_BAND);
      var side=new Vec3(0,.017,0);
      // Offset the band just beyond the full-block faces to avoid depth flicker.
      double lo=-.002,hi=1.002;
      var a=new Vec3(lo,.68,lo);
      for(var b:new Vec3[]{new Vec3(hi,.68,lo),new Vec3(hi,.68,hi),new Vec3(lo,.68,hi),a}){
        ribbon(out,pose.last().pose(),a,b,side,band,255);a=b;
      }
    }
    if(stack.isEmpty())return;
    if(debit>=0 && Industry.catalyst(stack)!=null){
      catalyst(be,pose,buffers,new Vec3(.5,y+RitualAreas.State.catalystHeight(be.getLevel().getGameTime(),partial),.5),partial);
    }
  }
  static void catalystFlight(net.minecraft.world.level.Level level,float t,float partial,PoseStack pose,MultiBufferSource buffers,RitualAreas.State state){
    int lane=state.lanes().indexOf(-1);
    if(lane<0)return;
    int i=lane+9;
    var be=RitualPlan.mount(level,state.center(),i);
    if(be==null)return;
    var color=Industry.catalyst(be.stack());
    if(color==null)return;
    var center=catalystPosition(Ritual.OFFSETS.get(i),t,level.getGameTime(),partial);
    catalyst(be,pose,buffers,center,partial);
    RitualLightning.catalyst(buffers.getBuffer(SpectraBeamMaterial.SAMPLE_GLOW),pose.last().pose(),
        center,source(i,t).add(0,-1,0),be.getBlockPos().asLong(),t,color.rgb);
  }
  static void spectra(net.minecraft.world.level.Level level,float t,Matrix4f matrix,MultiBufferSource.BufferSource buffers,RitualAreas.State state){
    // Submit all lanes together so their translucent puffs are depth sorted as one cloud.
    for(int pass=0;pass<2;pass++){
      var type=pass==0?SpectraBeamMaterial.RITUAL_MIST:SpectraBeamMaterial.SAMPLE_GLOW;
      var out=buffers.getBuffer(type);
      for(int lane=0;lane<state.lanes().size();lane++){
        if(state.lanes().get(lane)<=0)continue;
        int i=lane+9;
        var be=RitualPlan.mount(level,state.center(),i);
        if(be==null || !be.reservoir())continue;
        var color=be.vessel().contents().color();
        if(color==null)continue;
        if(pass==0)mist(out,matrix,i,t,color.rgb,Ritual.OFFSETS.get(i));
        else RitualLightning.cloud(out,matrix,i,state.center().asLong()^state.start(),t,color.rgb);
      }
      buffers.endBatch(type);
    }
  }
  static void mist(VertexConsumer out,Matrix4f m,int lane,float t,int rgb,net.minecraft.core.BlockPos offset){
    Vec3 from=new Vec3(offset.getX()+.5,2+cap(t),offset.getZ()+.5),to=orbit(azimuth(offset),0,0),delta=to.subtract(from);
    var sideways=new Vec3(-delta.z,0,delta.x).normalize();
    var camera=Minecraft.getInstance().gameRenderer.getMainCamera();
    var right=new Vec3(camera.getLeftVector()).scale(-1);
    var up=new Vec3(camera.getUpVector());
    int samples=24+16*density();
    double seed=lane*1.723;
    // Reconstruct each puff from its age. No persistent particles or per-puff light sources.
    for(int n=0;n<samples;n++){
      double u=((t-40)/15.0+n*.61803398875+seed)%1;
      double opacity=flow(t,u)*ease((float)u*29)*ease((1-(float)u)*25);
      if(opacity<=0)continue;
      double phase=seed+n*2.39996;
      double swell=Math.sin(Math.PI*u);
      double curl=seed+u*11.6-t*.155;
      double turn=curl+(n%3)*TAU/3+.58*Math.sin(phase+u*5);
      double radius=.035+swell*(.145+.074*Math.sin(phase*3+u*7));
      var normal=sideways.cross(delta.scale(4*u-3*u*u).add(0,5.3*(1-2*u),0)).normalize();
      double drift=.135*swell;
      var p=plume(from,to,u).add(sideways.scale(drift*Math.cos(curl)+radius*Math.cos(turn)))
          .add(normal.scale(drift*Math.sin(curl)+radius*Math.sin(turn)));
      double size=(.232+.174*swell)*(.87+.25*Math.sin(phase+t*.079));
      double spin=phase+t*.061+u*3.5;
      double dx=size*Math.cos(spin),dy=size*Math.sin(spin);
      Vec3 a=right.scale(dx).add(up.scale(dy)),b=up.scale(dx).subtract(right.scale(dy));
      int alpha=(int)(opacity*(.78+.22*Math.sin(phase+u*13))*8800/samples);
      puff(out,m,p,a,b,rgb,alpha);
      if(n%4==0)puff(out,m,p,a.scale(.12),b.scale(.12),0xfffcef,(int)(176*opacity));
    }
    if(t<55)return;
    // Continue the soft plume around the whole set. Stagger ages so the cloud grows
    // from the inlet and the last puffs keep circulating after the Reservoir drains.
    double entry=azimuth(offset);
    int count=40+32*density();
    for(int n=0;n<count;n++){
      float age=(t-55+n*ORBIT_LIFETIME/count)%ORBIT_LIFETIME;
      float strength=orbitStrength(t,age);
      if(strength<=0)continue;
      double phase=seed+n*2.39996, spin=phase+t*.09;
      var p=orbit(entry,age,phase);
      double size=.23+.055*Math.sin(phase+age*.38);
      double dx=size*Math.cos(spin),dy=size*Math.sin(spin);
      var a=right.scale(dx).add(up.scale(dy));
      var b=up.scale(dx).subtract(right.scale(dy));
      int alpha=(int)(strength*(.76+.24*Math.cos(phase+age*.22))*14200/count);
      puff(out,m,p,a,b,rgb,alpha);
      if(n%4==0)puff(out,m,p,a.scale(.14),b.scale(.14),0xfffcef,(int)(202*strength));
    }
  }
  private static void puff(VertexConsumer out,Matrix4f m,Vec3 p,Vec3 a,Vec3 b,int rgb,int alpha){
    for(int i=0;i<4;i++){
      int x=i==0||i==3?-1:1,y=i<2?-1:1;
      out.vertex(m,(float)(p.x+x*a.x+y*b.x),(float)(p.y+x*a.y+y*b.y),(float)(p.z+x*a.z+y*b.z))
          .color(rgb>>16&255,rgb>>8&255,rgb&255,alpha).uv(x,y).endVertex();
    }
  }
  static void burst(Matrix4f m,MultiBufferSource buffers,Vec3 center,float u){
    var out=buffers.getBuffer(SpectraBeamMaterial.SAMPLE_GLOW);
    for(int i=0;i<7;i++)spark(out,m,center,(1-u)*(.16+i*.089),0xffffff,180-i*22);
    for(int i=0;i<density()*18;i++){
      double a=i*2.39996, y=2*((i*.618)%1)-1, r=Math.sqrt(1-y*y);
      var dir=new Vec3(Math.cos(a)*r,y,Math.sin(a)*r);
      var at=center.add(dir.scale((.18+u*1.28)*(.7+.25*Math.sin(i))));
      line(out,m,at,at.add(dir.scale(.22*(1-u))),.02*(1-u),0xffffff,(int)(255*(1-u)));
    }
  }
  private static void catalyst(RitualEntity mount,PoseStack pose,MultiBufferSource buffers,Vec3 center,float partial){
    var mc=Minecraft.getInstance();
    float scale=.8f;
    pose.pushPose();
    pose.translate(center.x,center.y,center.z);
    pose.mulPose(Axis.YP.rotationDegrees(catalystYaw(mount.getLevel().getGameTime(),partial)));
    pose.scale(scale,scale,scale);
    mc.getItemRenderer().renderStatic(mount.stack(),ItemDisplayContext.FIXED,LightTexture.FULL_BRIGHT,
        OverlayTexture.NO_OVERLAY,pose,buffers,mount.getLevel(),0);
    pose.popPose();
  }
  private static void spark(VertexConsumer out,Matrix4f m,Vec3 p,double size,int rgb,int alpha){
    // Eight facets keep sparks round from above as well as from the side.
    var top=p.add(0,size,0);var bottom=p.add(0,-size,0);
    Vec3 a=p.add(size,0,0);
    for(int i=1;i<=4;i++){
      var b=p.add(i==2?-size:i==4?size:0,0,i==1?size:i==3?-size:0);
      vertex(out,m,a,rgb,alpha);vertex(out,m,top,rgb,alpha);
      vertex(out,m,b,rgb,alpha);vertex(out,m,bottom,rgb,alpha);
      a=b;
    }
  }
  static void line(VertexConsumer out,Matrix4f m,Vec3 a,Vec3 b,double width,int rgb,int alpha){
    var dir=b.subtract(a).normalize();
    var side=dir.cross(Math.abs(dir.y)>.88?X:UP).normalize().scale(width);
    ribbon(out,m,a,b,side,rgb,alpha);
    ribbon(out,m,a,b,dir.cross(side),rgb,alpha);
  }
  private static void ribbon(VertexConsumer out,Matrix4f m,Vec3 a,Vec3 b,Vec3 side,int rgb,int alpha){
    vertex(out,m,a.add(side),rgb,alpha);vertex(out,m,a.subtract(side),rgb,alpha);
    vertex(out,m,b.subtract(side),rgb,alpha);vertex(out,m,b.add(side),rgb,alpha);
  }
  static void vertex(VertexConsumer out,Matrix4f m,Vec3 p,int rgb,int alpha){
    out.vertex(m,(float)p.x,(float)p.y,(float)p.z).color(rgb>>16&255,rgb>>8&255,rgb&255,alpha).endVertex();
  }
}

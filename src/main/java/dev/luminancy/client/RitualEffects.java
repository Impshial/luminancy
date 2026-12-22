package dev.luminancy.client;

import com.mojang.blaze3d.vertex.*;
import dev.luminancy.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import static dev.luminancy.client.RitualMotion.*;

/** All short-lived effects are local meshes derived from the synchronized start tick. */
final class RitualEffects {
  private static final Vec3 UP=new Vec3(0,1,0), X=new Vec3(1,0,0);
  private static final double TAU=Math.PI*2;
  private static int density(){
    return switch(Minecraft.getInstance().options.particles().get()){
      case MINIMAL->1;
      case DECREASED->2;
      default->4;
    };
  }
  static void mount(RitualEntity be,float t,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay,int debit,boolean paid,int band){
    var stack=be.stack();
    var level=be.getLevel();
    long now=level.getGameTime();
    float y=1+cap(t);
    if(y>1.001)bridge(pose,buffers,be.getBlockPos().asLong(),t,y-1);
    if(band!=0){
      var out=buffers.getBuffer(SpectraBeamMaterial.PYLON_BAND);
      var side=new Vec3(0,.017,0);
      var a=new Vec3(.123,.68,.123);
      for(var b:new Vec3[]{new Vec3(.877,.68,.123),new Vec3(.877,.68,.877),new Vec3(.123,.68,.877),a}){
        ribbon(out,pose.last().pose(),a,b,side,band,255);a=b;
      }
    }
    if(stack.isEmpty())return;
    if(be.reservoir()){
      var stored=SpectraContents.of(stack);
      pose.pushPose();pose.translate(0,y,0);
      float amount=Math.min(1,units(t,stored.units(),debit,paid)/(float)SpectraContents.capacity(stack));
      if(amount>.0001){
        var glow=buffers.getBuffer(SpectraBeamMaterial.SAMPLE_GLOW);
        double phase=(now%100+partial)*TAU/100;
        Vec3 last=null;
        for(int k=0;k<=32;k++){
          double u=k/32d, angle=u*TAU*1.8+phase;
          Vec3 p=new Vec3(.5+.157*Math.cos(angle),.063+amount*.795*u,.5+.157*Math.sin(angle));
          if(last!=null){
            line(glow,pose.last().pose(),last,p,.037,stored.color().rgb,114);
            line(glow,pose.last().pose(),last,p,.013,0xffffff,241);
          }
          last=p;
        }
        SpectraReservoirRenderer.renderFill(pose,buffers,now,be.getBlockPos().asLong(),stored.color(),amount,false,151);
      }
      var mc=Minecraft.getInstance();
      var model=mc.getModelManager().getModel(Luminancy.id("block/reservoir"));
      for(var part:model.getRenderPasses(stack,true))for(var layer:part.getRenderTypes(stack,true))
        mc.getItemRenderer().renderModelLists(part,stack,light,overlay,pose,
            ItemRenderer.getFoilBufferDirect(buffers,layer,true,stack.hasFoil()));
      pose.popPose();
    }else{
      var color=Industry.catalyst(stack);
      if(color!=null&&t<100){
        crystal(pose,buffers,hover(y,now,partial),color.rgb,(now%80+partial)*TAU/80,1);
      }
    }
  }
  private static Vec3 hover(float y,long tick,float partial){
    return new Vec3(.5,y+.39+.042*Math.sin(((tick%60)+partial)*TAU/60),.5);
  }
  private static void bridge(PoseStack pose,MultiBufferSource buffers,long seed,float t,float gap){
    var out=buffers.getBuffer(SpectraBeamMaterial.SAMPLE_GLOW);
    var matrix=pose.last().pose();
    int alpha=(int)(248*ease(gap/.15f));
    for(int arc=0;arc<5;arc++){
      double theta=arc*TAU/5+(seed%47)+t*.039;
      Vec3 root=new Vec3(.5+.22*Math.cos(theta),.75,.5+.22*Math.sin(theta)),a=root;
      for(int i=1;i<=7;i++){
        double u=i/7d,jitter=Math.sin(Math.PI*u)*gap*.158;
        double noise=theta*13+i*4+t*1.35;
        var b=root.add(Math.sin(noise)*jitter,u*gap,Math.sin(noise*1.7)*jitter);
        line(out,matrix,a,b,.028,0xffffff,alpha/5);
        line(out,matrix,a,b,.008,0xffffff,alpha);a=b;
      }
    }
  }
  static void transfer(RitualEntity altar,float t,float partial,PoseStack pose,MultiBufferSource buffers,RitualAreas.State state){
    var level=altar.getLevel(); var floor=altar.getBlockPos().below();
    var matrix=pose.last().pose();
    if(t>=120){
      if(RitualView.showBurst(floor))burst(matrix,buffers,t);
      return;
    }
    for(int i=9;i<Ritual.OFFSETS.size();i++){
      var pos=floor.offset(Ritual.OFFSETS.get(i));
      if(!level.hasChunkAt(pos)||!(level.getBlockEntity(pos) instanceof RitualEntity be)||state.lane(pos)==0||be.stack().isEmpty())continue;
      if(be.reservoir()){
        var color=SpectraContents.of(be.stack()).color();
        if(color==null)continue;
        mist(buffers.getBuffer(SpectraBeamMaterial.RITUAL_MIST),matrix,i,t,color.rgb);
        if(t>=55)wisps(buffers.getBuffer(SpectraBeamMaterial.GUIDE),matrix,i,t,color.rgb);
      }else if(t>=100 && Industry.catalyst(be.stack())!=null){
        var origin=hover(1.5f,level.getGameTime(),partial).add(pos.getX()-floor.getX(),0,pos.getZ()-floor.getZ());
        float u=ease((t-100)/20);
        crystal(pose,buffers,arc(origin,PIVOT,u),Industry.catalyst(be.stack()).rgb,
            (level.getGameTime()%80+partial)*TAU/80,1-ease((t-115)/5));
      }
    }
  }
  private static void mist(VertexConsumer out,Matrix4f m,int lane,float t,int rgb){
    Vec3 from=source(lane,t),to=contact(lane,t),delta=to.subtract(from);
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
  }
  private static void puff(VertexConsumer out,Matrix4f m,Vec3 p,Vec3 a,Vec3 b,int rgb,int alpha){
    for(int i=0;i<4;i++){
      int x=i==0||i==3?-1:1,y=i<2?-1:1;
      out.vertex(m,(float)(p.x+x*a.x+y*b.x),(float)(p.y+x*a.y+y*b.y),(float)(p.z+x*a.z+y*b.z))
          .color(rgb>>16&255,rgb>>8&255,rgb&255,alpha).uv(x,y).endVertex();
    }
  }
  private static void wisps(VertexConsumer out,Matrix4f m,int lane,float t,int rgb){
    int samples=density()*10, ring=lane%3;
    double collapse=ease((t-100)/20), radius=1-collapse;
    double spin=(t-40)*.09+Math.pow(Math.max(0,t-100),2)*.014;
    for(int n=0;n<samples;n++){
      double strand=n%2==0?1:-1, seed=n*4.718+lane*8.7;
      double lag=(double)n/samples;
      if(t<55+lag*27)continue;
      double theta=longitude(lane)+strand*(spin-lag*3.5)+.045*Math.sin(seed+t*.18);
      double wiggle=.116+.045*Math.sin(seed+spin*2);
      var p=point(ring,t,theta,wiggle).add(0,.10*Math.sin(seed+theta*4),0).scale(radius).add(PIVOT);
      double size=(.017+.010*(1+Math.cos(seed+t*.27)))*Math.sqrt(radius);
      spark(out,m,p,size,rgb,235);
      var tail=PIVOT.add(point(ring,t,theta-strand*.057,wiggle).add(0,.10*Math.sin(seed+theta*4),0).scale(radius));
      line(out,m,p,tail,size*.68,rgb,176);
    }
    var hit=contact(lane,t);
    for(int j=0;j<density()*3;j++){
      double u=(t*.112+j*.618)%1, a=j*8.8+lane;
      var p=hit.add(Math.sin(a)*u*.24,u*(.26-u*.19),Math.cos(a)*u*.24);
      spark(out,m,p,.025*(1-u)*flow(t,1),rgb,(int)(250*flow(t,1)));
    }
  }
  private static void burst(Matrix4f m,MultiBufferSource buffers,float t){
    float u=(t-120)/5;
    var out=buffers.getBuffer(SpectraBeamMaterial.SAMPLE_GLOW);
    for(int i=0;i<7;i++)spark(out,m,PIVOT,(1-u)*(.16+i*.089),0xffffff,180-i*22);
    for(int i=0;i<density()*18;i++){
      double a=i*2.39996, y=2*((i*.618)%1)-1, r=Math.sqrt(1-y*y);
      var dir=new Vec3(Math.cos(a)*r,y,Math.sin(a)*r);
      var at=PIVOT.add(dir.scale((.18+u*1.28)*(.7+.25*Math.sin(i))));
      line(out,m,at,at.add(dir.scale(.22*(1-u))),.02*(1-u),0xffffff,(int)(255*(1-u)));
    }
  }
  private static void crystal(PoseStack pose,MultiBufferSource buffers,Vec3 center,int rgb,double turn,float scale){
    var m=pose.last().pose();var out=buffers.getBuffer(SpectraBeamMaterial.GUIDE);
    double radius=.175*scale;
    for(int i=0;i<8;i++){
      double a=turn+i*TAU/8,b=a+TAU/8;
      var first=center.add(radius*Math.cos(a),0,radius*Math.sin(a));
      var next=center.add(radius*Math.cos(b),0,radius*Math.sin(b));
      for(int side:new int[]{-1,1}){
        var peak=center.add(0,side*.29*scale,0);
        float intensity=(float)(.70+.16*Math.cos(a*3)+side*.14);
        int shade=(int)((rgb>>16)*intensity)<<16|(int)((rgb>>8&255)*intensity)<<8|(int)((rgb&255)*intensity);
        vertex(out,m,peak,side>0?0xfffada:shade,249);vertex(out,m,first,shade,249);
        vertex(out,m,next,shade,249);vertex(out,m,peak,shade,249);
      }
    }
    // A narrow highlight follows one edge without drawing a square halo over the facets.
    var edge=center.add(radius*Math.cos(turn),0,radius*Math.sin(turn));
    line(buffers.getBuffer(SpectraBeamMaterial.SAMPLE_GLOW),m,center.add(0,.29*scale,0),edge,
        .009*scale,0xfff9ee,168);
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
  private static void line(VertexConsumer out,Matrix4f m,Vec3 a,Vec3 b,double width,int rgb,int alpha){
    var dir=b.subtract(a).normalize();
    var side=dir.cross(Math.abs(dir.y)>.88?X:UP).normalize().scale(width);
    ribbon(out,m,a,b,side,rgb,alpha);
    ribbon(out,m,a,b,dir.cross(side),rgb,alpha);
  }
  private static void ribbon(VertexConsumer out,Matrix4f m,Vec3 a,Vec3 b,Vec3 side,int rgb,int alpha){
    vertex(out,m,a.add(side),rgb,alpha);vertex(out,m,a.subtract(side),rgb,alpha);
    vertex(out,m,b.subtract(side),rgb,alpha);vertex(out,m,b.add(side),rgb,alpha);
  }
  private static void vertex(VertexConsumer out,Matrix4f m,Vec3 p,int rgb,int alpha){
    out.vertex(m,(float)p.x,(float)p.y,(float)p.z).color(rgb>>16&255,rgb>>8&255,rgb&255,alpha).endVertex();
  }
}

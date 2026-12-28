package dev.luminancy.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.luminancy.client.light.LightSources;
import java.util.*;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** A brief discharge along the server's exact hit path. The return stroke reuses the channel. */
final class ChainBolt {
  private static final int TICKS=7;
  private final long start;
  private final List<Vec3> path;
  private record Stroke(Vec3 a,Vec3 b,double width){}
  private final List<Stroke> strokes=new ArrayList<>();
  private record Light(ChainBolt bolt,int jump){}

  ChainBolt(long start,long seed,List<Vec3> path){
    this.start=start;
    this.path=path;
    var random=new Random(seed);
    for(int i=1;i<path.size();i++){
      Vec3 a=path.get(i-1),b=path.get(i),delta=b.subtract(a);
      double length=delta.length();
      if(length<.01)continue;
      Vec3 side=delta.cross(Math.abs(delta.y)>.9*length?new Vec3(1,0,0):new Vec3(0,1,0)).normalize();
      Vec3 up=delta.cross(side).normalize();
      // Midpoint displacement keeps the coarse turns visible beneath the small jagged ones.
      var channel=new Vec3[17];
      channel[0]=a;channel[16]=b;
      for(int step=8;step>0;step/=2){
        for(int j=step;j<16;j+=step*2){
          double bend=Math.min(.46,length*.18)*Math.pow(step/8.,.72);
          channel[j]=channel[j-step].lerp(channel[j+step],.5)
              .add(side.scale(random.nextGaussian()*bend*.62)).add(up.scale(random.nextGaussian()*bend*.62));
        }
      }
      for(int j=1;j<=16;j++)strokes.add(new Stroke(channel[j-1],channel[j],.028));
      for(int j=3;j<=12;j+=4){
        Vec3 pt=channel[j+random.nextInt(3)];
        double turn=random.nextDouble()*Math.PI*2;
        var outward=side.scale(Math.cos(turn)).add(up.scale(Math.sin(turn)));
        var branch=outward.scale(.9).add(delta.normalize().scale(.55));
        for(int k=0;k<5;k++){
          var next=pt.add(branch.add(side.scale(random.nextGaussian()*.46))
              .add(up.scale(random.nextGaussian()*.46)).scale(Math.min(.18,length*.058)));
          strokes.add(new Stroke(pt,next,.015-.0025*k));
          pt=next;
        }
      }
    }
  }

  boolean expired(long tick){return tick-start>=TICKS || tick<start;}
  static float strength(double age){
    if(age<0 || age>=TICKS)return 0;
    if(age<1.5)return 1;
    if(age<3)return .34f;
    return (float)((TICKS-age)/(TICKS-3));
  }
  void lights(long tick,Map<Object,LightSources.Moving> lights){
    float power=strength(tick-start);
    if(power<=0)return;
    for(int i=1;i<path.size();i++)
      lights.put(new Light(this,i),new LightSources.Moving(path.get(i-1),path.get(i),0xbfdcff,5,15*power));
  }
  void render(VertexConsumer out,Matrix4f matrix,Vec3 eye,double now){
    float power=strength(now-start);
    if(power<=0)return;
    for(var stroke:strokes){
      Vec3 a=stroke.a.subtract(eye),b=stroke.b.subtract(eye);
      double width=stroke.width*(.6+.4*power);
      var overlap=b.subtract(a).normalize().scale(width*.48);
      a=a.subtract(overlap);b=b.add(overlap);
      RitualEffects.line(out,matrix,a,b,width*5.5,0x5785ff,(int)(32*power));
      RitualEffects.line(out,matrix,a,b,width*2.2,0x82baff,(int)(92*power));
      RitualEffects.line(out,matrix,a,b,width,0xffffff,(int)(255*power));
    }
  }
}

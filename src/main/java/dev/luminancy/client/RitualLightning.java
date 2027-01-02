package dev.luminancy.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Random;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import static dev.luminancy.client.RitualEffects.*;
import static dev.luminancy.client.RitualMotion.*;

/** Short, local discharges. A stroke follows both moving endpoints without rerolling every frame. */
final class RitualLightning {
  private static final Vec3 UP=new Vec3(0,1,0), X=new Vec3(1,0,0);
  private static final int CORONA=0xb4a2ff;

  static void rings(VertexConsumer out,Matrix4f matrix,long seed,float t){
    Vec3 pivot=new Vec3(.5,REST+(TOP-REST)*lift(t),.5);
    int count=density()==1?2:4;
    for(int i=0;i<count;i++){
      float clock=t+i*2;
      float intensity=charge(t)*strike(clock%8);
      if(intensity<=0)continue;
      int cycle=(int)(clock/8),ring=(i+cycle)%3;
      var random=new Random(seed+cycle*7919L+i*463L);
      double theta=random.nextDouble()*Math.PI*2;
      Vec3 a=pivot.add(point(ring,t,theta,0));
      Vec3 b;
      if(t>=100&&t<125&&i%2==0){
        b=pivot;
      }else if(i==1&&t<100){
        // Ground one branch at the raised altar's top face.
        b=new Vec3(.5+.29*Math.cos(theta),1,.5+.29*Math.sin(theta));
      }else{
        int other=(ring+1)%3;
        Vec3 radial=a.subtract(pivot);
        double nearest=Math.atan2(radial.dot(point(other,t,Math.PI/2,0)),radial.dot(point(other,t,0,0)));
        b=pivot.add(point(other,t,nearest+.48+random.nextDouble()*.45,0));
      }
      bolt(out,matrix,a,b,random,intensity,CORONA);
    }
  }

  static void cloud(VertexConsumer out,Matrix4f matrix,int lane,long seed,float t,int rgb){
    // Only light short stretches of the mist. Its leading and trailing edges travel with the flow.
    cloud(out,matrix,lane,seed,t,rgb,source(lane,t),orbitEntry(lane));
  }
  static void cloud(VertexConsumer out,Matrix4f matrix,int lane,long seed,float t,int rgb,Vec3 from,Vec3 to){
    for(int i=0;i<(density()==1?1:2);i++){
      float clock=t+lane*3+i*6;
      int cycle=(int)(clock/13);
      float pulse=strike(clock%13);
      if(pulse<=0)continue;
      var random=new Random(seed+lane*113L+cycle*2897L+i);
      double begin=switch((cycle+i+lane)%3){
        case 0->0;
        case 1->.70;
        default->.20+random.nextDouble()*.30;
      };
      double end=begin+.30;
      float strength=pulse*Math.min(flow(t,begin),flow(t,end));
      if(strength>0)bolt(out,matrix,plume(from,to,begin),plume(from,to,end),random,strength,rgb);
    }
  }

  static void gap(VertexConsumer out,Matrix4f matrix,long seed,float t,float gap){
    for(int i=0;i<3;i++){
      float clock=t+2*i;
      var random=new Random(seed+(int)(clock/6)*431L+i*29L);
      double theta=random.nextDouble()*Math.PI*2;
      var a=new Vec3(.5+.245*Math.cos(theta),.75,.5+.245*Math.sin(theta));
      bolt(out,matrix,a,a.add(0,gap,0),random,ease(gap/.15f)*(.28f+.72f*strike(clock%6)),CORONA);
    }
  }

  static void catalyst(VertexConsumer out,Matrix4f matrix,Vec3 center,Vec3 origin,long seed,float t,int rgb){
    float pulse=strike(t%11)*charge(t);
    if(pulse<=0)return;
    var random=new Random(seed+(int)(t/11)*173L);
    double theta=random.nextDouble()*Math.PI*2;
    var side=new Vec3(Math.cos(theta),0,Math.sin(theta));
    bolt(out,matrix,center.add(side.scale(.15)),origin.add(side.scale(.29)),random,pulse,rgb);
  }

  static void impact(VertexConsumer out,Matrix4f matrix,Vec3 center,long seed,float age){
    float strength=strike(age);
    if(strength>0)bolt(out,matrix,center.add(0,4,0),center,new Random(seed),strength,0xffffff);
  }
  private static void bolt(VertexConsumer out,Matrix4f matrix,Vec3 a,Vec3 b,Random random,float intensity,int rgb){
    var delta=b.subtract(a);
    double length=delta.length();
    if(length<.035)return;
    var side=delta.cross(Math.abs(delta.y)>.9*length?X:UP).normalize();
    var up=delta.cross(side).normalize();
    int steps=Math.min(18,4+(int)(length*6));
    double spread=Math.min(.19,length*.21);
    Vec3 prev=a;
    for(int i=1;i<=steps;i++){
      double u=(double)i/steps;
      double bend=spread*Math.sin(Math.PI*u);
      Vec3 next=i==steps?b:a.lerp(b,u).add(side.scale((random.nextDouble()*2-1)*bend))
          .add(up.scale((random.nextDouble()*2-1)*bend));
      stroke(out,matrix,prev,next,.010,intensity,rgb);
      if(i==steps/2&&length>.55&&density()>1){
        var fork=next.add(side.scale(spread*1.6)).add(delta.scale(.09));
        stroke(out,matrix,next,fork,.006,intensity*.8f,rgb);
        stroke(out,matrix,fork,fork.add(up.scale(spread)).add(delta.scale(.14)),.004,intensity*.56f,rgb);
      }
      prev=next;
    }
  }

  private static void stroke(VertexConsumer out,Matrix4f matrix,Vec3 a,Vec3 b,double width,float power,int rgb){
    line(out,matrix,a,b,width*3.6,rgb,(int)(42*power));
    line(out,matrix,a,b,width,0xffffff,(int)(250*power));
  }
}

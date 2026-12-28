package dev.luminancy.client;

import dev.luminancy.Ritual;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Positions are relative to the altar's lower corner, in blocks. */
final class RitualMotion {
  static final float RING_RADIUS=.82f; // model pixels
  static final float REST=9.04f/16, TOP=44f/16;
  static final Vec3 PIVOT=new Vec3(.5,TOP,.5);
  static boolean nameFacesAway(Matrix4f pose){
    // The local +Z axis is the front normal. Translation points from the eye to the item.
    return pose.m20()*pose.m30()+pose.m21()*pose.m31()+pose.m22()*pose.m32()>0;
  }
  static float ease(float x){x=Mth.clamp(x,0,1);return x*x*(3-2*x);}
  static float lift(float t){return ease((t-10)/20)*ease((Ritual.FRAMES-t)/20);}
  static float charge(float t){return ease((t-12)/18)*ease((140-t)/15);}
  // A short strike and a dimmer return stroke. The bolt geometry stays fixed during both.
  static float strike(float age){
    return ease(age/.45f)*ease((2.5f-age)/1.8f)+.62f*ease((age-2.5f)/.4f)*ease((4-age)/1.1f);
  }
  static float cap(float t){return dev.luminancy.RitualAreas.State.capLift(t);}
  // The leading edge leaves the lid at 40 and the last of the mist rises away at 100.
  static float flow(float t,double u){
    float age=(float)(t-40-15*u);
    return ease(age/4)*ease((64-age)/5);
  }
  static Vec3 plume(Vec3 from,Vec3 to,double u){
    // Leave the neck vertically and arc into the orbit around the entire assembly.
    double along=u*u*(2-u);
    return new Vec3(Mth.lerp(along,from.x,to.x),Mth.lerp(u,from.y,to.y)+5.3*u*(1-u),Mth.lerp(along,from.z,to.z));
  }
  static float units(float t,int stored,int debit,boolean paid){
    return paid?stored:Math.max(0,stored-Math.max(0,debit)*ease((t-40)/60));
  }
  static float angle(int ring,float t){
    if(t<=30||t>=140)return 0;
    // Integrate two linear velocity ramps. 97.5 full-speed ticks give whole half-turns.
    float elapsed=t<40?(t-30)*(t-30)/20:t<125?t-35:97.5f-(140-t)*(140-t)/30;
    return elapsed/97.5f*(ring==0?360:ring==1?-540:720);
  }
  static float ringRadius(int ring){return (23-3*ring)/16f;}
  // Whole tiles around the loop, one tile per second. Adjacent rings counterflow.
  static float ringU(int ring,float turn,long ticks,float partial){
    float scroll=((ticks%20)+partial)/20f;
    return turn*(12-2*ring)+(ring==1?scroll:-scroll);
  }
  static float ringFrame(int ring,long ticks,float partial){
    return (Math.floorMod(ticks+ring*63,3*SpectraReservoirRenderer.FRAMES)+partial)/3f;
  }
  static Vec3 point(int ring,float t,double theta,double offset){
    double yaw=ring*Math.PI/3,tilt=Math.toRadians(angle(ring,t));
    double radius=ringRadius(ring)+offset;
    double x=Math.cos(theta)*radius, z=Math.sin(theta)*radius;
    return new Vec3(x*Math.cos(yaw)+z*Math.cos(tilt)*Math.sin(yaw),-z*Math.sin(tilt),
        -x*Math.sin(yaw)+z*Math.cos(tilt)*Math.cos(yaw));
  }
  // A short shutter measured in game ticks, independent of the render frame rate.
  // Never sample across the switch back to level geometry at the end of rotation.
  static Vec3 ringCenterline(int ring,float t,double theta){
    return point(ring,t,theta,0).add(.5,REST+(TOP-REST)*lift(t),.5);
  }
  static Vec3 travel(int ring,float t,double theta){
    if(t<=10||t>=Ritual.FRAMES)return Vec3.ZERO;
    float previous=Math.max(t>=140?140:t>=30?30:10,t-.95f*Ritual.FRAMES/Ritual.DURATION);
    return ringCenterline(ring,t,theta).subtract(ringCenterline(ring,previous,theta));
  }
  static float blurOpacity(double distance){
    return .20f*ease((float)distance/.145f);
  }
  static Vec3 source(int index,float t){
    var off=Ritual.OFFSETS.get(index);
    return new Vec3(off.getX()+.5,2+cap(t),off.getZ()+.5);
  }
  static double azimuth(BlockPos off){return Math.atan2(off.getZ(),off.getX());}
  static final float ORBIT_LIFETIME=44;
  static float orbitStrength(float t,float age){
    return flow(t-age,1)*ease((ORBIT_LIFETIME-age)/8)*ease((Ritual.IMPACT_FRAME-t)/7);
  }
  // Each plume enters on its own side. Its mist circles the common pivot, independent of ring tilt.
  static Vec3 orbit(double entry,double age,double seed){
    double turn=age*.17, spread=ease((float)age/5);
    double latitude=-.43*Math.sin(turn)+spread*(.16*Math.sin(2*turn+entry)+.06*Math.sin(seed+turn*3));
    double radius=1.90+spread*.085*Math.cos(seed+turn*2);
    double horizontal=radius*Math.cos(latitude);
    return PIVOT.add(horizontal*Math.cos(entry+turn),radius*Math.sin(latitude),horizontal*Math.sin(entry+turn));
  }
  static Vec3 orbitEntry(int index){return orbit(azimuth(Ritual.OFFSETS.get(index)),0,0);}
  // Use world time for idle motion, independent of whether an Altar has formed.
  static float catalystYaw(long ticks,float partial){
    return (Math.floorMod(ticks,80)+partial)*4.5f;
  }
  static float swirlVolume(float t){
    return ease((t-40)/15)*ease((Ritual.IMPACT_FRAME-t)/8);
  }
  static Vec3 catalystImpact(BlockPos off){
    return ringCenterline(0,Ritual.IMPACT_FRAME,azimuth(off));
  }
  static float shake(float progress,double distance){
    return .16f*ease((float)(12-distance)/8)*ease(progress*8)*ease(1-progress);
  }
  static Vec3 catalystPosition(BlockPos off,float t,long ticks,float partial){
    // Launch from the current bob height, then smoothly release the idle motion.
    double height=Mth.lerp((double)ease(t/10),dev.luminancy.RitualAreas.State.catalystHeight(ticks,partial),.47);
    var from=new Vec3(.5+off.getX(),1+cap(t)+height,.5+off.getZ());
    return arc(from,catalystImpact(off),Math.min(1,t/Ritual.IMPACT_FRAME));
  }
  static Vec3 arc(Vec3 start,Vec3 end,double u){return start.lerp(end,u).add(0,6.2*u*(1-u),0);}
}

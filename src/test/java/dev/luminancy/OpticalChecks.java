package dev.luminancy;
import java.util.Map;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import static dev.luminancy.Optics.Color.*;

public final class OpticalChecks {
  public static void run(){
    var diagonal=new ExtractionDamage.Segment(new BeamTrace.Segment(Vec3.ZERO,new Vec3(2,0,2),Map.of(CYAN,4)));
    check(diagonal.intersects(new AABB(.9,0,.9,1.1,1,1.1)),"diagonal beam crosses hitbox");
    check(!diagonal.intersects(new AABB(.9,0,.5,1,1,.6)),"inside diagonal bounds but outside beam");
    var straight=new ExtractionDamage.Segment(new BeamTrace.Segment(Vec3.ZERO,new Vec3(2,0,0),Map.of()));
    check(straight.intersects(new AABB(.9,.12,-.01,1,1,.01)),"outer core touches hitbox");
    check(!straight.intersects(new AABB(.9,.1,.1,1,1,.2)),"round core excludes corners");
    check(!straight.intersects(new AABB(2.01,0,0,2.1,.1,.1)),"beam ends at its flat cap");
    check(!straight.intersects(new AABB(.9,.14,0,1,1,.1)),"visual halo outside damage radius");
    var tied=Map.of(BLUE,2,CYAN,2);
    var auto=BeamRouting.split(tied,null,false);
    check(auto.left().equals(Map.of(CYAN,2))&&auto.right().equals(Map.of(BLUE,2)),"tie order and two-pure split");
    check(BeamRouting.split(tied,BLUE,false).left().equals(Map.of(BLUE,2)),"matching lens");
    var missing=BeamRouting.split(tied,RED,false);check(missing.left().isEmpty()&&missing.right().equals(tied),"missing lens");
    check(BeamRouting.split(tied,RED,true).right().isEmpty(),"capped remainder");
    var cane=Map.of(GREEN,4);
    check(BeamRouting.split(cane,RED,false).right().equals(cane),"unmatched pure goes right");
    check(BeamRouting.split(cane,GREEN,false).left().equals(cane),"matched pure goes left");
    check(BeamRouting.split(cane,null,false).left().equals(cane),"bare pure goes left");
    var absorbed=BeamRouting.split(cane,RED,true);
    check(absorbed.left().isEmpty()&&absorbed.right().isEmpty(),"dampened mismatch");
    var legacy=new net.minecraft.nbt.CompoundTag();
    for(int old=0;old<16;old++){
      legacy.putInt("MirrorStep",old);
      check(OpticDevice.readSelection(legacy,true)==(old+1)/2,"legacy angle "+old);
    }
    legacy.putInt("OpticSelection",8);
    check(OpticDevice.readSelection(legacy,false)==8,"360 endpoint");
    check(BeamRouting.reflect(4,0)==0&&BeamRouting.reflect(4,1)==1,"mirror half-step");
    check(BeamRouting.reflect(0,0)<0&&BeamRouting.reflect(2,0)<0,"back and grazing incidence");
  }
  private static void check(boolean result,String description){if(!result)throw new AssertionError(description);}
}

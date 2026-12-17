package dev.luminancy;

import java.util.EnumMap;
import java.util.Map;
import net.minecraft.world.phys.Vec3;

final class BeamRouting {
  record Split(Map<Optics.Color,Integer> left,Map<Optics.Color,Integer> right){}
  // Use exact zeroes and equal diagonals so corner crossings visit the diagonal cell once.
  private static final double S=Math.sin(Math.PI/8), C=Math.cos(Math.PI/8), D=Math.sqrt(.5);
  private static final double[] SIN={0,S,D,C,1,C,D,S,0,-S,-D,-C,-1,-C,-D,-S};
  static Vec3 axis(double heading){
    int step=(int)heading;
    if(heading==step)return new Vec3(SIN[step],0,-SIN[(step+4)%16]);
    double radians=Math.toRadians(heading*OpticDevice.STEP_DEGREES);
    return new Vec3(Math.sin(radians),0,-Math.cos(radians));
  }
  static double reflect(double heading,int normal){
    if(axis(heading).dot(axis(normal))>=-1e-8)return -1;
    return (2*normal-heading+24)%16;
  }
  static Split split(Map<Optics.Color,Integer> mix,Optics.Color lens,boolean capped){
    Optics.Color left=lens;
    if(left==null){
      int largest=0;
      for(var color:Optics.Color.values()){
        int n=mix.getOrDefault(color,0);
        if(n>largest){largest=n;left=color;}
      }
    }
    var right=new EnumMap<Optics.Color,Integer>(Optics.Color.class);right.putAll(mix);
    Integer units=right.remove(left);
    return new Split(units==null?Map.of():Map.of(left,units),capped?Map.of():Map.copyOf(right));
  }
}

package dev.luminancy;

import java.util.EnumMap;
import java.util.Map;

final class BeamRouting {
  record Split(Map<Optics.Color,Integer> left,Map<Optics.Color,Integer> right){}
  static int reflect(int heading,int normal){
    if(Math.cos((heading*2-normal)*Math.PI/8)>=-1e-6)return -1;
    return Math.floorMod(normal-heading+4,8);
  }
  static Split split(Map<Optics.Color,Integer> mix,Optics.Color lens,boolean capped){
    Optics.Color left=lens;
    if(mix.size()==1)left=mix.keySet().iterator().next();
    else if(left==null){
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

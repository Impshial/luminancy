package dev.luminancy.client.light;

import dev.luminancy.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import java.util.Map;

public final class LightSources {
  // The vanilla block lightmap is amber, so the filter needs a blue-heavy violet.
  public static final int VIOLET=0x4408ff, LAVENDER=0xbd8bfd, WHITE=0xffffff;
  private static final float BEAM_SURFACE_TINT = .40f;
  private static final Map<Block,Integer> VANILLA=Map.ofEntries(
      Map.entry(Blocks.TORCH,0xffb760), Map.entry(Blocks.WALL_TORCH,0xffb760), Map.entry(Blocks.LANTERN,0xffb760),
      Map.entry(Blocks.SOUL_TORCH,0x53e7ff), Map.entry(Blocks.SOUL_WALL_TORCH,0x53e7ff), Map.entry(Blocks.SOUL_LANTERN,0x53e7ff),
      Map.entry(Blocks.LAVA,0xff7a22), Map.entry(Blocks.REDSTONE_TORCH,0xff3939), Map.entry(Blocks.REDSTONE_WALL_TORCH,0xff3939),
      Map.entry(Blocks.REDSTONE_LAMP,0xff994d), Map.entry(Blocks.GLOWSTONE,0xffda68), Map.entry(Blocks.SEA_LANTERN,0xb5f6f8),
      Map.entry(Blocks.AMETHYST_CLUSTER,0xc39bff), Map.entry(Blocks.END_ROD,0xe1eaff), Map.entry(Blocks.BEACON,WHITE),
      Map.entry(Blocks.FIRE,0xff842d), Map.entry(Blocks.SOUL_FIRE,0x53e7ff), Map.entry(Blocks.MAGMA_BLOCK,0xff591f),
      Map.entry(Blocks.CAMPFIRE,0xff842d), Map.entry(Blocks.SOUL_CAMPFIRE,0x53e7ff), Map.entry(Blocks.JACK_O_LANTERN,0xffa440),
      Map.entry(Blocks.SHROOMLIGHT,0xffb463), Map.entry(Blocks.NETHER_PORTAL,0xb351fe));
  static int hue(BlockState s,boolean mod,boolean vanilla) {
    if(s.is(Luminancy.LANTERN.get())) return mod?VIOLET:WHITE;
    if(s.is(Luminancy.INFUSED_GLOWSTONE.get())) return mod?LAVENDER:WHITE;
    if(s.is(Luminall.LIQUID.get())) return mod?(Luminall.COLOR&0xffffff):WHITE;
    int fallback = mod ? StorageLight.hue(s) : WHITE;
    return vanilla ? VANILLA.getOrDefault(s.getBlock(),fallback) : fallback;
  }
  public static int storageBand(double units,int capacity){return Math.min(4,1+(int)(units/capacity*4));}
  /** A point is a zero-length segment. Light levels are visual levels, in [0,15]. */
  public record Moving(Vec3 start,Vec3 end,int rgb,double range,double level,boolean spectral) {
    public Moving(Vec3 start,Vec3 end,int rgb,double range,double level){this(start,end,rgb,range,level,false);}
    public static Moving point(Vec3 at,int rgb,double radius,double level){return new Moving(at,at,rgb,radius,level);}
    public static Moving beam(Vec3 start,Vec3 end,int rgb,double radius){
      int r=rgb>>16,g=rgb>>8&255,b=rgb&255;
      int tint=beamChannel(r)<<16 | beamChannel(g)<<8 | beamChannel(b);
      return new Moving(start,end,tint,radius,15,rgb!=WHITE);
    }
    private static int beamChannel(int channel){
      return 255-Math.round((255-channel*channel/255)*BEAM_SURFACE_TINT);
    }
    double distance(double x,double y,double z) {
      double dx=end.x-start.x,dy=end.y-start.y,dz=end.z-start.z,len=dx*dx+dy*dy+dz*dz;
      x-=start.x;y-=start.y;z-=start.z;
      double t=len==0?0:Math.max(0,Math.min(1,(x*dx+y*dy+z*dz)/len));
      x-=t*dx;y-=t*dy;z-=t*dz;return Math.sqrt(x*x+y*y+z*z);
    }
  }
  private LightSources(){}
}

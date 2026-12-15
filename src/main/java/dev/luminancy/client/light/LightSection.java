package dev.luminancy.client.light;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.block.Block;

/** Immutable copies of terrain properties. Worker threads never dereference a Level or chunk. */
final class LightSection {
  static final LightSection AIR=new LightSection(null,List.of());
  record Seed(int x,int y,int z,int level,int rgb){}
  final short[] barrier;
  final List<Seed> seeds;
  LightSection(short[] barrier,List<Seed> seeds){this.barrier=barrier;this.seeds=seeds;}
  static boolean hasEmitter(LevelChunkSection s){return s.maybeHas(state->state.getLightEmission()>0);}
  static LightSection copy(ClientLevel w,long key,LevelChunkSection section,boolean mod,boolean vanilla) {
    if(section.hasOnlyAir())return AIR;
    int ox=SectionPos.x(key)<<4,oy=SectionPos.y(key)<<4,oz=SectionPos.z(key)<<4;
    boolean emitting=hasEmitter(section); var seeds=new ArrayList<Seed>();
    var mask=new short[4096];var p=new BlockPos.MutableBlockPos();
    for(int y=0;y<16;y++)for(int z=0;z<16;z++)for(int x=0;x<16;x++) {
      var s=section.getBlockState(x,y,z); if(s.isAir())continue;
      p.set(ox+x,oy+y,oz+z);
      int opacity=Math.min(15,s.getLightBlock(w,p)),faces=0;
      if(opacity<15 && s.useShapeForLightOcclusion())for(Direction d:Direction.values())
        if(Block.isFaceFull(s.getOcclusionShape(w,p),d))faces|=1<<d.ordinal();
      mask[(y<<8)|(z<<4)|x]=(short)(opacity | faces<<4);
      if(emitting){int level=s.getLightEmission(w,p);if(level>0)seeds.add(new Seed(p.getX(),p.getY(),p.getZ(),level,LightSources.hue(s,mod,vanilla)));}
    }
    return new LightSection(mask,List.copyOf(seeds));
  }
}

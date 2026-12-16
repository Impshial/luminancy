package dev.luminancy.client.light;

import dev.luminancy.Luminancy;
import dev.luminancy.LightingConfig;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.core.*;
import net.minecraft.world.phys.Vec3;

/** Render-thread state shared by terrain, particles and models. No writes to Minecraft's light engine. */
public final class HeldLanterns {
  private static final Map<UUID,LanternVolume> carriers=new HashMap<>();
  private static final Long2ObjectOpenHashMap<List<LanternVolume>> bySection=new Long2ObjectOpenHashMap<>();
  static long revision;

  static void reset(){
    carriers.clear();bySection.clear();revision++;
    if(com.mojang.blaze3d.systems.RenderSystem.isOnRenderThread())LanternTerrain.prune();
  }
  static void chunkChanged(int x,int z){
    for(var v:carriers.values())if(Math.abs((v.cell.getX()>>4)-x)<=1&&Math.abs((v.cell.getZ()>>4)-z)<=1)v.obstructorsChanged=true;
  }
  static void blockChanged(BlockPos p){
    for(var v:carriers.values())if(v.cell.distManhattan(p)<=15)v.obstructorsChanged=true;
  }
  public static void frame(float partial){
    var mc=Minecraft.getInstance();
    if(!ClientLighting.ready(mc.level)||!LightingConfig.MOVING.get()||!LanternTerrain.supported){
      if(!carriers.isEmpty())reset();
    }else{
      boolean changed=false;
      for(var player:mc.level.players()){
        if(player.isSpectator()||!player.isHolding(Luminancy.LANTERN.get().asItem()))continue;
        var v=carriers.computeIfAbsent(player.getUUID(),unused->new LanternVolume());
        Vec3 pos=player.getPosition(partial).add(0,player.getBbHeight()*.75,0);
        changed|=v.move(pos);
      }
      changed|=carriers.keySet().removeIf(id->{
        var p=mc.level.getPlayerByUUID(id);
        return p==null||p.isSpectator()||!p.isHolding(Luminancy.LANTERN.get().asItem());
      });
      if(changed){
        revision++;bySection.clear();
        for(var v:carriers.values()){
          int x=v.cell.getX(),y=v.cell.getY(),z=v.cell.getZ(),r=LanternVolume.RADIUS+1;
          for(int sy=(y-r)>>4;sy<=(y+r)>>4;sy++)for(int sz=(z-r)>>4;sz<=(z+r)>>4;sz++)
            for(int sx=(x-r)>>4;sx<=(x+r)>>4;sx++)
              bySection.computeIfAbsent(SectionPos.asLong(sx,sy,sz),unused->new ArrayList<>()).add(v);
        }
      }
    }
    LanternTerrain.prune();
  }
  static List<LanternVolume> near(long key){return bySection.get(key);}
  static boolean active(){return !bySection.isEmpty();}
  static int sample(BlockPos p){
    var nearby=near(SectionPos.asLong(p));int light=0;
    if(nearby!=null)for(var v:nearby)light=Math.max(light,v.sample(p.getX(),p.getY(),p.getZ()));
    return light;
  }
}

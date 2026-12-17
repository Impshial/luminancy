package dev.luminancy.client.light;

import dev.luminancy.LightingConfig;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.core.*;
import net.minecraft.world.phys.Vec3;

/** Render-thread state shared by terrain, particles and models. No writes to Minecraft's light engine. */
public final class HeldLanterns {
  private static final Map<Entity,LanternVolume> carriers=new HashMap<>();
  private static final Map<Entity,ItemEmission> sources=new HashMap<>();
  private static final Long2ObjectOpenHashMap<List<LanternVolume>> bySection=new Long2ObjectOpenHashMap<>();
  static long revision;

  static void reset(){
    sources.clear();carriers.clear();bySection.clear();revision++;
    if(com.mojang.blaze3d.systems.RenderSystem.isOnRenderThread())LanternTerrain.prune();
  }
  static void chunkChanged(int x,int z){
    for(var v:carriers.values())if(Math.abs((v.cell.getX()>>4)-x)<=1&&Math.abs((v.cell.getZ()>>4)-z)<=1)v.obstructorsChanged=true;
  }
  static void blockChanged(BlockPos p){
    for(var v:carriers.values())if(v.cell.distManhattan(p)<=15)v.obstructorsChanged=true;
  }
  static void collect(ClientLevel world,Map<Object,LightSources.Moving> fallback){
    sources.clear();
    for(var entity:world.entitiesForRendering()){
      var emission=ItemEmission.of(entity);
      if(emission.level()==0)continue;
      if(LanternTerrain.supported)sources.put(entity,emission);
      else fallback.put(entity.getUUID(),LightSources.Moving.point(position(entity,1),emission.rgb(),LanternVolume.RANGE,emission.level()));
    }
  }
  private static Vec3 position(Entity entity,float partial){
    return entity.getPosition(partial).add(0,entity.getBbHeight()*.75,0);
  }
  public static void frame(float partial){
    var mc=Minecraft.getInstance();
    if(mc.level!=null&&mc.player!=null&&!ClientLighting.ready(mc.level))ClientLighting.prepare(mc);
    if(!ClientLighting.ready(mc.level)||!LightingConfig.MOVING.get()||!LanternTerrain.supported){
      if(BeamLighting.active())BeamLighting.reset();
      if(!carriers.isEmpty())reset();
    }else{
      BeamLighting.frame(mc.level);
      boolean changed=false;
      for(var source:sources.entrySet()){
        var entity=source.getKey();
        if(entity.isRemoved())continue;
        var v=carriers.computeIfAbsent(entity,unused->new LanternVolume());
        changed|=v.style(source.getValue());
        changed|=v.move(position(entity,partial));
      }
      changed|=carriers.keySet().removeIf(entity->entity.isRemoved()||!sources.containsKey(entity));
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
  static int lightAt(BlockPos p){
    var nearby=near(SectionPos.asLong(p));int light=0;
    if(nearby!=null)for(var v:nearby)light=v.blend(light,p.getX(),p.getY(),p.getZ());
    return light;
  }
}

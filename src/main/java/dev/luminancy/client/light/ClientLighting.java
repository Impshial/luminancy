package dev.luminancy.client.light;

import dev.luminancy.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import it.unimi.dsi.fastutil.longs.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.*;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID,value=Dist.CLIENT)
public final class ClientLighting {
  private static ClientLevel world;
  private static final Set<Long> chunks=new HashSet<>(), emitters=new HashSet<>(), stale=new LinkedHashSet<>();
  private static final Map<Long,LightSection> geometry=new HashMap<>();
  private static final Set<Long> dirty=new LinkedHashSet<>(), meshes=new LinkedHashSet<>(), working=new HashSet<>();
  private static final Map<Object,LightSources.Moving> moving=new HashMap<>();
  private static final Map<Long,Set<Object>> nearby=new HashMap<>();
  static volatile Long2ObjectOpenHashMap<LightField.Page> pages=new Long2ObjectOpenHashMap<>();
  static volatile float strength,day;
  private static boolean mod,vanilla;
  private static long generation;
  public static int rebuilds,completed;
  private static long turns;
  // Alternate nearest work and insertion order so rapid motion cannot starve older removals.
  private static Long next(Set<Long> queue,Set<Long> skip,BlockPos eye){
    Long best=null;long bestDistance=Long.MAX_VALUE;boolean oldest=(++turns&3)==0;
    for(long k:queue){
      if(skip.contains(k))continue;if(oldest)return k;
      long dx=SectionPos.x(k)-(eye.getX()>>4),dy=SectionPos.y(k)-(eye.getY()>>4),dz=SectionPos.z(k)-(eye.getZ()>>4);
      long distance=dx*dx+dy*dy+dz*dz;
      if(distance<bestDistance){bestDistance=distance;best=k;if(distance==0)break;}
    }
    return best;
  }
  private static void reset(ClientLevel current){
    BeamLighting.reset();
    HeldLanterns.reset();
    world=current;generation++;chunks.clear();emitters.clear();stale.clear();geometry.clear();
    dirty.clear();meshes.clear();working.clear();moving.clear();nearby.clear();pages=new Long2ObjectOpenHashMap<>();
  }
  public static void rendererReset(){reset(null);}
  @SubscribeEvent public static void leave(net.minecraftforge.event.level.LevelEvent.Unload e){
    if(e.getLevel() instanceof ClientLevel level)
      Minecraft.getInstance().execute(()->{if(world==level)reset(null);});
  }
  @SubscribeEvent public static void load(ChunkEvent.Load event){
    if(event.getLevel() instanceof ClientLevel w && event.getChunk() instanceof LevelChunk c)
      Minecraft.getInstance().execute(()->{if(w==world)discover(c);});
  }
  @SubscribeEvent public static void unload(ChunkEvent.Unload event){
    if(event.getLevel() instanceof ClientLevel w){var cp=event.getChunk().getPos();
      Minecraft.getInstance().execute(()->{if(w!=world)return;chunks.remove(cp.toLong());
        HeldLanterns.chunkChanged(cp.x,cp.z);
        for(int y=w.getMinSection();y<w.getMaxSection();y++){long k=SectionPos.asLong(cp.x,y,cp.z);
          geometry.remove(k);BeamLighting.geometryChanged(k);stale.remove(k);if(emitters.remove(k)||pages.containsKey(k))around(k,dirty);}
      });}
  }
  private static void discover(LevelChunk c){
    var p=c.getPos();if(!chunks.add(p.toLong()))return;
    HeldLanterns.chunkChanged(p.x,p.z);
    for(int i=0;i<c.getSections().length;i++){
      long k=SectionPos.asLong(p.x,world.getSectionYFromSectionIndex(i),p.z);
      BeamLighting.geometryChanged(k);
      if(colored(c.getSection(i))){emitters.add(k);around(k,dirty);}
      else if(influence(k))around(k,dirty);
    }
  }
  private static boolean colored(LevelChunkSection s){return (mod||vanilla)&&s.maybeHas(b->b.getLightEmission()>0&&LightSources.hue(b,mod,vanilla)!=LightSources.WHITE);}
  private static void around(long k,Set<Long> out){
    for(int y=-1;y<=1;y++)for(int z=-1;z<=1;z++)for(int x=-1;x<=1;x++)out.add(SectionPos.offset(k,x,y,z));
  }
  private static boolean influence(long k){
    if(nearby.containsKey(k)||pages.containsKey(k))return true;
    for(int y=-1;y<=1;y++)for(int z=-1;z<=1;z++)for(int x=-1;x<=1;x++)
      if(emitters.contains(SectionPos.offset(k,x,y,z)))return true;
    return false;
  }
  public static void changed(ClientLevel w,BlockPos p,BlockState old,BlockState next){
    if(w!=world||old==next)return;
    if(old.getLightEmission(w,p)==next.getLightEmission(w,p) && old.getLightBlock(w,p)==next.getLightBlock(w,p)
        && !old.useShapeForLightOcclusion()&&!next.useShapeForLightOcclusion()
        && LightSources.hue(old,mod,vanilla)==LightSources.hue(next,mod,vanilla))return;
    long key=SectionPos.asLong(p);
    geometry.remove(key);
    BeamLighting.geometryChanged(key);
    HeldLanterns.blockChanged(p);
    stale.add(key);
  }
  static LightSection snapshot(long key){
    return geometry.computeIfAbsent(key,k->{
      var s=section(k);return s==null?null:LightSection.copy(world,k,s,mod,vanilla);
    });
  }
  static boolean ready(ClientLevel level){return world!=null&&world==level;}
  static LightSection[] neighbors(long key){
    var result=new LightSection[27];int i=0;
    for(int y=-1;y<=1;y++)for(int z=-1;z<=1;z++)for(int x=-1;x<=1;x++)
      result[i++]=snapshot(SectionPos.offset(key,x,y,z));
    return result;
  }
  private static LevelChunkSection section(long k){
    int i=world.getSectionIndexFromSectionY(SectionPos.y(k));
    var c=world.getChunkSource().getChunkNow(SectionPos.x(k),SectionPos.z(k));
    return c!=null && i>=0 && i<c.getSections().length ? c.getSection(i):null;
  }
  private static void index(Object id,LightSources.Moving s,boolean add){
    int radius=(int)Math.ceil(s.range())+1;var a=s.start();var b=s.end();
    for(int y=Mth.floor(Math.min(a.y,b.y)-radius)>>4;y<=(Mth.floor(Math.max(a.y,b.y)+radius)>>4);y++)
    for(int z=Mth.floor(Math.min(a.z,b.z)-radius)>>4;z<=(Mth.floor(Math.max(a.z,b.z)+radius)>>4);z++)
    for(int x=Mth.floor(Math.min(a.x,b.x)-radius)>>4;x<=(Mth.floor(Math.max(a.x,b.x)+radius)>>4);x++){
      long k=SectionPos.asLong(x,y,z);dirty.add(k);
      if(add)nearby.computeIfAbsent(k,i->new HashSet<>()).add(id);
      else {var set=nearby.get(k);if(set!=null){set.remove(id);if(set.isEmpty())nearby.remove(k);}}
    }
  }
  private static void discoverNear(Minecraft mc){
    int cx=mc.player.getBlockX()>>4,cz=mc.player.getBlockZ()>>4,r=mc.options.renderDistance().get()+2;
    for(int z=-r;z<=r;z++)for(int x=-r;x<=r;x++){
      var c=world.getChunkSource().getChunkNow(cx+x,cz+z);if(c!=null)discover(c);
    }
  }
  static void prepare(Minecraft mc){
    boolean m=LightingConfig.STATIC.get(),v=LightingConfig.VANILLA.get();
    if(world!=mc.level||m!=mod||v!=vanilla){
      var removed=new ArrayList<>(pages.keySet());boolean same=world==mc.level;
      reset(mc.level);if(same)meshes.addAll(removed);mod=m;vanilla=v;discoverNear(mc);
    }
    float nextStrength=LightingConfig.STRENGTH.get().floatValue();
    if(strength!=nextStrength){strength=nextStrength;meshes.addAll(pages.keySet());}
    // Use the sky intensity sampled by the client lightmap, including time and weather.
    float sunlight=Math.round(world.getSkyDarken(1f)*4)/4f;
    if(day!=sunlight){day=sunlight;meshes.addAll(pages.keySet());}
  }
  @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event){
    if(event.phase!=TickEvent.Phase.END)return;
    var mc=Minecraft.getInstance();
    if(mc.level==null||mc.player==null){if(world!=null)reset(null);return;}
    prepare(mc);
    var active=new HashMap<Object,LightSources.Moving>();
    if(LightingConfig.MOVING.get()){
      HeldLanterns.collect(world,active);
      dev.luminancy.client.PowerDisplay.lights(world,active);
      if(!LanternTerrain.supported)dev.luminancy.client.OpticalEffects.beamLights(world,active);
      dev.luminancy.client.OpticalEffects.lights(world,active);
    }
    var it=moving.entrySet().iterator();while(it.hasNext()){var e=it.next();if(!active.containsKey(e.getKey())){index(e.getKey(),e.getValue(),false);it.remove();}}
    active.forEach((id,s)->{var old=moving.get(id);
      if(old!=null&&old.level()==s.level()&&old.rgb()==s.rgb()&&old.range()==s.range()&&old.spectral()==s.spectral()&&old.start().distanceToSqr(s.start())<.01&&old.end().distanceToSqr(s.end())<.01)return;
      if(old!=null)index(id,old,false);moving.put(id,s);index(id,s,true);
    });
    for(long k:stale){
      geometry.remove(k);var section=section(k);boolean was=emitters.remove(k);
      if(section!=null&&colored(section))emitters.add(k);
      if(was||influence(k))around(k,dirty);
    }
    stale.clear();
    var eye=mc.player.blockPosition();
    for(int examined=0;working.size()<2&&!dirty.isEmpty()&&examined<32;examined++){
      var key=next(dirty,working,eye);if(key==null)break;long k=key;dirty.remove(key);
      if(section(k)==null||!influence(k)){publish(k,null);continue;}
      var neighbors=neighbors(k);
      var lights=nearby.getOrDefault(k,Set.of()).stream().map(moving::get).toList();long epoch=generation;working.add(k);
      CompletableFuture.supplyAsync(()->new LightField(k,neighbors).solve(lights),net.minecraft.Util.backgroundExecutor())
        .whenCompleteAsync((page,error)->{if(epoch!=generation)return;working.remove(k);
          if(error!=null){com.mojang.logging.LogUtils.getLogger().error("Section lighting failed",error);return;}
          completed++;publish(k,section(k)==null?null:page);},mc);
    }
    for(int i=0;i<LightingConfig.BUDGET.get()&&!meshes.isEmpty();i++){
      long k=next(meshes,Set.of(),eye);meshes.remove(k);if(section(k)!=null){mc.levelRenderer.setSectionDirty(SectionPos.x(k),SectionPos.y(k),SectionPos.z(k));rebuilds++;}
    }
  }
  private static void publish(long k,LightField.Page page){
    var previous=pages.get(k);if(page==null?previous==null:page.same(previous))return;
    var copy=new Long2ObjectOpenHashMap<>(pages);if(page==null)copy.remove(k);else copy.put(k,page);
    pages=copy;meshes.add(k);
    // A neighboring mesh only samples the outermost cells. Ignore borders with identical samples.
    boolean[] touched=new boolean[27];
    for(int i=0;i<4096;i++){
      int x=i&15,y=i>>8,z=i>>4&15;
      if(x!=0&&x!=15&&y!=0&&y!=15&&z!=0&&z!=15)continue;
      if((previous==null?0:previous.tint()[i])==(page==null?0:page.tint()[i])&&
          (previous==null?0:previous.moving()[i])==(page==null?0:page.moving()[i]))continue;
      for(int dy=y==0?-1:0;dy<=(y==15?1:0);dy++)for(int dz=z==0?-1:0;dz<=(z==15?1:0);dz++)
        for(int dx=x==0?-1:0;dx<=(x==15?1:0);dx++)touched[(dy+1)*9+(dz+1)*3+dx+1]=true;
    }
    for(int i=0;i<27;i++)if(touched[i])meshes.add(SectionPos.offset(k,i%3-1,i/9-1,i/3%3-1));
  }
  public static int queued(){return meshes.size()+dirty.size()+working.size();}
}

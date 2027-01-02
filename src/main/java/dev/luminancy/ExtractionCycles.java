package dev.luminancy;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fml.common.Mod;

/** Server-thread ownership of reservations. Only completed payouts ever enter saved block data. */
@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID)
public final class ExtractionCycles {
  public static final int EXTRACTION_COST_MB = 100;
  public static final int INTERFERENCE_STARTUP_COST_MB = 5;
  private record Cycle(BeamTrace trace,BeamInterference.Route route,BeamState state,Set<net.minecraft.world.level.ChunkPos> chunks,Set<UUID> viewers,ExtractionDamage damage){
    void show(ServerPlayer player,boolean attack){
      if(viewers.add(player.getUUID()))LuminaNetwork.beam(player,attack?state:state.quiet());
    }
  }
  private static final Map<Level,List<Cycle>> active=new IdentityHashMap<>();
  public static boolean locked(Level w,BlockPos p){return active.getOrDefault(w,List.of()).stream().anyMatch(c->c.trace.members.containsKey(p));}
  private static boolean permitted(ServerLevel world, BlockPos pos, ServerPlayer actor) {
    return world.mayInteract(actor,pos) && LuminaHooks.get().canProcess(world,pos,actor.getUUID());
  }
  static boolean start(OpticDevice source,ServerLevel w,UUID owner){
    var player=net.minecraftforge.common.util.FakePlayerFactory.get(w,new com.mojang.authlib.GameProfile(owner,"[Luminancy]"));
    if(!permitted(w,source.getBlockPos(),player)||locked(w,source.getBlockPos())||Optics.lens(source.parts.getStackInSlot(0))!=Optics.Color.WHITE
        ||source.tank.getFluidAmount()<EXTRACTION_COST_MB)return false;
    var trace=BeamTrace.extraction(source,p->!locked(w,p)&&permitted(w,p,player));
    if(trace.sample==null||trace.sample.stack().isEmpty()||locked(w,trace.sample.getBlockPos())||!permitted(w,trace.sample.getBlockPos(),player))return false;
    if(trace.sample.stack().getItem() instanceof SampleJar && !SampleJar.valid(w,trace.sample.stack()))return false;
    var route=new BeamInterference.Route(trace.segments,trace.contacts);
    var conflicts=BeamInterference.conflicts(route,active.getOrDefault(w,List.of()).stream().map(Cycle::route).toList());
    var chunks=new HashSet<net.minecraft.world.level.ChunkPos>();
    trace.terrain.keySet().forEach(p->chunks.add(new net.minecraft.world.level.ChunkPos(p)));
    chunks.add(new net.minecraft.world.level.ChunkPos(source.getBlockPos()));
    var viewers=new HashSet<ServerPlayer>();
    for(var chunk:chunks)viewers.addAll(w.getChunkSource().chunkMap.getPlayers(chunk,false));
    if(!conflicts.isEmpty()){
      source.tank.drain(INTERFERENCE_STARTUP_COST_MB,IFluidHandler.FluidAction.EXECUTE);
      var flash=new BeamFlash(UUID.randomUUID(),w.dimension().location(),source.getBlockPos(),trace.sample.getBlockPos(),
          List.copyOf(trace.segments),conflicts);
      for(var viewer:viewers)LuminaNetwork.flash(viewer,flash);
      return false;
    }
    if(trace.sample.stack().getItem() instanceof SampleJar)SampleJar.consume(w,trace.sample.stack());
    source.stopPreview();
    var state=new BeamState(UUID.randomUUID(),source.getBlockPos(),w.getGameTime(),true,List.copyOf(trace.segments),
        trace.sample.getBlockPos(),trace.sample.commitExtraction(),Map.copyOf(trace.gains));
    source.tank.drain(EXTRACTION_COST_MB,IFluidHandler.FluidAction.EXECUTE);
    var cycle=new Cycle(trace,route,state,Set.copyOf(chunks),new HashSet<>(),new ExtractionDamage(state.segments()));
    active.computeIfAbsent(w,k->new ArrayList<>()).add(cycle);
    for(var viewer:viewers)cycle.show(viewer,true);
    return true;
  }
  @SubscribeEvent public static void tick(TickEvent.LevelTickEvent e){
    if(e.phase!=TickEvent.Phase.END||!(e.level instanceof ServerLevel w))return;
    var cycles=active.get(w);if(cycles==null)return;
    for(var it=cycles.iterator();it.hasNext();){
      var c=it.next();var s=c.state;
      boolean valid=c.trace.intact();
      if(valid&&w.getGameTime()-s.start()<BeamState.DURATION){
        c.damage.sample(w);
        continue;
      }
      if(valid)s.gains().forEach((p,g)->{
        var d=(OpticDevice)c.trace.members.get(p);int accepted=Math.min(g.amount(),Math.max(0,SpectraEquipment.collectorCapacity()-g.initial()));
        d.setContents(new SpectraContents(g.color(),g.initial()+accepted));
      });
      it.remove();var ended=BeamState.ended(s,valid);
      for(var viewer:w.players())if(c.viewers.contains(viewer.getUUID()))LuminaNetwork.beam(viewer,ended);
    }
    if(cycles.isEmpty())active.remove(w);
  }
  @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){forget(e.getEntity().getUUID());}
  @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent e){forget(e.getEntity().getUUID());}
  private static void forget(UUID player){active.values().forEach(list->list.forEach(c->c.viewers.remove(player)));}
  @SubscribeEvent public static void leave(LevelEvent.Unload e){active.remove(e.getLevel());}
  @SubscribeEvent public static void watch(ChunkWatchEvent.Watch e){
    var p=e.getPos();for(var c:active.getOrDefault(e.getLevel(),List.of())){
      if(c.chunks.contains(p))c.show(e.getPlayer(),false);
    }
  }
}

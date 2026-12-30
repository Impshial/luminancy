package dev.luminancy;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fml.common.Mod;
import static net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.*;

/** Spectra is metered per Pull contact. Luminall retains its shared network budget. */
@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID)
public final class Transport {
  static final int INTERVAL=5, MB=25, SU=100;
  private static final Map<ServerLevel,Grid> grids=new IdentityHashMap<>();
  static Grid grid(ServerLevel w){return grids.computeIfAbsent(w,k->new Grid());}
  static void detach(ServerLevel w,Line line){
    var g=grids.get(w);if(g!=null)g.remove(line);
  }
  @SubscribeEvent public static void unload(LevelEvent.Unload e){if(e.getLevel() instanceof ServerLevel w)grids.remove(w);}
  @SubscribeEvent public static void chunk(ChunkEvent e){
    if(e.getLevel() instanceof ServerLevel w && grids.containsKey(w)){
      Grid g=grids.get(w);
      var chunk=e.getChunk().getPos();
      for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++){
        var bucket=g.chunks.get(net.minecraft.world.level.ChunkPos.asLong(chunk.x+x,chunk.z+z));
        if(bucket!=null)g.dirty.addAll(bucket);
      }
    }
  }
  @SubscribeEvent public static void tick(TickEvent.LevelTickEvent e){
    if(e.phase!=TickEvent.Phase.END||!(e.level instanceof ServerLevel w))return;
    var grid=grids.get(w);if(grid==null)return;
    grid.rebuild();
    if(w.getGameTime()%INTERVAL==0)for(var network:List.copyOf(grid.networks))network.route(w);
  }
  static final class Grid {
    final Map<BlockPos,Line> lines=new HashMap<>();
    final Map<Long,Set<Line>> chunks=new HashMap<>();
    final Set<Line> dirty=new LinkedHashSet<>();
    final Set<Network> networks=new HashSet<>();
    void add(Line line) {
      lines.put(line.getBlockPos(),line);dirty.add(line);
      chunks.computeIfAbsent(new net.minecraft.world.level.ChunkPos(line.getBlockPos()).toLong(),k->new HashSet<>()).add(line);
    }
    void remove(Line line) {
      var p=line.getBlockPos();
      if(!lines.remove(p,line))return;
      long key=new net.minecraft.world.level.ChunkPos(p).toLong();
      var bucket=chunks.get(key);if(bucket!=null){bucket.remove(line);if(bucket.isEmpty())chunks.remove(key);}
      dirty.remove(line);networks.remove(line.network);line.network=null;
      for(var d:Direction.values()){
        var other=lines.get(p.relative(d));if(other!=null)dirty.add(other);
      }
    }
    void rebuild() {
      if(dirty.isEmpty())return;
      // Detach old components, then merge only neighbors whose current assignment agrees.
      var affected=new LinkedHashSet<Line>();
      var queue=new ArrayDeque<>(dirty);dirty.clear();
      while(!queue.isEmpty()){
        var line=queue.remove();
        if(lines.get(line.getBlockPos())!=line||!affected.add(line))continue;
        if(line.network!=null){
          if(networks.remove(line.network))queue.addAll(line.network.parts);
          line.network=null;
        }
        line.refresh(this);
        for(var dir:Direction.values()){
          var neighbor=lines.get(line.getBlockPos().relative(dir));
          if(neighbor!=null && (line.joins(neighbor)||neighbor.network==null))queue.add(neighbor);
        }
      }
      for(var start:affected)if(start.network==null){
        Network net=new Network();networks.add(net);
        queue.add(start);start.network=net;
        while(!queue.isEmpty()){
          var line=queue.remove();net.parts.add(line);
          for(var d:Direction.values()){
            if(line.endpoint(d))net.ends.add(new End(line,d));
            var next=lines.get(line.getBlockPos().relative(d));
            if(line.joins(next)&&next.network==null){next.network=net;queue.add(next);}
          }
        }
        net.parts.sort(Comparator.comparing(Line::getBlockPos));
        net.ends.sort(Comparator.comparing(End::pos).thenComparing(End::side));
        net.running=net.parts.stream().anyMatch(Line::moving);
        if(net.ends.size()<2||start.spectra&&start.color()==null)net.motion(false);
      }
    }
  }
  static boolean spectraTarget(BlockEntity be){
    return be instanceof RitualEntity mount && mount.reservoir() || be instanceof SpectraTank||be instanceof SpectraReservoirBlockEntity||be instanceof Athanor
        ||be instanceof OpticDevice d&&d.kind()==Optics.Kind.SPECTRA_COLLECTOR;
  }
  record End(Line line,Direction side){
    BlockPos pos(){return line.getBlockPos().relative(side);}
    boolean pull(){return (line.caps()&Line.bit(side))!=0;}
    BlockEntity target(){
      var w=(ServerLevel)line.getLevel();var p=pos();
      if(line.isRemoved()||!w.hasChunkAt(p)||ExtractionCycles.locked(w,p))return null;
      var be=w.getBlockEntity(p);
      if(be instanceof RitualEntity mount && mount.locked()
          || be instanceof SpectraReservoirBlockEntity store && store.locked())return null;
      if(be==null||be.isRemoved()||be instanceof Line||line.spectra&&!spectraTarget(be))return null;
      if(line.owner!=null && (!LuminaHooks.get().canProcess(w,p,line.owner)
          ||pull()&&!LuminaHooks.get().canDraw(w,p,line.owner)))return null;
      return be;
    }
    IFluidHandler fluid(BlockEntity be){
      return be.getCapability(ForgeCapabilities.FLUID_HANDLER,side.getOpposite()).orElse(null);
    }
    int move(int n,boolean take,boolean commit) {
      if(n<=0)return 0;
      var be=target();if(be==null)return 0;
      if(!line.spectra){
        var h=fluid(be);if(h==null)return 0;
        var f=new FluidStack(Luminall.SOURCE.get(),n);
        var action=commit?EXECUTE:SIMULATE;
        if(!take)return Math.min(n,Math.max(0,h.fill(f,action)));
        var drained=h.drain(f,action);
        return drained.isFluidEqual(f)?Math.min(n,drained.getAmount()):0;
      }
      var type=line.color();if(type==null)return 0;
      if(be instanceof SpectraTank t)return take?t.withdraw(type,n,commit):t.insert(type,n,commit);
      SpectraContents stored;
      int capacity;
      java.util.function.Consumer<SpectraContents> save;
      if(be instanceof Athanor a){stored=a.contents();capacity=Athanor.SU;save=a::setContents;}
      else if(be instanceof RitualEntity || be instanceof SpectraReservoirBlockEntity){
        var r=be instanceof RitualEntity mount?mount.vessel():(SpectraReservoirBlockEntity)be;
        if(r==null || r.locked())return 0;
        stored=r.contents();capacity=LuminaConfig.RESERVOIR_SU.get();save=r::set;
      }else if(be instanceof OpticDevice d&&take){
        stored=d.contents();capacity=0;save=d::setContents;
      }else return 0;
      if(!stored.accepts(type))return 0;
      int count=Math.max(0,Math.min(n,take?stored.units():capacity-stored.units()));
      if(count>0&&commit)save.accept(new SpectraContents(type,stored.units()+(take?-count:count)));
      return count;
    }
    void restore(int n) {
      if(n==0)return;
      var be=target();
      // A creative Spectra source never spent anything. It needs no pipe refund.
      if(line.spectra && be instanceof SpectraTank tank && !tank.ordinary())return;
      if(line.spectra && be instanceof OpticDevice d){
        d.setContents(new SpectraContents(line.color(),d.contents().units()+n));return;
      }
      if(!line.spectra && be instanceof LuminallTankBlockEntity t && t.collector){
        t.tank.fill(new FluidStack(Luminall.SOURCE.get(),n),EXECUTE);return;
      }
      int returned=move(n,false,true);
      if(returned<n)Refunds.get((ServerLevel)line.getLevel()).add(pos(),n-returned);
    }
  }
  // Only used when an external receiver breaks its simulation promise and an extraction-only
  // source refuses a refund. Credit belongs to the original port and survives removal of the line.
  static final class Refunds extends net.minecraft.world.level.saveddata.SavedData {
    private final Map<BlockPos,Integer> credits=new HashMap<>();
    static Refunds get(ServerLevel w){
      return w.getDataStorage().computeIfAbsent(n->{
        Refunds r=new Refunds();
        for(var key:n.getAllKeys())r.credits.put(BlockPos.of(Long.parseLong(key)),n.getInt(key));
        return r;
      },Refunds::new,"luminancy_pipe_refunds");
    }
    int amount(BlockPos p){return credits.getOrDefault(p,0);}
    void add(BlockPos p,int n){
      if(n==0)return;
      if(credits.merge(p,n,Integer::sum)==0)credits.remove(p);
      setDirty();
    }
    @Override public net.minecraft.nbt.CompoundTag save(net.minecraft.nbt.CompoundTag n){
      credits.forEach((p,v)->n.putInt(Long.toString(p.asLong()),v));return n;
    }
  }
  static final class Store {
    final List<End> ends=new ArrayList<>();
    int planPulls(Map<End,Integer> remaining){
      // Ends are sorted by position (Y first). Reserve higher intakes first, since
      // a lower port can also reach the contents above it in the same column.
      var reserved=new HashMap<Long,Integer>();
      int total=0;
      Collections.reverse(ends); // Spend in reservation order, too.
      for(var end:ends){
        var p=end.pos();
        long column=BlockPos.asLong(p.getX(),0,p.getZ());
        int taken=reserved.getOrDefault(column,0);
        int n=Math.max(0,end.move(taken+SU,true,false)-taken);
        remaining.put(end,n);
        reserved.put(column,taken+n);
        total+=n;
      }
      return total;
    }
    int available(boolean pull,int budget) {
      if(ends.size()==1)return ends.get(0).move(budget,pull,false);
      // Multiple ports on one vertical column share the same accessible contents.
      // Distinct columns share a destination allocation but can both fulfil it.
      var columns=new HashMap<Long,Integer>();
      for(var e:ends){
        var p=e.pos();
        columns.merge(BlockPos.asLong(p.getX(),0,p.getZ()),e.move(budget,pull,false),Math::max);
      }
      int available=0;
      for(int n:columns.values())available+=Math.min(n,budget-available);
      return available;
    }
  }
  static final class Network {
    final List<Line> parts=new ArrayList<>();
    final List<End> ends=new ArrayList<>();
    boolean running,initialized;
    void motion(boolean active){
      if(initialized && running==active)return;
      initialized=true;
      running=active;for(var line:parts)line.motion(active);
    }
    void route(ServerLevel w){
      Line leader=parts.get(0);
      if(leader.isRemoved()||leader.network!=this||leader.spectra&&leader.color()==null)return;
      var from=new LinkedHashMap<Object,Store>();var to=new LinkedHashMap<Object,Store>();
      for(var e:ends){
        var be=e.target();if(be==null)continue;
        Object key=be instanceof TankCell t?t.identity():be;
        (e.pull()?from:to).computeIfAbsent(key,k->new Store()).ends.add(e);
      }
      from.keySet().forEach(to::remove);
      if(to.isEmpty()){motion(false);return;}
      int supply=0;
      Refunds refunds=leader.spectra?null:Refunds.get(w);
      var remaining=new HashMap<End,Integer>();
      for(var source:from.values()){
        if(leader.spectra){
          supply+=source.planPulls(remaining);
        }else{
          for(var e:source.ends)supply+=Math.min(MB-supply,refunds.amount(e.pos()));
          supply+=source.available(true,MB-supply);if(supply>=MB)break;
        }
      }
      if(supply==0){motion(false);return;}
      var receivers=new ArrayList<Store>();
      int[] room=new int[to.size()];
      for(var store:to.values()){
        int n=store.available(false,supply);
        if(n>0){room[receivers.size()]=n;receivers.add(store);}
      }
      room=Arrays.copyOf(room,receivers.size());
      int[] shares=Distribution.divide(supply,room,leader.cursor);
      int moved=0;
      for(int i=0;i<shares.length;i++)if(shares[i]>0){
        int left=shares[i];
        var outputs=receivers.get(i).ends;
        int count=outputs.size();
        boolean spread=leader.spectra && count>1;
        // Share between inlets, then offer any overflow to the ones with room.
        for(int j=0;j<(spread?2*count:count) && left>0;j++){
          var dest=outputs.get(j%count);
          int limit=spread && j<count?(left+count-j-1)/(count-j):left;
          for(var source:from.values())for(var src:source.ends){
            if(limit==0)break;
            if(refunds!=null&&refunds.amount(src.pos())>0){
              int restored=dest.move(Math.min(left,refunds.amount(src.pos())),false,true);
              refunds.add(src.pos(),-restored);left-=restored;limit-=restored;moved+=restored;
              if(left==0)break;
            }
            int offered=leader.spectra?Math.min(limit,remaining.get(src)):limit;
            if(offered==0)continue;
            int n=dest.move(offered,false,false);
            if(n==0)break;
            n=src.move(n,true,false);if(n==0)continue;
            int paid=src.move(n,true,true);
            int accepted=dest.move(paid,false,true);
            src.restore(paid-accepted);
            if(leader.spectra)remaining.put(src,remaining.get(src)-accepted);
            left-=accepted;limit-=accepted;moved+=accepted;
          }
          if(left==0)break;
        }
      }
      if(moved>0){leader.cursor=(leader.cursor+1)%room.length;leader.setChanged();}
      motion(moved>0);
    }
  }
}

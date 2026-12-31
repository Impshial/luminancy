package dev.luminancy;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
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

/** Direct transfers. A network carries one identity per batch, metered at each Pull. */
@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID)
public final class Transport {
  static final int INTERVAL=5, PER_PULL=100;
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
      for(var d:Direction.values()){
        var neighbor=lines.get(line.getBlockPos().relative(d));if(neighbor!=null)dirty.add(neighbor);
      }
      chunks.computeIfAbsent(new net.minecraft.world.level.ChunkPos(line.getBlockPos()).toLong(),k->new HashSet<>()).add(line);
    }
    void remove(Line line) {
      var p=line.getBlockPos();
      if(!lines.remove(p,line))return;
      long key=new net.minecraft.world.level.ChunkPos(p).toLong();
      var bucket=chunks.get(key);if(bucket!=null){bucket.remove(line);if(bucket.isEmpty())chunks.remove(key);}
      dirty.remove(line);
      if(line.network!=null){
        if(networks.remove(line.network)){
          for(var part:line.network.parts)if(part!=line){part.motion(null);dirty.add(part);}
        }
        line.network=null;
      }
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
        if(line.network!=null && networks.remove(line.network))queue.addAll(line.network.parts);
        line.refresh(this);
        line.network=null;
        for(var dir:Direction.values()){
          var neighbor=lines.get(line.getBlockPos().relative(dir));
          if(neighbor!=null && (line.joins(dir,neighbor)||neighbor.network==null))queue.add(neighbor);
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
            if(line.joins(d,next)&&next.network==null){next.network=net;queue.add(next);}
          }
        }
        net.parts.sort(Comparator.comparing(Line::getBlockPos));
        net.ends.sort(Comparator.comparing(End::pos).thenComparing(End::side));
        net.active=start.payload();
        if(net.ends.size()<2 || !start.enabled() || net.parts.stream().anyMatch(x->!Objects.equals(net.active,x.payload()))){
          for(var part:net.parts)part.motion(null);
          net.active=null;
        }
      }
    }
  }
  static boolean spectraTarget(BlockEntity be){
    return be instanceof RitualEntity mount && mount.reservoir() || be instanceof SpectraTank||be instanceof SpectraReservoirBlockEntity||be instanceof Athanor
        ||be instanceof OpticDevice d&&d.kind()==Optics.Kind.SPECTRA_COLLECTOR;
  }
  // A normalized sample, never inventory. Forge FluidStack identity includes its NBT.
  record Payload(Optics.Color color,FluidStack fluid){
    static Payload of(Optics.Color c){return c==null?null:new Payload(c,null);}
    static Payload of(FluidStack f){return f.isEmpty()?null:new Payload(null,new FluidStack(f,1));}
    CompoundTag save(){
      var tag=new CompoundTag();
      if(color!=null)tag.putString("Spectra",color.name());else fluid.writeToNBT(tag);
      return tag;
    }
    static Payload read(CompoundTag tag,boolean spectra){
      if(tag.isEmpty())return null;
      return spectra?of(Optics.Color.stored(tag.getString("Spectra"))):of(FluidStack.loadFluidStackFromNBT(tag));
    }
  }

  record End(Line line,Direction side){
    BlockPos pos(){return line.getBlockPos().relative(side);}
    boolean pull(){return (line.caps()&Line.bit(side))!=0;}
    BlockEntity target(){
      var w=(ServerLevel)line.getLevel();var p=pos();
      if(!line.endpoint(side)||line.isRemoved()||!w.hasChunkAt(p)||ExtractionCycles.locked(w,p))return null;
      var be=w.getBlockEntity(p);
      if(be instanceof RitualEntity mount && mount.locked()
          || be instanceof SpectraReservoirBlockEntity store && store.locked())return null;
      if(be==null||be.isRemoved()||be instanceof Line||line.spectra&&!spectraTarget(be))return null;
      if(line.owner!=null && (!LuminaHooks.get().canProcess(w,p,line.owner)
          ||pull()&&!LuminaHooks.get().canDraw(w,p,line.owner)))return null;
      if(be instanceof RitualEntity mount){
        var vessel=mount.vessel();
        if(vessel==null || vessel.locked() || line.owner!=null &&
            (!LuminaHooks.get().canProcess(w,vessel.getBlockPos(),line.owner)
             ||pull()&&!LuminaHooks.get().canDraw(w,vessel.getBlockPos(),line.owner)))return null;
        return vessel;
      }
      return be;
    }
    IFluidHandler fluid(BlockEntity be){
      return be.getCapability(ForgeCapabilities.FLUID_HANDLER,side.getOpposite()).orElse(null);
    }
    private static Optics.Color stored(BlockEntity be){
      if(be instanceof SpectraTank t)return (Optics.Color)t.sharedType();
      if(be instanceof Athanor a)return a.contents().color();
      if(be instanceof SpectraReservoirBlockEntity r)return r.contents().color();
      if(be instanceof OpticDevice d)return d.contents().color();
      return null;
    }
    private static boolean canSeed(BlockEntity be){
      return be instanceof SpectraTank t && t.ordinary() || be instanceof SpectraReservoirBlockEntity;
    }
    void discover(BlockEntity be,Set<Payload> choices,Refunds refunds){
      if(line.spectra){
        var type=line.any()?stored(be):line.color();
        if(type!=null)choices.add(Payload.of(type));
        if(line.any())refunds.discover(pos(),choices);
      }else{
        var h=fluid(be);if(h==null)return;
        refunds.discover(pos(),choices);
        for(int i=0;i<h.getTanks();i++){
          var f=h.getFluidInTank(i);
          if(!f.isEmpty())choices.add(Payload.of(f));
        }
        // Some wrappers expose no tank view but can still simulate a drain.
        var sample=h.drain(PER_PULL,SIMULATE);
        if(!sample.isEmpty())choices.add(Payload.of(sample));
      }
    }
    int move(Payload cargo,int n,boolean take,boolean commit) {
      if(n<=0)return 0;
      var be=target();if(be==null)return 0;
      if(!line.spectra){
        var h=fluid(be);if(h==null)return 0;
        var f=new FluidStack(cargo.fluid,n);
        var action=commit?EXECUTE:SIMULATE;
        if(!take)return Math.min(n,Math.max(0,h.fill(f,action)));
        var drained=h.drain(f,action);
        if(drained.isEmpty())return 0;
        if(!drained.isFluidEqual(cargo.fluid)){
          if(commit)restore(Payload.of(drained),drained.getAmount());
          return 0;
        }
        if(commit && drained.getAmount()>n)restore(cargo,drained.getAmount()-n);
        return Math.min(n,drained.getAmount());
      }
      var type=cargo.color;
      // Storage accepts its first color. Machines still require a matching color in Any mode.
      if(!take && !pull() && line.any() && !canSeed(be) && stored(be)!=type)return 0;
      if(be instanceof SpectraTank t)return take?t.withdraw(type,n,commit):t.insert(type,n,commit);
      SpectraContents stored;
      int capacity;
      java.util.function.Consumer<SpectraContents> save;
      if(be instanceof Athanor a){stored=a.contents();capacity=Athanor.SU;save=a::setContents;}
      else if(be instanceof SpectraReservoirBlockEntity r){
        stored=r.contents();capacity=LuminaConfig.RESERVOIR_SU.get();save=r::set;
      }else if(be instanceof OpticDevice d&&take){
        stored=d.contents();capacity=0;save=d::setContents;
      }else return 0;
      if(!stored.accepts(type))return 0;
      int count=Math.max(0,Math.min(n,take?stored.units():capacity-stored.units()));
      if(count>0&&commit)save.accept(new SpectraContents(type,stored.units()+(take?-count:count)));
      return count;
    }
    void restore(Payload cargo,int n){
      if(n<=0)return;
      var be=target();
      if(be instanceof SpectraTank tank && !tank.ordinary() ||
          be instanceof LuminallTankBlockEntity ft && ft.creative)return;
      if(be instanceof OpticDevice d && d.contents().accepts(cargo.color)){
        d.setContents(new SpectraContents(cargo.color,d.contents().units()+n));return;
      }
      int returned;
      if(be instanceof LuminallTankBlockEntity t && t.collector)
        returned=t.tank.fill(new FluidStack(cargo.fluid,n),EXECUTE);
      else returned=move(cargo,n,false,true);
      if(returned<n)Refunds.get((ServerLevel)line.getLevel()).add(pos(),cargo,n-returned);
    }
  }

  /** Recovery for extraction-only sources when a receiver breaks its simulation promise.
   * Keyed by source position and exact identity. Independent of the line's lifetime. */
  static final class Refunds extends net.minecraft.world.level.saveddata.SavedData {
    private final Map<BlockPos,Map<Payload,Long>> credits=new HashMap<>();
    static Refunds get(ServerLevel w){
      return w.getDataStorage().computeIfAbsent(Refunds::load,Refunds::new,"luminancy_pipe_refunds");
    }
    static Refunds load(CompoundTag n){
      Refunds r=new Refunds();
      for(var key:n.getAllKeys())if(n.contains(key,Tag.TAG_INT) && n.getInt(key)>0){
        r.add(BlockPos.of(Long.parseLong(key)),Payload.of(new FluidStack(Luminall.SOURCE.get(),1)),n.getInt(key));
      }
      for(Tag entry:n.getList("Credits",Tag.TAG_COMPOUND)){
        var tag=(CompoundTag)entry;
        var value=tag.getCompound("Type");
        var cargo=Payload.read(value,value.contains("Spectra"));
        if(cargo!=null && tag.getLong("Count")>0)r.add(BlockPos.of(tag.getLong("Source")),cargo,tag.getLong("Count"));
      }
      return r;
    }
    void discover(BlockPos p,Set<Payload> types){if(credits.containsKey(p))types.addAll(credits.get(p).keySet());}
    int amount(BlockPos p,Payload cargo){
      return (int)Math.min(Integer.MAX_VALUE,credits.getOrDefault(p,Map.of()).getOrDefault(cargo,0L));
    }
    void add(BlockPos p,Payload cargo,long n){
      if(n==0)return;
      var map=credits.computeIfAbsent(p,k->new LinkedHashMap<>());
      if(map.merge(cargo,n,Long::sum)==0)map.remove(cargo);
      if(map.isEmpty())credits.remove(p);
      setDirty();
    }
    @Override public CompoundTag save(CompoundTag n){
      ListTag list=new ListTag();
      credits.forEach((p,map)->map.forEach((cargo,count)->{
        var tag=new CompoundTag();
        tag.putLong("Source",p.asLong());tag.put("Type",cargo.save());tag.putLong("Count",count);list.add(tag);
      }));
      n.put("Credits",list);return n;
    }
  }

  static final class Store {
    final List<End> ends=new ArrayList<>();
    final BlockEntity target;

    Store(BlockEntity be){
      target=be;
    }

    int planPulls(Payload cargo,Refunds refunds,Map<End,Integer> remaining){
      // A low inlet can also reach higher intakes in its column. Reserve and
      // spend from the highest intake first. Credits are shared at a position.
      var reserved=new HashMap<Long,Integer>();
      var credits=new HashMap<BlockPos,Integer>();
      int total=0;
      for(var end:ends){
        var p=end.pos();
        long column=BlockPos.asLong(p.getX(),0,p.getZ());
        int taken=reserved.getOrDefault(column,0);
        int credit=Math.min(PER_PULL,refunds.amount(p,cargo)-credits.getOrDefault(p,0));
        int n=Math.max(0,end.move(cargo,taken+PER_PULL-credit,true,false)-taken);
        remaining.put(end,credit+n);
        credits.merge(p,credit,Integer::sum);
        reserved.put(column,taken+n);
        total+=credit+n;
      }
      return total;
    }
    int available(Payload cargo,int budget){
      // All inlets to the same tank group can now use its entire free space.
      int room=0;
      for(var e:ends)room=Math.max(room,e.move(cargo,budget,false,false));
      return room;
    }
  }

  static final class Network {
    final List<Line> parts=new ArrayList<>();
    final List<End> ends=new ArrayList<>();
    Payload active;
    void motion(Payload cargo){
      if(!Objects.equals(active,cargo)){
        active=cargo;
        for(var line:parts)line.motion(cargo);
      }
    }
    void route(ServerLevel w){
      Line leader=parts.get(0);
      if(leader.isRemoved()||leader.network!=this||!leader.enabled()||ends.size()<2){motion(null);return;}
      var from=new LinkedHashMap<Object,Store>();var to=new LinkedHashMap<Object,Store>();
      var choices=new LinkedHashSet<Payload>();
      var refunds=Refunds.get(w);
      for(var e:ends){
        var be=e.target();if(be==null)continue;
        Object key=be instanceof TankCell t?t.identity():be;
        (e.pull()?from:to).computeIfAbsent(key,k->new Store(be)).ends.add(e);
        if(e.pull())e.discover(be,choices,refunds);
      }
      from.keySet().forEach(to::remove);
      if(!to.isEmpty()&&!choices.isEmpty()){
        for(var store:from.values())Collections.reverse(store.ends);
        var candidates=List.copyOf(choices);
        List<Payload> order=candidates;
        if(candidates.size()>1){
          order=new ArrayList<>(candidates);
          Collections.rotate(order,-leader.sourceCursor);
          if(leader.any())prioritizeUnmatched(order,to.values());
        }
        for(var cargo:order){
          int previous=leader.cursor;
          if(deliver(leader,cargo,refunds,from.values(),to.values())){
            int next=(candidates.indexOf(cargo)+1)%candidates.size();
            if(leader.sourceCursor!=next || leader.cursor!=previous){
              leader.sourceCursor=next;leader.setChanged();
            }
            motion(cargo);
            return;
          }
        }
      }
      motion(null);
    }
    // Reserve just one empty group per multicolor batch so the first color
    // cannot claim every empty tank or reservoir. Reconsider the rest next pump.
    private static void prioritizeUnmatched(List<Payload> order,Collection<Store> outputs){
      var assigned=EnumSet.noneOf(Optics.Color.class);
      boolean empty=false;
      for(var it=outputs.iterator();it.hasNext();){
        var target=it.next().target;
        if(!End.canSeed(target))continue;
        var color=End.stored(target);
        if(color!=null)assigned.add(color);
        else if(empty)it.remove();
        else empty=true;
      }
      // Stable sort preserves round robin within each group, including fallback
      // if a nominally available source cannot actually supply any SU.
      if(empty)order.sort(Comparator.comparing(p->assigned.contains(p.color())));
    }
    private boolean deliver(Line leader,Payload cargo,Refunds refunds,Collection<Store> from,Collection<Store> to){
      var remaining=new LinkedHashMap<End,Integer>();
      int supply=0;
      for(var source:from)supply+=source.planPulls(cargo,refunds,remaining);
      if(supply==0)return false;
      var receivers=new ArrayList<Store>();
      int[] room=new int[to.size()];
      for(var store:to){
        int n=store.available(cargo,supply);
        if(n>0){room[receivers.size()]=n;receivers.add(store);}
      }
      if(receivers.isEmpty())return false;
      int[] shares=Distribution.divide(supply,Arrays.copyOf(room,receivers.size()),leader.cursor);
      int moved=0;
      for(int i=0;i<shares.length;i++)if(shares[i]>0){
        int left=shares[i];
        var outputs=receivers.get(i).ends;
        int count=outputs.size();
        // First spread across inlets, then reoffer any overflow.
        for(int j=0;j<(count>1?2*count:1) && left>0;j++){
          var dest=outputs.get(j%count);
          int limit=j<count?(left+count-j-1)/(count-j):left;
          for(var entry:remaining.entrySet()){
            if(limit==0)break;
            var src=entry.getKey();
            int offered=Math.min(limit,entry.getValue());
            if(offered==0||src.target()==null)continue;
            int n=dest.move(cargo,offered,false,false);
            if(n==0)break;
            int credit=Math.min(n,refunds.amount(src.pos(),cargo));
            int drawable=src.move(cargo,n-credit,true,false);
            int paid=src.move(cargo,drawable,true,true);
            int accepted=dest.move(cargo,credit+paid,false,true);
            int used=Math.min(credit,accepted);
            refunds.add(src.pos(),cargo,-used);
            src.restore(cargo,paid-(accepted-used));
            entry.setValue(entry.getValue()-accepted);
            left-=accepted;limit-=accepted;moved+=accepted;
          }
        }
      }
      if(moved>0)leader.cursor=(leader.cursor+1)%receivers.size();
      return moved>0;
    }
  }
}

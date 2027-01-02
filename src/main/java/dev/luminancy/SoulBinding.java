package dev.luminancy;

import com.mojang.logging.LogUtils;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.event.level.*;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Optional producer of a suspended creature. All access is on the server thread. */
@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID)
public final class SoulBinding implements AutoCloseable {
  public interface Display {
    void writeDisplay(CompoundTag safe);
    default boolean canCapture(){return true;}
  }
  /** Reapply a committed center mutation to a chunk which predates its receipt. */
  public interface Receiver {
    void recover(RitualEntity center,CompoundTag receipt,CompoundTag capture);
  }
  private static final Map<String,Receiver> receivers=new HashMap<>();
  public static void register(String id,Receiver receiver){receivers.put(id,receiver);}
  private static final Map<ServerLevel,Map<BlockPos,SoulBinding>> locks=new IdentityHashMap<>();
  private static final Map<SoulStore,Set<UUID>> tickets=new IdentityHashMap<>();
  private static final String APPLIED="luminancy:binding_checkpoint";
  private static final Map<ServerLevel,List<CompoundTag>> replay=new IdentityHashMap<>();
  private static final Map<ServerLevel,Map<Path,Set<net.minecraft.world.level.ChunkPos>>> pending=new IdentityHashMap<>();
  private final ServerLevel level;
  private final SoulStore store;
  private final Set<UUID> inputs=new HashSet<>();
  private final Set<BlockPos> positions;
  private final Map<SoulCradle.Seat,UUID> seats=new LinkedHashMap<>();
  private final RitualEntity center;
  private final UUID ticket=UUID.randomUUID(), operation=UUID.randomUUID();
  private final CompoundTag result=new CompoundTag(),capture=new CompoundTag();
  private boolean open,paid;

  static boolean reserved(SoulStore store,UUID ticket){
    return tickets.getOrDefault(store,Set.of()).contains(ticket);
  }
  public static boolean clear(RitualEntity mount){return mount.clear()&&!mount.locked();}
  public static boolean locked(Level world,BlockPos pos){
    return world instanceof ServerLevel w && locks.getOrDefault(w,Map.of()).containsKey(pos);
  }
  public static boolean cargo(ServerLevel level,ItemStack binder){
    var tag=binder.getTagElement(SoulVessel.KEY);
    if(tag==null||!tag.hasUUID("Ticket"))return true;
    var n=SoulStore.get(level).records.get(tag.getUUID("Ticket"));
    if(n==null)return true;
    for(String key:List.of("Items","Inventory","LuminancySlots"))
      for(var entry:n.getList(key,Tag.TAG_COMPOUND))
        if(!((CompoundTag)entry).isEmpty())return true;
    return false;
  }
  private SoulBinding(ServerLevel level,RitualEntity center,Set<BlockPos> positions){
    this.level=level;this.store=SoulStore.get(level);this.center=center;this.positions=Set.copyOf(positions);
  }
  public static boolean fits(Mob mob,ItemStack shell){
    return prepare(mob,shell,new CompoundTag(),new CompoundTag(),UUID.randomUUID());
  }
  private static boolean prepare(Mob mob,ItemStack shell,CompoundTag result,CompoundTag capture,UUID ticket){
    if(!(mob.level() instanceof ServerLevel level)||mob.isAddedToWorld()||!mob.isAlive()
        ||!(mob instanceof Display)||!SoulVessel.isVessel(shell)||shell.getCount()!=1||SoulVessel.isOccupied(shell))return false;
    var box=mob.getBoundingBox();
    if(!Double.isFinite(box.getSize())||box.getSize()>32||box.getYsize()>level.getHeight()
        ||!mob.save(result)||!SoulStore.serializable(result))return false;
    var restored=SoulStore.restore(level,result,mob.position());
    if(restored==null||restored.getBbWidth()!=mob.getBbWidth()||restored.getBbHeight()!=mob.getBbHeight())return false;
    var view=SoulStore.view(mob,result);
    if(view.sizeInBytes()>16*1024||!SoulStore.serializable(view))return false;
    capture.putUUID("Ticket",ticket);
    capture.put("View",view);
    var trial=shell.copy();
    trial.addTagElement(SoulVessel.KEY,capture.copy());
    return trial.serializeNBT().sizeInBytes()<=32768;
  }
  public static SoulBinding reserve(ServerLevel level,RitualEntity center,Set<BlockPos> locksNeeded,
                                    Collection<SoulCradle.Seat> donors,Mob mob,ItemStack shell){
    if(!level.getServer().isSameThread()||donors.size()<2||donors.size()>4||mob.level()!=level)return null;
    var tx=new SoulBinding(level,center,locksNeeded);
    if(!prepare(mob,shell,tx.result,tx.capture,tx.ticket)||tx.store.suspended.contains(mob.getUUID()))return null;
    for(var seat:donors){
      var item=seat.vessel();
      if(!SoulVessel.liveCapture(level,item)||cargo(level,item))return null;
      var key=item.getTagElement(SoulVessel.KEY).getUUID("Ticket");
      if(!tx.inputs.add(key)||reserved(tx.store,key))return null;
      tx.seats.put(seat,key);
    }
    var area=locks.computeIfAbsent(level,k->new HashMap<>());
    for(var pos:tx.positions)if(area.containsKey(pos))return null;
    for(var pos:tx.positions)area.put(pos,tx);
    var reserved=tickets.computeIfAbsent(tx.store,k->new HashSet<>());
    reserved.addAll(tx.inputs);
    reserved.add(tx.ticket); // even a copied Output must wait for collection to unlock
    tx.open=true;
    return tx;
  }
  public UUID operation(){return operation;}
  public boolean paid(){return paid;}
  @Override public void close(){
    if(!open)return;
    open=false;
    var area=locks.get(level);
    if(area!=null)for(var pos:positions)area.remove(pos,this);
    var reserved=tickets.get(store);
    if(reserved!=null){reserved.removeAll(inputs);reserved.remove(ticket);}
  }
  /** Only local state assignments are allowed in apply/undo. The durable rename is the commit point. */
  public boolean commit(String handler,CompoundTag token,ItemStack shell,
                        Map<SpectraReservoirBlockEntity,SpectraContents> after,Runnable apply,Runnable undo){
    if(!open||paid||!level.getServer().isSameThread()||!receivers.containsKey(handler)
        ||!SoulVessel.isVessel(shell)||SoulVessel.isOccupied(shell)||shell.getCount()!=1)return false;
    var donors=new HashMap<UUID,CompoundTag>();
    var oldTags=new IdentityHashMap<ItemStack,CompoundTag>();
    var before=new IdentityHashMap<SpectraReservoirBlockEntity,SpectraContents>();
    var log=new CompoundTag();
    var parts=new ListTag();
    long sequence=Math.max(System.currentTimeMillis(),store.checkpoint+1);
    log.putLong("Sequence",sequence);
    log.putString("Dimension",level.dimension().location().toString());
    log.putString("Handler",handler);log.putUUID("Operation",operation);
    log.put("Token",token.copy());log.put("Record",result.copy());log.put("Capture",capture.copy());
    log.putLong("Center",center.getBlockPos().asLong());
    for(var e:seats.entrySet()){
      var s=e.getKey();
      var key=e.getValue();
      if(s.isRemoved()||!SoulVessel.liveCapture(level,s.vessel())||
          !key.equals(s.vessel().getTagElement(SoulVessel.KEY).getUUID("Ticket")))return false;
      donors.put(key,store.records.get(key));
      oldTags.put(s.vessel(),s.vessel().getTag().copy());
      var entry=new CompoundTag();
      entry.putLong("Pos",s.getBlockPos().asLong());entry.putUUID("Donor",key);parts.add(entry);
    }
    for(var e:after.entrySet()){
      var v=e.getKey();var prior=v.contents();
      if(v.isRemoved()||!v.mounted()||!positions.contains(v.getBlockPos())
          ||e.getValue().units()>=prior.units()||e.getValue().units()>0&&e.getValue().color()!=prior.color())return false;
      before.put(v,prior);
      var entry=new CompoundTag();
      entry.putLong("Pos",v.getBlockPos().asLong());e.getValue().write(entry);
      entry.putInt("Prior",prior.units());entry.putString("Color",prior.color().name());parts.add(entry);
    }
    log.put("Parts",parts);
    var oldOutput=shell.hasTag()?shell.getTag().copy():null;
    Path file=folder(level).resolve(sequence+"-"+operation+".dat");
    try{
      for(var s:seats.keySet())s.vessel().removeTagKey(SoulVessel.KEY);
      after.forEach(SpectraReservoirBlockEntity::stage);
      shell.addTagElement(SoulVessel.KEY,capture.copy());
      apply.run();
      // Nothing outside this transaction has observed the staged values yet.
      write(file,log);
    }catch(Exception failure){
      oldTags.forEach(ItemStack::setTag);before.forEach(SpectraReservoirBlockEntity::stage);
      shell.setTag(oldOutput);undo.run();
      LogUtils.getLogger().warn("Binding {} rolled back before commit",operation,failure);
      return false;
    }
    paid=true;
    install(store,log);
    mark(center,sequence);
    seats.keySet().forEach(s->mark(s,sequence));
    after.keySet().forEach(v->mark(v,sequence));
    var chunks=new HashSet<net.minecraft.world.level.ChunkPos>();
    chunks.add(new net.minecraft.world.level.ChunkPos(center.getBlockPos()));
    seats.keySet().forEach(s->chunks.add(new net.minecraft.world.level.ChunkPos(s.getBlockPos())));
    after.keySet().forEach(v->chunks.add(new net.minecraft.world.level.ChunkPos(v.getBlockPos())));
    pending.computeIfAbsent(level,k->new LinkedHashMap<>()).put(file,chunks);
    for(var seat:seats.keySet())publish(seat::changed);
    for(var v:after.keySet())publish(()->{StorageLight.refresh(v);v.sync();});
    return true;
  }
  private static void publish(Runnable r){
    try{r.run();}catch(RuntimeException failure){LogUtils.getLogger().warn("Binding notification failed",failure);}
  }
  private static void mark(BlockEntity be,long sequence){
    be.getPersistentData().putLong(APPLIED,sequence);
    be.setChanged();
  }

  private static void install(SoulStore store,CompoundTag log){
    if(store.checkpoint>=log.getLong("Sequence"))return;
    for(var tag:log.getList("Parts",Tag.TAG_COMPOUND)){
      var part=(CompoundTag)tag;
      if(!part.hasUUID("Donor"))continue;
      var saved=store.records.remove(part.getUUID("Donor"));
      if(saved!=null)store.suspended.remove(saved.getUUID("UUID"));
    }
    var saved=log.getCompound("Record");
    store.records.put(log.getCompound("Capture").getUUID("Ticket"),saved);
    store.suspended.add(saved.getUUID("UUID"));
    store.checkpoint=log.getLong("Sequence");
    store.setDirty();
  }
  private static Path folder(ServerLevel w){
    return w.getServer().getWorldPath(LevelResource.ROOT).resolve("data/luminancy_bindings");
  }
  private static void write(Path file,CompoundTag log)throws IOException{
    Files.createDirectories(file.getParent());
    var temp=file.resolveSibling(file.getFileName()+".partial");
    try(var stream=new FileOutputStream(temp.toFile());var out=new DataOutputStream(stream)){
      NbtIo.write(log,out);out.flush();stream.getFD().sync();
    }
    Files.move(temp,file,StandardCopyOption.ATOMIC_MOVE);
  }
  // A barrier is only needed after a payment. Simultaneous bindings share one flush.
  public static void checkpoint(ServerLevel level){
    var files=pending.get(level);
    if(files==null||files.isEmpty())return;
    try{
      level.getServer().overworld().getDataStorage().save();
      // Snapshot only the affected chunks through the normal chunk I/O worker.
      // Do not force a world-wide lighting, generation and chunk unload barrier.
      var source=level.getChunkSource();
      var chunks=new HashSet<net.minecraft.world.level.ChunkPos>();
      files.values().forEach(chunks::addAll);
      for(var pos:chunks){
        var chunk=source.getChunkNow(pos.x,pos.z);
        if(chunk==null)return; // keep the receipt for load-time repair
        source.chunkMap.write(pos,net.minecraft.world.level.chunk.storage.ChunkSerializer.write(level,chunk));
      }
      source.chunkMap.flushWorker();
      if(!SoulStore.get(level).isDirty()){
        for(var file:files.keySet())Files.deleteIfExists(file);
        files.clear();
      }
    }catch(Exception ex){LogUtils.getLogger().error("Binding checkpoint deferred",ex);}
  }
  @SubscribeEvent public static void load(LevelEvent.Load event){
    if(!(event.getLevel() instanceof ServerLevel w)||!Files.isDirectory(folder(w)))return;
    try(var stream=Files.list(folder(w))){
      for(var path:stream.filter(p->p.toString().endsWith(".dat")).sorted().toList()){
        CompoundTag log;
        try(var in=new DataInputStream(Files.newInputStream(path))){log=NbtIo.read(in);}
        if(w.dimension()==Level.OVERWORLD)install(SoulStore.get(w),log);
        if(w.dimension().location().toString().equals(log.getString("Dimension")))
          replay.computeIfAbsent(w,k->new ArrayList<>()).add(log);
      }
    }catch(IOException e){throw new IllegalStateException("Cannot recover pending bindings",e);}
  }
  @SubscribeEvent public static void loaded(ChunkEvent.Load e){
    if(!(e.getLevel() instanceof ServerLevel w)||!(e.getChunk() instanceof LevelChunk chunk))return;
    var logs=replay.get(w);
    if(logs==null)return;
    for(var log:logs){
      long seq=log.getLong("Sequence");
      var pos=BlockPos.of(log.getLong("Center"));
      if(chunk.getPos().equals(new net.minecraft.world.level.ChunkPos(pos))
          && chunk.getBlockEntity(pos) instanceof RitualEntity center && center.getPersistentData().getLong(APPLIED)<seq){
        var handler=receivers.get(log.getString("Handler"));
        if(handler!=null){
          var capture=log.getCompound("Capture");
          handler.recover(center,log.getCompound("Token"),SoulStore.get(w).records.containsKey(capture.getUUID("Ticket"))
              ?capture.copy():new CompoundTag());
          mark(center,seq);
        }
      }
      for(var raw:log.getList("Parts",Tag.TAG_COMPOUND)){
        var part=(CompoundTag)raw;pos=BlockPos.of(part.getLong("Pos"));
        if(!chunk.getPos().equals(new net.minecraft.world.level.ChunkPos(pos)))continue;
        var be=chunk.getBlockEntity(pos);
        if(be==null||be.getPersistentData().getLong(APPLIED)>=seq)continue;
        if(be instanceof SoulCradle.Seat seat&&part.hasUUID("Donor")){
          var tag=seat.vessel().getTagElement(SoulVessel.KEY);
          if(tag!=null&&tag.hasUUID("Ticket")&&tag.getUUID("Ticket").equals(part.getUUID("Donor")))
            seat.vessel().removeTagKey(SoulVessel.KEY);
        }else if(be instanceof SpectraReservoirBlockEntity v&&v.contents().units()==part.getInt("Prior")
            &&v.contents().color()!=null&&v.contents().color().name().equals(part.getString("Color")))
          v.stage(SpectraContents.read(part));
        mark(be,seq);
      }
    }
  }
  @SubscribeEvent public static void stopped(ServerStoppedEvent e){
    locks.clear();tickets.clear();replay.clear();pending.clear();
  }
}

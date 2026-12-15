package dev.luminancy;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** The floor center is the persistent identity of a ritual, including before an altar is placed. */
@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID)
public final class RitualAreas extends SavedData {
  public record State(BlockPos center, boolean floor, int installed, long start) {
    public boolean formed() { return floor && installed == Ritual.COMPLETE; }
    public boolean running(long now) { return formed() && start >= 0 && now >= start && now-start < Ritual.DURATION; }
  }
  private final Map<BlockPos,State> areas = new HashMap<>();
  private final Map<Long,Set<BlockPos>> byChunk = new HashMap<>();
  private final Set<BlockPos> dirtyBlocks = new LinkedHashSet<>();
  private final Set<ChunkPos> loadedChunks = new LinkedHashSet<>();
  public static RitualAreas get(ServerLevel level) {
    return level.getDataStorage().computeIfAbsent(RitualAreas::read,RitualAreas::new,"luminancy_ritual_areas");
  }
  private static RitualAreas read(CompoundTag tag) {
    var data = new RitualAreas();
    for (Tag t : tag.getList("Areas",Tag.TAG_COMPOUND)) {
      CompoundTag n=(CompoundTag)t;
      data.index(new State(BlockPos.of(n.getLong("Center")),n.getBoolean("Floor"),n.getInt("Installed"),n.getLong("Start")));
    }
    return data;
  }
  @Override public CompoundTag save(CompoundTag tag) {
    ListTag list = new ListTag();
    for (var area : areas.values()) {
      CompoundTag n = new CompoundTag();
      n.putLong("Center",area.center.asLong()); n.putBoolean("Floor",area.floor);
      n.putInt("Installed",area.installed); n.putLong("Start",area.start); list.add(n);
    }
    tag.put("Areas",list); return tag;
  }
  private static List<Long> chunks(BlockPos center) {
    List<Long> keys=new ArrayList<>(4);
    for (int x=(center.getX()-4)>>4; x<=(center.getX()+4)>>4; x++)
      for (int z=(center.getZ()-4)>>4; z<=(center.getZ()+4)>>4; z++) keys.add(ChunkPos.asLong(x,z));
    return keys;
  }
  private void index(State area) {
    areas.put(area.center,area);
    for (long key:chunks(area.center)) byChunk.computeIfAbsent(key,k->new HashSet<>()).add(area.center);
  }
  private Set<BlockPos> inChunk(ChunkPos chunk) { return byChunk.getOrDefault(chunk.toLong(),Set.of()); }
  private void forget(ServerLevel w,BlockPos c) {
    if (areas.remove(c)==null) return;
    for (long key:chunks(c)) {
      var set=byChunk.get(key); set.remove(c); if (set.isEmpty()) byChunk.remove(key);
    }
    setDirty(); LuminaNetwork.ritual(w,new State(c,false,-1,-1));
  }
  public State at(BlockPos c) { return areas.get(c); }
  public boolean active(BlockPos c,long now) { var area=areas.get(c); return area!=null && area.running(now); }
  private static boolean within(BlockPos a,BlockPos b,int radius) {
    return a.getY()==b.getY() && Math.abs(a.getX()-b.getX())<=radius && Math.abs(a.getZ()-b.getZ())<=radius;
  }
  private Set<BlockPos> overlaps(BlockPos c) {
    Set<BlockPos> found=new HashSet<>();
    for (long key:chunks(c)) for (var other:byChunk.getOrDefault(key,Set.of()))
      if (within(c,other,8)) found.add(other);
    return found;
  }
  private static boolean loaded(ServerLevel w,BlockPos c) {
    return w.hasChunksAt(c.offset(-4,0,-4),c.offset(4,1,4));
  }
  private static boolean floor(ServerLevel w,BlockPos c) {
    if (!loaded(w,c)) return false;
    for (var p:BlockPos.betweenClosed(c.offset(-4,0,-4),c.offset(4,0,4)))
      if (!w.getBlockState(p).is(Ritual.PLATFORM.get())) return false;
    return true;
  }
  private void update(ServerLevel w,State state) {
    if (state.equals(areas.get(state.center))) return;
    if (areas.containsKey(state.center)) areas.put(state.center,state); else index(state);
    setDirty(); LuminaNetwork.ritual(w,state);
  }
  private void validate(ServerLevel w,BlockPos c) {
    var old=areas.get(c);
    if (old==null) return;
    boolean allLoaded=loaded(w,c), anyFloor=false, intact=allLoaded || old.floor;
    for (var p:BlockPos.betweenClosed(c.offset(-4,0,-4),c.offset(4,0,4))) {
      if (!w.hasChunkAt(p)) continue;
      if (w.getBlockState(p).is(Ritual.PLATFORM.get())) anyFloor=true; else intact=false;
    }
    if (allLoaded && !anyFloor) { forget(w,c); return; }
    int mask=old.installed;
    for (int i=0;i<Ritual.OFFSETS.size();i++) {
      var p=c.offset(Ritual.OFFSETS.get(i));
      if (!w.hasChunkAt(p)) continue;
      if (w.getBlockState(p).is(Ritual.required(i))) mask |= 1<<i; else mask &= ~(1<<i);
    }
    // A partially loaded footprint may invalidate a known structure but cannot newly form one.
    if (!allLoaded && !old.formed() && mask==Ritual.COMPLETE && intact) return;
    var next=new State(c,intact,mask,intact && mask==Ritual.COMPLETE ? old.start : -1);
    update(w,next);
    if (next.formed() && !old.formed()) {
      w.playSound(null,c.above(),SoundEvents.BEACON_ACTIVATE,SoundSource.BLOCKS,.8f,1.35f);
      for (var p:w.players()) if (c.closerToCenterThan(p.position(),24)) message(p,"formed");
    }
  }
  private void establish(ServerLevel w,BlockPos c) {
    update(w,new State(c,true,0,-1)); validate(w,c);
  }
  private void detect(ServerLevel w,BlockPos p) {
    if (!w.hasChunkAt(p) || !w.getBlockState(p).is(Ritual.PLATFORM.get())) return;
    for (var c:inChunk(new ChunkPos(p))) if (within(p,c,4)) return;
    // Every new candidate contains the changed tile. Prefer its nearest possible center.
    BlockPos best=null; double distance=Double.MAX_VALUE;
    for (int x=-4;x<=4;x++) for (int z=-4;z<=4;z++) {
      double d=x*x+z*z;
      if (d>=distance) continue;
      var c=p.offset(x,0,z);
      if (floor(w,c) && overlaps(c).isEmpty()) {best=c; distance=d;}
    }
    if (best!=null) establish(w,best);
  }
  public static void changed(ServerLevel w,BlockPos p) { get(w).dirtyBlocks.add(p.immutable()); }
  @SubscribeEvent public static void chunkLoaded(ChunkEvent.Load e) {
    if (e.getLevel() instanceof ServerLevel w && e.getChunk() instanceof LevelChunk chunk)
      get(w).loadedChunks.add(chunk.getPos());
  }
  @SubscribeEvent public static void watched(ChunkWatchEvent.Watch e) {
    var data=get(e.getLevel());
    for (var c:data.inChunk(e.getPos())) if (new ChunkPos(c).equals(e.getPos()))
      LuminaNetwork.ritual(e.getPlayer(),data.areas.get(c));
  }
  @SubscribeEvent public static void tick(TickEvent.LevelTickEvent e) {
    if (e.phase==TickEvent.Phase.END && e.level instanceof ServerLevel w) get(w).flush(w);
  }
  void flush(ServerLevel w) {
    if (loadedChunks.isEmpty() && dirtyBlocks.isEmpty()) return;
    Set<BlockPos> check=new LinkedHashSet<>();
    for (var key:loadedChunks) {
      var chunk=w.getChunkSource().getChunkNow(key.x,key.z);
      if (chunk==null) continue;
      check.addAll(inChunk(key));
      // Recover a floor completed against an unloaded chunk. Skip sections without platforms.
      var sections=chunk.getSections();
      for (int s=0;s<sections.length;s++) {
        var section=sections[s];
        if (!section.maybeHas(b->b.is(Ritual.PLATFORM.get()))) continue;
        int y0=chunk.getSectionYFromSectionIndex(s)<<4;
        for (int y=0;y<16;y++) for (int z=0;z<16;z++) for (int x=0;x<16;x++)
          if (section.getBlockState(x,y,z).is(Ritual.PLATFORM.get()))
            dirtyBlocks.add(new BlockPos(key.getMinBlockX()+x,y0+y,key.getMinBlockZ()+z));
      }
    }
    loadedChunks.clear();
    for (var p:dirtyBlocks) for (var c:inChunk(new ChunkPos(p)))
      if (within(p,c,4) || within(p.below(),c,4)) check.add(c);
    check.forEach(c->validate(w,c));
    for (var p:dirtyBlocks) detect(w,p);
    dirtyBlocks.clear();
  }
  static boolean mayUse(ServerPlayer p,BlockPos pos) {
    return !p.isSpectator() && p.mayBuild() && p.canReach(pos,0) && p.serverLevel().mayInteract(p,pos)
        && LuminaHooks.get().canProcess(p.serverLevel(),pos,p.getUUID());
  }
  static InteractionResult message(ServerPlayer p,String key) {
    p.displayClientMessage(Component.translatable("message.luminancy.ritual."+key),true);
    return InteractionResult.CONSUME;
  }
  public InteractionResult designate(ServerPlayer p,BlockPos c) {
    var w=p.serverLevel();
    if (!mayUse(p,c)) return InteractionResult.FAIL;
    flush(w);
    if (!floor(w,c)) return message(p,"floor");
    var others=overlaps(c);
    if (others.size()>1) return message(p,"overlap");
    if (!others.isEmpty()) {
      var previous=others.iterator().next();
      if (!within(c,previous,4)) return message(p,"overlap");
      validate(w,previous);
      if (areas.get(previous).installed!=0) return message(p,"locked");
      if (!previous.equals(c)) forget(w,previous);
    }
    if (!areas.containsKey(c)) establish(w,c);
    w.playSound(null,c,SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.BLOCKS,.65f,1.2f);
    return message(p,"center");
  }
  InteractionResult activate(ServerPlayer p,BlockPos c,RitualEntity altar) {
    var w=p.serverLevel(); flush(w); validate(w,c);
    var a=areas.get(c);
    if (a==null || !a.formed() || !loaded(w,c)) return message(p,"incomplete");
    if (a.running(w.getGameTime())) return message(p,"running");
    if (altar.stack().isEmpty()) return message(p,"empty");
    update(w,new State(c,true,a.installed,w.getGameTime()));
    return InteractionResult.CONSUME;
  }
}

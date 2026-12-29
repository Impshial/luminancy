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
  public record State(BlockPos center, boolean floor, int installed, long start,List<Integer> lanes,boolean paid) {
    public State(BlockPos center,boolean floor,int installed,long start){this(center,floor,installed,start,List.of(),false);}
    public int lane(BlockPos pos){
      int i=Ritual.OFFSETS.indexOf(pos.subtract(center))-9;
      return i<0 || i>=lanes.size()?0:lanes.get(i);
    }
    static void write(State s,net.minecraft.network.FriendlyByteBuf b){
      b.writeBlockPos(s.center).writeBoolean(s.floor).writeInt(s.installed).writeLong(s.start);
      if(s.start>=0){
        b.writeBoolean(s.paid);
        for(int i=0;i<8;i++)b.writeVarInt(s.lanes.get(i));
      }
    }
    static State read(net.minecraft.network.FriendlyByteBuf b){
      var center=b.readBlockPos();boolean floor=b.readBoolean();int mask=b.readInt();long start=b.readLong();
      if(start<0)return new State(center,floor,mask,-1);
      boolean paid=b.readBoolean();
      var lanes=new ArrayList<Integer>(8);
      for(int i=0;i<8;i++)lanes.add(b.readVarInt());
      return new State(center,floor,mask,start,List.copyOf(lanes),paid);
    }
    public float frame(long now,float partial){
      return running(now)?(now-start+partial)*Ritual.FRAMES/Ritual.DURATION:0;
    }
    public static float capLift(float elapsed){
      float f=net.minecraft.util.Mth.clamp(Math.min(elapsed/10,(Ritual.FRAMES-elapsed)/20),0,1);
      return .5f*f*f*(3-2*f);
    }
    public static double catalystHeight(long ticks,float partial){
      return .47+.05*Math.sin((Math.floorMod(ticks,48)+partial)*Math.PI/24);
    }
    public static net.minecraft.world.phys.AABB catalystBounds(long ticks,float partial){
      double y=catalystHeight(ticks,partial);
      return new net.minecraft.world.phys.AABB(.19,y-.35,.19,.81,y+.35,.81);
    }
    public boolean formed() { return floor && installed == Ritual.COMPLETE; }
    public boolean running(long now) { return formed() && start >= 0 && now >= start && now-start < Ritual.DURATION; }
  }
  private final Map<BlockPos,State> areas = new HashMap<>();
  private final Map<Long,Set<BlockPos>> byChunk = new HashMap<>();
  private final Map<BlockPos,RitualPayment> runs = new HashMap<>();
  private final Set<BlockPos> dirtyBlocks = new LinkedHashSet<>();
  private final Set<ChunkPos> loadedChunks = new LinkedHashSet<>();
  public static RitualAreas get(ServerLevel level) {
    return level.getDataStorage().computeIfAbsent(RitualAreas::read,RitualAreas::new,"luminancy_ritual_areas");
  }
  private static RitualAreas read(CompoundTag tag) {
    var data = new RitualAreas();
    for (Tag t : tag.getList("Areas",Tag.TAG_COMPOUND)) {
      CompoundTag n=(CompoundTag)t;
      data.index(new State(BlockPos.of(n.getLong("Center")),n.getBoolean("Floor"),n.getInt("Installed"),-1));
    }
    return data;
  }
  @Override public CompoundTag save(CompoundTag tag) {
    ListTag list = new ListTag();
    for (var area : areas.values()) {
      CompoundTag n = new CompoundTag();
      n.putLong("Center",area.center.asLong()); n.putBoolean("Floor",area.floor);
      n.putInt("Installed",area.installed); list.add(n);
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
    runs.remove(c);
    for (long key:chunks(c)) {
      var set=byChunk.get(key); set.remove(c); if (set.isEmpty()) byChunk.remove(key);
    }
    setDirty(); LuminaNetwork.ritual(w,new State(c,false,-1,-1));
  }
  public State at(BlockPos c) { return areas.get(c); }
  public boolean active(BlockPos c,long now) { var area=areas.get(c); return area!=null && area.running(now); }
  State runningAt(BlockPos pos,long now) {
    for (var center:inChunk(new ChunkPos(pos)))
      if(active(center,now) && Ritual.OFFSETS.contains(pos.subtract(center)))return at(center);
    return null;
  }
  boolean locked(BlockPos pos,long now){ return runningAt(pos,now)!=null; }
  private static boolean within(BlockPos a,BlockPos b,int radius) {
    return a.getY()==b.getY() && Math.abs(a.getX()-b.getX())<=radius && Math.abs(a.getZ()-b.getZ())<=radius;
  }
  private Set<BlockPos> overlaps(BlockPos c) {
    Set<BlockPos> found=new HashSet<>();
    for (long key:chunks(c)) for (var other:byChunk.getOrDefault(key,Set.of()))
      if (within(c,other,8) && areas.get(other).floor) found.add(other);
    return found;
  }
  private static boolean loaded(ServerLevel w,BlockPos c) {
    return w.hasChunksAt(c.offset(-4,0,-4),c.offset(4,1,4));
  }
  public static final List<BlockPos> CORNERS=List.of(new BlockPos(-4,0,-4),new BlockPos(-4,0,4),
      new BlockPos(4,0,-4),new BlockPos(4,0,4));
  private static boolean tile(ServerLevel w,BlockPos c,BlockPos p) {
    boolean corner=Math.abs(p.getX()-c.getX())==4&&Math.abs(p.getZ()-c.getZ())==4;
    return w.getBlockState(p).is(corner?Ritual.CORNERSTONE.get():Ritual.PLATFORM.get());
  }
  private static void lightCorners(ServerLevel w,BlockPos c,boolean lit) {
    for(var offset:CORNERS){
      var pos=c.offset(offset);
      if(!w.hasChunkAt(pos))continue;
      var state=w.getBlockState(pos);
      if(state.is(Ritual.CORNERSTONE.get()) && state.getValue(RitualBlock.Corner.LIT)!=lit)
        w.setBlock(pos,state.setValue(RitualBlock.Corner.LIT,lit),2);
    }
  }
  private static boolean floor(ServerLevel w,BlockPos c) {
    if (!loaded(w,c)) return false;
    for (var off:CORNERS) if(!w.getBlockState(c.offset(off)).is(Ritual.CORNERSTONE.get()))return false;
    for (var p:BlockPos.betweenClosed(c.offset(-4,0,-4),c.offset(4,0,4)))
      if (!tile(w,c,p)) return false;
    return true;
  }
  private void update(ServerLevel w,State state) {
    if (state.equals(areas.get(state.center))) return;
    if (areas.containsKey(state.center)) areas.put(state.center,state); else index(state);
    if(state.start<0)runs.remove(state.center);
    setDirty(); LuminaNetwork.ritual(w,state);
  }
  // Forge captures placements before the normal block callbacks. Wait for validation
  // after rollback, keeping the last actual contributor for each footprint.
  private record Placement(ServerPlayer player,net.minecraft.world.level.block.Block block){}
  private final Map<BlockPos,Placement> placements=new LinkedHashMap<>();

  @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.LOWEST)
  public static void contributor(BlockEvent.EntityPlaceEvent e){
    if(!(e.getLevel() instanceof ServerLevel w)||!(e.getEntity() instanceof ServerPlayer p)||p.isSpectator())return;
    var pos=e.getPos().immutable();
    var state=w.getBlockState(pos);
    if(state.getBlock() instanceof StationBlock)pos=WorkshopBlock.owner(pos,state);
    else if(!(state.getBlock() instanceof RitualBlock))return;
    var queue=get(w).placements;
    queue.remove(pos);
    queue.put(pos,new Placement(p,state.getBlock()));
  }
  private void credit(ServerLevel w,BlockPos center){
    ServerPlayer last=null;
    for(var e:placements.entrySet()){
      var pos=e.getKey();
      if((within(pos,center,4)||Ritual.OFFSETS.contains(pos.subtract(center)))
          &&w.getBlockState(pos).is(e.getValue().block()))last=e.getValue().player();
    }
    if(last!=null)GuideProgress.mark(last,"formed");
  }
  private void validate(ServerLevel w,BlockPos c) {
    var old=areas.get(c);
    if (old==null) return;
    boolean allLoaded=loaded(w,c), intact=allLoaded || old.floor;
    for (var p:BlockPos.betweenClosed(c.offset(-4,0,-4),c.offset(4,0,4))) {
      if (!w.hasChunkAt(p)) continue;
      if (!tile(w,c,p)) intact=false;
    }
    lightCorners(w,c,intact);
    if (allLoaded && !intact) { forget(w,c); return; }
    int mask=old.installed;
    for (int i=0;i<Ritual.OFFSETS.size();i++) {
      var p=c.offset(Ritual.OFFSETS.get(i));
      if (!w.hasChunkAt(p)) continue;
      if (i==0?Rank.altar(w.getBlockState(p))!=null:w.getBlockState(p).is(Ritual.required(i))) mask |= 1<<i; else mask &= ~(1<<i);
    }
    // A partially loaded footprint may invalidate a known structure but cannot newly form one.
    if (!allLoaded && !old.formed() && mask==Ritual.COMPLETE && intact) return;
    var next=allLoaded && intact && mask==Ritual.COMPLETE && old.formed()?old:new State(c,intact,mask,-1);
    update(w,next);
    if (next.formed() && !old.formed()) {
      credit(w,c);
      w.playSound(null,c.above(),SoundEvents.BEACON_ACTIVATE,SoundSource.BLOCKS,.8f,1.35f);
      for (var p:w.players()) if (c.closerToCenterThan(p.position(),24)) message(p,"formed");
    }
  }
  private void establish(ServerLevel w,BlockPos c) {
    update(w,new State(c,true,0,-1)); validate(w,c);
  }
  private void detect(ServerLevel w,BlockPos p) {
    if(!w.hasChunkAt(p))return;
    var state=w.getBlockState(p);
    boolean corner=state.is(Ritual.CORNERSTONE.get());
    if(!corner&&!state.is(Ritual.PLATFORM.get()))return;
    for(var c:inChunk(new ChunkPos(p)))if(within(p,c,4)&&areas.get(c).floor)return;
    // A completed square has a unique corner signature, even beside more masonry.
    for(int x=-4;x<=4;x++)for(int z=-4;z<=4;z++){
      if(corner!=(Math.abs(x)==4&&Math.abs(z)==4))continue;
      var c=p.offset(x,0,z);
      var first=c.offset(CORNERS.get(0));
      if(w.hasChunkAt(first)&&w.getBlockState(first).is(Ritual.CORNERSTONE.get())
          && floor(w,c)&&overlaps(c).isEmpty()){establish(w,c);return;}
    }
  }
  public static void changed(ServerLevel w,BlockPos p) {
    var data=get(w);
    data.dirtyBlocks.add(p.immutable());
    for(var c:data.inChunk(new ChunkPos(p)))if(data.runs.containsKey(c)
        && (within(p,c,4) || Ritual.OFFSETS.contains(p.subtract(c))))data.cancel(w,data.at(c));
  }
  private void cancel(ServerLevel w,State a){update(w,new State(a.center,a.floor,a.installed,-1));}
  @SubscribeEvent public static void logout(net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent e){
    if(!(e.getEntity() instanceof ServerPlayer p))return;
    for(var w:p.server.getAllLevels()){
      var data=get(w);
      for(var c:List.copyOf(data.runs.keySet()))
        if(!data.at(c).paid && data.runs.get(c).owner().equals(p.getUUID()))data.cancel(w,data.at(c));
    }
  }
  @SubscribeEvent public static void chunkLoaded(ChunkEvent.Load e) {
    if (e.getLevel() instanceof ServerLevel w && e.getChunk() instanceof LevelChunk chunk)
      get(w).loadedChunks.add(chunk.getPos());
  }
  @SubscribeEvent public static void unload(ChunkEvent.Unload e) {
    if(!(e.getLevel() instanceof ServerLevel w))return;
    var data=get(w);
    for(var c:data.inChunk(e.getChunk().getPos())){
      var a=data.at(c);
      if(a.start>=0)data.update(w,new State(c,a.floor,a.installed,-1));
    }
  }
  @SubscribeEvent public static void blockPlacement(BlockEvent.EntityPlaceEvent e){
    if(!(e.getLevel() instanceof ServerLevel w))return;
    if(e instanceof BlockEvent.EntityMultiPlaceEvent multi){
      for(var change:multi.getReplacedBlockSnapshots())if(reserved(w,change.getPos())){e.setCanceled(true);return;}
    }else if(reserved(w,e.getPos()))e.setCanceled(true);
  }
  private static boolean reserved(ServerLevel w,BlockPos p){
    for(int dy=1;dy<=2;dy++)
      if(w.getBlockEntity(p.below(dy)) instanceof RitualEntity mount&&mount.pylon()
          && (!mount.stack().isEmpty() || dy==2 && mount.reservoir()))
        return true;
    return false;
  }
  @SubscribeEvent public static void watched(ChunkWatchEvent.Watch e) {
    var data=get(e.getLevel());
    for (var c:data.inChunk(e.getPos())) if (new ChunkPos(c).equals(e.getPos()))
      LuminaNetwork.ritual(e.getPlayer(),data.areas.get(c));
  }
  @SubscribeEvent public static void tick(TickEvent.LevelTickEvent e) {
    if(e.phase!=TickEvent.Phase.END || !(e.level instanceof ServerLevel w))return;
    var data=get(w);
    data.flush(w);
    for(var center:List.copyOf(data.runs.keySet())){
      var run=data.runs.get(center);var a=data.at(center);
      if(run==null)continue;
      long elapsed=w.getGameTime()-run.start();
      if(!a.running(w.getGameTime()) || !loaded(w,center) || !run.clear()
          || !a.paid && w.getPlayerByUUID(run.owner())==null){
        data.cancel(w,a);
      }else if(!a.paid && elapsed>=Ritual.PAYMENT_TICK){
        data.validate(w,center);
        if(data.at(center)!=a)continue;
        if(!run.commit(w,center)){data.cancel(w,a);continue;}
        Knowledge.get(w.getServer()).mark(run.owner(),"imbue");
        data.update(w,new State(center,true,a.installed,a.start,a.lanes,true));
        w.playSound(null,center.above(3),SoundEvents.ENCHANTMENT_TABLE_USE,SoundSource.BLOCKS,1f,.92f);
        w.playSound(null,center.above(3),SoundEvents.LIGHTNING_BOLT_THUNDER,SoundSource.BLOCKS,.38f,1.2f);
      }else if(elapsed==Ritual.DURATION*(Ritual.FRAMES-20)/Ritual.FRAMES){
        w.playSound(null,center.above(),SoundEvents.RESPAWN_ANCHOR_CHARGE,SoundSource.BLOCKS,.85f,.95f);
      }else if(elapsed==Ritual.PAYMENT_TICK-20){
        w.playSound(null,center.above(3),SoundEvents.TRIDENT_RETURN,SoundSource.BLOCKS,.85f,1.2f);
      }
    }
  }
  void flush(ServerLevel w) {
    if (loadedChunks.isEmpty() && dirtyBlocks.isEmpty() && placements.isEmpty()) return;
    placements.forEach((pos,entry)->{
      if(!(entry.block() instanceof StationBlock station)||!w.hasChunkAt(pos))return;
      var state=w.getBlockState(pos);
      if(state.is(station)&&!WorkshopBlock.proxy(state)&&w.getBlockEntity(pos) instanceof Station)
        GuideProgress.station(entry.player(),station.kind);
    });
    Set<BlockPos> check=new LinkedHashSet<>();
    for (var key:loadedChunks) {
      var chunk=w.getChunkSource().getChunkNow(key.x,key.z);
      if (chunk==null) continue;
      check.addAll(inChunk(key));
      // Recover a floor completed against an unloaded chunk. Skip sections without platforms.
      var sections=chunk.getSections();
      for (int s=0;s<sections.length;s++) {
        var section=sections[s];
        if (!section.maybeHas(b->b.is(Ritual.PLATFORM.get())||b.is(Ritual.CORNERSTONE.get()))) continue;
        int y0=chunk.getSectionYFromSectionIndex(s)<<4;
        for (int y=0;y<16;y++) for (int z=0;z<16;z++) for (int x=0;x<16;x++)
          if (section.getBlockState(x,y,z).is(Ritual.PLATFORM.get())||section.getBlockState(x,y,z).is(Ritual.CORNERSTONE.get()))
            dirtyBlocks.add(new BlockPos(key.getMinBlockX()+x,y0+y,key.getMinBlockZ()+z));
      }
    }
    loadedChunks.clear();
    for (var p:dirtyBlocks) for (var c:inChunk(new ChunkPos(p)))
      if (within(p,c,4) || within(p.below(),c,4)) check.add(c);
    check.forEach(c->validate(w,c));
    for (var p:dirtyBlocks) detect(w,p);
    dirtyBlocks.clear();
    placements.clear();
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
      if (areas.containsKey(previous)&&areas.get(previous).installed!=0) return message(p,"locked");
      if (!previous.equals(c)) forget(w,previous);
    }
    if (!areas.containsKey(c)) establish(w,c);
    w.playSound(null,c,SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.BLOCKS,.65f,1.2f);
    return message(p,"center");
  }
  boolean formed(ServerLevel w,BlockPos c){
    flush(w);validate(w,c);
    var area=at(c);
    return area!=null && area.formed() && loaded(w,c);
  }
  static InteractionResult requireRank(ServerPlayer p,Rank rank,String type){
    p.displayClientMessage(net.minecraft.network.chat.Component.translatable("luminancy.rank."+type,rank.label()),true);
    return InteractionResult.CONSUME;
  }
  InteractionResult activate(ServerPlayer p,BlockPos c,RitualEntity altar,net.minecraft.world.InteractionHand hand) {
    var w=p.serverLevel();
    if(!p.isAlive() || !p.getItemInHand(hand).is(Luminancy.LUMINANCE_WAND.get()) || !mayUse(p,c.above())
        || RitualPlan.mount(w,c,0)!=altar || altar.pylon())return InteractionResult.FAIL;
    if(!formed(w,c))return message(p,"incomplete");
    GuideProgress.usedAltar(p,c);
    if(runs.containsKey(c))return message(p,"running");
    if(altar.selected()!=null){
      var needed=Rank.required(altar.selected());
      if(!Rank.altar(altar.getBlockState()).meets(needed))return requireRank(p,needed,"altar");
      if(!Rank.of(p.getItemInHand(hand)).meets(needed))return requireRank(p,needed,"wand");
    }
    var quote=RitualPlan.quote(altar,altar.selected(),true);
    if(!quote.ready())return message(p,quote.failure());
    var payment=RitualPayment.reserve(p,c,quote);
    if(payment==null)return message(p,"denied");
    runs.put(c,payment);
    update(w,new State(c,true,Ritual.COMPLETE,payment.start(),payment.lanes(),false));
    altar.select(quote.choice());
    w.playSound(null,c.above(),SoundEvents.BEACON_ACTIVATE,SoundSource.BLOCKS,1f,.95f);
    w.playSound(null,c.above(),SoundEvents.RESPAWN_ANCHOR_CHARGE,SoundSource.BLOCKS,.85f,1.2f);
    return InteractionResult.CONSUME;
  }
}

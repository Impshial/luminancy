package dev.luminancy;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.*;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

/** Position data is independent of vanilla tile NBT. Only loaded chunks participate in ticking. */
@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID)
public final class PlacedPowers extends SavedData {
  private static final String OWNER="luminancy:placer";
  private final Map<Long,Map<BlockPos,ItemStack>> chunks=new HashMap<>();
  private final Set<Long> active=new LinkedHashSet<>();
  public static PlacedPowers get(ServerLevel level){
    return level.getDataStorage().computeIfAbsent(PlacedPowers::read,PlacedPowers::new,"luminancy_imbued_blocks");
  }
  private static PlacedPowers read(CompoundTag n){
    var data=new PlacedPowers();
    for(var t:n.getList("Blocks",Tag.TAG_COMPOUND)){
      var tag=(CompoundTag)t;
      var pos=BlockPos.of(tag.getLong("Pos"));
      var stack=ItemStack.of(tag);
      if(!stack.isEmpty())data.chunks.computeIfAbsent(ChunkPos.asLong(pos),k->new HashMap<>()).put(pos,stack);
    }
    return data;
  }
  @Override public CompoundTag save(CompoundTag n){
    var list=new ListTag();
    for(var chunk:chunks.values())chunk.forEach((pos,stack)->{
      var tag=stack.save(new CompoundTag());tag.putLong("Pos",pos.asLong());list.add(tag);
    });
    n.put("Blocks",list);return n;
  }
  public static BlockPos base(BlockPos p,BlockState state){
    if(state.getBlock() instanceof DoorBlock && state.getValue(DoorBlock.HALF)==DoubleBlockHalf.UPPER)return p.below();
    if(state.getBlock() instanceof BedBlock && state.getValue(BedBlock.PART)==BedPart.HEAD)
      return p.relative(state.getValue(BedBlock.FACING).getOpposite());
    return p.immutable();
  }
  private static ItemStack blockItem(BlockState state){
    if(state.getBlock() instanceof AbstractCauldronBlock)return new ItemStack(Items.CAULDRON);
    return new ItemStack(state.getBlock().asItem());
  }
  private static boolean same(BlockState state,ItemStack stack){
    return state.getBlock().asItem()==stack.getItem() || state.getBlock() instanceof AbstractCauldronBlock && stack.is(Items.CAULDRON)
        || state.getBlock() instanceof AnvilBlock && Block.byItem(stack.getItem()) instanceof AnvilBlock;
  }
  public static ItemStack at(ServerLevel level,BlockPos pos){
    if(!level.hasChunkAt(pos))return ItemStack.EMPTY;
    var state=level.getBlockState(pos);
    var p=base(pos,state);
    var item=get(level).lookup(p);
    return same(state,item)?item:ItemStack.EMPTY;
  }
  static ItemStack saved(ServerLevel w,BlockPos q){return get(w).lookup(q);}
  private ItemStack lookup(BlockPos p){
    var chunk=chunks.get(ChunkPos.asLong(p));
    return chunk==null?ItemStack.EMPTY:chunk.getOrDefault(p,ItemStack.EMPTY);
  }
  public static boolean allowed(ServerLevel world,BlockPos pos,ItemStack item){
    if(!world.hasChunkAt(pos) || !world.getWorldBorder().isWithinBounds(pos) || RitualAreas.get(world).locked(pos,world.getGameTime()))return false;
    UUID owner=owner(item);
    return owner!=null && LuminaHooks.get().canProcess(world,pos,owner) && LuminaHooks.get().canDraw(world,pos,owner);
  }
  public static UUID owner(ItemStack stack){
    var n=stack.getTag();
    return n!=null && n.hasUUID(OWNER)?n.getUUID(OWNER):null;
  }
  public record Target(BlockPos pos,ItemStack stack){}
  public static Target target(ServerPlayer p){
    var level=p.serverLevel();
    double reach=p.getBlockReach();
    Vec3 from=p.getEyePosition(),to=from.add(p.getLookAngle().scale(reach));
    if(!BlockGetter.traverseBlocks(from,to,level,(w,pos)->w.hasChunkAt(pos)?null:Boolean.FALSE,w->Boolean.TRUE))return null;
    if(!(p.pick(reach,1,false) instanceof BlockHitResult hit) || hit.getType()!=HitResult.Type.BLOCK)return null;
    var at=hit.getBlockPos();var state=level.getBlockState(at);
    var pos=base(at,state);
    for(var check:List.of(at,pos))if(!level.hasChunkAt(check) || !RitualAreas.mayUse(p,check)
        || !level.getWorldBorder().isWithinBounds(check) || !LuminaHooks.get().canDraw(level,check,p.getUUID())
        || RitualAreas.get(level).locked(check,level.getGameTime()))return null;
    if(!level.getBlockState(pos).is(state.getBlock()))return null;
    var stack=at(level,pos);
    return new Target(pos,stack.isEmpty()?blockItem(state):stack);
  }
  private static CompoundTag packet(BlockPos pos,ItemStack s){
    var n=new CompoundTag();n.putLong("Position",pos.asLong());
    n.put("Item",s.save(new CompoundTag()));return n;
  }
  public static void put(ServerLevel level,BlockPos p,ItemStack s,UUID user){
    var data=get(level);long key=ChunkPos.asLong(p);
    CircuitPowers.clear(level,p,data.lookup(p));
    var chunk=data.chunks.computeIfAbsent(key,k->new HashMap<>());
    if(s.isEmpty() || !s.hasTag() || !s.getTag().contains("luminancy:imbuements")){
      chunk.remove(p);s=ItemStack.EMPTY;
      if(chunk.isEmpty()){data.chunks.remove(key);data.active.remove(key);}
    }else{
      if(owner(s)==null && user!=null)s.getOrCreateTag().putUUID(OWNER,user);
      chunk.put(p.immutable(),s);data.active.add(key);
    }
    data.setDirty();
    if(level.hasChunkAt(p)){
      LuminaNetwork.tracking(level,p,"placed",packet(p,s));
      level.updateNeighborsAt(p,level.getBlockState(p).getBlock());
      level.getChunkSource().getLightEngine().checkBlock(p);
    }
  }
  public static void copy(ItemStack source,ItemStack dest){
    if(!source.hasTag())return;
    for(String key:source.getTag().getAllKeys())
      if(key.startsWith("luminancy:") && !key.equals(OWNER))dest.getOrCreateTag().put(key,source.getTag().get(key).copy());
  }
  private record Held(long tick,net.minecraft.world.InteractionHand hand){}
  private static final Map<ServerPlayer,Held> placement=new WeakHashMap<>();
  @SubscribeEvent(priority=EventPriority.LOWEST)
  public static void hand(net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock e){
    if(e.getEntity() instanceof ServerPlayer p)placement.put(p,new Held(p.level().getGameTime(),e.getHand()));
  }
  @SubscribeEvent(priority=EventPriority.LOWEST)
  public static void placed(BlockEvent.EntityPlaceEvent e){
    if(!(e.getEntity() instanceof ServerPlayer p)||!(e.getLevel() instanceof ServerLevel world))return;
    var state=world.getBlockState(e.getPos());
    var pos=base(e.getPos(),state);
    var pick=placement.get(p);
    var held=p.getItemInHand(pick!=null && pick.tick==world.getGameTime()?pick.hand:p.getUsedItemHand());
    if(held.isEmpty() || !same(state,held))held=p.getMainHandItem();
    if(!same(state,held))held=p.getOffhandItem();
    if(!same(state,held) || !Imbuement.valid(held) || Imbuement.count(held)==0)return;
    var stack=blockItem(state);copy(held,stack);
    stack.getOrCreateTag().putInt("luminancy:facing",p.getDirection().get3DDataValue());
    put(world,pos,stack,p.getUUID());
  }
  public static void drops(List<ItemStack> loot,ServerLevel level,BlockPos pos,BlockState state){
    var p=base(pos,state);
    var stack=get(level).lookup(p);
    if(stack.isEmpty() || !same(state,stack))return;
    for(var out:loot)if(out.is(stack.getItem()) || state.getBlock() instanceof AnvilBlock && out.is(state.getBlock().asItem())){
      copy(stack,out);break;
    }
  }
  @SubscribeEvent public static void load(ChunkEvent.Load e){
    if(e.getLevel() instanceof ServerLevel level && level.getServer().isSameThread()){
      long key=e.getChunk().getPos().toLong();
      var data=get(level);if(data.chunks.containsKey(key))data.active.add(key);
    }
  }
  @SubscribeEvent public static void unload(ChunkEvent.Unload e){
    if(e.getLevel() instanceof ServerLevel level && level.getServer().isSameThread())get(level).active.remove(e.getChunk().getPos().toLong());
  }
  @SubscribeEvent public static void watch(ChunkWatchEvent.Watch e){
    var data=get(e.getLevel());long key=e.getPos().toLong();
    var chunk=data.chunks.get(key);
    if(chunk!=null){
      data.active.add(key);
      chunk.forEach((pos,item)->LuminaNetwork.update(e.getPlayer(),"placed",packet(pos,item)));
    }
  }
  private record Shift(BlockPos from,BlockPos to,ItemStack s){}
  private final Map<BlockPos,List<Shift>> moves=new HashMap<>();
  @SubscribeEvent(priority=EventPriority.LOWEST)
  public static void pushing(PistonEvent.Pre e){
    if(!(e.getLevel() instanceof ServerLevel w))return;
    var data=get(w);data.moves.remove(e.getPos());
    var helper=e.getStructureHelper();
    if(helper==null || !helper.resolve())return;
    var changes=new ArrayList<Shift>();
    for(var p:helper.getToPush()){
      var s=data.lookup(p);
      if(!s.isEmpty())changes.add(new Shift(p,p.relative(helper.getPushDirection()),s));
    }
    if(!changes.isEmpty())data.moves.put(e.getPos().immutable(),changes);
  }
  @SubscribeEvent public static void moved(PistonEvent.Post e){
    if(!(e.getLevel() instanceof ServerLevel w))return;
    var moves=get(w).moves.remove(e.getPos());if(moves==null)return;
    for(var move:moves)put(w,move.from,ItemStack.EMPTY,null);
    for(var move:moves)put(w,move.to,move.s,null);
  }
  @SubscribeEvent public static void tick(TickEvent.LevelTickEvent e){
    if(e.phase!=TickEvent.Phase.END || !(e.level instanceof ServerLevel world))return;
    var data=get(world);
    for(long key:List.copyOf(data.active)){
      var chunk=data.chunks.get(key);if(chunk==null)continue;
      for(var p:List.copyOf(chunk.keySet())){
        if(!world.hasChunkAt(p))continue;
        var s=chunk.get(p);if(s==null)continue;
        var state=world.getBlockState(p);
        if(state.is(Blocks.MOVING_PISTON))continue;
        if(!same(state,s)){put(world,p,ItemStack.EMPTY,null);continue;}
        if(state.getBlock() instanceof AnvilBlock && !s.is(state.getBlock().asItem())){
          // A vanilla anvil changes its block ID as it wears in place.
          var worn=blockItem(state);
          worn.setTag(s.getTag().copy());put(world,p,worn,null);s=worn;
        }
        if(!world.shouldTickBlocksAt(p) || !allowed(world,p,s))continue;
        TimedPowers.tick(world,p,state,s);
        StoragePowers.tick(world,p,state,s);
        EnvironmentPowers.tick(world,p,state,s);
        CircuitPowers.tick(world,p,state,s);
      }
    }
  }
}

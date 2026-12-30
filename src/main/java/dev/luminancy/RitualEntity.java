package dev.luminancy;

import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

public final class RitualEntity extends BlockEntity {
  private ItemStack stack = ItemStack.EMPTY;
  public RitualEntity(BlockPos p, BlockState s) { super(Ritual.ENTITY.get(),p,s); }
  public ItemStack stack() { return stack; }
  public boolean pylon(){return getBlockState().is(Ritual.PYLON.get());}
  public SpectraReservoirBlockEntity vessel(){
    return pylon() && level!=null && level.getBlockEntity(worldPosition.above()) instanceof SpectraReservoirBlockEntity store
        && !store.isRemoved()?store:null;
  }
  public boolean reservoir(){return vessel()!=null;}
  @Override public void onLoad(){
    super.onLoad();
    if(level instanceof ServerLevel server && pylon() && !stack.isEmpty())
      server.scheduleTick(worldPosition,getBlockState().getBlock(),1);
  }
  // Older worlds saved a complete reservoir item on the pylon. Convert once on the
  // server thread after the chunk loads. Never overwrite an occupied block.
  void migrateReservoir(){
    if(!stack.is(SpectraEquipment.CONTAINER.get()))return;
    var pos=worldPosition.above();
    if(level.getBlockState(pos).isAir() && level.setBlockAndUpdate(pos,
        SpectraEquipment.RESERVOIR.get().defaultBlockState().setValue(SpectraReservoirBlock.MOUNTED,true))
        && vessel()!=null){
      vessel().remember(stack);
      vessel().set(SpectraContents.of(stack));
      stack=ItemStack.EMPTY;
    }else drop();
    sync(true);
  }
  static boolean mountable(ItemStack s){return Industry.catalyst(s)!=null;}
  private Imbuement selected;
  private long revision;
  public Imbuement selected(){return selected;}
  public long revision(){return revision;}
  void select(Imbuement ability){selected=ability;revision++;sync(false);}
  void settle(ItemStack next){stack=next;}
  boolean clear(){
    var above=level.getBlockState(worldPosition.above());
    return (above.isAir() || reservoir() || above.is(Ritual.MOUNTED_CATALYST.get()) && mountable(stack))
        && level.getBlockState(worldPosition.above(2)).isAir();
  }
  boolean locked(){
    return level instanceof ServerLevel w && RitualAreas.get(w).locked(worldPosition,w.getGameTime());
  }
  void sync(boolean mountChanged){
    setChanged();
    if(mountChanged && pylon() && level instanceof ServerLevel server){
      var pos=worldPosition.above();
      var above=server.getBlockState(pos);
      if(mountable(stack) && above.isAir())server.setBlockAndUpdate(pos,Ritual.MOUNTED_CATALYST.get().defaultBlockState());
      else if(stack.isEmpty() && above.is(Ritual.MOUNTED_CATALYST.get()))server.removeBlock(pos,false);
    }
    level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),2);
    if(mountChanged)for(Direction d:Direction.values()){
      var p=worldPosition.relative(d);
      if(level.hasChunkAt(p)&&level.getBlockEntity(p) instanceof Line line)line.invalidate();
    }
  }
  InteractionResult interact(ServerPlayer p, InteractionHand hand) {
    var areas = RitualAreas.get(p.serverLevel());
    var floor = worldPosition.below();
    var held = p.getItemInHand(hand);
    if (!pylon() && held.is(Luminancy.LUMINANCE_WAND.get())) return areas.activate(p,floor,this,hand);
    if (locked()) return RitualAreas.message(p,"running");
    if(!pylon()){
      if(!held.isEmpty() && !Imbuement.eligible(held))return RitualAreas.message(p,"target");
      if(held.isEmpty() && !p.isShiftKeyDown()){
        if(stack.isEmpty())return RitualAreas.message(p,"empty");
        if(!Imbuement.valid(stack))return RitualAreas.message(p,"target");
        GuideProgress.usedAltar(p,floor);
        long ticket=java.util.concurrent.ThreadLocalRandom.current().nextLong();
        net.minecraftforge.network.NetworkHooks.openScreen(p,new SimpleMenuProvider(
            (id,inv,viewer)->new AltarMenu(id,inv,worldPosition,ticket),getBlockState().getBlock().getName()),
            buf->buf.writeBlockPos(worldPosition).writeLong(ticket));
        return InteractionResult.CONSUME;
      }
    }
    if(pylon()){
      if(held.isEmpty()){
        if(!p.isShiftKeyDown())return InteractionResult.PASS;
        if(reservoir())return retrieve(p,hand);
        if(stack.isEmpty())return InteractionResult.PASS;
      }else{
        if(!mountable(held)||!stack.isEmpty()||reservoir())return InteractionResult.FAIL;
        if(!clear() || !RitualAreas.mayUse(p,worldPosition.above()))return RitualAreas.message(p,"clearance");
      }
    }
    if (stack.isEmpty() && !held.isEmpty()) {
      if(!pylon())GuideProgress.usedAltar(p,floor);
      // Keep one authoritative copy of a previously imbued tool, even in Creative.
      if(!pylon() && !Imbuement.valid(held))return RitualAreas.message(p,"target");
      int amount=!pylon() && Imbuement.family(held).batch()?Math.min(64,held.getCount()):1;
      if (!pylon() && Imbuement.installedMask(held)!=0) {
        stack=held.split(amount);
        p.getInventory().setChanged();
        p.containerMenu.broadcastChanges();
      } else {
        stack = held.copyWithCount(amount);
        if(pylon())mountSound(level,worldPosition);
        if (!p.getAbilities().instabuild) held.shrink(amount);
      }
    } else if (!stack.isEmpty() && held.isEmpty()) {
      return retrieve(p,hand);
    } else return InteractionResult.CONSUME;
    return depositChanged();
  }
  static void mountSound(net.minecraft.world.level.Level level,BlockPos pos){
    level.playSound(null,pos,net.minecraft.sounds.SoundEvents.ITEM_FRAME_ADD_ITEM,
        net.minecraft.sounds.SoundSource.BLOCKS,1f,.9f);
  }
  InteractionResult retrieve(ServerPlayer p,InteractionHand hand){
    if(locked() || !p.getItemInHand(hand).isEmpty())return InteractionResult.FAIL;
    var store=vessel();
    if(store!=null){
      var pos=store.getBlockPos();
      if(!RitualAreas.mayUse(p,pos) || !LuminaHooks.get().canPack(p.serverLevel(),pos,p.getUUID())
          || net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(new net.minecraftforge.event.level.BlockEvent.BreakEvent(
              level,pos,store.getBlockState(),p)) || vessel()!=store || locked())return InteractionResult.FAIL;
      var item=store.packed();
      if(!level.removeBlock(pos,false))return InteractionResult.FAIL;
      p.setItemInHand(hand,item);
      return depositChanged();
    }
    if(stack.isEmpty())return InteractionResult.FAIL;
    p.setItemInHand(hand,stack);
    stack=ItemStack.EMPTY;
    return depositChanged();
  }
  private InteractionResult depositChanged(){
    selected=null;revision++;
    sync(pylon());
    return InteractionResult.CONSUME;
  }
  void eject(){if(!locked()){drop();sync(true);}}
  void drop() {
    var previous = stack;
    stack = ItemStack.EMPTY;
    if (!previous.isEmpty()) Containers.dropItemStack(level,worldPosition.getX()+.5,worldPosition.getY()+1,worldPosition.getZ()+.5,previous);
  }
  @Override protected void saveAdditional(CompoundTag n) {
    super.saveAdditional(n);
    if(selected!=null)n.putString("Selected",selected.id);
    if(revision!=0)n.putLong("Revision",revision);
    if (!stack.isEmpty()) n.put("Deposit",stack.save(new CompoundTag()));
  }
  @Override public void load(CompoundTag n) { super.load(n);
    stack=ItemStack.of(n.getCompound("Deposit"));revision=n.getLong("Revision");
    selected=Imbuement.find(n.getString("Selected"));
    if(selected!=null && (!Imbuement.valid(stack) || !selected.applies(stack) || selected.installed(stack)))selected=null;
  }
  @Override public CompoundTag getUpdateTag() {
    // An entirely empty update is dropped by the block entity packet. Send an explicit
    // empty stack so clients clear the previous target, vessel or crystal on retrieval.
    var tag=saveWithoutMetadata();
    if(stack.isEmpty())tag.put("Deposit",ItemStack.EMPTY.save(new CompoundTag()));
    return tag;
  }
  @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
  @Override public AABB getRenderBoundingBox() { return pylon()?new AABB(worldPosition).inflate(.2,0,.2).expandTowards(0,1.7,0)
        :new AABB(worldPosition).inflate(4.5,.25,4.5).expandTowards(0,4.4,0); }
}

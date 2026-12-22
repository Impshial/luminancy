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
  public boolean reservoir(){return pylon() && stack.is(SpectraEquipment.CONTAINER.get());}
  static boolean mountable(ItemStack s){return s.is(SpectraEquipment.CONTAINER.get()) || Industry.catalyst(s)!=null;}
  private Imbuement selected;
  private long revision;
  public Imbuement selected(){return selected;}
  public long revision(){return revision;}
  void select(Imbuement ability){selected=ability;revision++;sync(false);}
  void settle(ItemStack next){stack=next;}
  boolean clear(){
    return level.getBlockState(worldPosition.above()).isAir() && level.getBlockState(worldPosition.above(2)).isAir();
  }
  boolean locked(){
    return level instanceof ServerLevel w && RitualAreas.get(w).locked(worldPosition,w.getGameTime());
  }
  void setContents(SpectraContents contents){
    if(!reservoir()||locked())return;
    contents.set(stack);
    sync(false);
  }
  void sync(boolean mountChanged){
    setChanged();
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
    if (!pylon() && held.is(Luminancy.LUMINANCE_WAND.get())) return areas.activate(p,floor,this);
    if (locked()) return RitualAreas.message(p,"running");
    if(!pylon()){
      if(!held.isEmpty() && !Imbuement.eligible(held))return RitualAreas.message(p,"target");
      if(held.isEmpty() && !p.isShiftKeyDown()){
        if(stack.isEmpty())return RitualAreas.message(p,"empty");
        if(!Imbuement.valid(stack))return RitualAreas.message(p,"target");
        long ticket=java.util.concurrent.ThreadLocalRandom.current().nextLong();
        net.minecraftforge.network.NetworkHooks.openScreen(p,new SimpleMenuProvider(
            (id,inv,viewer)->new AltarMenu(id,inv,worldPosition,ticket),Ritual.ALTAR.get().getName()),
            buf->buf.writeBlockPos(worldPosition).writeLong(ticket));
        return InteractionResult.CONSUME;
      }
    }
    if(pylon()){
      if(held.isEmpty()){
        if(!p.isShiftKeyDown()||stack.isEmpty())return InteractionResult.PASS;
      }else{
        if(!mountable(held)||!stack.isEmpty())return InteractionResult.FAIL;
        if(!clear())return RitualAreas.message(p,"clearance");
      }
    }
    if (stack.isEmpty() && !held.isEmpty()) {
      stack = held.copyWithCount(1);
      if (!p.getAbilities().instabuild) held.shrink(1);
    } else if (!stack.isEmpty() && held.isEmpty()) {
      p.setItemInHand(hand,stack);
      stack = ItemStack.EMPTY;
    } else return InteractionResult.CONSUME;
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
    if(selected!=null && (!Imbuement.valid(stack) || selected.installed(stack)))selected=null;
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

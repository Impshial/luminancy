package dev.luminancy;

import net.minecraft.core.BlockPos;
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
  InteractionResult interact(ServerPlayer p, InteractionHand hand) {
    var areas = RitualAreas.get(p.serverLevel());
    var floor = worldPosition.below();
    var held = p.getItemInHand(hand);
    if (held.is(Luminancy.LUMINANCE_WAND.get())) return areas.activate(p,floor,this);
    if (areas.active(floor,level.getGameTime())) return InteractionResult.FAIL;
    if (stack.isEmpty() && !held.isEmpty()) {
      stack = held.copyWithCount(1);
      if (!p.getAbilities().instabuild) held.shrink(1);
    } else if (!stack.isEmpty() && held.isEmpty()) {
      p.setItemInHand(hand,stack);
      stack = ItemStack.EMPTY;
    } else return InteractionResult.CONSUME;
    setChanged();
    level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),2);
    return InteractionResult.CONSUME;
  }
  void drop() {
    var previous = stack;
    stack = ItemStack.EMPTY;
    if (!previous.isEmpty()) Containers.dropItemStack(level,worldPosition.getX()+.5,worldPosition.getY()+1,worldPosition.getZ()+.5,previous);
  }
  @Override protected void saveAdditional(CompoundTag n) {
    super.saveAdditional(n);
    if (!stack.isEmpty()) n.put("Deposit",stack.save(new CompoundTag()));
  }
  @Override public void load(CompoundTag n) { super.load(n); stack = ItemStack.of(n.getCompound("Deposit")); }
  @Override public CompoundTag getUpdateTag() { return saveWithoutMetadata(); }
  @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
  @Override public AABB getRenderBoundingBox() { return new AABB(worldPosition).inflate(1,0,1).expandTowards(0,3.4,0); }
}

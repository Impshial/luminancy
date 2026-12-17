package dev.luminancy.client.light;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;

/** Evaluate Forge's contextual emission against the carried block and its saved contents. */
final class CarriedBlockView implements BlockGetter {
  private final Level level;
  private final BlockPos pos;
  private final BlockState state;
  private final ItemStack stack;
  private BlockEntity contents;

  CarriedBlockView(Level level, BlockPos pos, BlockState state, ItemStack stack) {
    this.level = level;
    this.pos = pos;
    this.state = state;
    this.stack = stack;
  }

  @Override public BlockState getBlockState(BlockPos at) { return pos.equals(at) ? state : level.getBlockState(at); }
  @Override public FluidState getFluidState(BlockPos at) { return getBlockState(at).getFluidState(); }
  @Override public int getHeight() { return level.getHeight(); }
  @Override public int getMinBuildHeight() { return level.getMinBuildHeight(); }

  @Override public BlockEntity getBlockEntity(BlockPos at) {
    if (!pos.equals(at)) return level.getBlockEntity(at);
    if (contents == null && state.getBlock() instanceof EntityBlock block) {
      contents = block.newBlockEntity(pos, state);
      if (contents != null) {
        var saved = BlockItem.getBlockEntityData(stack);
        if (saved != null) contents.load(saved.copy());
        contents.setLevel(level);
      }
    }
    return contents;
  }
}

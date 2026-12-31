package dev.luminancy;

import java.util.List;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.shapes.*;

public final class MortarBlock extends BaseEntityBlock {
  private static final VoxelShape SHAPE = Shapes.or(
      box(4,0,4,12,1,12), box(3,1,3,13,4,13),
      box(2,4,3,14,6,13), box(3,4,2,13,6,14),
      box(7,6,6.5,11,10,9.5), box(9,10,6.5,13,14,9.5));

  MortarBlock() {
    super(Properties.of().strength(0.7f).sound(SoundType.STONE).noOcclusion());
  }
  @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
  @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
    return SHAPE;
  }
  @Override public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
    return canSupportCenter(level, pos.below(), Direction.UP);
  }
  @Override public BlockState updateShape(BlockState state, Direction side, BlockState neighbor, LevelAccessor level,
                                          BlockPos pos, BlockPos other) {
    return side == Direction.DOWN && !state.canSurvive(level,pos) ? Blocks.AIR.defaultBlockState()
        : super.updateShape(state,side,neighbor,level,pos,other);
  }
  @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Placed(pos,state); }
  @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity owner, ItemStack stack) {
    if (!level.isClientSide && level.getBlockEntity(pos) instanceof Placed placed) {
      placed.tool = Placed.single(stack);
      placed.setChanged();
    }
  }
  @Override public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
    if (params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof Placed placed) {
      params.withDynamicDrop(Luminancy.id("mortar_tool"), out -> {
        if (!placed.tool.isEmpty()) out.accept(placed.tool.copy());
      });
    }
    return super.getDrops(state,params);
  }

  /** Non-ticking storage for the original tool, including its name and wear. */
  public static final class Placed extends BlockEntity {
    private ItemStack tool = ItemStack.EMPTY;
    Placed(BlockPos pos, BlockState state) { super(Luminancy.MORTAR_BE.get(),pos,state); }
    private static ItemStack single(ItemStack source) {
      if (!(source.getItem() instanceof MortarItem)) return ItemStack.EMPTY;
      var copy = source.copyWithCount(1);
      copy.removeTagKey(BlockItem.BLOCK_ENTITY_TAG);
      return copy;
    }
    @Override protected void saveAdditional(CompoundTag tag) {
      super.saveAdditional(tag);
      if (!tool.isEmpty()) tag.put("Tool",tool.save(new CompoundTag()));
    }
    @Override public void load(CompoundTag tag) {
      super.load(tag);
      tool = single(ItemStack.of(tag.getCompound("Tool")));
    }
  }
}

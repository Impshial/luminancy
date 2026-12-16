package dev.luminancy;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class PedestalBlock extends net.minecraft.world.level.block.BaseEntityBlock {
  // Solid rows of the foot, lower step, shaft, upper step and tabletop in model pixels.
  private static final VoxelShape PEDESTAL_SHAPE =
      Shapes.or(
          Block.box(5, 0, 0, 11, 2, 1),
          Block.box(3, 0, 1, 13, 2, 2),
          Block.box(2, 0, 2, 14, 2, 3),
          Block.box(1, 0, 3, 15, 2, 5),
          Block.box(0, 0, 5, 16, 2, 11),
          Block.box(1, 0, 11, 15, 2, 13),
          Block.box(2, 0, 13, 14, 2, 14),
          Block.box(3, 0, 14, 13, 2, 15),
          Block.box(5, 0, 15, 11, 2, 16),
          Block.box(5, 2, 1, 11, 4, 2),
          Block.box(4, 2, 2, 12, 4, 3),
          Block.box(3, 2, 3, 13, 4, 4),
          Block.box(2, 2, 4, 14, 4, 5),
          Block.box(1, 2, 5, 15, 4, 11),
          Block.box(2, 2, 11, 14, 4, 12),
          Block.box(3, 2, 12, 13, 4, 13),
          Block.box(4, 2, 13, 12, 4, 14),
          Block.box(5, 2, 14, 11, 4, 15),
          Block.box(6, 4, 3, 10, 12, 4),
          Block.box(5, 4, 4, 11, 12, 5),
          Block.box(4, 4, 5, 12, 12, 6),
          Block.box(3, 4, 6, 13, 12, 10),
          Block.box(4, 4, 10, 12, 12, 11),
          Block.box(5, 4, 11, 11, 12, 12),
          Block.box(6, 4, 12, 10, 12, 13),
          Block.box(5, 12, 1, 11, 14, 2),
          Block.box(4, 12, 2, 12, 14, 3),
          Block.box(3, 12, 3, 13, 14, 4),
          Block.box(2, 12, 4, 14, 14, 5),
          // The 2 x 2 socket passes through both upper layers to the shaft at Y = 12.
          Block.box(1, 12, 5, 7, 14, 11),
          Block.box(9, 12, 5, 15, 14, 11),
          Block.box(7, 12, 5, 9, 14, 7),
          Block.box(7, 12, 9, 9, 14, 11),
          Block.box(2, 12, 11, 14, 14, 12),
          Block.box(3, 12, 12, 13, 14, 13),
          Block.box(4, 12, 13, 12, 14, 14),
          Block.box(5, 12, 14, 11, 14, 15),
          Block.box(5, 14, 0, 11, 16, 1),
          Block.box(3, 14, 1, 13, 16, 2),
          Block.box(2, 14, 2, 14, 16, 3),
          Block.box(1, 14, 3, 15, 16, 5),
          Block.box(0, 14, 5, 7, 16, 11),
          Block.box(9, 14, 5, 16, 16, 11),
          Block.box(7, 14, 5, 9, 16, 7),
          Block.box(7, 14, 9, 9, 16, 11),
          Block.box(1, 14, 11, 15, 16, 13),
          Block.box(2, 14, 13, 14, 16, 14),
          Block.box(3, 14, 14, 13, 16, 15),
          Block.box(5, 14, 15, 11, 16, 16));

  @Override public net.minecraft.world.level.block.RenderShape getRenderShape(BlockState state){
    return net.minecraft.world.level.block.RenderShape.MODEL;
  }
  @Override public PlatformSample newBlockEntity(BlockPos pos,BlockState state){return new PlatformSample(pos,state);}
  @Override public net.minecraft.world.InteractionResult use(BlockState state,net.minecraft.world.level.Level level,BlockPos pos,
      net.minecraft.world.entity.player.Player player,net.minecraft.world.InteractionHand hand,net.minecraft.world.phys.BlockHitResult hit){
    return PlatformSample.use(level,pos,player,hand,hit);
  }
  @Override public void onRemove(BlockState state,net.minecraft.world.level.Level w,BlockPos p,BlockState next,boolean moving){
    if(!state.is(next.getBlock())&&!w.isClientSide&&w.getBlockEntity(p) instanceof PlatformSample sample)
      net.minecraft.world.Containers.dropItemStack(w,p.getX()+.5,p.getY()+1,p.getZ()+.5,sample.take());
    super.onRemove(state,w,p,next,moving);
  }
  @Override public void neighborChanged(BlockState state, net.minecraft.world.level.Level level, BlockPos pos, Block neighbor, BlockPos from, boolean moving) {
    if (!level.isClientSide && level.getBlockEntity(pos.above()) instanceof OpticDevice device) device.checkPower();
  }
  public PedestalBlock() {
    super(Properties.copy(Blocks.POLISHED_DEEPSLATE).noOcclusion());
  }

  @Override
  public VoxelShape getShape(
      BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
    return PEDESTAL_SHAPE;
  }

  @Override
  public VoxelShape getCollisionShape(
      BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
    return PEDESTAL_SHAPE;
  }
}

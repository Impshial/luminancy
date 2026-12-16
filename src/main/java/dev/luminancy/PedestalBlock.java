package dev.luminancy;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class PedestalBlock extends net.minecraft.world.level.block.BaseEntityBlock {
  private static final VoxelShape PEDESTAL_SHAPE = PlatformProfile.collision();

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

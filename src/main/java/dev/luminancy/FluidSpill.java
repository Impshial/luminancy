package dev.luminancy;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.*;

/** Legacy cosmetic puddles can still expire in upgraded saves. */
public final class FluidSpill extends Block {
  public static final IntegerProperty KIND = IntegerProperty.create("kind", 0, 2);

  public FluidSpill() {
    super(Properties.of().noCollission().noOcclusion().replaceable().instabreak().noLootTable());
    registerDefaultState(stateDefinition.any().setValue(KIND, 0));
  }

  @Override
  protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
    b.add(KIND);
  }

  @Override
  public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
    return Shapes.empty();
  }

  @Override
  public void onPlace(BlockState s, Level l, BlockPos p, BlockState old, boolean moving) {
    if (!l.isClientSide) l.scheduleTick(p, this, 60);
  }

  @Override
  public void tick(BlockState s, ServerLevel l, BlockPos p, RandomSource random) {
    l.removeBlock(p, false);
  }
}

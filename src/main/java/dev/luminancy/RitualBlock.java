package dev.luminancy;

import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

public class RitualBlock extends Block {
  private static final VoxelShape HALF = box(0,0,0,16,8,16);
  final Ritual.Part part;
  RitualBlock(Ritual.Part part) {
    super(BlockBehaviour.Properties.copy(Blocks.STONE_BRICKS).requiresCorrectToolForDrops()
        .isViewBlocking((s,w,p) -> part != Ritual.Part.PYLON && part != Ritual.Part.FOUNDATION)
        .isSuffocating((s,w,p) -> part != Ritual.Part.PYLON && part != Ritual.Part.FOUNDATION)
        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK));
    this.part = part;
  }
  @Override public VoxelShape getShape(BlockState s, BlockGetter w, BlockPos p, CollisionContext ctx) {
    return part == Ritual.Part.FOUNDATION ? HALF : Shapes.block();
  }
  @Override public RenderShape getRenderShape(BlockState s) {
    return part == Ritual.Part.PYLON ? RenderShape.ENTITYBLOCK_ANIMATED : RenderShape.MODEL;
  }
  @Override public void onPlace(BlockState s, Level w, BlockPos p, BlockState old, boolean moving) {
    super.onPlace(s,w,p,old,moving);
    if (!s.is(old.getBlock()) && w instanceof ServerLevel level) RitualAreas.changed(level,p);
  }
  @Override public void onRemove(BlockState s, Level w, BlockPos p, BlockState next, boolean moving) {
    if (!s.is(next.getBlock()) && w instanceof ServerLevel level) {
      if (part == Ritual.Part.ALTAR && level.getBlockEntity(p) instanceof RitualEntity altar) altar.drop();
      RitualAreas.changed(level,p);
    }
    super.onRemove(s,w,p,next,moving);
  }
  @Override public InteractionResult use(BlockState s, Level w, BlockPos pos, Player p, InteractionHand hand, BlockHitResult hit) {
    if (part != Ritual.Part.ALTAR || p.isShiftKeyDown()) return InteractionResult.PASS;
    if (w.isClientSide) return InteractionResult.SUCCESS;
    if (!(p instanceof ServerPlayer player) || !(w.getBlockEntity(pos) instanceof RitualEntity altar)) return InteractionResult.FAIL;
    if (!RitualAreas.mayUse(player,pos)) return InteractionResult.FAIL;
    return altar.interact(player,hand);
  }
  static final class WithEntity extends RitualBlock implements EntityBlock {
    WithEntity(Ritual.Part part) { super(part); }
    @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return new RitualEntity(p,s); }
  }
}

package dev.luminancy;

import net.minecraft.core.BlockPos;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;

public final class SpectraTankBlock extends BaseEntityBlock {
  SpectraTankBlock(){super(Properties.copy(Blocks.GLASS).strength(2).noOcclusion().requiresCorrectToolForDrops().pushReaction(PushReaction.BLOCK));}
  @Override public SpectraTank newBlockEntity(BlockPos p,BlockState state){return new SpectraTank(p,state);}
  @Override public RenderShape getRenderShape(BlockState s){return RenderShape.ENTITYBLOCK_ANIMATED;}
  @Override public InteractionResult use(BlockState s,Level level,BlockPos pos,Player player,InteractionHand hand,BlockHitResult hit){
    if(!player.getItemInHand(hand).isEmpty())return InteractionResult.PASS;
    if(!level.isClientSide && level.getBlockEntity(pos) instanceof SpectraTank t)player.displayClientMessage(t.inspection(),true);
    return InteractionResult.sidedSuccess(level.isClientSide);
  }
}

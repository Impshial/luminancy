package dev.luminancy;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.fluids.FluidUtil;
import net.minecraftforge.network.NetworkHooks;

public final class ArtisanBlock extends BaseEntityBlock {
  ArtisanBlock(){super(Properties.copy(Blocks.CRAFTING_TABLE).noOcclusion().pushReaction(PushReaction.BLOCK));}
  @Override public RenderShape getRenderShape(BlockState s){return RenderShape.MODEL;}
  @Override public ArtisanBench newBlockEntity(BlockPos p,BlockState s){return new ArtisanBench(p,s);}
  @Override public InteractionResult use(BlockState s,Level w,BlockPos pos,Player p,InteractionHand hand,BlockHitResult hit){
    var held=p.getItemInHand(hand);
    if(LuminaHooks.get().packingTool(held))return InteractionResult.PASS;
    if(w.isClientSide)return InteractionResult.SUCCESS;
    if(!(p instanceof ServerPlayer player)||!RitualAreas.mayUse(player,pos)
        ||!(w.getBlockEntity(pos) instanceof ArtisanBench bench))return InteractionResult.FAIL;
    if(FluidUtil.getFluidContained(held).isPresent()){
      FluidUtil.interactWithFluidHandler(player,hand,w,pos,hit.getDirection());
    }else NetworkHooks.openScreen(player,bench,pos);
    return InteractionResult.CONSUME;
  }
}

package dev.luminancy;

import net.minecraft.core.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.fluids.FluidUtil;
import net.minecraftforge.network.NetworkHooks;

public final class AthanorBlock extends BaseEntityBlock {
  AthanorBlock(){
    super(Properties.copy(Blocks.DEEPSLATE).noOcclusion().pushReaction(PushReaction.BLOCK));
    registerDefaultState(defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,Direction.NORTH));
  }
  @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(BlockStateProperties.HORIZONTAL_FACING);}
  @Override public BlockState getStateForPlacement(BlockPlaceContext c){
    return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,c.getHorizontalDirection().getOpposite());
  }
  @Override public RenderShape getRenderShape(BlockState s){return RenderShape.MODEL;}
  @Override public Athanor newBlockEntity(BlockPos p,BlockState state){return new Athanor(p,state);}
  @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level w,BlockState s,BlockEntityType<T> t){
    return w.isClientSide?null:createTickerHelper(t,Industry.FURNACE.get(),Athanor::tick);
  }
  @Override public InteractionResult use(BlockState state,Level w,BlockPos pos,Player p,InteractionHand hand,BlockHitResult hit){
    var held=p.getItemInHand(hand);
    if(p.isShiftKeyDown() && (held.is(SpectraEquipment.VIAL.get()) || LuminaHooks.get().packingTool(held)))return InteractionResult.PASS;
    if(w.isClientSide)return InteractionResult.SUCCESS;
    if(!(p instanceof ServerPlayer player)||!p.mayBuild()||p.isSpectator()||!player.canReach(pos,0)||!w.mayInteract(p,pos)
        ||!LuminaHooks.get().canProcess(player.serverLevel(),pos,p.getUUID())||!(w.getBlockEntity(pos) instanceof Athanor a))return InteractionResult.FAIL;
    if(held.is(SpectraEquipment.VIAL.get()))
      return SpectraReservoirBlock.exchange(w,pos,p,hand,a.contents(),Athanor.SU,true,a::setContents);
    if(FluidUtil.getFluidContained(held).isPresent()){
      FluidUtil.interactWithFluidHandler(player,hand,w,pos,hit.getDirection());
      return InteractionResult.CONSUME;
    }
    NetworkHooks.openScreen(player,a,pos);
    return InteractionResult.CONSUME;
  }
}

package dev.luminancy;

import net.minecraft.core.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import net.minecraftforge.network.NetworkHooks;

public final class StationBlock extends WorkshopBlock {
  final Magic.Kind kind;
  StationBlock(Magic.Kind kind){
    super(Properties.copy(Blocks.DARK_OAK_PLANKS).noOcclusion().pushReaction(PushReaction.BLOCK),switch(kind){
      case ORRERY -> box(0,0,0,16,16,16);
      case ALCHEMY_TABLE -> Shapes.or(box(.5,0,1,7.8,9,10),box(7.8,0,4,14.5,6,11),box(11,0,11,16,4,15.9));
      case WANDCRAFTING_CRADLE -> Shapes.or(box(.6,0,1,15.4,1,15),box(.5,1,5.7,15.5,8,9.3));
    });
    this.kind=kind;
  }
  @Override public BlockEntity newBlockEntity(BlockPos p,BlockState s){return new Station(p,s);}
  @Override public InteractionResult use(BlockState s,Level l,BlockPos p,Player player,InteractionHand h,BlockHitResult hit){
    var base=s.getValue(TOP)?p.below():p;
    if(player.getItemInHand(h).getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.FLUID_HANDLER_ITEM).isPresent()
        &&net.minecraftforge.fluids.FluidUtil.interactWithFluidHandler(player,h,l,base,hit.getDirection()))
      return InteractionResult.sidedSuccess(l.isClientSide);
    if(player instanceof ServerPlayer sp && l.getBlockEntity(base) instanceof Station station)
      NetworkHooks.openScreen(sp,station,base);
    return InteractionResult.sidedSuccess(l.isClientSide);
  }
  @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l,BlockState s,BlockEntityType<T> t){
    return l.isClientSide||s.getValue(TOP)?null:createTickerHelper(t,Magic.ENTITY.get(),(level,pos,state,station)->station.tick());
  }
}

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
  public static final net.minecraft.world.level.block.state.properties.BooleanProperty RIGHT=
      net.minecraft.world.level.block.state.properties.BooleanProperty.create("right");
  @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){
    super.createBlockStateDefinition(b);b.add(RIGHT);
  }
  @Override public VoxelShape getShape(BlockState s,BlockGetter l,BlockPos p,CollisionContext ctx){
    if(s.getValue(TOP)&&s.getValue(RIGHT))return box(0,0,0,16,kind==Magic.Kind.WAND_CRAFTER?4:8,16);
    return super.getShape(s,l,p,ctx);
  }
  final Magic.Kind kind;
  StationBlock(Magic.Kind kind){
    super(Properties.copy(Blocks.DARK_OAK_PLANKS).noOcclusion().pushReaction(PushReaction.BLOCK),switch(kind){
      case ORRERY -> box(0,0,0,16,16,16);
      case ALCHEMY_TABLE -> box(4,0,4,12,7,12);
      case WAND_CRAFTER -> Shapes.or(box(.6,0,1,15.4,1,15),box(.5,1,5.7,15.5,8,9.3));
    });
    this.kind=kind;registerDefaultState(defaultBlockState().setValue(RIGHT,false));
  }
  @Override public BlockEntity newBlockEntity(BlockPos p,BlockState s){return new Station(p,s);}
  @Override public InteractionResult use(BlockState s,Level l,BlockPos p,Player player,InteractionHand h,BlockHitResult hit){
    var base=owner(p,s);
    if(player.getItemInHand(h).getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.FLUID_HANDLER_ITEM).isPresent()
        &&net.minecraftforge.fluids.FluidUtil.interactWithFluidHandler(player,h,l,base,hit.getDirection()))
      return InteractionResult.sidedSuccess(l.isClientSide);
    if(player instanceof ServerPlayer sp && l.getBlockEntity(base) instanceof Station station
        && l.getBlockState(base).is(this) && !proxy(l.getBlockState(base))){
      NetworkHooks.openScreen(sp,station,buf->{buf.writeBlockPos(base);buf.writeEnum(station.kind);});
      if(sp.containerMenu instanceof StationMenu)GuideProgress.usedStation(sp,kind);
    }
    return InteractionResult.sidedSuccess(l.isClientSide);
  }
  @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l,BlockState s,BlockEntityType<T> t){
    return l.isClientSide||proxy(s)?null:createTickerHelper(t,Magic.ENTITY.get(),(level,pos,state,station)->station.tick());
  }
}

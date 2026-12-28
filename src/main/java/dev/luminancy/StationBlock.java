package dev.luminancy;

import net.minecraft.core.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import net.minecraftforge.network.NetworkHooks;

public final class StationBlock extends BaseEntityBlock {
  public static final BooleanProperty TOP=BooleanProperty.create("upper");
  public static final DirectionProperty FACING=BlockStateProperties.HORIZONTAL_FACING;
  final Magic.Kind kind;
  StationBlock(Magic.Kind kind){
    super(Properties.copy(Blocks.DARK_OAK_PLANKS).noOcclusion().pushReaction(PushReaction.BLOCK));
    this.kind=kind;
    registerDefaultState(defaultBlockState().setValue(TOP,false).setValue(FACING,Direction.SOUTH));
  }
  @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(TOP,FACING);}
  @Override public RenderShape getRenderShape(BlockState s){return s.getValue(TOP)?RenderShape.INVISIBLE:RenderShape.MODEL;}
  @Override public VoxelShape getShape(BlockState s,BlockGetter l,BlockPos p,CollisionContext ctx){
    return s.getValue(TOP)?box(0,0,0,16,8,16):box(0,0,0,16,16,16);
  }
  @Override public BlockState getStateForPlacement(BlockPlaceContext ctx){
    var l=ctx.getLevel();var above=ctx.getClickedPos().above();
    var upper=defaultBlockState().setValue(TOP,true);
    if(kind==Magic.Kind.ORRERY && (l.isOutsideBuildHeight(above)||!l.getBlockState(above).canBeReplaced(ctx)
        ||!l.isUnobstructed(upper,above,CollisionContext.empty())))return null;
    return defaultBlockState().setValue(FACING,ctx.getHorizontalDirection().getOpposite());
  }
  @Override public void setPlacedBy(Level l,BlockPos p,BlockState s,LivingEntity placer,ItemStack stack){
    if(kind==Magic.Kind.ORRERY)l.setBlock(p.above(),s.setValue(TOP,true),3);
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
  @Override public void playerWillDestroy(Level l,BlockPos p,BlockState s,Player player){
    if(!l.isClientSide && s.getValue(TOP) && player.isCreative() && l.getBlockState(p.below()).is(this))
      l.destroyBlock(p.below(),false);
    super.playerWillDestroy(l,p,s,player);
  }
  @Override public void onRemove(BlockState s,Level l,BlockPos p,BlockState next,boolean moving){
    if(!next.is(this)&&!l.isClientSide){
      boolean upper=s.getValue(TOP);
      if(!upper && l.getBlockEntity(p) instanceof Station station)Containers.dropContents(l,p,station.inventory);
      if(kind==Magic.Kind.ORRERY){
        var other=upper?p.below():p.above();var peer=l.getBlockState(other);
        if(peer.is(this)&&peer.getValue(TOP)!=upper)l.destroyBlock(other,upper);
      }
    }
    super.onRemove(s,l,p,next,moving);
  }
  @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l,BlockState s,BlockEntityType<T> t){
    return l.isClientSide||s.getValue(TOP)?null:createTickerHelper(t,Magic.ENTITY.get(),(level,pos,state,station)->station.tick());
  }
}

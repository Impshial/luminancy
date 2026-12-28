package dev.luminancy;

import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.shapes.*;

/** The upper block reserves space for the fittings. Only the cabinet owns the contents and drops. */
public abstract class WorkshopBlock extends BaseEntityBlock {
  public static final BooleanProperty TOP=BooleanProperty.create("upper");
  public static final DirectionProperty FACING=BlockStateProperties.HORIZONTAL_FACING;
  private final VoxelShape[] fittings=new VoxelShape[4];

  protected WorkshopBlock(Properties properties,VoxelShape shape){
    super(properties);
    registerDefaultState(defaultBlockState().setValue(TOP,false).setValue(FACING,Direction.SOUTH));
    for(int i=0;i<4;i++){
      fittings[i]=shape;
      VoxelShape rotated=Shapes.empty();
      for(var b:shape.toAabbs())
        rotated=Shapes.or(rotated,Shapes.box(1-b.maxZ,b.minY,b.minX,1-b.minZ,b.maxY,b.maxX));
      shape=rotated;
    }
  }
  @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(TOP,FACING);}
  @Override public RenderShape getRenderShape(BlockState s){return RenderShape.MODEL;}
  @Override public VoxelShape getShape(BlockState s,BlockGetter l,BlockPos p,CollisionContext ctx){
    return s.getValue(TOP)?fittings[s.getValue(FACING).get2DDataValue()]:Shapes.block();
  }
  @Override public BlockState getStateForPlacement(BlockPlaceContext ctx){
    var l=ctx.getLevel();var above=ctx.getClickedPos().above();
    var base=defaultBlockState().setValue(FACING,ctx.getHorizontalDirection().getOpposite());
    if(l.isOutsideBuildHeight(above)||!l.getBlockState(above).canBeReplaced(ctx)
        ||!l.isUnobstructed(base.setValue(TOP,true),above,CollisionContext.empty()))return null;
    return base;
  }
  @Override public void setPlacedBy(Level l,BlockPos p,BlockState s,LivingEntity placer,ItemStack stack){
    l.setBlock(p.above(),s.setValue(TOP,true),3);
  }

  // Older saves may have a pipe or a ceiling directly above the old single-block cabinet.
  // Wait until that space is empty. Never replace another block or push entities on load.
  static void checkClearance(Level l,BlockPos pos,BlockState state){
    if(!l.isClientSide&&!state.getValue(TOP)&&l.isEmptyBlock(pos.above())&&!l.isOutsideBuildHeight(pos.above()))
      l.scheduleTick(pos,state.getBlock(),1);
  }
  @Override public void neighborChanged(BlockState s,Level l,BlockPos p,Block other,BlockPos from,boolean moving){
    if(from.equals(p.above()))checkClearance(l,p,s);
  }
  @Override public void tick(BlockState s,ServerLevel l,BlockPos p,RandomSource random){
    var above=p.above();
    if(s.getValue(TOP)||!l.isEmptyBlock(above)||l.isOutsideBuildHeight(above))return;
    var upper=s.setValue(TOP,true);
    if(l.isUnobstructed(upper,above,CollisionContext.empty()))l.setBlock(above,upper,3);
    else l.scheduleTick(p,this,20);
  }
  @Override public void playerWillDestroy(Level l,BlockPos p,BlockState s,Player player){
    if(!l.isClientSide&&s.getValue(TOP)&&player.isCreative()&&l.getBlockState(p.below())==s.setValue(TOP,false))
      l.destroyBlock(p.below(),false);
    super.playerWillDestroy(l,p,s,player);
  }
  @Override public void onRemove(BlockState s,Level l,BlockPos p,BlockState next,boolean moving){
    if(!next.is(this)&&!l.isClientSide){
      boolean upper=s.getValue(TOP);
      if(!upper && l.getBlockEntity(p) instanceof Station station)Containers.dropContents(l,p,station.inventory);
      var other=upper?p.below():p.above();
      if(l.getBlockState(other)==s.setValue(TOP,!upper))l.destroyBlock(other,upper);
    }
    super.onRemove(s,l,p,next,moving);
  }
}

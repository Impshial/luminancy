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
  static boolean proxy(BlockState state){
    return state.getValue(TOP)||state.hasProperty(StationBlock.RIGHT)&&state.getValue(StationBlock.RIGHT);
  }
  public static BlockPos owner(BlockPos pos,BlockState state){
    if(state.getValue(TOP))pos=pos.below();
    return state.hasProperty(StationBlock.RIGHT)&&state.getValue(StationBlock.RIGHT)
        ?pos.relative(state.getValue(FACING).getClockWise()):pos;
  }
  private static BlockState base(BlockState s){
    s=s.setValue(TOP,false);
    return s.hasProperty(StationBlock.RIGHT)?s.setValue(StationBlock.RIGHT,false):s;
  }
  private static java.util.Map<BlockPos,BlockState> fittings(BlockPos p,BlockState s){
    var result=new java.util.LinkedHashMap<BlockPos,BlockState>();
    result.put(p.above(),s.setValue(TOP,true));
    if(s.hasProperty(StationBlock.RIGHT)){
      var right=p.relative(s.getValue(FACING).getCounterClockWise());
      result.put(right,s.setValue(StationBlock.RIGHT,true));
      result.put(right.above(),s.setValue(StationBlock.RIGHT,true).setValue(TOP,true));
    }
    return result;
  }
  @Override public BlockState getStateForPlacement(BlockPlaceContext ctx){
    var l=ctx.getLevel();var pos=ctx.getClickedPos();
    var s=defaultBlockState().setValue(FACING,ctx.getHorizontalDirection().getOpposite());
    for(var e:fittings(pos,s).entrySet()){
      var q=e.getKey();var player=ctx.getPlayer();
      if(l.isOutsideBuildHeight(q)||!l.getWorldBorder().isWithinBounds(q)||!l.hasChunkAt(q)
          ||!l.getBlockState(q).canBeReplaced(ctx)||!l.isUnobstructed(e.getValue(),q,CollisionContext.empty())
          ||player!=null&&(!l.mayInteract(player,q)||!player.mayUseItemAt(q,ctx.getClickedFace(),ctx.getItemInHand())))return null;
    }
    return s;
  }
  @Override public void setPlacedBy(Level l,BlockPos p,BlockState s,LivingEntity placer,ItemStack stack){
    for(var e:fittings(p,s).entrySet())l.setBlock(e.getKey(),e.getValue(),3);
  }

  // Existing cabinets retain their inventory and remain usable while the extension is obstructed.
  static void checkClearance(Level l,BlockPos pos,BlockState s){
    if(!l.isClientSide&&!proxy(s))l.scheduleTick(pos,s.getBlock(),1);
  }
  @Override public void neighborChanged(BlockState s,Level l,BlockPos p,Block other,BlockPos from,boolean moving){
    var q=owner(p,s);
    if(l.getBlockState(q)==base(s))checkClearance(l,q,base(s));
  }
  @Override public void tick(BlockState s,ServerLevel l,BlockPos p,RandomSource random){
    if(proxy(s))return;
    var parts=fittings(p,s);
    for(var e:parts.entrySet()){
      var q=e.getKey();
      if(!l.hasChunkAt(q)){l.scheduleTick(p,this,40);return;}
      if(l.getBlockState(q)==e.getValue())continue;
      if(l.isOutsideBuildHeight(q)||!l.getWorldBorder().isWithinBounds(q)||!l.isEmptyBlock(q))return;
      if(!l.isUnobstructed(e.getValue(),q,CollisionContext.empty())){l.scheduleTick(p,this,20);return;}
    }
    parts.forEach((q,part)->{if(l.isEmptyBlock(q))l.setBlock(q,part,3);});
  }
  @Override public void playerWillDestroy(Level l,BlockPos p,BlockState s,Player player){
    var q=owner(p,s);
    if(!l.isClientSide&&proxy(s)&&player.isCreative()&&l.getBlockState(q)==base(s))l.destroyBlock(q,false);
    super.playerWillDestroy(l,p,s,player);
  }
  @Override public void onRemove(BlockState s,Level l,BlockPos p,BlockState next,boolean moving){
    if(!next.is(this)&&!l.isClientSide){
      if(proxy(s)){
        var q=owner(p,s);
        if(l.getBlockState(q)==base(s))l.destroyBlock(q,true);
      }else{
        if(l.getBlockEntity(p) instanceof Station station)Containers.dropContents(l,p,station.inventory);
        fittings(p,s).forEach((q,part)->{if(l.getBlockState(q)==part)l.destroyBlock(q,false);});
      }
    }
    super.onRemove(s,l,p,next,moving);
  }
}

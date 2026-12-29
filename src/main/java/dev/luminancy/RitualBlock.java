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
  private static final VoxelShape BODY=box(0,0,0,16,12,16);
  private static final VoxelShape CAP=box(0,12,0,16,16,16);
  final Ritual.Part part;
  private static Properties properties(Ritual.Part part){
    var properties=BlockBehaviour.Properties.copy(Blocks.STONE_BRICKS).requiresCorrectToolForDrops()
        .isViewBlocking((s,w,p) -> part != Ritual.Part.PYLON && part != Ritual.Part.FOUNDATION)
        .isSuffocating((s,w,p) -> part != Ritual.Part.PYLON && part != Ritual.Part.FOUNDATION)
        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK);
    if(part==Ritual.Part.ALTAR)properties.noOcclusion();
    if(part==Ritual.Part.PYLON)properties.dynamicShape().noOcclusion();
    if(part==Ritual.Part.CORNERSTONE)properties.lightLevel(s->s.getValue(Corner.LIT)?7:0);
    return properties;
  }
  RitualBlock(Ritual.Part part) {
    super(properties(part));
    this.part = part;
  }
  @Override public VoxelShape getShape(BlockState s, BlockGetter w, BlockPos p, CollisionContext ctx) {
    if(part!=Ritual.Part.PYLON)return part==Ritual.Part.FOUNDATION?HALF:Shapes.block();
    if(w instanceof Level level && level.getBlockEntity(p) instanceof RitualEntity mount && mount.pylon()){
      long now=level.getGameTime();
      var state=level instanceof ServerLevel server ? RitualAreas.get(server).runningAt(p,now)
          :dev.luminancy.client.RitualView.forPylon(p);
      if(state!=null && state.running(now) && state.lane(p)!=0)
        return Shapes.or(BODY,CAP.move(0,RitualAreas.State.capLift(state.frame(now,0)),0));
    }
    return Shapes.block();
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
      if (s.hasBlockEntity() && level.getBlockEntity(p) instanceof RitualEntity entity) entity.drop();
      RitualAreas.changed(level,p);
    }
    super.onRemove(s,w,p,next,moving);
  }
  @Override public void neighborChanged(BlockState s,Level w,BlockPos p,Block other,BlockPos at,boolean moving){
    if(part==Ritual.Part.PYLON&&!w.isClientSide&&at.equals(p.above()))w.scheduleTick(p,this,1);
    super.neighborChanged(s,w,p,other,at,moving);
  }
  @Override public void tick(BlockState s,ServerLevel w,BlockPos pos,net.minecraft.util.RandomSource rng){
    if(w.getBlockEntity(pos) instanceof RitualEntity mount && mount.pylon()){
      mount.migrateReservoir();
      var above=w.getBlockState(pos.above());
      if(!mount.stack().isEmpty() && !above.isAir() && !above.is(Ritual.MOUNTED_CATALYST.get()))mount.eject();
      mount.sync(true);
    }
  }
  static boolean deferToOffhand(Player p){
    return !p.isShiftKeyDown() && p.getMainHandItem().isEmpty()
        && (p.getOffhandItem().is(Luminancy.LUMINANCE_WAND.get()) || Imbuement.eligible(p.getOffhandItem()));
  }
  @Override public InteractionResult use(BlockState s, Level w, BlockPos pos, Player p, InteractionHand hand, BlockHitResult hit) {
    if(part==Ritual.Part.PYLON){
      var held=p.getItemInHand(hand);
      if(held.is(SpectraEquipment.CONTAINER.get()) || held.is(Luminancy.LUMINANCE_WAND.get()) || held.is(Industry.CONDUIT.get().asItem()) && hit.getDirection().getAxis().isHorizontal())
        return InteractionResult.PASS;
      if(!RitualEntity.mountable(held) && !(p.isShiftKeyDown()&&held.isEmpty()))return InteractionResult.FAIL;
    }else if (part != Ritual.Part.ALTAR || p.isShiftKeyDown() && !p.getItemInHand(hand).isEmpty()) return InteractionResult.PASS;
    if(part==Ritual.Part.ALTAR && hand==InteractionHand.MAIN_HAND && deferToOffhand(p))
      return InteractionResult.PASS;
    if (w.isClientSide) return InteractionResult.SUCCESS;
    if (!(p instanceof ServerPlayer player) || !(w.getBlockEntity(pos) instanceof RitualEntity altar)) return InteractionResult.FAIL;
    if (!RitualAreas.mayUse(player,pos)) return InteractionResult.FAIL;
    return altar.interact(player,hand);
  }
  static final class Corner extends RitualBlock {
    static final net.minecraft.world.level.block.state.properties.BooleanProperty LIT =
        net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT;
    Corner(){super(Ritual.Part.CORNERSTONE);registerDefaultState(defaultBlockState().setValue(LIT,false));}
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder){builder.add(LIT);}
  }
  static final class WithEntity extends RitualBlock implements EntityBlock {
    WithEntity(Ritual.Part part) { super(part); }
    @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return new RitualEntity(p,s); }
  }
}

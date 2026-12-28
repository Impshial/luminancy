package dev.luminancy;

import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

/** A pickable outline in the reserved space above the Pylon. Only the Pylon owns and drops the item. */
final class MountedCatalystBlock extends Block {
  MountedCatalystBlock(){
    super(Properties.of().noCollission().noOcclusion().dynamicShape().noLootTable().instabreak().noParticlesOnBreak()
        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK));
  }
  @Override public RenderShape getRenderShape(BlockState state){return RenderShape.INVISIBLE;}
  @Override public BlockState updateShape(BlockState state,Direction side,BlockState other,LevelAccessor level,BlockPos pos,BlockPos neighbor){
    return side==Direction.DOWN && !other.is(Ritual.PYLON.get())?Blocks.AIR.defaultBlockState():state;
  }
  @Override public ItemStack getCloneItemStack(BlockGetter level,BlockPos pos,BlockState state){
    return level.getBlockEntity(pos.below()) instanceof RitualEntity mount && mount.pylon()?mount.stack().copy():ItemStack.EMPTY;
  }
  @Override public VoxelShape getShape(BlockState state,BlockGetter world,BlockPos pos,CollisionContext context){
    var base=pos.below();
    if(!(world instanceof Level level) || !(world.getBlockEntity(base) instanceof RitualEntity mount)
        || !mount.pylon() || mount.stack().isEmpty())return Shapes.empty();
    long now=level.getGameTime();
    var area=level instanceof ServerLevel server?RitualAreas.get(server).runningAt(base,now)
        :dev.luminancy.client.RitualView.forPylon(base);
    if(area!=null && area.running(now) && area.lane(base)<0)return Shapes.empty();
    return Shapes.create(RitualAreas.State.catalystBounds(now,0));
  }
  @Override public InteractionResult use(BlockState state,Level level,BlockPos pos,Player player,InteractionHand hand,BlockHitResult hit){
    if(!player.isShiftKeyDown() || !player.getItemInHand(hand).isEmpty())return InteractionResult.PASS;
    if(level.isClientSide)return InteractionResult.SUCCESS;
    if(player instanceof ServerPlayer p && RitualAreas.mayUse(p,pos.below())
        && level.getBlockEntity(pos.below()) instanceof RitualEntity mount && mount.pylon())return mount.retrieve(p,hand);
    return InteractionResult.FAIL;
  }
  @Override public void onRemove(BlockState state,Level level,BlockPos pos,BlockState next,boolean moving){
    if(!next.is(this) && level instanceof ServerLevel server && server.getBlockEntity(pos.below()) instanceof RitualEntity mount
        && mount.pylon() && !mount.stack().isEmpty()){
      if(mount.locked())RitualAreas.changed(server,pos.below());
      mount.eject();
    }
    super.onRemove(state,level,pos,next,moving);
  }
}

package dev.luminancy;

import net.minecraft.core.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import net.minecraftforge.fluids.FluidUtil;
import net.minecraftforge.network.NetworkHooks;

public final class OpticBlock extends BaseEntityBlock {
  public final Optics.Kind kind;
  public OpticBlock(Optics.Kind kind) {
    super(BlockBehaviour.Properties.copy(Blocks.IRON_BLOCK).strength(2).noOcclusion().dynamicShape());
    this.kind = kind;
  }
  @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.ENTITYBLOCK_ANIMATED; }
  @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new OpticDevice(pos,state); }
  @Override public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
    return level.getBlockState(pos.below()).is(Optics.PLATFORM.get());
  }
  @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
    var w=context.getLevel();var p=context.getClickedPos();
    return canSurvive(defaultBlockState(),w,p)&&!ExtractionCycles.locked(w,p.below())&&
      (!(w.getBlockEntity(p.below()) instanceof PlatformSample s)||s.stack().isEmpty())?defaultBlockState():null;
  }
  @Override public BlockState updateShape(BlockState state, Direction face, BlockState neighbor,
      LevelAccessor level, BlockPos pos, BlockPos next) {
    return face == Direction.DOWN && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState()
        : super.updateShape(state, face, neighbor, level, pos, next);
  }
  @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
    double angle = level.getBlockEntity(pos) instanceof OpticDevice d ? Math.toRadians(d.degrees()) : 0;
    double halfWidth = kind == Optics.Kind.SPECTRA_COLLECTOR ? 5 : 4;
    // The resonator reaches 8 pixels forward and 7.5 behind the rotation pivot.
    double halfDepth = kind == Optics.Kind.RESONATOR ? 7.75 : halfWidth;
    double offset = kind == Optics.Kind.RESONATOR ? .25 : 0;
    double sin = Math.sin(angle), cos = Math.cos(angle);
    double cx = 8 + offset*sin, cz = 8 - offset*cos;
    double x = Math.abs(cos)*halfWidth + Math.abs(sin)*halfDepth;
    double z = Math.abs(sin)*halfWidth + Math.abs(cos)*halfDepth;
    return box(cx-x,0,cz-z,cx+x,kind == Optics.Kind.SPECTRA_COLLECTOR ? 10 : 8,cz+z);
  }
  @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, net.minecraft.world.entity.LivingEntity placer, net.minecraft.world.item.ItemStack stack) {
    super.setPlacedBy(level,pos,state,placer,stack);
    if (placer instanceof ServerPlayer p && level.getBlockEntity(pos) instanceof OpticDevice d) {
      d.authorize(p, true);
      d.checkPower();
    }
  }
  @Override public void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbor, BlockPos from, boolean moving) {
    if (!level.isClientSide && level.getBlockEntity(pos) instanceof OpticDevice device) device.checkPower();
  }
  @Override public InteractionResult use(BlockState state, Level level, BlockPos pos, Player p, InteractionHand hand, BlockHitResult hit) {
    if (p.isShiftKeyDown() && kind==Optics.Kind.SPECTRA_COLLECTOR &&
        (p.getItemInHand(hand).is(SpectraEquipment.CONTAINER.get()) || p.getItemInHand(hand).is(SpectraEquipment.VIAL.get())))
      return InteractionResult.PASS;
    if (!(level.getBlockEntity(pos) instanceof OpticDevice d)) return InteractionResult.PASS;
    if (level.isClientSide) return InteractionResult.SUCCESS;
    if (!(p instanceof ServerPlayer player) || !d.allowed(player)) return InteractionResult.FAIL;
    d.authorize(player, false);
    if(ExtractionCycles.locked(level,pos))return InteractionResult.FAIL;
    if(kind==Optics.Kind.SPECTRA_COLLECTOR && p.getItemInHand(hand).is(SpectraEquipment.CONTAINER.get()))
      return SpectraReservoirBlock.exchange(level,pos,p,hand,d.contents(),SpectraEquipment.collectorCapacity(),false,d::setContents);
    if (p.isShiftKeyDown() && p.getItemInHand(hand).isEmpty()) {
      if (net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(new net.minecraftforge.event.level.BlockEvent.BreakEvent(level,pos,state,p)))
        return InteractionResult.FAIL;
      level.destroyBlock(pos,true,player);
    } else if (kind == Optics.Kind.RESONATOR && FluidUtil.interactWithFluidHandler(player,hand,level,pos,hit.getDirection())) {
      return InteractionResult.CONSUME;
    } else if (kind == Optics.Kind.RESONATOR || kind == Optics.Kind.SPLITTER) {
      NetworkHooks.openScreen(player,d,buffer->buffer.writeBlockPos(pos).writeEnum(kind));
    } else player.displayClientMessage(d.status(),true);
    return InteractionResult.CONSUME;
  }
  @Override public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
    if (!state.is(next.getBlock()) && !level.isClientSide && level.getBlockEntity(pos) instanceof OpticDevice device)
      device.dropParts();
    super.onRemove(state,level,pos,next,moving);
  }
  @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
    return !level.isClientSide && kind == Optics.Kind.RESONATOR ? createTickerHelper(type, Optics.ENTITY.get(), OpticDevice::tick) : null;
  }
}

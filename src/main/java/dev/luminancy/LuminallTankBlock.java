package dev.luminancy;

import net.minecraft.core.BlockPos;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.material.*;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import net.minecraftforge.fluids.FluidUtil;

public final class LuminallTankBlock extends BaseEntityBlock {
  private final boolean collector;

  public LuminallTankBlock(boolean collector) {
    super(
        BlockBehaviour.Properties.of()
            .mapColor(MapColor.STONE)
            .strength(2.5f)
            .sound(SoundType.STONE)
            .noOcclusion().lightLevel(s -> s.getValue(StorageLight.FLUID))
            .pushReaction(PushReaction.BLOCK));
    this.collector = collector;
  }

  @Override protected void createBlockStateDefinition(net.minecraft.world.level.block.state.StateDefinition.Builder<Block,BlockState> builder){
    builder.add(StorageLight.FLUID);
  }
  @Override
  public RenderShape getRenderShape(BlockState state) {
    return collector ? RenderShape.MODEL : RenderShape.ENTITYBLOCK_ANIMATED;
  }

  @Override
  public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
    VoxelShape body = bodyShape();
    if (collector && l.getBlockEntity(p) instanceof LuminallTankBlockEntity r && !r.stand.isEmpty())
      return Shapes.or(body, box(4, 17, 4, 12, 26, 12));
    return body;
  }

  @Override
  public VoxelShape getCollisionShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
    return bodyShape();
  }

  private VoxelShape bodyShape() {
    if (collector) return Shapes.or(
          box(4, 0, 4, 12, 2, 12), box(5, 2, 5, 11, 10, 11),
          box(0, 10, 0, 16, 12, 16), box(0, 12, 0, 16, 16, 2),
          box(0, 12, 14, 16, 16, 16), box(0, 12, 2, 2, 16, 14),
          box(14, 12, 2, 16, 16, 14), box(6, 12, 6, 10, 16, 10));
    return Shapes.block();
  }

  @Override
  public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
    return new LuminallTankBlockEntity(pos, state);
  }

  @Override
  public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
      Level level, BlockState state, BlockEntityType<T> type) {
    return level.isClientSide
        ? null
        : createTickerHelper(
            type,
            collector ? Luminall.COLLECTOR_BE.get() : Luminall.TANK_BE.get(),
            LuminallTankBlockEntity::tick);
  }

  @Override
  public InteractionResult use(
      BlockState state,
      Level level,
      BlockPos pos,
      Player player,
      InteractionHand hand,
      BlockHitResult hit) {
    if (!(level.getBlockEntity(pos) instanceof LuminallTankBlockEntity machine)) return InteractionResult.PASS;
    ItemStack held = player.getItemInHand(hand);
    // A portable tank is also a fluid handler. Let BlockItem predict the placement
    // and play its normal sound on the placing client as well as on observers.
    if (!collector && (held.is(Luminall.TANK_ITEM.get()) || held.is(Luminall.CREATIVE_TANK_ITEM.get()))) return InteractionResult.PASS;
    // Picking up an existing item takes priority over placing or using the held item.
    if (collector && !machine.stand.isEmpty() && !player.isShiftKeyDown()) {
      if (level.isClientSide) return InteractionResult.SUCCESS;
      return player instanceof net.minecraft.server.level.ServerPlayer server
          && pickupStand(server, pos, hand) ? InteractionResult.CONSUME : InteractionResult.FAIL;
    }
    if (player.isShiftKeyDown() && player.getMainHandItem().isEmpty()
        && player.getOffhandItem().isEmpty()) {
      if (collector || level.isClientSide) return InteractionResult.SUCCESS;
      return player instanceof net.minecraft.server.level.ServerPlayer server && pack(server, pos)
          ? InteractionResult.CONSUME : InteractionResult.FAIL;
    }
    boolean wand = held.is(Luminancy.LUMINANCE_WAND.get());
    if ((player.isShiftKeyDown() && (collector || wand)) || (!wand && LuminaHooks.get().packingTool(held)))
      return InteractionResult.PASS;
    if (player.isSpectator() || !player.mayBuild() || !level.mayInteract(player, pos))
      return InteractionResult.FAIL;
    if (level instanceof net.minecraft.server.level.ServerLevel server
        && !LuminaHooks.get().canProcess(server, pos, player.getUUID()))
      return InteractionResult.FAIL;
    if (wand) {
      if (hand!=InteractionHand.MAIN_HAND || !Lumina.eligible(player)) return InteractionResult.FAIL;
      if (level.isClientSide) return InteractionResult.SUCCESS;
      if (!(player instanceof net.minecraft.server.level.ServerPlayer server)
          || !LuminaHooks.get().canDraw(server.serverLevel(),pos,player.getUUID()))
        return InteractionResult.FAIL;
      if (collector) {
        if (!machine.stand.isEmpty() || !level.isEmptyBlock(pos.above()) || held.getCount()!=1)
          return InteractionResult.CONSUME;
        machine.stand = held;
        machine.standOwner = player.getUUID();
        player.setItemInHand(hand,ItemStack.EMPTY);
        machine.changed();
        machine.synchronize();
      } else if (Lumina.draw(held,machine,server)) {
        GuideProgress.mark(server,"direct");
        machine.synchronize();
      }
      return InteractionResult.CONSUME;
    }
    if (machine.ordinary() && held.isEmpty()) {
      if (!level.isClientSide) player.displayClientMessage(machine.inspection(), true);
      return InteractionResult.sidedSuccess(level.isClientSide);
    }
    if (!collector && held.is(Items.GLASS_BOTTLE)) {
      if (level.isClientSide) return InteractionResult.SUCCESS;
      ItemStack filled;
      if (machine.tank.getFluid().getFluid().isSame(Fluids.WATER)) {
        var action = net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.SIMULATE;
        if (machine.tank.drain(250,action).getAmount()!=250) return InteractionResult.CONSUME;
        machine.tank.drain(250,net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
        filled = net.minecraft.world.item.alchemy.PotionUtils.setPotion(
            new ItemStack(Items.POTION), net.minecraft.world.item.alchemy.Potions.WATER);
      } else filled = LuminaHooks.get().fillServing(machine.tank);
      if (filled.isEmpty()) return InteractionResult.CONSUME;
      held.shrink(1);
      if (held.isEmpty()) player.setItemInHand(hand, filled);
      else {
        var rest = net.minecraftforge.items.ItemHandlerHelper.insertItemStacked(
            new net.minecraftforge.items.wrapper.PlayerMainInvWrapper(player.getInventory()), filled, false);
        if (!rest.isEmpty()) player.drop(rest, false);
      }
      level.playSound(null, pos, net.minecraft.sounds.SoundEvents.BOTTLE_FILL,
          net.minecraft.sounds.SoundSource.BLOCKS, .8f, 1);
      machine.synchronize();
      return InteractionResult.CONSUME;
    }
    // Let BlockItem place the tank on the stand instead of filling the held item via FluidUtil.
    if (collector
        && (held.is(Luminall.TANK_ITEM.get()) || held.is(Luminall.CREATIVE_TANK_ITEM.get()))
        && hit.getDirection() == net.minecraft.core.Direction.UP) {
      if (!machine.stand.isEmpty()) {
        if (!level.isClientSide)
          player.displayClientMessage(
              net.minecraft.network.chat.Component.literal(
                  "Retrieve the item before placing a Fluid Tank here"),
              true);
        return InteractionResult.FAIL;
      }
      return InteractionResult.PASS;
    }
    if (collector
        && (held.isEmpty() || LuminaHooks.get().acceptsStandItem(held))) {
      if (held.isEmpty()) return InteractionResult.CONSUME;
      if (level.isClientSide) return InteractionResult.SUCCESS;
      machine.stand = held.split(1);
      machine.changed();
      machine.synchronize();
      return InteractionResult.CONSUME;
    }
    // Normal tank clicks also need to preserve the bucket's abilities and disabled set.
    if (machine.ordinary() && held.is(Items.BUCKET) && Imbuement.count(held)>0 && !player.isCreative()) {
      if (level.isClientSide) return InteractionResult.SUCCESS;
      if (ExplorerPowers.fillBucket(player,hand,machine.tank)) {
        level.playSound(null,pos,net.minecraft.sounds.SoundEvents.BUCKET_FILL,
            net.minecraft.sounds.SoundSource.BLOCKS,1,1);
        machine.synchronize();
      }
      return InteractionResult.CONSUME;
    }
    // Buckets require a complete transaction. Consume a rejected click too, so vanilla
    // cannot retry the same filled bucket against the neighboring world block.
    if (machine.ordinary() && held.getItem() instanceof BucketItem bucket
        && !(bucket instanceof MobBucketItem) && bucket.getFluid()!=Fluids.EMPTY) {
      if (level.isClientSide) return InteractionResult.SUCCESS;
      var fluid = FluidUtil.getFluidContained(held).orElse(net.minecraftforge.fluids.FluidStack.EMPTY);
      if (fluid.getAmount()==1000 && machine.insertBucket(fluid)) {
        if (!player.isCreative()) ExplorerPowers.pour(player,hand);
        var sound = bucket.getFluid().isSame(Fluids.LAVA)
            ? net.minecraft.sounds.SoundEvents.BUCKET_EMPTY_LAVA : net.minecraft.sounds.SoundEvents.BUCKET_EMPTY;
        level.playSound(null,pos,sound,net.minecraft.sounds.SoundSource.BLOCKS,1,1);
      }
      return InteractionResult.CONSUME;
    }
    if (level.isClientSide)
      return FluidUtil.getFluidHandler(held).isPresent()
          ? InteractionResult.SUCCESS
          : InteractionResult.PASS;
    if (FluidUtil.interactWithFluidHandler(player, hand, level, pos, null)) {
      machine.synchronize();
      return InteractionResult.CONSUME;
    }
    return held.getItem() instanceof BucketItem ? InteractionResult.CONSUME : InteractionResult.PASS;
  }

  @Override
  public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
    // Creative removal normally omits loot; still recover stored fluid and stand item exactly once.
    if (collector
        && !level.isClientSide
        && player.isCreative()
        && level.getBlockEntity(pos) instanceof LuminallTankBlockEntity machine
        && (machine.tank.getFluidAmount() > 0
            || machine.pendingSixths() > 0
            || !machine.stand.isEmpty()
            || machine.machineFuelThirds > 0
            || machine.machineFuelFraction > 0)) {
      ItemStack packed = new ItemStack(asItem());
      BlockItem.setBlockEntityData(packed, machine.getType(), machine.saveWithoutMetadata());
      popResource(level, pos, packed);
    }
    super.playerWillDestroy(level, pos, state, player);
  }

  public static boolean pack(net.minecraft.server.level.ServerPlayer player, BlockPos pos) {
    var level = player.serverLevel();
    return level.getBlockEntity(pos) instanceof LuminallTankBlockEntity tank && !tank.collector
        && EquipmentPickup.pickUp(player, pos, false).consumesAction();
  }

  public static boolean pickupStand(net.minecraft.server.level.ServerPlayer player, BlockPos pos, InteractionHand hand) {
    var level = player.serverLevel();
    if (player.isShiftKeyDown() || !player.mayBuild() || player.isSpectator() || !level.mayInteract(player, pos)
        || !(level.getBlockEntity(pos) instanceof LuminallTankBlockEntity collector) || !collector.collector
        || collector.stand.isEmpty()
        || !LuminaHooks.get().canProcess(level, pos, player.getUUID())) return false;
    ItemStack dropped = collector.stand;
    collector.stand = ItemStack.EMPTY;
    collector.standOwner = null;
    collector.changed(); collector.synchronize();
    if (player.getItemInHand(hand).isEmpty()) player.setItemInHand(hand, dropped);
    else {
      ItemStack rest = net.minecraftforge.items.ItemHandlerHelper.insertItemStacked(
          new net.minecraftforge.items.wrapper.PlayerMainInvWrapper(player.getInventory()), dropped, false);
      if (!rest.isEmpty()) player.drop(rest, false);
    }
    level.playSound(null, pos, net.minecraft.sounds.SoundEvents.ITEM_FRAME_REMOVE_ITEM,
        net.minecraft.sounds.SoundSource.BLOCKS, .7f, 1);
    return true;
  }

  /** The floating item extends above its block, so also pick it when the ray traverses air. */
  public static BlockPos standTarget(Player player) {
    var from = player.getEyePosition();
    double reach = player.getAttributeValue(net.minecraftforge.common.ForgeMod.BLOCK_REACH.get());
    var to = from.add(player.getLookAngle().scale(reach));
    var obstruction = player.level().clip(new net.minecraft.world.level.ClipContext(from, to,
        net.minecraft.world.level.ClipContext.Block.OUTLINE,
        net.minecraft.world.level.ClipContext.Fluid.NONE, player));
    double nearest = from.distanceToSqr(obstruction.getLocation()) + .001;
    BlockPos found = null;
    var search = new net.minecraft.world.phys.AABB(from, to).inflate(1);
    for (BlockPos pos : BlockPos.betweenClosed(
        BlockPos.containing(search.minX, search.minY-1, search.minZ),
        BlockPos.containing(search.maxX, search.maxY, search.maxZ))) {
      if (!player.level().hasChunkAt(pos)
          || !(player.level().getBlockEntity(pos) instanceof LuminallTankBlockEntity r)
          || !r.collector || r.stand.isEmpty()) continue;
      var hit = new net.minecraft.world.phys.AABB(pos.getX()+.25,pos.getY()+1.0625,pos.getZ()+.25,
          pos.getX()+.75,pos.getY()+1.625,pos.getZ()+.75).clip(from,to);
      if (hit.isPresent() && from.distanceToSqr(hit.get()) <= nearest) {
        found = pos.immutable(); nearest = from.distanceToSqr(hit.get());
      }
    }
    return found;
  }
}

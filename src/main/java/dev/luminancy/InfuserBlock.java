package dev.luminancy;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Luminancy.MOD_ID)
public final class InfuserBlock extends BaseEntityBlock {
  public InfuserBlock() {
    super(
        BlockBehaviour.Properties.of()
            .mapColor(MapColor.QUARTZ)
            .strength(2.5f)
            .sound(SoundType.STONE)
            .noOcclusion());
  }

  @Override
  public void setPlacedBy(Level w, BlockPos pos, BlockState state, net.minecraft.world.entity.LivingEntity entity, ItemStack stack) {
    super.setPlacedBy(w,pos,state,entity,stack);
    if (entity instanceof net.minecraft.server.level.ServerPlayer p && w.getBlockEntity(pos) instanceof Infuser infuser)
      infuser.authorize(p,true);
  }

  @Override
  public RenderShape getRenderShape(BlockState s) {
    return RenderShape.MODEL;
  }

  @Override
  public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
    return Shapes.or(
        box(0, 0, 0, 16, 3, 16),
        box(1, 3, 1, 15, 4, 15),
        box(3, 4, 3, 13, 11, 13),
        box(1, 11, 1, 15, 14, 15),
        box(2, 14, 2, 6, 16, 6),
        box(10, 14, 2, 14, 16, 6),
        box(2, 14, 10, 6, 16, 14),
        box(10, 14, 10, 14, 16, 14));
  }

  @Override
  public BlockEntity newBlockEntity(BlockPos p, BlockState s) {
    return new Infuser(p, s);
  }

  @Override
  public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
      Level l, BlockState s, BlockEntityType<T> t) {
    return l.isClientSide
        ? null
        : createTickerHelper(t, Luminancy.INFUSER_BE.get(), Infuser::tick);
  }

  // Sneaking normally skips Block.use and places a held BlockItem against the pedestal.
  @SubscribeEvent(priority = EventPriority.LOWEST)
  public static void handleHeldMaterial(PlayerInteractEvent.RightClickBlock event) {
    if (!event.getEntity().isSecondaryUseActive() || event.getUseBlock() == Event.Result.DENY
        || !event.getLevel().getBlockState(event.getPos()).is(Luminancy.INFUSER.get())) return;
    var held = event.getItemStack();
    if (held.getItem() instanceof net.minecraft.world.item.BlockItem
        || PedestalInfusion.forInput(held) != null || PedestalInfusion.isOutput(held))
      event.setUseBlock(Event.Result.ALLOW);
  }

  @Override
  public InteractionResult use(
      BlockState state, Level l, BlockPos pos, Player p, InteractionHand hand, BlockHitResult hit) {
    if (!(l.getBlockEntity(pos) instanceof Infuser infuser)) return InteractionResult.PASS;
    ItemStack held = p.getItemInHand(hand);
    int corner = corner(hit, p);
    if (hand == InteractionHand.OFF_HAND && held.isEmpty() && !p.getMainHandItem().isEmpty())
      return InteractionResult.CONSUME;
    var offhand = p.getOffhandItem();
    if (hand == InteractionHand.MAIN_HAND && held.isEmpty()
        && ((infuser.shards[corner].isEmpty() && PedestalInfusion.forInput(offhand) != null)
            || (!infuser.shards[corner].isEmpty() && PedestalInfusion.isOutput(offhand))))
      return InteractionResult.PASS;
    boolean collecting = held.isEmpty() || PedestalInfusion.isOutput(held);
    if (!collecting && PedestalInfusion.forInput(held) == null)
      return held.getItem() instanceof net.minecraft.world.item.BlockItem
          ? InteractionResult.CONSUME : InteractionResult.PASS;
    if (p.isSpectator() || !p.mayBuild() || !l.mayInteract(p, pos)) return InteractionResult.FAIL;
    if (l.isClientSide) return InteractionResult.SUCCESS;
    if (!(p instanceof net.minecraft.server.level.ServerPlayer player) || !LuminaHooks.get().canProcess(player.serverLevel(),pos,p.getUUID())) return InteractionResult.FAIL;
    infuser.authorize(player,false);
    if (infuser.shards[corner].isEmpty()) {
      if (collecting) return InteractionResult.CONSUME;
      if (infuser.place(corner, held, p.getUUID())) held.shrink(1);
    } else if (collecting) {
      if (!ownsDonor(p, infuser.authority(corner)) && !p.hasPermissions(2)) {
        p.displayClientMessage(Component.translatable("message.luminancy.infuser.owner"), true);
        return InteractionResult.CONSUME;
      }
      if (!takeIntoHand(p, hand, PedestalInfusion.departing(infuser.shards[corner]))) return InteractionResult.CONSUME;
      infuser.clearCorner(corner);
      retrievalSound(l, pos);
    } else p.displayClientMessage(Component.literal("That corner is occupied"), true);
    return InteractionResult.CONSUME;
  }

  static boolean ownsDonor(Player player, java.util.UUID donor) {
    if (player.getUUID().equals(donor)) return true;
    if (donor == null || !(player.level() instanceof net.minecraft.server.level.ServerLevel level)) return false;
    return player.getUUID().equals(LuminaHooks.get().owner(level, donor));
  }

  private static boolean takeIntoHand(Player player, InteractionHand hand, ItemStack stored) {
    ItemStack held = player.getItemInHand(hand);
    if (held.isEmpty()) {
      player.setItemInHand(hand, stored);
      return true;
    }
    if (PedestalInfusion.isOutput(stored) && ItemStack.isSameItemSameTags(held, stored)
        && stored.getCount() <= held.getMaxStackSize() - held.getCount()) {
      held.grow(stored.getCount());
      return true;
    }
    player.displayClientMessage(
        Component.translatable("message.luminancy.infuser.hand"), true);
    return false;
  }

  public static void retrievalSound(Level level, BlockPos pos) {
    level.playSound(null, pos, net.minecraft.sounds.SoundEvents.ITEM_PICKUP,
        net.minecraft.sounds.SoundSource.BLOCKS, .4f, 1.25f);
  }

  public static int corner(BlockHitResult hit, Player player) {
    double x = hit.getLocation().x - hit.getBlockPos().getX();
    double z = hit.getLocation().z - hit.getBlockPos().getZ();
    // Center-line hits choose the player's side; each raised prong has an unambiguous quadrant.
    if (Math.abs(x - .5) < .001) x = player.getX() - hit.getBlockPos().getX();
    if (Math.abs(z - .5) < .001) z = player.getZ() - hit.getBlockPos().getZ();
    return (x >= .5 ? 1 : 0) | (z >= .5 ? 2 : 0);
  }

  @Override
  public void onRemove(BlockState old, Level l, BlockPos p, BlockState next, boolean moving) {
    if (!old.is(next.getBlock()) && l.getBlockEntity(p) instanceof Infuser s && !s.beingPacked) {
      if (!l.isClientSide) {
        for (int i = 0; i < 4; i++) {
          ItemStack stack = PedestalInfusion.departing(s.shards[i]);
          s.shards[i] = ItemStack.EMPTY;
          s.transferring[i] = false;
          Containers.dropItemStack(l, p.getX() + .5, p.getY() + .5, p.getZ() + .5, stack);
        }
      }
    }
    super.onRemove(old, l, p, next, moving);
  }
}

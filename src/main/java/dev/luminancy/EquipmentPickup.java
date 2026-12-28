package dev.luminancy;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.level.BlockEvent;

final class EquipmentPickup {
  static boolean supports(BlockState state) {
    return state.getBlock() instanceof LineBlock || state.getBlock() instanceof AthanorBlock || state.getBlock() instanceof ArtisanBlock || state.getBlock() instanceof SpectraTankBlock
        || state.getBlock() instanceof OpticBlock || state.getBlock() instanceof RitualBlock || state.is(Optics.PLATFORM.get())
        || state.is(SpectraEquipment.RESERVOIR.get()) || state.is(Luminancy.INFUSER.get())
        || state.is(Luminall.COLLECTOR.get()) || state.is(Luminall.TANK.get())
        || state.is(Luminall.CREATIVE_TANK.get()) || state.is(Luminall.DRAIN.get())
        || state.is(Luminancy.LANTERN.get());
  }

  static InteractionResult pickUp(ServerPlayer player, BlockPos pos, boolean preferInventory) {
    var level = player.serverLevel();
    if (!level.hasChunkAt(pos) || !player.canReach(pos, 0)) return InteractionResult.FAIL;
    var state = level.getBlockState(pos);
    if (state.getBlock() instanceof ArtisanBlock && state.getValue(WorkshopBlock.TOP))
      return level.getBlockState(pos.below())==state.setValue(WorkshopBlock.TOP,false)
          ?pickUp(player,pos.below(),preferInventory):InteractionResult.FAIL;
    if (!supports(state)) return InteractionResult.PASS;
    if (state.is(Optics.PLATFORM.get()) && level.getBlockState(pos.above()).getBlock() instanceof OpticBlock)
      return pickUp(player, pos.above(), preferInventory);
    if (player.isSpectator() || !player.mayBuild() || !level.mayInteract(player, pos)
        || !level.getWorldBorder().isWithinBounds(pos)
        || (!player.isCreative() && (state.is(Luminall.CREATIVE_TANK.get()) || state.getBlock() instanceof SpectraTankBlock tank && tank.creative()))
        || !LuminaHooks.get().canPack(level, pos, player.getUUID())
        || MinecraftForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, pos, state, player)))
      return fail(player, "denied");
    if (level.getBlockState(pos) != state) return fail(player, "changed");
    if (ExtractionCycles.locked(level,pos) || state.getBlock() instanceof RitualBlock && RitualAreas.get(level).locked(pos,level.getGameTime())) return InteractionResult.FAIL;
    if (state.is(Optics.PLATFORM.get())) {
      var result = LuminaHooks.get().removePedestalAttachment(player, pos);
      if (result != InteractionResult.PASS) return result;
    }
    var entity = level.getBlockEntity(pos);
    if(entity instanceof SpectraReservoirBlockEntity store && store.locked())return InteractionResult.FAIL;
    var packed = entity instanceof SpectraReservoirBlockEntity store ? store.packed() : new ItemStack(state.getBlock());
    // A removed altar drops its deposit through the normal block removal callback.
    if (state.hasBlockEntity() && !(entity instanceof Line) && !(entity instanceof RitualEntity) && !(entity instanceof SpectraReservoirBlockEntity) && !(entity instanceof PlatformSample)) {
      if (state.is(Luminancy.INFUSER.get())) {
        if (!(entity instanceof Infuser infuser)) return fail(player, "contents");
        for (int i = 0; i < infuser.shards.length; i++) {
          if (!infuser.shards[i].isEmpty() && !player.hasPermissions(2)
              && !InfuserBlock.ownsDonor(player, infuser.authority(i))) return fail(player, "donor");
        }
      } else if (!(entity instanceof TankCell) && !(entity instanceof Athanor) && !(entity instanceof ArtisanBench) && !(entity instanceof OpticDevice)) return fail(player, "contents");
      if (!(entity instanceof Infuser) && !(entity instanceof SpectraTank t && (!t.ordinary() || t.amount()==0))) BlockItem.setBlockEntityData(packed, entity.getType(), entity.saveWithoutMetadata());
      if (entity instanceof OpticDevice) OpticMountItem.normalizePackedStack(packed);
    }

    // Reserve a destination before removing the equipment. A failed item spawn leaves it intact.
    var inventory = player.getInventory();
    int slot = preferInventory ? inventory.getSlotWithRemainingSpace(packed) : -1;
    if (preferInventory && slot < 0) slot = inventory.getFreeSlot();
    ItemStack previous = slot < 0 ? ItemStack.EMPTY : inventory.getItem(slot);
    ItemEntity drop = null;
    if (slot >= 0) {
      inventory.setItem(slot, packed.copyWithCount(previous.getCount() + 1));
    } else {
      drop = new ItemEntity(level, pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5, packed);
      drop.setDefaultPickUpDelay();
      if (!level.addFreshEntity(drop)) return fail(player, "destination");
    }

    if (entity instanceof LuminallTankBlockEntity luminallTank) luminallTank.beingPacked = true;
    if (entity instanceof OpticDevice optic) optic.beingPacked = true;
    var cornerDrops = new java.util.ArrayList<ItemEntity>();
    if (entity instanceof Infuser infuser) {
      for (var stack : infuser.shards) {
        if (stack.isEmpty()) continue;
        var item = new ItemEntity(level,pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5,PedestalInfusion.departing(stack));
        item.setDefaultPickUpDelay();
        if (!level.addFreshEntity(item)) {
          cornerDrops.forEach(ItemEntity::discard);
          if (drop != null) drop.discard(); else inventory.setItem(slot,previous);
          return fail(player,"destination");
        }
        cornerDrops.add(item);
      }
      infuser.beingPacked = true;
    }
    boolean removed = false;
    try {
      removed = level.getBlockState(pos) == state && level.getBlockEntity(pos) == entity
          && level.removeBlock(pos, false);
    } finally {
      if (entity instanceof LuminallTankBlockEntity luminallTank) luminallTank.beingPacked = false;
      if (entity instanceof OpticDevice optic) optic.beingPacked = false;
      if (entity instanceof Infuser infuser) infuser.beingPacked = false;
      if (!removed) {
        cornerDrops.forEach(ItemEntity::discard);
        if (drop != null) drop.discard();
        else inventory.setItem(slot, previous);
      }
    }
    if (!removed) return fail(player, "changed");
    inventory.setChanged();
    return InteractionResult.CONSUME;
  }

  private static InteractionResult fail(ServerPlayer player, String reason) {
    player.displayClientMessage(Component.translatable("message.luminancy.pickup." + reason), true);
    return InteractionResult.FAIL;
  }
}

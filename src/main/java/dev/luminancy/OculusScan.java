package dev.luminancy;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

@Mod.EventBusSubscriber(modid = Luminancy.MOD_ID)
public final class OculusScan {
  public static final int DURATION = 40;
  private static final Map<ServerPlayer, OculusScan> active = new WeakHashMap<>();
  // A negative mask means scanning. Zero is a completed discovery with no Spectra.
  public record View(boolean raised, BlockPos target, long started, int mask) {
    public void write(FriendlyByteBuf b) {
      b.writeBoolean(raised);
      if (raised) { b.writeNullable(target, FriendlyByteBuf::writeBlockPos); b.writeLong(started); b.writeInt(mask); }
    }
    public static View read(FriendlyByteBuf b) {
      return b.readBoolean() ? new View(true,b.readNullable(FriendlyByteBuf::readBlockPos),b.readLong(),b.readInt()) : LOWERED;
    }
  }
  private static final View LOWERED = new View(false,null,0,-1);
  private final ServerLevel level;
  private final BlockPos pos;
  private final Block block;
  private final ItemStack sample, original, instrument;
  private final String material;
  private final long started;
  private int mask;

  private OculusScan(ServerPlayer player, BlockHitResult hit) {
    level = player.serverLevel();
    instrument = player.getMainHandItem();
    pos = hit == null ? null : hit.getBlockPos().immutable();
    block = pos == null ? null : level.getBlockState(pos).getBlock();
    original = pos == null ? player.getOffhandItem() : ItemStack.EMPTY;
    sample = pos == null ? original.copy() : new ItemStack(block.asItem());
    material = sample.isEmpty() ? "block/" + ForgeRegistries.BLOCKS.getKey(block)
        : "item/" + ForgeRegistries.ITEMS.getKey(sample.getItem());
    started = level.getGameTime();
    mask = Librum.recall(player, material);
  }

  static void start(ServerPlayer player, BlockHitResult hit) {
    var scan = new OculusScan(player, hit);
    active.put(player, scan);
    scan.sync(player);
  }
  private void sync(ServerPlayer player) { LuminaNetwork.oculus(player, new View(true,pos,started,mask)); }

  private boolean focused(ServerPlayer player) {
    if (!player.isAlive() || player.serverLevel() != level || !player.isUsingItem() ||
        player.getUsedItemHand() != InteractionHand.MAIN_HAND || player.getUseItem() != instrument ||
        player.getMainHandItem() != instrument) return false;
    if (pos == null) return player.getOffhandItem() == original && !original.isEmpty()
        && ItemStack.isSameItemSameTags(original, sample);
    var hit = OculusItem.focusedBlock(player);
    return hit != null && pos.equals(hit.getBlockPos()) && level.getBlockState(pos).is(block);
  }

  static void clear(ServerPlayer player) {
    if (active.remove(player) != null) LuminaNetwork.oculus(player, LOWERED);
  }

  @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent event) {
    if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;
    var scan = active.get(player);
    if (scan == null) return;
    if (!scan.focused(player)) { clear(player); return; }
    if (scan.mask < 0 && scan.level.getGameTime() - scan.started >= DURATION) {
      var profile = scan.block == null ? SpectraProfiles.lookup(scan.sample) : SpectraProfiles.lookup(scan.block);
      scan.mask = Librum.discover(player, scan.material, profile);
      scan.sync(player);
    }
  }
  @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
    if (event.getEntity() instanceof ServerPlayer player) active.remove(player);
  }
}

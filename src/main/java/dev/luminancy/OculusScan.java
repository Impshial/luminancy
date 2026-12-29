package dev.luminancy;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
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
  // Deployment belongs to this wearing session, never to an item in storage.
  private static final Map<ServerPlayer, ItemStack> deployed = new WeakHashMap<>();
  // A negative mask means scanning. Zero is a completed discovery with no Spectra.
  public record View(boolean raised, BlockPos target, long started, int mask, int[] amounts) {
    public View(boolean r,BlockPos p,long t,int m){this(r,p,t,m,new int[0]);}
    public void write(FriendlyByteBuf b) {
      b.writeBoolean(raised);
      if (raised) { b.writeNullable(target, FriendlyByteBuf::writeBlockPos); b.writeLong(started); b.writeInt(mask); b.writeVarIntArray(amounts); }
    }
    public static View read(FriendlyByteBuf b) {
      return b.readBoolean() ? new View(true,b.readNullable(FriendlyByteBuf::readBlockPos),b.readLong(),b.readInt(),b.readVarIntArray(8)) : LOWERED;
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
    stow(player);
    focus(player, hit);
  }

  private static void focus(ServerPlayer player, BlockHitResult hit) {
    if (hit == null && player.getOffhandItem().isEmpty()) { clear(player); return; }
    var scan = new OculusScan(player, hit);
    active.put(player, scan);
    if(scan.mask>=0)GuideProgress.mark(player,scan.block==null?"offhand":"block");
    scan.sync(player);
  }
  private void sync(ServerPlayer player) {
    var row=LibrumCatalog.row(Librum.records(player),material);
    var amounts=new int[8];
    row.verified().forEach((c,n)->amounts[c.ordinal()]=n);
    LuminaNetwork.oculus(player,new View(true,pos,started,mask,amounts));
  }
  static void changed(ServerPlayer player){
    var scan=active.get(player);
    if(scan!=null){scan.mask=Librum.recall(player,scan.material);scan.sync(player);}
  }

  private boolean focused(ServerPlayer player, BlockHitResult hit) {
    if (player.serverLevel() != level) return false;
    if (pos == null) return hit == null && player.getOffhandItem() == original && !original.isEmpty()
        && ItemStack.isSameItemSameTags(original, sample);
    return hit != null && pos.equals(hit.getBlockPos()) && level.getBlockState(pos).is(block);
  }

  static void toggle(ServerPlayer player) {
    if (deployed.containsKey(player)) { stow(player); return; }
    var hat = player.getItemBySlot(EquipmentSlot.HEAD);
    if (!player.isAlive() || player.isSpectator() || player.containerMenu != player.inventoryMenu
        || !VestmentItem.hasLens(hat) || player.getUseItem().is(Luminancy.OCULUS.get())) return;
    clear(player);
    deployed.put(player, hat);
    LuminaNetwork.hatPose(player, true);
  }

  private static void stow(ServerPlayer player) {
    if (deployed.remove(player) != null) {
      clear(player);
      LuminaNetwork.hatPose(player, false);
    }
  }

  static void clear(ServerPlayer player) {
    if (active.remove(player) != null) LuminaNetwork.oculus(player, LOWERED);
  }

  @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent event) {
    if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;
    var scan = active.get(player);
    var hat = deployed.get(player);
    if (hat != null) {
      if (!player.isAlive() || player.isSpectator() || player.getItemBySlot(EquipmentSlot.HEAD) != hat
          || !VestmentItem.hasLens(hat)) { stow(player); return; }
    } else if (!player.isUsingItem() || player.getUsedItemHand() != InteractionHand.MAIN_HAND
        || !player.getUseItem().is(Luminancy.OCULUS.get()) || player.getUseItem() != player.getMainHandItem()
        || !player.isAlive() || player.isSpectator()) {
      if (scan != null) clear(player);
      return;
    }
    // A raised lens can be looking at empty space. Keep checking for a target in either mode.
    var hit = OculusItem.focusedBlock(player);
    if (scan == null || (hat == null && scan.instrument != player.getUseItem()) || !scan.focused(player, hit)) {
      focus(player, hit);
      return;
    }
    if (scan.mask < 0 && scan.level.getGameTime() - scan.started >= DURATION) {
      var profile = scan.block == null ? SpectraProfiles.lookup(scan.sample) : SpectraProfiles.lookup(scan.block);
      GuideProgress.mark(player,scan.block==null?"offhand":"block");
      scan.mask = Librum.discover(player, scan.material, profile);
      scan.sync(player);
    }
  }
  @SubscribeEvent public static void track(PlayerEvent.StartTracking event) {
    if (event.getEntity() instanceof ServerPlayer viewer && event.getTarget() instanceof ServerPlayer wearer
        && deployed.containsKey(wearer)) LuminaNetwork.syncHat(viewer, wearer);
  }
  @SubscribeEvent public static void travel(PlayerEvent.PlayerChangedDimensionEvent event) {
    if (event.getEntity() instanceof ServerPlayer player) { stow(player); clear(player); }
  }
  @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
    if (event.getEntity() instanceof ServerPlayer player) { active.remove(player); deployed.remove(player); }
  }
}

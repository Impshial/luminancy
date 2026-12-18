package dev.luminancy;

import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.inventory.LecternMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Luminancy.MOD_ID)
public final class LibrumLectern {
  // Bind each opening to the exact block entity and stack. An identical replacement is a different book.
  private record Reading(UUID opening, WeakReference<LecternBlockEntity> lectern, ItemStack book) {}
  private static final Map<ServerPlayer,Reading> readers = new WeakHashMap<>();

  // LecternBlockEntity.hasBook checks two literal vanilla items, independently of the placement tag.
  public static boolean hasBook(boolean vanilla, LecternBlockEntity lectern) {
    return vanilla || lectern.getBlockState().is(Blocks.LECTERN) && lectern.getBook().getItem() instanceof LibrumItem;
  }

  @SubscribeEvent(priority = EventPriority.LOWEST)
  public static void read(PlayerInteractEvent.RightClickBlock event) {
    var level = event.getLevel();
    var pos = event.getPos();
    var state = level.getBlockState(pos);
    if (!state.is(Blocks.LECTERN)) return;
    if (event.getUseBlock() == Event.Result.DENY
        || (!state.getValue(LecternBlock.HAS_BOOK) && event.getUseItem() == Event.Result.DENY)) {
      if (event.getItemStack().is(Luminancy.LIBRUM.get())) {
        event.setCancellationResult(InteractionResult.FAIL);
        event.setCanceled(true);
      }
      return;
    }
    // The client already consumes a normal occupied-lectern click. Only the server knows its contents.
    if (!(event.getEntity() instanceof ServerPlayer player) || !state.getValue(LecternBlock.HAS_BOOK)
        || !(level.getBlockEntity(pos) instanceof LecternBlockEntity lectern)
        || !lectern.getBook().is(Luminancy.LIBRUM.get())) return;
    // Match Forge's block-use bypass so the empty main hand cannot also open an offhand click.
    if (event.getUseBlock() != Event.Result.ALLOW && player.isSecondaryUseActive()
        && (!player.getMainHandItem().isEmpty() || !player.getOffhandItem().isEmpty())
        && !(player.getMainHandItem().doesSneakBypassUse(level,pos,player)
            && player.getOffhandItem().doesSneakBypassUse(level,pos,player))
        && !event.getItemStack().is(Luminancy.LIBRUM.get())) return;
    event.setCancellationResult(InteractionResult.CONSUME);
    event.setCanceled(true);
    if (!player.isAlive() || !player.canReach(pos,0) || !level.mayInteract(player,pos)
        || player.containerMenu != player.inventoryMenu) return;
    player.awardStat(Stats.INTERACT_WITH_LECTERN);
    LuminaNetwork.openLibrum(player, lectern);
  }

  static boolean begin(ServerPlayer player, UUID opening, LecternBlockEntity lectern) {
    readers.remove(player);
    if (lectern == null || !player.mayBuild() || player.isSpectator()) return false;
    readers.put(player, new Reading(opening, new WeakReference<>(lectern), lectern.getBook()));
    return true;
  }

  static void finish(ServerPlayer player, UUID opening, boolean take) {
    var reading = readers.get(player);
    if (reading == null || !reading.opening.equals(opening)) return;
    readers.remove(player);
    if (!take || !player.isAlive() || player.isSpectator() || !player.mayBuild()
        || player.containerMenu != player.inventoryMenu) return;
    var lectern = reading.lectern.get();
    var level = player.serverLevel();
    if (lectern == null || lectern.isRemoved() || lectern.getLevel() != level) return;
    var pos = lectern.getBlockPos();
    if (!level.hasChunkAt(pos) || !player.canReach(pos,0) || !level.mayInteract(player,pos)
        || !LuminaHooks.get().canProcess(level,pos,player.getUUID()) || level.getBlockEntity(pos) != lectern) return;
    var state = level.getBlockState(pos);
    if (!state.is(Blocks.LECTERN) || !state.getValue(LecternBlock.HAS_BOOK)
        || lectern.getBook() != reading.book || !reading.book.is(Luminancy.LIBRUM.get())) return;

    // Use vanilla's server-side Take Book action. Never open the vanilla reader or change its page.
    var menu = lectern.createMenu(0, player.getInventory(), player);
    if (menu.stillValid(player)) menu.clickMenuButton(player, LecternMenu.BUTTON_TAKE_BOOK);
  }

  @SubscribeEvent public static void travel(PlayerEvent.PlayerChangedDimensionEvent event) {
    if (event.getEntity() instanceof ServerPlayer player) readers.remove(player);
  }

  @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
    if (event.getEntity() instanceof ServerPlayer player) readers.remove(player);
  }
}

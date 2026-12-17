package dev.luminancy;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Luminancy.MOD_ID)
public final class LibrumItem extends Item {
  LibrumItem() { super(new Properties().stacksTo(1)); }

  // Forge fires this from ResultSlot after a successful take, including quick moves.
  @SubscribeEvent public static void crafted(PlayerEvent.ItemCraftedEvent event) {
    if (event.getEntity() instanceof ServerPlayer player && event.getCrafting().is(Luminancy.LIBRUM.get()))
      Librum.unlock(player);
  }

  @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
    if (player instanceof ServerPlayer server) LuminaNetwork.openLibrum(server);
    return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
  }

  @Override public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
    var player = context.getPlayer();
    if (player == null) return InteractionResult.PASS;
    return use(context.getLevel(), player, context.getHand()).getResult();
  }
}

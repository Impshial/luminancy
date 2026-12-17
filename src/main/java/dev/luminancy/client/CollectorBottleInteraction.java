package dev.luminancy.client;

import dev.luminancy.*;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Forward a click on the floating bottle through the ordinary, server-checked block interaction. */
@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID, value=Dist.CLIENT)
public final class CollectorBottleInteraction {
  private static java.util.function.BooleanSupplier suspended = () -> false;

  public static void suspendWhile(java.util.function.BooleanSupplier condition) {
    suspended = condition;
  }

  @SubscribeEvent
  public static void use(InputEvent.InteractionKeyMappingTriggered event) {
    var mc=Minecraft.getInstance();
    if (!event.isUseItem() || event.getHand()!=InteractionHand.MAIN_HAND || mc.player==null
        || mc.player.getMainHandItem().is(Luminancy.OCULUS.get())
        || mc.player.getMainHandItem().is(Luminancy.LIBRUM.get())
        || mc.gameMode==null || mc.screen!=null || mc.player.isShiftKeyDown()
        || mc.player.isSpectator() || suspended.getAsBoolean()) return;
    var pos=LuminallTankBlock.bottleTarget(mc.player);
    if (pos==null) return;
    // The item floats in the air cell above the Collector; vanilla block raycasting may miss it.
    // Use the Collector's block position so vanilla validates reach and protection on the server.
    event.setCanceled(true); event.setSwingHand(false);
    var hit=new BlockHitResult(Vec3.atCenterOf(pos).add(0,.85,0),Direction.UP,pos,false);
    if (mc.gameMode.useItemOn(mc.player,InteractionHand.MAIN_HAND,hit).consumesAction())
      mc.player.swing(InteractionHand.MAIN_HAND);
  }
}

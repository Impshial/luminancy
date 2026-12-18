package dev.luminancy.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.luminancy.LibrumCatalog;
import dev.luminancy.LibrumSnapshot;
import dev.luminancy.LuminaNetwork;
import dev.luminancy.Luminancy;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = Luminancy.MOD_ID, value = Dist.CLIENT)
public final class LibrumClient {
  private static final KeyMapping OPEN = new KeyMapping("key.luminancy.librum", KeyConflictContext.IN_GAME,
      InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, "key.categories.luminancy");
  private static UUID opening;
  private static final List<LibrumCatalog.Discovery> pending = new ArrayList<>();

  @Mod.EventBusSubscriber(modid = Luminancy.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
  public static final class Keys {
    @SubscribeEvent public static void register(RegisterKeyMappingsEvent event) { event.register(OPEN); }
  }

  @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event) {
    if (event.phase != TickEvent.Phase.END) return;
    var mc = Minecraft.getInstance();
    while (OPEN.consumeClick()) {
      if (mc.screen == null && mc.player != null && mc.getOverlay() == null && opening == null)
        LuminaNetwork.requestLibrum();
    }
  }

  public static void receive(LibrumSnapshot packet) {
    var mc = Minecraft.getInstance();
    if (mc.player == null || mc.level == null || mc.screen != null) return;
    if (packet.offset() == 0) {
      pending.clear();
      opening = packet.opening();
    }
    if (!packet.opening().equals(opening) || packet.offset() != pending.size()) return;
    pending.addAll(packet.rows());
    if (packet.last()) {
      var screen = new LibrumScreen(List.copyOf(pending), packet.canTake() ? packet.opening() : null);
      clear();
      mc.setScreen(screen);
    }
  }

  private static void clear() {
    opening = null;
    pending.clear();
  }

  @SubscribeEvent public static void screen(ScreenEvent.Opening event) { clear(); }
  @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { clear(); }
  @SubscribeEvent public static void unload(LevelEvent.Unload event) {
    if (event.getLevel().isClientSide()) clear();
  }
}

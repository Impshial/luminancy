package dev.luminancy.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.luminancy.Luminancy;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID, value=Dist.CLIENT, bus=Mod.EventBusSubscriber.Bus.MOD)
public final class LuminancyKeys {
  static final KeyMapping GUILD = mapping("guild", GLFW.GLFW_KEY_G);
  static final KeyMapping WHEEL = mapping("imbuement_wheel", GLFW.GLFW_KEY_V);
  static final KeyMapping LIBRUM = mapping("librum", GLFW.GLFW_KEY_K);
  static final KeyMapping HAT_LENS = mapping("hat_lens", GLFW.GLFW_KEY_I);

  private static KeyMapping mapping(String name, int key) {
    return new KeyMapping("key.luminancy." + name, KeyConflictContext.IN_GAME,
        InputConstants.Type.KEYSYM, key, "key.categories.luminancy");
  }

  // Forge 1.20.1 omits the enclosing class when naming handlers for nested subscribers.
  @SubscribeEvent public static void register(RegisterKeyMappingsEvent event) {
    event.register(GUILD);
    event.register(WHEEL);
    event.register(LIBRUM);
    event.register(HAT_LENS);
  }
}

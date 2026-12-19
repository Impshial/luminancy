package dev.luminancy.client;

import dev.luminancy.*;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.world.item.DyeColor;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID, bus=Mod.EventBusSubscriber.Bus.MOD, value=Dist.CLIENT)
public final class TailoringClient {
  private TailoringClient() {}

  @SubscribeEvent public static void setup(FMLClientSetupEvent event) {
    event.enqueueWork(() -> {
      MenuScreens.register(VestmentsBench.MENU.get(), BenchScreen::new);
      for (var garment : Garment.values())
        ItemProperties.register(garment.item(), Luminancy.id("tailored"),
            (stack, level, player, seed) -> stack.getTagElement("Cloth") == null ? 0 : 1);
    });
  }

  static int tint(DyeColor color) {
    if (color == null) return 0xffffff;
    return switch (color) {
      case WHITE -> 0xfffefa;
      case LIGHT_GRAY -> 0xb1b2b0;
      case GRAY -> 0x5a606b;
      case BLACK -> 0x282634;
      case BROWN -> 0x91613d;
      case RED -> 0xcf2832;
      case ORANGE -> 0xff8325;
      case YELLOW -> 0xffdf32;
      case LIME -> 0x86da21;
      case GREEN -> 0x448735;
      case CYAN -> 0x1ca3a8;
      case LIGHT_BLUE -> 0x59c5fc;
      case BLUE -> 0x4052d6;
      case PURPLE -> 0x9632c6;
      case MAGENTA -> 0xdb45be;
      case PINK -> 0xff80af;
    };
  }

  @SubscribeEvent public static void items(RegisterColorHandlersEvent.Item event) {
    for (var garment : Garment.values()) {
      event.register((stack, layer) -> layer > 0 && layer <= garment.rows.size()
          ? tint(garment.rows.get(layer-1).color(stack)) : -1, garment.item());
    }
    event.register((stack, layer) -> tint(VestmentsBench.color(stack)), VestmentsBench.ITEM.get());
  }

  @SubscribeEvent public static void blocks(RegisterColorHandlersEvent.Block event) {
    event.register((state, level, pos, layer) -> tint(state.getValue(VestmentsBench.COLOR)), VestmentsBench.BLOCK.get());
  }
}

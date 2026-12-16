package dev.luminancy;

import java.util.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.*;

public final class Optics {
  public enum Kind {
    RESONATOR, SPLITTER, MIRROR, SPECTRA_COLLECTOR;
    public String id() { return name().toLowerCase(Locale.ROOT); }
  }
  public enum Color {
    WHITE(0xffffff), RED(0xff465e), ORANGE(0xff912d), YELLOW(0xffe158), GREEN(0x50f298),
    CYAN(0x26e8ff), BLUE(0x4084ff), VIOLET(0xbf75ff);
    public final int rgb;
    Color(int rgb){this.rgb=rgb;}
    public net.minecraft.network.chat.Component spectrumName(){
      return net.minecraft.network.chat.Component.translatable("luminancy.spectra."+id());
    }
    public static Color stored(String name){
      if("indigo".equalsIgnoreCase(name))return CYAN;
      for(var c:values())if(c!=WHITE && c.name().equalsIgnoreCase(name))return c;
      return null;
    }
    public String id() { return name().toLowerCase(Locale.ROOT); }
  }
  public static final RegistryObject<Block> PLATFORM = Luminancy.BLOCKS.register("platform",
      PedestalBlock::new);
  public static final Map<Kind, RegistryObject<OpticBlock>> DEVICES = new EnumMap<>(Kind.class);
  public static final Map<Color, RegistryObject<Item>> LENSES = new EnumMap<>(Color.class);
  public static final RegistryObject<Item> DAMPENER = Luminancy.ITEMS.register("dampener", () -> new Item(new Item.Properties()));
  private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, Luminancy.MOD_ID);
  public static final RegistryObject<MenuType<OpticMenu>> MENU = MENUS.register("optic", () -> IForgeMenuType.create(OpticMenu::new));
  public static final RegistryObject<BlockEntityType<OpticDevice>> ENTITY = Luminancy.BES.register("optic_device",
      () -> BlockEntityType.Builder.of(OpticDevice::new, DEVICES.values().stream().map(RegistryObject::get).toArray(Block[]::new)).build(null));

  static void register(IEventBus bus) {
    Luminancy.ITEMS.register("platform", () -> new BlockItem(PLATFORM.get(), new Item.Properties()));
    for (Kind kind : Kind.values()) {
      var block = Luminancy.BLOCKS.register(kind.id(), () -> new OpticBlock(kind));
      DEVICES.put(kind, block);
      Luminancy.ITEMS.register(kind.id(), () -> kind == Kind.SPECTRA_COLLECTOR
          ? new SpectraCollectorItem(block.get()) : new OpticMountItem(block.get()));
    }
    for (Color color : Color.values()) LENSES.put(color,
        Luminancy.ITEMS.register(color.id() + "_focal_lens", () -> new Item(new Item.Properties())));
    MENUS.register(bus);
  }

  public static Color lens(ItemStack stack) {
    if (!stack.isEmpty()) for (var entry : LENSES.entrySet()) if (stack.is(entry.getValue().get())) return entry.getKey();
    return null;
  }
}

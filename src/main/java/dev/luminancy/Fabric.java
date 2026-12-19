package dev.luminancy;

import java.util.EnumMap;
import net.minecraft.world.item.*;
import net.minecraftforge.registries.RegistryObject;

/** The old uncolored stack remains usable as the original green cloth. */
public final class Fabric extends Item {
  private static final EnumMap<DyeColor, RegistryObject<Fabric>> RAW = new EnumMap<>(DyeColor.class);
  private static final EnumMap<DyeColor, RegistryObject<Fabric>> INFUSED = new EnumMap<>(DyeColor.class);
  public final DyeColor color;
  public final boolean infused;

  private Fabric(DyeColor color, boolean infused) {
    super(new Properties());
    this.color = color;
    this.infused = infused;
  }

  static void register() {
    for (DyeColor color : DyeColor.values()) {
      RAW.put(color, Luminancy.ITEMS.register(color.getName() + "_fabric", () -> new Fabric(color, false)));
      INFUSED.put(color, Luminancy.ITEMS.register(color.getName() + "_infused_fabric", () -> new Fabric(color, true)));
    }
  }

  public static Fabric item(DyeColor color, boolean infused) {
    return (infused ? INFUSED : RAW).get(color).get();
  }

  public static DyeColor infusedColor(ItemStack stack) {
    if (stack.is(Luminancy.INFUSED_FABRIC.get())) return DyeColor.GREEN;
    return stack.getItem() instanceof Fabric f && f.infused ? f.color : null;
  }

  // Only called on saved corners. Never accept fresh wool for infusion.
  static ItemStack restore(ItemStack stack) {
    var id = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(stack.getItem());
    if (id == null || !id.getNamespace().equals("minecraft") || !id.getPath().endsWith("_wool")) return stack;
    for (DyeColor dye : DyeColor.values()) {
      if (!id.getPath().equals(dye.getName() + "_wool")) continue;
      ItemStack cloth = new ItemStack(item(dye, false), stack.getCount());
      if (stack.hasTag()) cloth.setTag(stack.getTag().copy());
      return cloth;
    }
    return stack;
  }
}

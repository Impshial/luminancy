package dev.luminancy;

import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.*;
import static dev.luminancy.Garment.Region.*;

public enum Garment {
  HAT(Luminancy.HAT, SpectraEquipment.MECHANICAL_SOCKET, 1, true, CROWN, BRIM),
  ROBES(Luminancy.ROBES, Luminancy.LUMINA_CORE, 1, true, TORSO, SHOULDER_MANTLE, SLEEVES, LOWER_ROBES),
  LEGGINGS(Luminancy.LEGGINGS, () -> Items.LEATHER, 2, true, LEGS, WAISTBAND),
  BOOTS(Luminancy.BOOTS, () -> Items.LEATHER, 2, false, BODY, CUFFS);

  public enum Region {
    CROWN(4), BRIM(2), TORSO(3), SHOULDER_MANTLE(2), SLEEVES(2), LOWER_ROBES(2),
    LEGS(4), WAISTBAND(2), BODY(2), CUFFS(2);
    public final int count;
    final String id = name().toLowerCase(Locale.ROOT);
    Region(int count) { this.count = count; }
    public Component label() { return Component.translatable("luminancy.bench." + id); }

    public DyeColor color(ItemStack garment) {
      var tag = garment.getTagElement("Cloth");
      return tag == null ? null : DyeColor.byName(tag.getString(id), null);
    }
  }

  private final Supplier<VestmentItem> clothing;
  private final Supplier<Item> material;
  public final int count;
  public final boolean gold;
  public final java.util.List<Region> rows;
  Garment(Supplier<VestmentItem> clothing, Supplier<Item> material, int count, boolean gold, Region... rows) {
    this.clothing = clothing;
    this.material = material;
    this.count = count;
    this.gold = gold;
    this.rows = java.util.List.of(rows);
  }

  public VestmentItem item() { return clothing.get(); }
  public EquipmentSlot slot() { return item().getEquipmentSlot(); }
  public Item material() { return material.get(); }
  public boolean accepts(ItemStack stack) {
    return stack.is(material()) || (gold && stack.is(Items.GOLD_INGOT));
  }

  // Each row is a separate payment even when adjacent rows use the same color.
  public ItemStack preview(Container input) {
    var stack = new ItemStack(item());
    for (int i = 0; i < rows.size(); i++) {
      var color = Fabric.infusedColor(input.getItem(2 + i));
      if (color != null) stack.getOrCreateTagElement("Cloth").putString(rows.get(i).id, color.getName());
    }
    return stack;
  }

  int[] payment(Container input) {
    int[] costs = new int[6];
    int left = count, ingots = gold ? 1 : 0;
    for (int i = 0; i < 2; i++) {
      var stack = input.getItem(i);
      if (stack.isEmpty()) continue;
      if (stack.is(material())) {
        costs[i] = Math.min(left, stack.getCount());
        left -= costs[i];
      } else if (gold && stack.is(Items.GOLD_INGOT)) {
        costs[i] = ingots;
        ingots = 0;
      } else return null;
    }
    if (left != 0 || ingots != 0) return null;
    for (int i = 0; i < rows.size(); i++) {
      var stack = input.getItem(2 + i);
      if (Fabric.infusedColor(stack) == null || stack.getCount() < rows.get(i).count) return null;
      costs[2 + i] = rows.get(i).count;
    }
    return costs;
  }
}

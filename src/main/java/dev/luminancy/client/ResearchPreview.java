package dev.luminancy.client;

import dev.luminancy.Imbuement;
import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/** Research categories and globally learned Imbuements. */
final class ResearchPreview {
  enum Category {
    ALL, TOOLS, WEAPONS, ARMOR;
    Component label() { return labelFor(name().toLowerCase(Locale.ROOT)); }
  }

  record Entry(String name, Item icon, Category category, List<Imbuement> readable) {
    Component label() { return labelFor(name); }
  }

  private static Component labelFor(String key) {
    return Component.translatable("luminancy.librum." + key);
  }

  static final List<Entry> ITEMS = List.of(
      new Entry("pickaxe", Items.DIAMOND_PICKAXE, Category.TOOLS, Imbuement.Family.PICKAXE.choices),
      new Entry("axe", Items.DIAMOND_AXE, Category.TOOLS, Imbuement.Family.AXE.choices),
      new Entry("shovel", Items.DIAMOND_SHOVEL, Category.TOOLS, Imbuement.Family.SHOVEL.choices),
      new Entry("hoe", Items.DIAMOND_HOE, Category.TOOLS, Imbuement.Family.HOE.choices),
      new Entry("sword", Items.DIAMOND_SWORD, Category.WEAPONS, Imbuement.Family.SWORD.choices),
      new Entry("helmet", Items.IRON_HELMET, Category.ARMOR, List.of()),
      new Entry("chestplate", Items.DIAMOND_CHESTPLATE, Category.ARMOR, List.of()),
      new Entry("fishing_rod", Items.FISHING_ROD, Category.TOOLS, List.of()),
      new Entry("bow", Items.BOW, Category.WEAPONS, List.of()));

  static List<Entry> matching(String query, Category category) {
    String search = query.strip().toLowerCase(Locale.ROOT);
    return ITEMS.stream().filter(item -> category == Category.ALL || item.category == category)
        .filter(item -> item.label().getString().toLowerCase(Locale.ROOT).contains(search)).toList();
  }

  private ResearchPreview() {}
}

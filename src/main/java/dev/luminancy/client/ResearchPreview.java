package dev.luminancy.client;

import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/** Examples used only by the Research spread. No recipes, packets or player state. */
final class ResearchPreview {
  enum Category {
    ALL, TOOLS, WEAPONS, ARMOR;
    Component label() { return labelFor(name().toLowerCase(Locale.ROOT)); }
  }

  record Cost(int rgb, int units) {}
  record Card(String name, List<Cost> costs, Item catalyst) {}
  record Entry(String name, Item icon, Category category, List<Card> readable) {
    Component label() { return labelFor(name); }
  }

  private static Component labelFor(String key) {
    return Component.translatable("luminancy.librum." + key);
  }

  static final List<Entry> ITEMS = List.of(
      new Entry("pickaxe", Items.DIAMOND_PICKAXE, Category.TOOLS, List.of(
          new Card("excavation", List.of(new Cost(0x443eff, 24), new Cost(0xff8918, 16),
              new Cost(0x40e935, 8), new Cost(0xc62aff, 4)), Items.SUGAR),
          new Card("magnetism", List.of(new Cost(0x5427ff, 16), new Cost(0xf31013, 8),
              new Cost(0xffcc02, 4)), Items.REDSTONE))),
      new Entry("sword", Items.DIAMOND_SWORD, Category.WEAPONS, List.of()),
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

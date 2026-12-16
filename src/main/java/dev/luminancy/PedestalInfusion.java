package dev.luminancy;

import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.world.item.*;

/** One input, one output. All payments use thirds of a Lumina. */
public enum PedestalInfusion {
  SHARD(Luminancy.LUMITE_SHARD, Luminancy.INFUSED_LUMITE, LumiteShardItem.COST),
  DUST(() -> Items.GLOWSTONE_DUST, Luminancy.INFUSED_DUST, 10),
  GLOWSTONE(() -> Items.GLOWSTONE, () -> Luminancy.INFUSED_GLOWSTONE.get().asItem(), 40),
  OBSIDIAN(() -> Items.OBSIDIAN, () -> Items.CRYING_OBSIDIAN, 400);

  private static final PedestalInfusion[] RECIPES = values();
  private static final String PARTIAL = "LuminancyInfusion";
  private final Supplier<Item> input, output;
  public final int costThirds;

  PedestalInfusion(Supplier<Item> input, Supplier<Item> output, int lumina) {
    this.input = input;
    this.output = output;
    this.costThirds = lumina * 3;
  }

  public static PedestalInfusion forInput(ItemStack stack) {
    if (stack.isEmpty()) return null;
    for (var recipe : RECIPES) if (stack.is(recipe.input.get())) return recipe;
    return null;
  }

  public static boolean isOutput(ItemStack stack) {
    if (stack.isEmpty()) return false;
    for (var recipe : RECIPES) if (stack.is(recipe.output.get())) return true;
    return false;
  }

  static ItemStack departing(ItemStack stored) {
    var copy = stored.copy();
    var recipe = forInput(copy);
    if (recipe != null) copy.removeTagKey(recipe == SHARD ? "LuminaPaidThirds" : PARTIAL);
    return copy;
  }

  public Item outputItem() {
    return output.get();
  }

  public int paid(ItemStack stack) {
    if (this == SHARD) return LumiteShardItem.paid(stack);
    var tag = stack.getTagElement(PARTIAL);
    if (tag == null || !tag.hasUUID("Unit") || !name().equals(tag.getString("Recipe"))) return 0;
    return Math.max(0, Math.min(costThirds - 1, tag.getInt("PaidThirds")));
  }

  ItemStack payThird(ItemStack single) {
    if (this == SHARD) return LumiteShardItem.charge(single, 1);
    int next = paid(single) + 1;
    if (next == costThirds) return new ItemStack(output.get());
    var tag = single.getOrCreateTagElement(PARTIAL);
    // Distinct interrupted vanilla inputs cannot stack even at the same charge.
    if (next == 1) {
      tag.putUUID("Unit", UUID.randomUUID());
      tag.putString("Recipe", name());
    }
    tag.putInt("PaidThirds", next);
    return single;
  }
}

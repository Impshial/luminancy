package dev.luminancy;

import java.util.UUID;
import java.util.function.Supplier;
import java.util.function.Predicate;
import net.minecraft.world.item.*;

/** One input, one output. All payments use thirds of a Lumina. */
public enum PedestalInfusion {
  SHARD(s -> s.is(Luminancy.LUMITE_SHARD.get()), Luminancy.INFUSED_LUMITE, LumiteShardItem.COST),
  DUST(s -> s.is(Items.GLOWSTONE_DUST), Luminancy.INFUSED_DUST, 10),
  GLOWSTONE(s -> s.is(Items.GLOWSTONE), () -> Luminancy.INFUSED_GLOWSTONE.get().asItem(), 40),
  OBSIDIAN(s -> s.is(Items.OBSIDIAN), () -> Items.CRYING_OBSIDIAN, 400),
  APPLE(s -> s.is(Items.APPLE), Wildlife.APPLE, 50),
  ANTLER(s -> s.is(Wildlife.ANTLER.get()), Wildlife.INFUSED_ANTLER, 50),
  STEEL(s -> s.is(Industry.STEEL_TAG), Industry.INFUSED_STEEL, 50),
  FABRIC(s -> s.getItem() instanceof Fabric f && !f.infused, Luminancy.INFUSED_FABRIC, 10);

  private static final PedestalInfusion[] RECIPES = values();
  private static final String PARTIAL = "LuminancyInfusion";
  private final Predicate<ItemStack> input;
  private final Supplier<Item> output;
  public final int costThirds;

  PedestalInfusion(Predicate<ItemStack> input, Supplier<Item> output, int lumina) {
    this.input = input;
    this.output = output;
    this.costThirds = lumina * 3;
  }

  public static PedestalInfusion forInput(ItemStack stack) {
    if (stack.isEmpty()) return null;
    for (var recipe : RECIPES) if (recipe.input.test(stack)) return recipe;
    return null;
  }

  public static boolean isOutput(ItemStack stack) {
    if (stack.isEmpty()) return false;
    if (Fabric.infusedColor(stack) != null) return true;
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

  public Item outputItem(ItemStack input) {
    return this == FABRIC && input.getItem() instanceof Fabric f ? Fabric.item(f.color, true) : output.get();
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
    if (next == costThirds) return new ItemStack(outputItem(single));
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

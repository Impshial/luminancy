package dev.luminancy;

import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraftforge.common.ForgeHooks;

/** A reversible eighth of the parent fuel; never tagged as a whole coal ingredient. */
public final class FuelPieceItem extends Item {
  private final Item parent;

  public static String canonical(String id) {
    return switch (id) {
      case "luminancy_automatons:coal_piece" -> "luminancy:coal_piece";
      case "luminancy_automatons:charcoal_piece" -> "luminancy:charcoal_piece";
      default -> id;
    };
  }

  // Nested inventories and player data can still carry a literal legacy ID after Forge remaps.
  public static void migrate(net.minecraft.nbt.CompoundTag stack) {
    String id = stack.getString("id");
    String current = canonical(id);
    if (!current.equals(id)) stack.putString("id", current);
  }

  public FuelPieceItem(Item parent) {
    super(new Properties());
    this.parent = parent;
  }

  @Override
  public int getBurnTime(ItemStack stack, RecipeType<?> recipeType) {
    return ForgeHooks.getBurnTime(new ItemStack(parent), recipeType) / 8;
  }
}

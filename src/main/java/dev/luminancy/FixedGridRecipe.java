package dev.luminancy;

import com.google.gson.JsonObject;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;

/** Fixed 3x3 layouts with no mirroring or shifting. */
public final class FixedGridRecipe extends ShapedRecipe {
  private final Serializer serializer;

  private FixedGridRecipe(ShapedRecipe source, Serializer serializer) {
    super(source.getId(),source.getGroup(),source.category(),3,3,
        grid(source),source.getResultItem(RegistryAccess.EMPTY),source.showNotification());
    this.serializer = serializer;
  }
  private static NonNullList<Ingredient> grid(ShapedRecipe source) {
    // Vanilla trims the blank top row of the boots. Restore it for matching and recipe book placement.
    if (source.getWidth() != 3 || source.getHeight() < 2 || source.getHeight() > 3)
      throw new IllegalArgumentException("Expected a 3x3 or bottom-aligned 3x2 recipe");
    var ingredients = source.getIngredients();
    if (ingredients.size() == 9) return ingredients;
    var grid = NonNullList.withSize(9, Ingredient.EMPTY);
    for (int i=0;i<6;i++) grid.set(i+3, ingredients.get(i));
    return grid;
  }
  @Override public boolean matches(CraftingContainer grid, Level level) {
    if (grid.getWidth()!=3 || grid.getHeight()!=3 || getIngredients().size()!=9) return false;
    for (int i=0;i<9;i++) if (!getIngredients().get(i).test(grid.getItem(i))) return false;
    return true;
  }
  @Override public RecipeSerializer<?> getSerializer() { return serializer; }
  public static final class Serializer extends ShapedRecipe.Serializer {
    @Override public ShapedRecipe fromJson(ResourceLocation id, JsonObject json) { return new FixedGridRecipe(super.fromJson(id,json),this); }
    @Override public ShapedRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buffer) { return new FixedGridRecipe(super.fromNetwork(id,buffer),this); }
  }
}

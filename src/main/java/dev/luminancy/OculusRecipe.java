package dev.luminancy;

import com.google.gson.JsonObject;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;

/** The lens and end cap occupy opposite, fixed corners of the crafting table. */
public final class OculusRecipe extends ShapedRecipe {
  private OculusRecipe(ShapedRecipe source) {
    super(source.getId(),source.getGroup(),source.category(),source.getWidth(),source.getHeight(),
        source.getIngredients(),source.getResultItem(RegistryAccess.EMPTY),source.showNotification());
  }
  @Override public boolean matches(CraftingContainer grid, Level level) {
    if (grid.getWidth()!=3 || grid.getHeight()!=3 || getIngredients().size()!=9) return false;
    for (int i=0;i<9;i++) if (!getIngredients().get(i).test(grid.getItem(i))) return false;
    return true;
  }
  @Override public RecipeSerializer<?> getSerializer() { return Luminancy.OCULUS_RECIPE.get(); }
  public static final class Serializer extends ShapedRecipe.Serializer {
    @Override public ShapedRecipe fromJson(ResourceLocation id, JsonObject json) { return new OculusRecipe(super.fromJson(id,json)); }
    @Override public ShapedRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buffer) { return new OculusRecipe(super.fromNetwork(id,buffer)); }
  }
}

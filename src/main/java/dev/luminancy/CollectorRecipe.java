package dev.luminancy;

import com.google.gson.JsonObject;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.*;

/** Use the shaped ingredient, including its custom empty-Reservoir network codec. */
public final class CollectorRecipe extends ShapedRecipe {
  public CollectorRecipe(ShapedRecipe recipe) {
    super(
        recipe.getId(),
        recipe.getGroup(),
        recipe.category(),
        recipe.getWidth(),
        recipe.getHeight(),
        recipe.getIngredients(),
        recipe.getResultItem(net.minecraft.core.RegistryAccess.EMPTY),
        recipe.showNotification());
  }

  @Override
  public RecipeSerializer<?> getSerializer() {
    return SERIALIZER.get();
  }

  public static final net.minecraftforge.registries.RegistryObject<
          RecipeSerializer<CollectorRecipe>>
      SERIALIZER =
          Luminancy.SERIALIZERS.register(
              "collector",
              () ->
                  new RecipeSerializer<>() {
                    private final ShapedRecipe.Serializer shaped = new ShapedRecipe.Serializer();

                    public CollectorRecipe fromJson(ResourceLocation id, JsonObject json) {
                      return new CollectorRecipe(shaped.fromJson(id, json));
                    }

                    public CollectorRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buf) {
                      return new CollectorRecipe(shaped.fromNetwork(id, buf));
                    }

                    public void toNetwork(FriendlyByteBuf buf, CollectorRecipe recipe) {
                      shaped.toNetwork(buf, recipe);
                    }
                  });

  public static void register() {}
}

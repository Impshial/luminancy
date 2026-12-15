package dev.luminancy;

import com.google.gson.JsonObject;
import net.minecraft.core.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.*;

/** Preserve the empty columns for both the shaped matcher and vanilla recipe-book placement. */
public final class CenteredSocketRecipe extends ShapedRecipe {
  private CenteredSocketRecipe(ShapedRecipe r,NonNullList<Ingredient> grid){
    super(r.getId(),r.getGroup(),r.category(),3,3,grid,r.getResultItem(RegistryAccess.EMPTY),r.showNotification());
  }
  @Override public RecipeSerializer<?> getSerializer(){return SpectraEquipment.SOCKET.get();}
  public static final class Serializer extends ShapedRecipe.Serializer {
    @Override public ShapedRecipe fromJson(ResourceLocation id,JsonObject json){
      var r=super.fromJson(id,json);
      if(r.getWidth()!=1||r.getHeight()!=3)throw new com.google.gson.JsonSyntaxException("Expected a vertical socket recipe");
      var grid=NonNullList.withSize(9,Ingredient.EMPTY);
      for(int i=0;i<3;i++)grid.set(1+3*i,r.getIngredients().get(i));
      return new CenteredSocketRecipe(r,grid);
    }
    @Override public ShapedRecipe fromNetwork(ResourceLocation id,FriendlyByteBuf b){
      var r=super.fromNetwork(id,b);return new CenteredSocketRecipe(r,r.getIngredients());
    }
  }
}

package dev.luminancy;

import com.google.gson.JsonObject;
import net.minecraft.core.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;

/** Only this wrapper is registered. The nested pattern never enters the crafting table's recipe list. */
public record ArtisanRecipe(CraftingRecipe pattern, int fluid, Optics.Color color, int units)
    implements Recipe<CraftingContainer> {
  public ArtisanRecipe {
    if (fluid < 1 || fluid > ArtisanBench.CAPACITY || units < 1 || color == null || color == Optics.Color.WHITE
        || !pattern.canCraftInDimensions(3,3) || pattern.getIngredients().size()>9)
      throw new IllegalArgumentException("Invalid Artisan's Bench recipe "+pattern.getId());
  }
  public boolean matches(CraftingContainer grid,Level level){
    if(!pattern.matches(grid,level))return false;
    for(int i=0;i<grid.getContainerSize();i++){
      var s=grid.getItem(i);
      if(s.is(SpectraEquipment.VIAL.get())&&SpectraContents.rawUnits(s)>0)return false;
    }
    return true;}
  public boolean canCraftInDimensions(int w,int h){return pattern.canCraftInDimensions(w,h);}
  public ItemStack assemble(CraftingContainer grid,RegistryAccess registry){
    var result=pattern.assemble(grid,registry);
    if(result.getItem() instanceof net.minecraft.world.item.BlockItem item && item.getBlock() instanceof VestmentsBench){
      for(int i=0;i<grid.getContainerSize();i++){
        var dye=Fabric.infusedColor(grid.getItem(i));
        if(dye!=null)return VestmentsBench.colored(dye);
      }
      return ItemStack.EMPTY;
    }
    return result;}
  public ItemStack getResultItem(RegistryAccess registry){return pattern.getResultItem(registry);}
  public ResourceLocation getId(){return pattern.getId();}
  public RecipeType<?> getType(){return Industry.ARTISAN_TYPE.get();}
  public RecipeSerializer<?> getSerializer(){return Industry.ARTISAN_SERIALIZER.get();}
  public NonNullList<Ingredient> getIngredients(){return pattern.getIngredients();}
  public NonNullList<ItemStack> getRemainingItems(CraftingContainer grid){return pattern.getRemainingItems(grid);}
  public boolean isSpecial(){return true;}
  public int width(){return pattern instanceof ShapedRecipe s?s.getWidth():3;}
  public static final class Serializer implements RecipeSerializer<ArtisanRecipe> {
    public ArtisanRecipe fromJson(ResourceLocation id,JsonObject json){
      CraftingRecipe recipe=json.has("pattern")?RecipeSerializer.SHAPED_RECIPE.fromJson(id,json)
          :RecipeSerializer.SHAPELESS_RECIPE.fromJson(id,json);
      return new ArtisanRecipe(recipe,GsonHelper.getAsInt(json,"luminall"),
          Optics.Color.stored(GsonHelper.getAsString(json,"spectra")),GsonHelper.getAsInt(json,"units"));
    }
    public void toNetwork(FriendlyByteBuf buf,ArtisanRecipe recipe){
      buf.writeVarInt(recipe.fluid).writeEnum(recipe.color).writeVarInt(recipe.units);
      buf.writeBoolean(recipe.pattern instanceof ShapedRecipe);
      if(recipe.pattern instanceof ShapedRecipe s)RecipeSerializer.SHAPED_RECIPE.toNetwork(buf,s);
      else RecipeSerializer.SHAPELESS_RECIPE.toNetwork(buf,(ShapelessRecipe)recipe.pattern);
    }
    public ArtisanRecipe fromNetwork(ResourceLocation id,FriendlyByteBuf buf){
      int mb=buf.readVarInt(); var color=buf.readEnum(Optics.Color.class); int su=buf.readVarInt();
      CraftingRecipe recipe=buf.readBoolean()?RecipeSerializer.SHAPED_RECIPE.fromNetwork(id,buf)
          :RecipeSerializer.SHAPELESS_RECIPE.fromNetwork(id,buf);
      return new ArtisanRecipe(recipe,mb,color,su);
    }
  }
}

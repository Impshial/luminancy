package dev.luminancy;

import com.google.gson.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.Container;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;

/** Counted material requirements. Allocation can move an earlier match to another slot
 * if a later, narrower ingredient needs it. An item can never be paid twice. */
public final class AthanorRecipe implements Recipe<Container> {
  public record Cost(Ingredient item,int count) {}
  final ResourceLocation id;
  final List<Cost> costs;
  final int fluid,units,ticks;
  final Optics.Color color;
  final ItemStack result;
  AthanorRecipe(ResourceLocation id,List<Cost> costs,int fluid,Optics.Color color,int units,int ticks,ItemStack result) {
    if(costs.isEmpty()||costs.size()>384||costs.stream().anyMatch(c->c.count<=0||c.count>384)
        ||costs.stream().mapToInt(Cost::count).sum()>384||fluid<1||fluid>Athanor.MB||units<1||units>Athanor.SU
        ||color==null||color==Optics.Color.WHITE||ticks<1||ticks>32767||result.isEmpty()||result.getCount()>result.getMaxStackSize())
      throw new IllegalArgumentException("Invalid Athanor recipe "+id);
    this.id=id;this.costs=List.copyOf(costs);this.fluid=fluid;this.color=color;this.units=units;this.ticks=ticks;this.result=result;
  }
  public List<Cost> materials() { return costs; }
  public int luminall() { return fluid; }
  public int spectra() { return units; }
  public int duration() { return ticks; }
  public Optics.Color color() { return color; }
  boolean accepts(ItemStack s){return !s.isEmpty()&&costs.stream().anyMatch(c->c.item.test(s));}
  int[] plan(java.util.function.IntFunction<ItemStack> slots) {
    int[] stock=new int[6];
    boolean[][] fits=new boolean[costs.size()][6];
    for(int i=0;i<6;i++){
      var stack=slots.apply(i);stock[i]=stack.getCount();
      for(int c=0;c<costs.size();c++)fits[c][i]=!stack.isEmpty()&&costs.get(c).item.test(stack);
    }
    return Distribution.allocate(stock,fits,costs.stream().mapToInt(Cost::count).toArray());
  }
  @Override public boolean matches(Container input,Level level){return input.getContainerSize()>=6&&plan(input::getItem)!=null;}
  @Override public ItemStack assemble(Container input,RegistryAccess registry){return result.copy();}
  @Override public boolean canCraftInDimensions(int w,int h){return w*h>=6;}
  @Override public ItemStack getResultItem(RegistryAccess registry){return result;}
  @Override public ResourceLocation getId(){return id;}
  @Override public RecipeType<?> getType(){return Industry.TYPE.get();}
  @Override public RecipeSerializer<?> getSerializer(){return Industry.SERIALIZER.get();}
  @Override public boolean isSpecial(){return true;}
  @Override public NonNullList<Ingredient> getIngredients(){
    var list=NonNullList.<Ingredient>create();for(var cost:costs)list.add(cost.item);return list;
  }
  public static final class Serializer implements RecipeSerializer<AthanorRecipe>{
    @Override public AthanorRecipe fromJson(ResourceLocation id,JsonObject obj){
      var costs=new ArrayList<Cost>();
      for(var e:GsonHelper.getAsJsonArray(obj,"ingredients")){
        var c=e.getAsJsonObject();costs.add(new Cost(Ingredient.fromJson(c.get("ingredient")),GsonHelper.getAsInt(c,"count")));
      }
      return new AthanorRecipe(id,costs,GsonHelper.getAsInt(obj,"luminall"),Optics.Color.stored(GsonHelper.getAsString(obj,"spectra")),
          GsonHelper.getAsInt(obj,"units"),GsonHelper.getAsInt(obj,"ticks"),ShapedRecipe.itemStackFromJson(GsonHelper.getAsJsonObject(obj,"result")));
    }
    @Override public AthanorRecipe fromNetwork(ResourceLocation id,FriendlyByteBuf b){
      int n=b.readVarInt();if(n<1||n>384)throw new IllegalArgumentException();
      var costs=new ArrayList<Cost>();for(int i=0;i<n;i++)costs.add(new Cost(Ingredient.fromNetwork(b),b.readVarInt()));
      return new AthanorRecipe(id,costs,b.readVarInt(),b.readEnum(Optics.Color.class),b.readVarInt(),b.readVarInt(),b.readItem());
    }
    @Override public void toNetwork(FriendlyByteBuf b,AthanorRecipe r){
      b.writeVarInt(r.costs.size());
      for(var c:r.costs){c.item.toNetwork(b);b.writeVarInt(c.count);}
      b.writeVarInt(r.fluid).writeEnum(r.color).writeVarInt(r.units).writeVarInt(r.ticks).writeItem(r.result);
    }
  }
}

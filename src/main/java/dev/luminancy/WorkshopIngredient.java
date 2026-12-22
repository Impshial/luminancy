package dev.luminancy;

import com.google.gson.JsonObject;
import java.util.stream.Stream;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.*;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.common.crafting.*;

/** Non-simple ingredients keep Forge's NBT-aware match path in tables and automated crafters. */
public final class WorkshopIngredient extends AbstractIngredient {
  private final boolean potion;
  private static Stream<Ingredient.ItemValue> choices(boolean potion){
    if(!potion)return Stream.of(new Ingredient.ItemValue(new ItemStack(SpectraEquipment.VIAL.get())));
    return BuiltInRegistries.POTION.stream().filter(p->p!=Potions.EMPTY && p!=Potions.WATER)
        .flatMap(p->Stream.of(Items.POTION,Items.SPLASH_POTION,Items.LINGERING_POTION)
            .map(item->new Ingredient.ItemValue(PotionUtils.setPotion(new ItemStack(item),p))));
  }
  private WorkshopIngredient(boolean potion){super(choices(potion));this.potion=potion;}
  @Override public boolean test(ItemStack s){
    if(s==null||s.isEmpty())return false;
    if(!potion)return s.is(SpectraEquipment.VIAL.get())&&SpectraContents.rawUnits(s)==0;
    if(!(s.getItem() instanceof PotionItem))return false;
    var type=PotionUtils.getPotion(s);
    return type!=Potions.EMPTY&&type!=Potions.WATER;
  }
  @Override public boolean isSimple(){return false;}
  private static IIngredientSerializer<WorkshopIngredient> serializer(boolean potion){
    return new IIngredientSerializer<>(){
      public WorkshopIngredient parse(JsonObject json){return new WorkshopIngredient(potion);}
      public WorkshopIngredient parse(FriendlyByteBuf b){return new WorkshopIngredient(potion);}
      public void write(FriendlyByteBuf b,WorkshopIngredient i){}
    };
  }
  private static final IIngredientSerializer<WorkshopIngredient> BREWED=serializer(true),EMPTY=serializer(false);
  static void register(){
    CraftingHelper.register(Luminancy.id("brewed_potion"),BREWED);
    CraftingHelper.register(Luminancy.id("empty_vial"),EMPTY);
  }
  @Override public IIngredientSerializer<? extends Ingredient> getSerializer(){return potion?BREWED:EMPTY;}
  @Override public JsonObject toJson(){
    var json=new JsonObject(); json.addProperty("type","luminancy:"+(potion?"brewed_potion":"empty_vial"));return json;
  }
}

package dev.luminancy;

import com.google.gson.*;
import java.util.stream.Stream;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.common.crafting.*;

public final class SpectraIngredient extends AbstractIngredient {
  private final boolean shard;
  private SpectraIngredient(boolean shard){
    super(Stream.of(new Ingredient.ItemValue(new ItemStack(shard?Luminancy.LUMITE_SHARD.get():SpectraEquipment.CONTAINER.get()))));
    this.shard=shard;
  }
  static boolean raw(ItemStack s){
    return s.is(Luminancy.LUMITE_SHARD.get()) && LumiteShardItem.paid(s)==0;
  }
  @Override public boolean test(ItemStack s){
    return s!=null&&(shard?raw(s):
        s.is(SpectraEquipment.CONTAINER.get())&&SpectraContents.rawUnits(s)==0);
  }
  @Override public boolean isSimple(){return false;}
  private static IIngredientSerializer<SpectraIngredient> serializer(boolean shard){
    return new IIngredientSerializer<>(){
      public SpectraIngredient parse(JsonObject j){return new SpectraIngredient(shard);}
      public SpectraIngredient parse(FriendlyByteBuf b){return new SpectraIngredient(shard);}
      public void write(FriendlyByteBuf b,SpectraIngredient i){}
    };
  }
  private static final IIngredientSerializer<SpectraIngredient> SHARD=serializer(true),EMPTY=serializer(false);
  static void register(){CraftingHelper.register(Luminancy.id("uncharged_shard"),SHARD);CraftingHelper.register(Luminancy.id("empty_spectra_reservoir"),EMPTY);}
  @Override public IIngredientSerializer<? extends Ingredient> getSerializer(){return shard?SHARD:EMPTY;}
  @Override public JsonElement toJson(){var j=new JsonObject();j.addProperty("type","luminancy:"+(shard?"uncharged_shard":"empty_spectra_reservoir"));return j;}
}

package dev.luminancy;

import java.util.*;
import com.google.gson.*;
import net.minecraft.nbt.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.Container;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.ForgeRegistries;

public record MagicRecipe(ResourceLocation id,Kind kind,Rank rank,Spell spell,Map<Item,Integer> items,
    Map<Optics.Color,Integer> spectra,int fluid,int ticks,int lumina,int cooldown,ItemStack result) implements Recipe<Container> {
  public enum Kind { ALCHEMY, LEARN, UPGRADE }
  @Override public boolean matches(Container c,Level l){return false;}
  @Override public boolean isSpecial(){return true;}
  @Override public boolean canCraftInDimensions(int w,int h){return false;}
  @Override public ItemStack assemble(Container c,RegistryAccess a){return result.copy();}
  @Override public ItemStack getResultItem(RegistryAccess a){return result.copy();}
  @Override public ResourceLocation getId(){return id;}
  @Override public RecipeSerializer<?> getSerializer(){return Magic.SERIALIZER.get();}
  @Override public RecipeType<?> getType(){return Magic.TYPE.get();}
  public static List<MagicRecipe> all(Level level,Kind kind){
    return level.getRecipeManager().getAllRecipesFor(Magic.TYPE.get()).stream().filter(r->r.kind==kind)
        .sorted(Comparator.comparing(MagicRecipe::rank).thenComparing(MagicRecipe::id)).toList();
  }
  public String timing(){return seconds(ticks)+" s";}
  public String casting(){return lumina+" Lumina · "+seconds(cooldown)+" s";}
  public static String seconds(int t){return t%20==0?Integer.toString(t/20):Float.toString(t/20f);}
  public int first(){return kind==Kind.ALCHEMY?0:1;}
  public int limit(){return kind==Kind.ALCHEMY?8:7;}
  public int count(Container inv,Item item){
    int n=0;
    for(int i=first();i<limit();i++)if(inv.getItem(i).is(item))n+=inv.getItem(i).getCount();
    return n;
  }
  boolean matchesInputs(Container inv){
    for(int i=first();i<limit();i++){
      var s=inv.getItem(i);
      if(!s.isEmpty()&&!items.containsKey(s.getItem()))return false;
    }
    return items.entrySet().stream().allMatch(e->count(inv,e.getKey())>=e.getValue());
  }
  void consume(Container inv){
    items.forEach((item,n)->{
      for(int i=first();i<limit()&&n>0;i++)if(inv.getItem(i).is(item))n-=inv.removeItem(i,n).getCount();
    });
  }
  public ItemStack output(ItemStack wand){
    return switch(kind){
      case ALCHEMY -> result.copy();
      case UPGRADE -> rank.next().apply(wand);
      case LEARN -> spell.learn(wand);
    };
  }
  public CompoundTag note(){
    var tag=new CompoundTag();
    tag.putString("Rank",rank.name());tag.putInt("Fluid",fluid);tag.putInt("Ticks",ticks);tag.putInt("Lumina",lumina);tag.putInt("Cooldown",cooldown);
    if(spell!=null)tag.putString("Spell",spell.name());
    var in=new ListTag();
    items.forEach((item,n)->in.add(new ItemStack(item,n).save(new CompoundTag())));
    tag.put("Items",in);
    spectra.forEach((c,n)->tag.putInt(c.id(),n));
    tag.put("Result",result.save(new CompoundTag()));
    return tag;
  }
  public static final class Serializer implements RecipeSerializer<MagicRecipe>{
    private static int amount(int v,int max){
      if(v<=0||v>max)throw new JsonSyntaxException("Invalid magic recipe quantity "+v);
      return v;
    }
    private static Item item(String key){
      var item=ForgeRegistries.ITEMS.getValue(new ResourceLocation(key));
      if(item==null||item==Items.AIR)throw new JsonSyntaxException("Unknown ingredient "+key);
      return item;
    }
    @Override public MagicRecipe fromJson(ResourceLocation id,JsonObject j){
      var kind=Kind.valueOf(j.get("kind").getAsString().toUpperCase(Locale.ROOT));
      var rank=Rank.valueOf(j.get("rank").getAsString().toUpperCase(Locale.ROOT));
      if(kind==Kind.UPGRADE&&rank==Rank.MASTER)throw new JsonSyntaxException("Master is the last rank");
      var spell=kind==Kind.LEARN?Spell.valueOf(j.get("spell").getAsString().toUpperCase(Locale.ROOT)):null;
      var items=new LinkedHashMap<Item,Integer>();
      j.getAsJsonObject("items").entrySet().forEach(e->items.put(item(e.getKey()),amount(e.getValue().getAsInt(),64)));
      if(items.isEmpty()||items.size()>(kind==Kind.ALCHEMY?8:6))throw new JsonSyntaxException("Invalid ingredient count");
      var spectra=new EnumMap<Optics.Color,Integer>(Optics.Color.class);
      j.getAsJsonObject("spectra").entrySet().forEach(e->spectra.put(Optics.Color.valueOf(e.getKey().toUpperCase(Locale.ROOT)),amount(e.getValue().getAsInt(),700)));
      if(spectra.containsKey(Optics.Color.WHITE)||spectra.values().stream().mapToInt(n->(n+99)/100).sum()>7)
        throw new JsonSyntaxException("Invalid mini-tank requirements");
      ItemStack result=ItemStack.EMPTY;
      if(kind==Kind.ALCHEMY){
        result=new ItemStack(item(j.get("output").getAsString()));
        if(j.has("potion")){
          var potion=ForgeRegistries.POTIONS.getValue(new ResourceLocation(j.get("potion").getAsString()));
          if(potion==null)throw new JsonSyntaxException("Unknown potion");
          PotionUtils.setPotion(result,potion);
        }
      }
      return new MagicRecipe(id,kind,rank,spell,items,spectra,amount(j.get("luminall").getAsInt(),2000),
          amount(j.get("ticks").getAsInt(),72000),spell==null?0:amount(j.get("lumina").getAsInt(),2000),
          spell==null?0:amount(j.has("cooldown")?j.get("cooldown").getAsInt():spell.defaultCooldown,72000),result);
    }
    @Override public void toNetwork(FriendlyByteBuf b,MagicRecipe r){
      b.writeEnum(r.kind);
      // RecipeManager synchronizes all recipes. Never publish the Alchemy ingredients or result.
      if(r.kind==Kind.ALCHEMY)return;
      b.writeEnum(r.rank);if(r.spell!=null)b.writeEnum(r.spell);
      b.writeMap(r.items,(buf,i)->buf.writeItem(new ItemStack(i)),FriendlyByteBuf::writeVarInt);
      b.writeMap(r.spectra,(buf,c)->buf.writeEnum(c),FriendlyByteBuf::writeVarInt);
      b.writeVarInt(r.fluid);b.writeVarInt(r.ticks);b.writeVarInt(r.lumina);b.writeVarInt(r.cooldown);
    }
    @Override public MagicRecipe fromNetwork(ResourceLocation id,FriendlyByteBuf b){
      var kind=b.readEnum(Kind.class);
      if(kind==Kind.ALCHEMY)return new MagicRecipe(id,kind,Rank.NOVICE,null,Map.of(),Map.of(),0,0,0,0,ItemStack.EMPTY);
      return new MagicRecipe(id,kind,b.readEnum(Rank.class),kind==Kind.LEARN?b.readEnum(Spell.class):null,
          b.readMap(LinkedHashMap::new,buf->buf.readItem().getItem(),FriendlyByteBuf::readVarInt),
          b.readMap(buf->buf.readEnum(Optics.Color.class),FriendlyByteBuf::readVarInt),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),ItemStack.EMPTY);
    }
  }
}

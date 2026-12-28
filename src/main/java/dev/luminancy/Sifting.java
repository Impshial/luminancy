package dev.luminancy;

import com.google.gson.*;
import java.util.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/** Each row describes four disjoint intervals followed by the ordinary loot interval. */
@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID)
public final class Sifting {
  static final int RANGE=10_000;
  record Find(String item,int weight){}
  static Map<String,List<Find>> parse(JsonObject json){
    Map<String,List<Find>> rows=new LinkedHashMap<>();
    for(var entry:json.entrySet()){
      var row=new ArrayList<Find>();
      int remaining=RANGE;
      for(var element:entry.getValue().getAsJsonArray()){
        var object=element.getAsJsonObject();
        int weight=object.get("weight").getAsBigDecimal().intValueExact();
        if(weight<0 || weight>remaining)throw new IllegalArgumentException(entry.getKey());
        remaining-=weight;
        row.add(new Find(object.get("item").getAsString(),weight));
      }
      if(row.size()!=4)throw new IllegalArgumentException(entry.getKey());
      rows.put(entry.getKey(),List.copyOf(row));
    }
    return Map.copyOf(rows);
  }
  static String roll(List<Find> row,int draw){
    for(var find:row){
      if(draw<find.weight)return find.item;
      draw-=find.weight;
    }
    return null;
  }
  private static Map<String,List<Find>> table=Map.of();
  @SubscribeEvent public static void reload(AddReloadListenerEvent event){
    event.addListener((ResourceManagerReloadListener)Sifting::load);
  }
  private static void load(ResourceManager manager){
    try(var reader=manager.openAsReader(Luminancy.id("imbuements/sifting.json"))){
      var rows=parse(JsonParser.parseReader(reader).getAsJsonObject());
      rows.forEach((block,finds)->{
        if(!ForgeRegistries.BLOCKS.containsKey(ResourceLocation.tryParse(block)))throw new IllegalArgumentException(block);
        for(var find:finds)if(!ForgeRegistries.ITEMS.containsKey(ResourceLocation.tryParse(find.item)))
          throw new IllegalArgumentException(find.item);
      });
      table=rows;
    }catch(java.io.IOException e){throw new java.io.UncheckedIOException(e);}
  }
  static ItemStack find(ServerLevel level,BlockState state){
    var row=table.get(ForgeRegistries.BLOCKS.getKey(state.getBlock()).toString());
    if(row==null || !level.getGameRules().getBoolean(GameRules.RULE_DOBLOCKDROPS))return ItemStack.EMPTY;
    var result=roll(row,level.random.nextInt(RANGE));
    return result==null?ItemStack.EMPTY:new ItemStack(ForgeRegistries.ITEMS.getValue(ResourceLocation.tryParse(result)));
  }
}

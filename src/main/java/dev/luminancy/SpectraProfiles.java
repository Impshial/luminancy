package dev.luminancy;
import java.util.*;
import com.google.gson.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.*;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.*;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID)
public final class SpectraProfiles extends SimpleJsonResourceReloadListener {
  private static Map<ResourceLocation,Map<Optics.Color,Integer>> items=Map.of(),blocks=Map.of();
  private SpectraProfiles(){super(new Gson(),"spectra");}
  @SubscribeEvent public static void reload(AddReloadListenerEvent e){e.addListener(new SpectraProfiles());}
  @Override protected void apply(Map<ResourceLocation,JsonElement> json,ResourceManager resources,ProfilerFiller profiler){
    var item=new HashMap<ResourceLocation,Map<Optics.Color,Integer>>();var block=new HashMap<ResourceLocation,Map<Optics.Color,Integer>>();
    json.forEach((id,raw)->{
      if(!id.getNamespace().equals(Luminancy.MOD_ID))return;
      try {
        String[] path=id.getPath().split("/",3);if(path.length!=3||!Set.of("items","blocks").contains(path[0]))throw new IllegalArgumentException("Invalid profile path");
        var mix=new EnumMap<Optics.Color,Integer>(Optics.Color.class);
        for(var e:raw.getAsJsonObject().entrySet()){
          var c=Optics.Color.stored(e.getKey());var v=e.getValue().getAsJsonPrimitive();
          if(c==null||!c.id().equals(e.getKey())||!v.isNumber())throw new IllegalArgumentException("Invalid color or quantity");
          int n=v.getAsBigDecimal().intValueExact();if(n<1)throw new IllegalArgumentException("Expected positive SU");mix.put(c,n);
        }
        if(mix.isEmpty())throw new IllegalArgumentException("Empty profile");
        (path[0].equals("items")?item:block).put(new ResourceLocation(path[1],path[2]),Map.copyOf(mix));
      }catch(RuntimeException ex){com.mojang.logging.LogUtils.getLogger().warn("Skipping Spectra profile {}: {}",id,ex.getMessage());}
    });
    items=Map.copyOf(item);blocks=Map.copyOf(block);
  }
  // Match OculusScan: a block with an item has one canonical item entry.
  // Only blocks with no corresponding item have their own block entry.
  static Map<ResourceLocation,String> analyzable(){
    var entries=new TreeMap<ResourceLocation,String>();
    for(var id:items.keySet())if(ForgeRegistries.ITEMS.containsKey(id) && ForgeRegistries.ITEMS.getValue(id)!=Items.AIR)
      entries.put(id,"item/"+id);
    for(var id:blocks.keySet()){
      if(!ForgeRegistries.BLOCKS.containsKey(id))continue;
      var block=ForgeRegistries.BLOCKS.getValue(id);
      var item=block.asItem();
      if(item==Items.AIR)entries.putIfAbsent(id,"block/"+id);
      else if(!lookup(new ItemStack(item)).isEmpty()){
        var key=ForgeRegistries.ITEMS.getKey(item);
        entries.put(key,"item/"+key);
      }
    }
    return entries;
  }
  static Map<Optics.Color,Integer> profile(ResourceLocation id,String key){
    return key.startsWith("item/")?lookup(new ItemStack(ForgeRegistries.ITEMS.getValue(id)))
        :lookup(ForgeRegistries.BLOCKS.getValue(id));
  }
  static Map<Optics.Color,Integer> lookup(net.minecraft.world.level.block.Block block){
    var item=block.asItem();
    if(item!=Items.AIR){
      var profile=items.get(ForgeRegistries.ITEMS.getKey(item));
      if(profile!=null)return profile;
      if(item instanceof BlockItem)return lookup(new ItemStack(item));
    }
    return blocks.getOrDefault(ForgeRegistries.BLOCKS.getKey(block),Map.of());
  }
  static Map<Optics.Color,Integer> lookup(ItemStack s){
    if(s.isEmpty())return Map.of();
    if(s.getItem() instanceof SampleJar){
      var color=SampleJar.color(s);
      return color==null?Map.of():Map.of(color,SampleJar.YIELD);
    }
    var v=items.get(ForgeRegistries.ITEMS.getKey(s.getItem()));
    return v!=null?v:s.getItem() instanceof BlockItem b?blocks.getOrDefault(ForgeRegistries.BLOCKS.getKey(b.getBlock()),Map.of()):Map.of();
  }
}

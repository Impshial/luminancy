package dev.luminancy;

import com.google.gson.*;
import com.google.gson.stream.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/** Only the server builds this index. Neither inputs nor outputs are RecipeManager entries. */
@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID)
final class Alchemy {
  private static final String PATH="/luminancy-transmutations.json";
  private static final List<String> NAMES=List.of("impetus","ignis","lux","vita","nexus","spatium","essentia");
  private static final int[] FUEL={10,25,50,100,200};
  private static Alchemy load(){
    try(var stream=Objects.requireNonNull(Alchemy.class.getResourceAsStream(PATH),PATH);
        var reader=new JsonReader(new InputStreamReader(stream,StandardCharsets.UTF_8))){
      var root=read(reader).getAsJsonObject();
      require(reader.peek()==JsonToken.END_DOCUMENT,PATH+" trailing data");
      return new Alchemy(root);
    }catch(Exception e){throw new IllegalStateException("Invalid "+PATH+" — "+e.getMessage(),e);}
  }
  private static class Index {static final Alchemy DATA=load();}
  static Alchemy get(){return Index.DATA;}
  @SubscribeEvent public static void starting(ServerAboutToStartEvent e){get();}
  private static void require(boolean ok,String path){
    if(!ok)throw new IllegalArgumentException(path);
  }
  // Gson's normal object parser silently overwrites duplicate keys.
  private static JsonElement read(JsonReader reader)throws IOException{
    return switch(reader.peek()){
      case BEGIN_OBJECT -> {
        var obj=new JsonObject();reader.beginObject();
        while(reader.hasNext()){
          String key=reader.nextName();
          require(!obj.has(key),"Duplicate key "+reader.getPath());
          obj.add(key,read(reader));
        }
        reader.endObject();yield obj;
      }
      case NUMBER -> new JsonPrimitive(new java.math.BigDecimal(reader.nextString()));
      case STRING -> new JsonPrimitive(reader.nextString());
      default -> throw new IOException("Unexpected token at "+reader.getPath());
    };
  }
  private static int number(JsonObject obj,String key){
    var value=obj.getAsJsonPrimitive(key);
    require(value!=null&&value.isNumber()&&value.getAsBigDecimal().scale()==0,"Expected integer "+key);
    int n=value.getAsBigDecimal().intValueExact();
    require(n>0,"Nonpositive "+key);return n;
  }
  private record Material(Item item,int mv,int limit){}
  record Reaction(Item source,Optics.Color color,int input,Item result,int output,Rank rank,int fuel,int wear){
    String key(){return ForgeRegistries.ITEMS.getKey(source)+"/"+color.id();}
    ItemStack product(){return new ItemStack(result,output);}
    CompoundTag note(){
      var n=new CompoundTag();
      n.putString("Source",ForgeRegistries.ITEMS.getKey(source).toString());
      n.putString("Result",ForgeRegistries.ITEMS.getKey(result).toString());
      n.putInt("Input",input);n.putInt("Output",output);
      n.putString("Color",color.id());n.putString("Rank",rank.name());
      n.putInt("Fluid",fuel);n.putInt("Wear",wear);
      return n;
    }
  }
  private final Map<Item,EnumMap<Optics.Color,Reaction>> rows=new HashMap<>();
  final double fracture;
  Reaction find(Item item,Optics.Color color){
    var choices=rows.get(item);return choices==null?null:choices.get(color);
  }
  private static int gcd(int a,int b){while(b!=0){int r=a%b;a=b;b=r;}return a;}
  private Alchemy(JsonObject root){
    require(number(root,"format_version")==1&&"1.20.1".equals(root.get("minecraft").getAsString()),"Catalog version");
    require(number(root,"base_durability")==TransmutationCrystal.LIFE,"Crystal durability");
    fracture=root.get("fracture_probability").getAsDouble();
    require(root.getAsJsonPrimitive("fracture_probability").isNumber()&&fracture==.0025,"Fracture probability");
    var spectra=root.getAsJsonObject("spectra");
    var colors=new HashMap<String,Optics.Color>();
    for(var name:NAMES){
      var color=Optics.Color.stored(spectra.get(name).getAsString());
      require(color==Optics.Color.values()[NAMES.indexOf(name)+1]&&color.id().equals(spectra.get(name).getAsString()),name+" mapping");
      colors.put(name,color);
    }
    require(spectra.size()==7,"Expected seven Spectra");
    for(var rank:Rank.values()){
      var defaults=root.getAsJsonObject("rank_defaults").getAsJsonObject(rank.id());
      require(number(defaults,"luminall_mb")==FUEL[rank.ordinal()]&&number(defaults,"wear")==1<<rank.ordinal(),rank+" defaults");
    }
    var all=root.getAsJsonObject("materials");
    var materials=new HashMap<String,Material>();
    for(var id:all.keySet()){
      try{
        var key=new ResourceLocation(id);var item=ForgeRegistries.ITEMS.getValue(key);
        var m=all.getAsJsonObject(id);
        require(key.getNamespace().equals("minecraft")&&key.toString().equals(id)&&item!=null&&item!=Items.AIR
            &&key.equals(ForgeRegistries.ITEMS.getKey(item)),"Unknown vanilla item");
        int limit=number(m,"max_stack");
        require(limit==new ItemStack(item).getMaxStackSize(),"Bad stack limit "+limit);
        require(!m.get("family").getAsString().isBlank(),"Missing family");
        materials.put(id,new Material(item,number(m,"mv"),limit));
      }catch(Exception e){throw new IllegalArgumentException(id+": "+e.getMessage(),e);}
    }
    int[] totals=new int[7];
    for(var id:all.keySet()){
      var a=materials.get(id);
      var index=new EnumMap<Optics.Color,Reaction>(Optics.Color.class);
      rows.put(a.item,index);
      var reactions=all.getAsJsonObject(id).getAsJsonObject("reactions");
      for(String name:reactions.keySet()){
        try{
          var color=colors.get(name);
          require(color!=null,"Unknown Spectra");
          var r=reactions.getAsJsonObject(name);
          var b=materials.get(r.get("result").getAsString());
          require(b!=null&&a!=b,"Invalid result "+r.get("result"));
          int in=number(r,"input"),out=number(r,"output");
          require(in<=a.limit&&out<=b.limit&&gcd(in,out)==1&&(long)in*a.mv==(long)out*b.mv,"Invalid quantity or value");
          var rank=Rank.valueOf(r.get("rank").getAsString().toUpperCase(Locale.ROOT));
          int fuel=number(r,"luminall_mb"),wear=number(r,"wear");
          require(rank.id().equals(r.get("rank").getAsString())&&fuel==FUEL[rank.ordinal()]&&wear==1<<rank.ordinal(),"Rank cost mismatch");
          index.put(color,new Reaction(a.item,color,in,b.item,out,rank,fuel,wear));
          totals[color.ordinal()-1]++;
        }catch(Exception e){throw new IllegalArgumentException(id+"/"+name+": "+e.getMessage(),e);}
      }
    }
    require(rows.size()==865&&Arrays.equals(totals,new int[]{853,575,750,559,668,384,824}),
        "Incomplete catalog: "+rows.size()+" materials, reactions "+Arrays.toString(totals));
  }
}

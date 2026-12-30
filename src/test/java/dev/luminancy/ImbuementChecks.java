package dev.luminancy;

import java.util.*;
import com.google.gson.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import javax.imageio.ImageIO;

final class ImbuementChecks {
  private static Map<String,List<Sifting.Find>> table;
  private static JsonObject read(String path){
    try(var in=ImbuementChecks.class.getResourceAsStream(path)){
      if(in==null)throw new AssertionError(path);
      return JsonParser.parseReader(new InputStreamReader(in,StandardCharsets.UTF_8)).getAsJsonObject();
    }catch(IOException ex){throw new AssertionError(ex);}
  }
  private static void verify(String id,int... counts){
    var row=table.get(id);
    var actual=new int[5];
    var items=row.stream().map(Sifting.Find::item).toList();
    for(int roll=0;roll<10_000;roll++){
      String result=Sifting.roll(row,roll);
      int index=result==null?4:items.indexOf(result);
      actual[index]++;
      if(actual[index]>counts[index] || index>0 && actual[index-1]!=counts[index-1])
        throw new AssertionError(id+" at "+roll);
    }
    if(!Arrays.equals(counts,actual))throw new AssertionError(id);
  }
  private static void checkInlay(String path,BitSet occupied){
    try(var stream=ImbuementChecks.class.getResourceAsStream("/assets/luminancy/textures/item/imbuement/"+path+".png")){
      if(stream==null)throw new AssertionError(path);
      var mask=ImageIO.read(stream);
      if(mask.getWidth()!=16 || mask.getHeight()!=16)throw new AssertionError(path);
      int solid=0,count=0;
      for(int i=0;i<256;i++){
        int rgba=mask.getRGB(i%16,i/16);
        if((rgba>>>24)==0)continue;
        if((rgba>>>24)!=255 || (count>0 && rgba!=solid) || occupied.get(i))
          throw new AssertionError("Shaded or overlapping inlay "+path+" at "+i);
        solid=rgba;
        occupied.set(i);
        count++;
      }
      if(count<2 || count>4)throw new AssertionError("Inlay size "+path);
    }catch(IOException ex){throw new AssertionError(ex);}
  }
  static void run(){
    table=Sifting.parse(read("/data/luminancy/imbuements/sifting.json"));
    if(table.size()!=14)throw new AssertionError("Sifting table");
    verify("minecraft:dirt",400,200,50,10,9340);
    verify("minecraft:grass_block",400,200,50,5,9345);
    verify("minecraft:coarse_dirt",400,200,50,10,9340);
    verify("minecraft:rooted_dirt",500,200,50,10,9240);
    verify("minecraft:podzol",400,200,100,5,9295);
    verify("minecraft:mycelium",400,400,100,10,9090);
    verify("minecraft:gravel",500,200,50,5,9245);
    verify("minecraft:sand",300,200,50,5,9445);
    verify("minecraft:red_sand",500,200,50,5,9245);
    verify("minecraft:clay",400,200,100,10,9290);
    verify("minecraft:mud",500,200,100,25,9175);
    verify("minecraft:snow_block",400,100,10,1,9489);
    verify("minecraft:soul_sand",500,300,100,10,9090);
    verify("minecraft:soul_soil",500,200,50,1,9249);
    if(!"minecraft:diamond".equals(Sifting.roll(table.get("minecraft:gravel"),754)))throw new AssertionError("gravel");
    var powers=EnumSet.noneOf(Imbuement.class);
    int cases=0,pairs=0;
    for(var family:Imbuement.Family.values()){
      if(family.choices.size()<2 || family.choices.size()>5 || new HashSet<>(family.choices).size()!=family.choices.size() || family.choices.stream().map(i->i.accent).distinct().count()!=family.choices.size())throw new AssertionError(family);
      var order=family==Imbuement.Family.PICKAXE
          ?List.of(Imbuement.EXCAVATION,Imbuement.AUTO_SMELT,Imbuement.MAGNETISM,Imbuement.COMPRESSION,Imbuement.VEIN_MINING)
          :family.choices;
      for(int subset=0;subset<(1<<order.size());subset++){
        var installed=new LinkedHashSet<Imbuement>();
        for(int i=order.size()-1;i>=0;i--)if((subset & 1<<i)!=0)installed.add(order.get(i));
        if(!Imbuement.wheelOrder(family,installed).equals(order.stream().filter(installed::contains).toList()))
          throw new AssertionError("wheel order "+family+" "+subset);
      }
      var occupied=new BitSet(256);
      for(var power:family.choices){
        powers.add(power);
        String path=(family==Imbuement.Family.PICKAXE?"":family.path()+"/")+power.path;
        var model=read("/assets/luminancy/models/item/imbuement/"+path+".json");
        if(!model.getAsJsonObject("textures").get("layer0").getAsString().equals("luminancy:item/imbuement/"+path)
            || model.has("elements") || !model.get("parent").getAsString().equals("minecraft:item/generated"))
          throw new AssertionError(path);
        checkInlay(path,occupied);
        pairs++;
        var low=power.costs.stream().min(Comparator.comparingInt(Imbuement.Cost::base)).orElseThrow();
        for(int i=0;i<family.choices.size();i++){
          int reservoirs=0;
          for(var cost:power.costs){
            int want=cost.base()+(cost==low && i>0?100<<(i-1):0);
            if(cost.units(i)!=want)throw new AssertionError(power+" position "+i);
            reservoirs+=(want+999)/1000;
          }
          for(var shortCost:power.costs){
            var remaining=new EnumMap<Optics.Color,Integer>(Optics.Color.class);
            for(var cost:power.costs){
              int need=cost.units(i);
              remaining.put(cost.color(),need);
              int supply=need-(cost==shortCost?1:0);
              while(supply>0){
                int units=Math.min(supply,1000);
                if(RitualPlan.allocate(remaining,cost.color(),units)!=units)throw new AssertionError("debit "+power);
                supply-=units;
              }
            }
            if(!RitualPlan.underpaid(remaining) || RitualPlan.allocate(remaining,shortCost.color(),1000)!=1
                || RitualPlan.underpaid(remaining))throw new AssertionError("one SU short "+power);
          }
          if(reservoirs>7)throw new AssertionError("Capacity "+power);
          cases++;
        }
      }
    }
    if(powers.size()!=223 || pairs!=279 || cases!=1041 || Imbuement.Family.values().length!=78 || !SwordEffects.executes(2.99f,20) || SwordEffects.executes(3,20))
      throw new AssertionError("compatibility or execution threshold");
    System.out.println("279 combinations, 1041 prices with one-SU shortfalls, 140000 Sifting rolls and execution threshold passed");
  }
}

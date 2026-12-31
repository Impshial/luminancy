package dev.luminancy;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import javax.imageio.ImageIO;

public final class WandChecks {
  private static void check(boolean ok, String msg) {
    if (!ok) throw new AssertionError(msg);
  }

  private static void workstationChecks() throws IOException {
    check(java.util.Arrays.equals(java.util.Arrays.stream(Rank.values()).mapToInt(r->r.slots).toArray(),
        new int[]{3,5,6,9,10}),"Prepared slot limits");
    check(Spell.byId("wrong:the_jericho")==null&&Spell.byId("999")==null,"unknown spell");
    var keys=new java.util.HashSet<String>();
    var primary=new java.util.EnumMap<Optics.Color,Integer>(Optics.Color.class);
    check(Station.analysisTicks(0)==6&&Station.analysisTicks(25)==106&&Station.analysisTicks(26)==108
        &&Station.analysisTicks(400)==406&&Station.analysisTicks(10000)==1200,"Orrery duration");
    var counts=new int[5];
    for(var spell:Spell.values()){
      String name=spell.path;
      primary.merge(spell.color,1,Integer::sum);
      check(keys.add(spell.id)&&Spell.byId(spell.id)==spell,"stable ID "+spell.id);
      try(var stream=WandChecks.class.getResourceAsStream("/data/luminancy/recipes/magic/learn_"+name+".json")){
        check(stream!=null,"Missing recipe "+name);
        var r=JsonParser.parseReader(new InputStreamReader(stream,StandardCharsets.UTF_8)).getAsJsonObject();
        Rank rank=Rank.valueOf(r.get("rank").getAsString().toUpperCase(java.util.Locale.ROOT));
        counts[rank.ordinal()]++;
        int cells=r.getAsJsonObject("spectra").entrySet().stream().mapToInt(e->(e.getValue().getAsInt()+99)/100).sum();
        check(Spell.byId(r.get("spell").getAsString())==spell&&r.get("kind").getAsString().equals("learn")
            &&r.get("lumina").getAsInt()<=rank.capacity&&r.get("cooldown").getAsInt()==spell.defaultCooldown
            &&r.get("luminall").getAsInt()<=Station.CAPACITY&&r.getAsJsonObject("items").size()<=6&&cells<=7,
            "Learn recipe must fit the station and its minimum Wand rank: "+name);
      }
    }
    for(int n:counts)check(n==10,"Ten spells per rank");
    for(var color:LibrumCatalog.COLORS)check(primary.get(color)==(color==Optics.Color.VIOLET?8:7),"primary "+color);
    for(var rank:Rank.values()){
      var name=(rank==Rank.NOVICE?"":rank.id()+"_")+"imbuement_altar";
      try(var top=WandChecks.class.getResourceAsStream("/assets/luminancy/textures/block/altar_top_"+rank.id()+".png");
          var block=WandChecks.class.getResourceAsStream("/assets/luminancy/models/block/"+name+".json");
          var item=WandChecks.class.getResourceAsStream("/assets/luminancy/models/item/"+name+".json")){
        var texture=ImageIO.read(top);
        var faces=JsonParser.parseReader(new InputStreamReader(block,StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonArray("elements");
        var lid=faces.get(faces.size()-1).getAsJsonObject();
        var up=lid.getAsJsonObject("faces").getAsJsonObject("up");
        check(texture.getWidth()==32&&texture.getHeight()==32&&lid.getAsJsonArray("to").get(1).getAsInt()==16
            &&up.getAsJsonArray("uv").toString().equals("[0,0,16,16]")&&up.get("texture").getAsString().equals("#altar_top_"+rank.id())
            &&JsonParser.parseReader(new InputStreamReader(item,StandardCharsets.UTF_8)).getAsJsonObject()
              .get("parent").getAsString().equals("luminancy:block/"+name),"Altar lid and inventory model "+rank);
      }
    }
    System.out.println("All 50 spell recipes, stable IDs, Orrery timings and five Altar lids passed.");
  }

  public static void run() {
    try {workstationChecks();}catch(IOException ex){throw new AssertionError(ex);}
    check(java.util.Arrays.equals(java.util.Arrays.stream(Rank.values()).mapToInt(r->r.capacity).toArray(),new int[]{100,250,500,1000,2000}),"Wand capacities");
    check(Lumina.format(2, 1).equals("2") && Lumina.format(2, 2).equals("3"),
        "Round thirds to the nearest whole Lumina");
    check(Lumina.formatThirds(7.49).equals("2") && Lumina.formatThirds(7.5).equals("3"),
        "Include partial bottle credit when rounding");
    check(Lumina.formatThirds(0).equals("0") && Lumina.formatThirds(1499).equals("500")
        && Lumina.formatThirds(1500).equals("500"), "Wand display bounds");
    for (Rank rank:Rank.values()) for (int stored = 0; stored <= rank.capacity*3; stored++) {
      int max=rank.capacity*3;
      for (double tail : new double[] {0, .25, .5, .75}) {
        if (stored == max && tail != 0) continue;
        int room = Lumina.wholeThirdsFree(max,stored, tail);
        check(room >= 0 && stored + tail + room <= max && stored + tail + room > max-1,
            "Whole thirds must fit without losing fractional credit");
        for (double serving : new double[] {.25, .5, 1, 3, 750, 1500}) {
          check(Lumina.fits(max,stored, tail, serving) == (stored + tail + serving <= max),
              "Serving fit " + stored + " + " + tail + " + " + serving);
        }
      }
    }
    check(Lumina.wholeThirdsFree(1500,1499, 0) == 1, "One third free at 499 and two thirds");
    check(!Lumina.fits(1500,750, 1e-15, 750), "Tiny remainder must still reserve space");
    check(!Lumina.fits(1500,0, 0, Double.NaN) && !Lumina.fits(1500,0, 0, -1), "Invalid serving");
    check(Lumina.wholeMillibuckets(100,225,0)==25, "Novice 75/100");
    check(Lumina.wholeMillibuckets(100,225,Double.MIN_VALUE)==24, "Honor even a tiny fraction");
    check(Lumina.wholeMillibuckets(100,298,0)==0, "Leave sub-mB space unfilled");
    for(var rank:Rank.values())for(int thirds=0;thirds<=3*rank.capacity;thirds++){
      int moved=Lumina.wholeMillibuckets(rank.capacity,thirds,0);
      check(thirds+3*moved<=3*rank.capacity && thirds+3*(moved+1)>3*rank.capacity,"Whole mB transfer");
    }
    check(WandChecks.class.getResource("/assets/luminancy/models/item/luminall_bottle.json")==null &&
        WandChecks.class.getResource("/data/luminancy/spectra/items/luminancy/luminall_bottle.json")==null,
        "Sealed worker fuel belongs to the add-on");
    try (var image = WandChecks.class.getResourceAsStream("/assets/luminancy/textures/gui/wand_gauge.png");
         var recipe = WandChecks.class.getResourceAsStream("/data/luminancy/recipes/lumina_collector.json")) {
      var atlas = ImageIO.read(image);
      check(atlas.getWidth() == 112 && atlas.getHeight() == 54, "Wand HUD atlas");
      for (int x = 0; x < 112; x++) {
        for (int y = 0; y < 24; y++) {
          check((atlas.getRGB(x,y) >>> 24) == (atlas.getRGB(x,y+30) >>> 24), "Pulse silhouette");
        }
        for (int y = 24; y < 30; y++)
          check((atlas.getRGB(x,y) != 0) == (x < 72), "Charge strip");
      }
      var data = JsonParser.parseReader(new InputStreamReader(recipe, StandardCharsets.UTF_8)).getAsJsonObject();
      var keys = data.getAsJsonObject("key");
      check(data.get("type").getAsString().equals("luminancy:collector")
          && keys.getAsJsonObject("C").get("item").getAsString().equals("luminancy:lumite_shard")
          && keys.getAsJsonObject("C").get("type").getAsString().equals("forge:nbt")
          && keys.getAsJsonObject("T").get("type").getAsString().equals("luminancy:empty_spectra_reservoir"),
          "First Collector must accept only uncharged shards and an empty Reservoir");
    } catch (IOException e) {
      throw new AssertionError(e);
    }
    System.out.println("Wand capacity, HUD atlas and Collector checks passed.");
  }
}

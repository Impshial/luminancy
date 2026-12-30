package dev.luminancy;
import java.util.Map;
import java.util.List;
import java.util.Set;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import static dev.luminancy.Optics.Color.*;

public final class OpticalChecks {
  private static java.awt.image.BufferedImage sprite(String name) {
    try (var in=OpticalChecks.class.getResourceAsStream("/assets/luminancy/textures/"+name+".png")) {
      check(in!=null,"missing "+name);
      return javax.imageio.ImageIO.read(in);
    } catch (java.io.IOException ex) {
      throw new AssertionError(name,ex);
    }
  }

  private static void checkVestments() {
    var atlas = sprite("models/armor/vestments");
    check(atlas.getWidth()==256 && atlas.getHeight()==128, "Vestments model UV dimensions");
    for (var id : List.of("hat","hat_lens","robes","leggings","boots","infused_fabric")) {
      var icon = sprite("item/"+id);
      check(icon.getWidth()==16 && icon.getHeight()==16, "Vestments inventory sprite "+id);
    }
    for(var id:List.of("hat","robes","leggings","boots")) {
      check(OpticalChecks.class.getResource("/data/luminancy/recipes/"+id+".json")==null,"bench only "+id);
      var base=sprite("item/"+id);
      int[] used=new int[256];
      for(int layer=0;layer<=(id.equals("robes")?4:2);layer++) {
        var mask=sprite("item/tailored/"+id+"_"+layer);
        int pixels=0;
        for(int i=0;i<256;i++) {
          int color=mask.getRGB(i%16,i/16);
          if((color>>>24)==0)continue;
          pixels++;
          used[i]++;
          if(layer>0)check((color&255)==(color>>8&255)&&(color&255)==(color>>16&255),"neutral mask "+id);
        }
        check(pixels>0,id+" empty region "+layer);
      }
      for(int i=0;i<256;i++) check(used[i]==(base.getRGB(i%16,i/16)>>>24==0?0:1),"region coverage "+id);
    }
    for(String name:List.of("white","orange","magenta","light_blue","yellow","lime","pink","gray",
        "light_gray","cyan","purple","blue","brown","green","red","black")) {
      for(var suffix:List.of("_fabric","_infused_fabric")) {
        var texture=sprite("item/"+name+suffix);
        check(texture.getWidth()==16 && texture.getHeight()==16 && texture.getColorModel().hasAlpha(),name+suffix);
      }
      var recipe=recipe(name+"_fabric");
      var keys=recipe.getAsJsonObject("key");
      check(keys.getAsJsonObject("W").get("item").getAsString().equals("minecraft:"+name+"_wool"),name+" wool");
      check(keys.getAsJsonObject("S").get("item").getAsString().equals("minecraft:string"),name+" string");
      check(recipe.getAsJsonObject("result").get("count").getAsInt()==2,name+" yield");
      check(recipe.getAsJsonObject("result").get("item").getAsString().equals("luminancy:"+name+"_fabric"),name+" roll");
    }
    var bench=recipe("vestments_bench");
    check(bench.getAsJsonObject("result").get("count").getAsInt()==1,"one complete bench");
    check(bench.getAsJsonObject("key").getAsJsonObject("F").get("tag").getAsString().equals("luminancy:infused_fabric"),"any infused color");
  }

  private static com.google.gson.JsonObject recipe(String id) {
    return resourceJson("/data/luminancy/recipes/"+id+".json");
  }
  private static com.google.gson.JsonObject resourceJson(String id) {
    try (var stream=OpticalChecks.class.getResourceAsStream(id);
         var reader=new java.io.InputStreamReader(java.util.Objects.requireNonNull(stream),java.nio.charset.StandardCharsets.UTF_8)) {
      return com.google.gson.JsonParser.parseReader(reader).getAsJsonObject();
    } catch (java.io.IOException ex) { throw new AssertionError(id,ex); }
  }

  private static void checkOculusArt() {
    var frame = sprite("gui/oculus");
    var glass = sprite("gui/oculus_glass");
    check(frame.getWidth()==1024 && frame.getHeight()==1024,"high-resolution Oculus frame");
    int tint = glass.getRGB(512,512);
    check((tint>>>24)>0 && (tint>>>24)<128,"translucent overlay glass");
    for(int y=0;y<glass.getHeight();y++) for(int x=0;x<glass.getWidth();x++) {
      int pixel=glass.getRGB(x,y);
      if ((pixel>>>24)!=0)
        check(pixel==tint && (frame.getRGB(x,y)>>>24)==0,"flat unobstructed overlay glass");
    }
    var strip = sprite("misc/bound_spectra");
    check(strip.getHeight()==64*strip.getWidth(),"collector animation strip");
    for (int i=0;i<LibrumCatalog.COLORS.size();i++) {
      double angle = i*2*Math.PI/7;
      int x = (int)Math.round(66*Math.sin(angle)), y = -(int)Math.round(66*Math.cos(angle));
      int socket = frame.getRGB(512+(int)(x*6.4),512+(int)(y*6.4));
      check((socket>>>24)==255, "backing for Spectra circle "+i);
    }

    var lens = sprite("item/oculus_lens");
    var tool = sprite("item/oculus");
    for (var icon : List.of(lens,tool))
      check(icon.getWidth()==16 && icon.getHeight()==16,"16px Oculus item sprite");
    int center = lens.getRGB(8,8);
    check((center>>>24)>0 && (center>>>24)<128 && (center&255)>(center>>8&255),"light purple item glass");
    for (int y=0;y<12;y++) for (int x=0;x<12;x++) {
      int pixel=lens.getRGB(x+2,y+2);
      if ((pixel>>>24)!=0) check(pixel==tool.getRGB(x+4,y),"matching Oculus lens artwork");
    }
    check((lens.getRGB(1,14)>>>24)==0 && (tool.getRGB(1,14)>>>24)==255,"only the Oculus has a handle");

    // The generated item parent would extrude the rim and glass into separate walls.
    for (String id : List.of("oculus_lens","oculus")) {
      try (var stream=OpticalChecks.class.getResourceAsStream("/assets/luminancy/models/item/"+id+".json");
           var reader=new java.io.InputStreamReader(java.util.Objects.requireNonNull(stream),java.nio.charset.StandardCharsets.UTF_8)) {
        var model=com.google.gson.JsonParser.parseReader(reader).getAsJsonObject();
        check(model.getAsJsonObject("textures").get("layer0").getAsString().equals("luminancy:item/"+id),"item texture "+id);
        if (id.equals("oculus")) {
          check(!model.has("elements") && model.get("parent").getAsString().equals("luminancy:item/oculus_lens"),"shared flat sprite");
        } else {
          var planes=model.getAsJsonArray("elements");
          check(planes.size()==1,"one lens plane");
          var plane=planes.get(0).getAsJsonObject();
          check(plane.getAsJsonArray("from").get(2).equals(plane.getAsJsonArray("to").get(2))
              && plane.getAsJsonObject("faces").keySet().equals(Set.of("north","south")),"no extruded edges");
        }
      } catch (java.io.IOException ex) { throw new AssertionError(id,ex); }
    }
  }

  private static void checkCatalog(net.minecraft.nbt.CompoundTag entries) {
    entries.putBoolean("crafted", true);
    entries.putString("item/example:invalid", "metadata");
    entries.put("item/invalid:bad path", new net.minecraft.nbt.CompoundTag());
    Librum.discover(entries, "block/example:removed", Map.of(BLUE, 900));
    var saved = entries.copy();
    var visible = LibrumCatalog.read(entries);
    check(visible.size() == 3 && entries.equals(saved), "read only valid discovery keys without changing old records");
    var diamond = visible.stream().filter(row -> row.key().endsWith(":diamond")).findFirst().orElseThrow();
    check(visible.stream().anyMatch(row -> row.key().endsWith(":empty") && row.mask()==0), "empty profile row");
    check(diamond.cell(CYAN).equals("?") && diamond.cell(BLUE).isEmpty() && diamond.cell(VIOLET).equals("?"),
        "presence-only Oculus values and column mapping");
    var complete = Map.of(RED, 40, CYAN, 50, VIOLET, 10);
    var partial = Map.of(RED, 40, VIOLET, 10);
    for (var color : LibrumCatalog.COLORS) {
      check(diamond.cell(color, partial).equals(diamond.has(color) ? "?" : ""), "partial analysis conceals all amounts");
      check(diamond.cell(color, complete).equals(diamond.has(color) ? complete.get(color).toString() : ""), "complete analysis");
    }
    var rows = new java.util.ArrayList<LibrumCatalog.Discovery>();
    for (int i=0; i<301; i++) rows.add(new LibrumCatalog.Discovery("item/example:entry_" + i, i%2==0 ? 2 : 4));
    for (int count : new int[]{0,1,12,13,24,25}) {
      var list = rows.subList(0,count);
      check(LibrumCatalog.lastPage(count,24)==(count>24 ? 1 : 0), "spread arrows");
      check(LibrumCatalog.page(list,0,24).equals(list.subList(0,Math.min(count,24))), "first spread");
      check(LibrumCatalog.page(list,9,24).equals(list.subList(count>24 ? 24 : 0,count)), "clamp last spread");
    }
    var filtered = LibrumCatalog.browse(rows, LibrumCatalog.Discovery::key, row -> row, "ENTRY_29", RED, true);
    check(filtered.size()==5 && filtered.get(0).key().endsWith("298"), "filter and sort across spreads");
    var chunks = new java.util.ArrayList<LibrumSnapshot>();
    var opening = java.util.UUID.randomUUID();
    LibrumSnapshot.send(opening, true, rows, chunks::add);
    check(chunks.stream().allMatch(batch -> batch.canTake() && batch.opening().equals(opening)),
        "all lectern chunks belong to the same opening");
    check(chunks.size()==3 && chunks.get(2).last() && chunks.get(2).offset()==256, "bounded journal batches");
    check(chunks.stream().flatMap(batch -> batch.rows().stream()).toList().equals(rows), "complete journal");
    var buffer = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
    try {
      LibrumSnapshot.send(java.util.UUID.randomUUID(), false, List.of(diamond), packet -> packet.write(buffer));
      buffer.readUUID();
      check(buffer.readVarInt()==0 && buffer.readBoolean() && !buffer.readBoolean() && buffer.readVarInt()==1,
          "handheld journal has no Take Book action");
      check(buffer.readUtf().equals(diamond.key()) && buffer.readUnsignedByte()==diamond.mask() && !buffer.isReadable(),
          "journal wire format contains only key and presence mask");
      buffer.clear();
      LibrumSnapshot.send(opening,true,List.of(),packet -> packet.write(buffer));
      var empty = LibrumSnapshot.read(buffer);
      check(empty.opening().equals(opening) && empty.last() && empty.rows().isEmpty() && empty.canTake(),
          "a new reader can take a lectern book without any discoveries");
    } finally { buffer.release(); }
  }

  private static void storage() {
    String assets="/assets/luminancy/";
    var lang=resourceJson(assets+"lang/en_us.json");
    var names=new java.util.HashSet<String>();
    for(var color:Optics.Color.values()){
      String id="creative_"+color.id()+"_spectra_tank";
      String key="block.luminancy."+id;
      if(color==WHITE){
        check(!lang.has(key),"white is not storable Spectra");
        continue;
      }
      var name=lang.get(key).getAsString();
      check(names.add(name)&&name.contains(lang.get("luminancy.spectra."+color.id()).getAsString()),"named creative tank "+id);
      check(resourceJson(assets+"models/item/"+id+".json").get("parent").getAsString().equals("luminancy:item/spectra_tank"),"tank item renderer "+id);
      check(resourceJson(assets+"blockstates/"+id+".json").equals(resourceJson(assets+"blockstates/spectra_tank.json")),"tank model "+id);
      check(OpticalChecks.class.getResource("/data/luminancy/recipes/"+id+".json")==null,"no survival tank recipe "+id);
    }
    check(names.size()==7,"seven creative Spectra tanks");
    for (int[] row : new int[][]{{12000,0,0,0},{6000,0,0,0},{1,0,0},{20001,0},{9,11,10,10,10}}) {
      int[] before=row.clone();
      Distribution.level(row,16000);
      check(java.util.Arrays.stream(row).sum()==java.util.Arrays.stream(before).sum(),"settling conserves units");
      if(before.length==4) for(int n:row)check(n==before[0]/4,"one neighborhood average");
      if(before[0]==1)check(java.util.Arrays.equals(row,before),"one unit stays put");
    }
    boolean[][] matches={{true,true,false,false,false,false},{false,false,true,true,true,true}};
    int[] cost={1,4};
    int[] stacks={64,64,64,64,64,64};
    check(java.util.Arrays.equals(Distribution.allocate(stacks,matches,cost),new int[]{1,0,4,0,0,0}),"one payment per batch");
    check(stacks[0]==64&&stacks[2]==64,"planning does not consume");
    check(java.util.Arrays.equals(Distribution.allocate(new int[]{0,1,1,1,1,1},matches,cost),
        new int[]{0,1,1,1,1,1}),"split coal across four slots");
    check(Distribution.allocate(new int[]{2,0,1,1,1,0},matches,cost)==null,"three coal insufficient");
    matches[1][0]=true;
    check(Distribution.allocate(new int[]{4,0,0,0,0,0},matches,cost)==null,"overlapping ingredients cannot double spend");
    check(java.util.Arrays.equals(Distribution.allocate(new int[]{4,1,0,0,0,0},matches,cost),
        new int[]{4,1,0,0,0,0}),"reserve narrow match");
    var random=new java.util.Random(400);
    for(int pass=0;pass<5000;pass++){
      int[] values=random.ints(2+random.nextInt(4),0,20000).toArray();
      int[] before=values.clone();
      Distribution.level(values,16000);
      check(java.util.Arrays.stream(values).sum()==java.util.Arrays.stream(before).sum(),"no overflow loss");
      for(int i=0;i<values.length;i++)check(values[i]>=0&&values[i]<=Math.max(before[i],16000),"bounded transfer");
    }
    check(java.util.Arrays.equals(Distribution.divide(10,new int[]{10,10,10},0),new int[]{4,3,3}),"equal shares");
    check(java.util.Arrays.equals(Distribution.divide(10,new int[]{10,10,10},1),new int[]{3,4,3}),"rotating remainder");
    check(java.util.Arrays.equals(Distribution.divide(10,new int[]{1,10,10},0),new int[]{1,5,4}),"redistribute partial share");
    check(java.util.Arrays.equals(Distribution.divide(1,new int[]{0,5,5},2),new int[]{0,0,1}),"trickle");
  }

  private static void checkPylonFootprint(){
    String models="/assets/luminancy/models/block/";
    var reservoir=resourceJson(models+"reservoir.json").getAsJsonArray("elements");
    for(int axis:new int[]{0,2}){
      double min=16,max=0;
      for(var element:reservoir){
        var box=element.getAsJsonObject();
        min=Math.min(min,box.getAsJsonArray("from").get(axis).getAsDouble());
        max=Math.max(max,box.getAsJsonArray("to").get(axis).getAsDouble());
      }
      var closed=resourceJson(models+"pylon.json").getAsJsonArray("elements");
      int i=0;
      for(String id:List.of("pylon_body","pylon_cap")){
        boolean body=id.equals("pylon_body");
        boolean foot=false,shaft=false,shoulder=false,plate=false,seam=false;
        for(var element:resourceJson(models+id+".json").getAsJsonArray("elements")){
          var box=element.getAsJsonObject();
          var from=box.getAsJsonArray("from");var to=box.getAsJsonArray("to");
          double a=from.get(axis).getAsDouble(),b=to.get(axis).getAsDouble();
          double low=from.get(1).getAsDouble(),high=to.get(1).getAsDouble();
          check(a>=0&&b<=16&&a<b&&low>=0&&high<=16&&low<high&&(body?high<=12:low>=12),"Pylon bounds");
          boolean full=a==min-2&&b==max+2;
          if(low==0)foot|=full;
          if(low<6&&high>6){shaft=true;check(a>=4&&b<=12,"recessed shaft");}
          if(low<=10.6&&high>=11.16)shoulder|=full;
          if(high==16)plate|=a<min&&b>max;
          // Only surfaces hidden at the split disappear when the renderer switches models.
          if(body?high==12:low==12){
            seam=true;
            check(box.getAsJsonObject("faces").remove(body?"up":"down")!=null,"missing exposed surface");
          }
          check(box.equals(closed.get(i++)),"Pylon changed shape at zero lift");
        }
        check(seam&&(body?foot&&shaft&&shoulder:plate),"Pylon supports, ribbon and plate");
      }
      check(i==closed.size(),"closed Pylon has extra geometry");
    }
  }

  public static void run(){
    ImbuementChecks.run();
    ProgressionChecks.run();
    checkPylonFootprint();
    storage();
    interference();
    var librum = new net.minecraft.nbt.CompoundTag();
    String material = "item/minecraft:diamond";
    check(Librum.recall(librum, material) == -1, "unknown Oculus material");
    int discovered = Librum.discover(librum, material, Map.of(RED, 40, CYAN, 50, VIOLET, 10));
    check(discovered == ((1 << RED.ordinal()) | (1 << CYAN.ordinal()) | (1 << VIOLET.ordinal())), "presence-only Oculus readout");
    var originalEntry = librum.copy();
    check(Librum.discover(librum, material, Map.of(BLUE, 1)) == discovered && librum.equals(originalEntry), "recall preserves prior research");
    check(Librum.discover(librum, "item/example:empty", Map.of()) == 0, "empty profile is a discovery");
    checkCatalog(librum);
    checkOculusArt();
    checkVestments();
    var saved=new net.minecraft.nbt.CompoundTag();
    saved.putString("Spectra","Indigo");saved.putInt("Units",128);
    var contents=SpectraContents.read(saved);
    check(contents.equals(new SpectraContents(CYAN,128)),"legacy Indigo storage");
    contents.write(saved);
    check(saved.getString("Spectra").equals("CYAN")&&SpectraContents.read(saved).equals(contents),"stable color-keyed storage");
    var diagonal=new ExtractionDamage.Segment(new BeamTrace.Segment(Vec3.ZERO,new Vec3(2,0,2),Map.of(CYAN,4)));
    check(diagonal.intersects(new AABB(.9,0,.9,1.1,1,1.1)),"diagonal beam crosses hitbox");
    check(!diagonal.intersects(new AABB(.9,0,.5,1,1,.6)),"inside diagonal bounds but outside beam");
    var straight=new ExtractionDamage.Segment(new BeamTrace.Segment(Vec3.ZERO,new Vec3(2,0,0),Map.of()));
    check(straight.intersects(new AABB(.9,.12,-.01,1,1,.01)),"outer core touches hitbox");
    check(!straight.intersects(new AABB(.9,.1,.1,1,1,.2)),"round core excludes corners");
    check(!straight.intersects(new AABB(2.01,0,0,2.1,.1,.1)),"beam ends at its flat cap");
    check(!straight.intersects(new AABB(.9,.14,0,1,1,.1)),"visual halo outside damage radius");
    var pure=new ExtractionDamage.Segment(new BeamTrace.Segment(Vec3.ZERO,new Vec3(2,0,0),Map.of(CYAN,1)));
    check(pure.intersects(new AABB(.9,.09,0,1,1,.01))&&!pure.intersects(new AABB(.9,.10,0,1,1,.01)),
        "Pure Spectra should be one model pixel narrower across than the white source");
    var tied=Map.of(BLUE,2,CYAN,2);
    var auto=BeamRouting.split(tied,null,false);
    check(auto.left().equals(Map.of(CYAN,2))&&auto.right().equals(Map.of(BLUE,2)),"tie order and two-pure split");
    check(BeamRouting.split(tied,BLUE,false).left().equals(Map.of(BLUE,2)),"matching lens");
    var missing=BeamRouting.split(tied,RED,false);check(missing.left().isEmpty()&&missing.right().equals(tied),"missing lens");
    check(BeamRouting.split(tied,RED,true).right().isEmpty(),"capped remainder");
    var cane=Map.of(GREEN,4);
    check(BeamRouting.split(cane,RED,false).right().equals(cane),"unmatched pure goes right");
    check(BeamRouting.split(cane,GREEN,false).left().equals(cane),"matched pure goes left");
    check(BeamRouting.split(cane,null,false).left().equals(cane),"bare pure goes left");
    var absorbed=BeamRouting.split(cane,RED,true);
    check(absorbed.left().isEmpty()&&absorbed.right().isEmpty(),"dampened mismatch");
    var legacy=new net.minecraft.nbt.CompoundTag();
    for(int old=0;old<16;old++){
      legacy.putInt("MirrorStep",old);
      check(OpticDevice.readSelection(legacy,true)==old,"legacy mirror angle "+old);
      double radians=Math.toRadians(22.5*old);
      var axis=BeamRouting.axis(old);
      check(axis.distanceTo(new Vec3(Math.sin(radians),0,-Math.cos(radians)))<1e-12,"heading "+old);
      for(int n=0;n<16;n++){
        var normal=BeamRouting.axis(n);
        double dot=normal.dot(axis);
        double result=BeamRouting.reflect(old,n);
        if(dot>=-1e-8)check(result<0,"mirror back and edge");
        else check(BeamRouting.axis(result).distanceTo(axis.subtract(normal.scale(2*dot)))<1e-12,"reflected axis");
      }
    }
    legacy.remove("MirrorStep");
    for(double heading:new double[]{.125,3.5,8.75,15.99}){
      Vec3 axis=BeamRouting.axis(heading);
      double radians=Math.toRadians(heading*22.5);
      check(axis.distanceTo(new Vec3(Math.sin(radians),0,-Math.cos(radians)))<1e-12,"turning guide direction");
      for(int mirror=0;mirror<16;mirror++){
        var normal=BeamRouting.axis(mirror);
        double dot=axis.dot(normal),bounce=BeamRouting.reflect(heading,mirror);
        if(dot>=-1e-8)check(bounce<0,"turning guide hits mirror back");
        else check(BeamRouting.axis(bounce).distanceTo(axis.subtract(normal.scale(2*dot)))<1e-12,"turning guide reflection");
      }
    }
    for(int old=0;old<=8;old++){
      legacy.putInt("OpticSelection",old);
      check(OpticDevice.readSelection(legacy,false)==old*2,"legacy 45-degree saves");
    }
    legacy.remove("OpticSelection");legacy.putBoolean("NorthAtEnd",true);
    check(OpticDevice.readSelection(legacy,false)==16,"legacy 360 endpoint");
    legacy.putInt("Heading",7);
    check(OpticDevice.readSelection(legacy,false)==14,"legacy heading");
    legacy.putInt("OpticStep16",15);
    check(OpticDevice.readSelection(legacy,true)==15,"new packed angle");
  }
  private static BeamTrace.Segment ray(double x,double z,double endX,double endZ,Map<Optics.Color,Integer> mix){
    return new BeamTrace.Segment(new Vec3(x,64.25,z),new Vec3(endX,64.25,endZ),mix);
  }
  private static void interference(){
    var red=Map.of(RED,2);var mixed=Map.of(CYAN,1,VIOLET,2);
    var across=ray(.5,2.5,6.5,2.5,red);
    var perpendicular=ray(2.5,.5,2.5,4.5,red);
    var angled=ray(.5,.5,4.5,4.5,mixed);
    var white=ray(4.5,.5,.5,4.5,Map.of());
    var middle=new Vec3(2.5,64.25,2.5);
    var a=new BeamInterference.Route(List.of(across),Set.of());
    var b=new BeamInterference.Route(List.of(perpendicular,angled,white),Set.of());
    hits(BeamInterference.conflicts(b,List.of(a)), middle);
    var diagonalA=ray(.5,.5,3.5,3.5,mixed);
    var diagonalB=ray(.5,3.5,3.5,.5,Map.of());
    hits(self(diagonalA,diagonalB),new Vec3(2,64.25,2));
    for(var overlap:List.of(ray(4.5,2.5,8.5,2.5,red),ray(8.5,2.5,4.5,2.5,red)))
      hits(self(across,overlap),new Vec3(5.5,64.25,2.5));
    // A reflected ray returns along the incoming leg, including when that mirror is a valid endpoint.
    var reverse=ray(6.5,2.5,.5,2.5,red);
    hits(BeamInterference.conflicts(new BeamInterference.Route(List.of(across,reverse),Set.of(across.to())),List.of()),new Vec3(3.5,64.25,2.5));
    var shifted=new Vec3(0,1,0);
    hits(self(across,new BeamTrace.Segment(perpendicular.from().add(shifted),perpendicular.to().add(shifted),red)));
    hits(self(across,ray(.5,2.51,6.5,2.51,mixed)));
    hits(self(across,ray(7.5,2.5,9.5,2.5,red)));
    hits(self(across,ray(2.5,-1,2.5,2.49,Map.of())));
    var source=ray(-2.5,2.5,.5,2.5,Map.of());
    var left=ray(6.5,2.5,8.5,.5,red);
    var right=ray(6.5,2.5,8.5,4.5,mixed);
    var reflected=ray(8.5,.5,10.5,2.5,red);
    var contacts=Set.of(source.to(),across.to(),left.to());
    var valid=new BeamInterference.Route(List.of(source,across,left,reflected,right),contacts);
    hits(BeamInterference.conflicts(valid,List.of()));
    var leftTurn=ray(8.5,.5,12.5,4.5,red);
    var rightTurn=ray(8.5,4.5,12.5,.5,mixed);
    var crossed=new BeamInterference.Route(List.of(source,across,left,leftTurn,right,rightTurn),
        Set.of(source.to(),across.to(),left.to(),right.to()));
    hits(BeamInterference.conflicts(crossed,List.of()),new Vec3(10.5,64.25,2.5));
    var secondCrossing=ray(5.5,.5,5.5,4.5,red);
    hits(self(across,perpendicular,secondCrossing,angled),middle,new Vec3(5.5,64.25,2.5));
    hits(self(source,across),source.to()); // Endpoint contact in open space has no junction exemption.
    var terminal=new BeamInterference.Route(List.of(across),Set.of(across.to()));
    var sharedDevice=new BeamInterference.Route(List.of(ray(6.5,.5,6.5,2.5,red)),Set.of(across.to()));
    hits(BeamInterference.conflicts(terminal,List.of(sharedDevice)));
    var oblique=ray(5.5,.5,Math.nextUp(6.5),2.5,red);
    hits(BeamInterference.conflicts(terminal,List.of(new BeamInterference.Route(List.of(oblique),Set.of(oblique.to())))));
    hits(BeamInterference.conflicts(a,List.of(new BeamInterference.Route(List.of(ray(2.5,.5,2.5,2.5,red)),Set.of(middle)))),middle);
  }
  private static List<Vec3> self(BeamTrace.Segment... rays){
    return BeamInterference.conflicts(new BeamInterference.Route(List.of(rays),Set.of()),List.of());
  }
  private static void hits(List<Vec3> actual,Vec3... expected){
    check(actual.size()==expected.length,"unexpected interference points "+actual);
    for(var point:expected)check(actual.stream().anyMatch(v->v.distanceToSqr(point)<1e-12),"missing spark "+point);
  }
  private static void check(boolean result,String description){if(!result)throw new AssertionError(description);}
}

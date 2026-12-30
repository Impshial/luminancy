import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.*;
import java.util.zip.ZipFile;
import javax.imageio.ImageIO;

/** Generate original two-pixel accents. The installed client is only queried for silhouette occupancy. */
class ImbuementInlays {
  static final Path ROOT=Path.of("src/main/resources/assets/luminancy");
  static final Map<String,Integer> COLORS=Map.of("Impetus",0xff465e,"Ignis",0xff912d,"Lux",0xffe158,
      "Vita",0x50f298,"Nexus",0x26e8ff,"Spatium",0x4084ff,"Essentia",0xbf75ff);
  public static void main(String[] args)throws Exception {
    Map<String,BitSet> taken=new HashMap<>();
    try(var jar=new ZipFile(args[0])){
      for(var line:Files.readAllLines(Path.of("tools/imbuements.tsv"))){
        String[] pair=line.split("\t");
        if(pair[8].equals("-"))continue;
        String family=pair[0].toLowerCase(Locale.ROOT);
        int target=Integer.parseInt(pair[8],16);
        var shape=jar.getEntry("assets/minecraft/textures/item/"+pair[1]+".png");
        var art=shape==null?null:ImageIO.read(jar.getInputStream(shape));
        var image=new BufferedImage(16,16,BufferedImage.TYPE_INT_ARGB);
        BitSet used=taken.computeIfAbsent(family,k->new BitSet(256));
        for(int j=0;j<2;j++){
          int best=-1,score=Integer.MAX_VALUE;
          for(int x=0;x<16;x++)for(int y=0;y<16;y++){
            if(used.get(16*x+y))continue;
            if(art!=null && (art.getRGB(x,y)>>>24)<200)continue;
            int dx=x-target/16,dy=y-target%16;
            int dist=dx*dx+dy*dy;
            if(dist<score){score=dist;best=16*x+y;}
          }
          if(best<0)throw new IllegalArgumentException(family);
          used.set(best);
          image.setRGB(best/16,best%16,0xff000000|COLORS.get(pair[4]));
        }
        var path="item/imbuement/"+family+"/"+pair[2];
        Path png=ROOT.resolve("textures/"+path+".png"),model=ROOT.resolve("models/"+path+".json");
        Files.createDirectories(png.getParent());Files.createDirectories(model.getParent());
        ImageIO.write(image,"png",png.toFile());
        Files.writeString(model,"{\"parent\":\"minecraft:item/generated\",\"textures\":{\"layer0\":\"luminancy:"+path+"\"}}\n");
      }
    }
  }
}

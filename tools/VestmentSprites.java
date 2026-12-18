import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.Random;
import javax.imageio.ImageIO;

/** Rebuild the model swatches and hand-pixelled inventory sprites with java tools/VestmentSprites.java. */
public final class VestmentSprites {
  private static final File ROOT = new File("src/main/resources/assets/luminancy/textures");
  private static final int[] SWATCHES = {
    0x10552a, 0x07361c, 0x146333, 0x492057,
    0x34143e, 0xf2bb41, 0xae6926, 0x62351d,
    0x844924, 0x311e16, 0x2d292c, 0x383438,
    0xb55bdd, 0xf4bcff, 0x8739ac, 0x092d17
  };

  private static void save(BufferedImage image, String name) throws IOException {
    var file = new File(ROOT, name + ".png");
    file.getParentFile().mkdirs();
    ImageIO.write(image, "png", file);
  }

  private static void icon(String id, String... rows) throws IOException {
    var img = new BufferedImage(16,16,BufferedImage.TYPE_INT_ARGB);
    String chars = "#fgDVPpYbBcC";
    int[] colors = {0x17121c,0x359555,0x11683a,0x093821,0xa05fbc,0x682c78,0x40154e,
                    0xffca53,0x9c5b2e,0x5d341e,0x49444e,0x2f2935};
    for (int i=0;i<rows.length;i++) {
      if (rows[i].length()!=16) throw new IllegalArgumentException(id+" row "+i);
      for (int x=0;x<16;x++) {
        char c = rows[i].charAt(x);
        if (c != '.') img.setRGB(x,i+(16-rows.length)/2,0xff000000 | colors[chars.indexOf(c)]);
      }
    }
    save(img,"item/"+id);
  }

  public static void main(String[] args) throws IOException {
    var atlas = new BufferedImage(256,128,BufferedImage.TYPE_INT_ARGB);
    var random = new Random(1876);
    for (int y=0;y<128;y++) for (int x=0;x<256;x++) {
      int i = y/32*4+x/64;
      int shade = random.nextInt(9)-4;
      if (i < 3 || i == 5) shade += random.nextInt(16)-7;
      if (i == 0 && random.nextInt(12)==0) shade += 15;
      int rgb = 0xff000000;
      for (int shift=0;shift<=16;shift+=8) {
        int base = SWATCHES[i]>>shift & 255;
        rgb |= Math.min(255,Math.max(0,base+shade)) << shift;
      }
      atlas.setRGB(x,y,rgb);
    }
    save(atlas,"models/armor/vestments");
    icon("hat_lens",
        "................",
        "................",
        "................",
        "................",
        "....YYY.........",
        "...YVVPY........",
        "...YVPPY........",
        "...YPPpY........",
        "....YYY.........",
        ".....b..........",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................");
    icon("hat",
        "...........####.",
        "........####gfD#",
        ".......#fggggDD#",
        "......#fggDD####",
        ".....#ffgggg#...",
        "....#fggggDD#...",
        "....#ggDDDDD#...",
        "...#PPpppYYp#...",
        "...#pYpppYBp#...",
        "..##gbgggYYg##..",
        "##fffggggggggD##",
        "#ggggDDDDDDDDDD#",
        ".####DDDDDD####.",
        ".....######.....");
    icon("robes",
        "....##....##....",
        "..##VP####PV##..",
        ".#VPPgccccgPPV#.",
        "#PPppgcccbbppPP#",
        "#YYYfgcYbgggYYY#",
        "#ggDfgcbbgDgggD#",
        "#gD#fgYbcgg#ggD#",
        "#gg#fgbcccD#gDD#",
        "#YY#gbbcccD#YYb#",
        "#bb#gbcccgg#bbB#",
        ".##fgY###YgD###.",
        "...fgY#..#YgD...",
        "..#ggY#..#YgD#..",
        "..#gYP#..#pYg#..",
        "..#YYp#..#pYY#..",
        "...###....###...");
    icon("leggings",
        "...##########...",
        "..#bbbbbYYbbB#..",
        "..#BBbbYBYBBbB#.",
        "..#ccccYYC#bbB#.",
        "..#cCCcccc#BYB#.",
        "..#CcCccCc#BBB#.",
        "..#cCcc##cccC#..",
        "..#CccC##cCcc#..",
        "..#cccC##cCcc#..",
        "..#cCcC##cccC#..",
        "..#cccC##CccC#..",
        "..#ccCC##ccCC#..",
        "..#CcCC##cCCC#..",
        "..#####..#####..");
    icon("boots",
        "..#####..#####..",
        ".#bbbbB##bbbbB#.",
        ".#bBbBB##bBbBB#.",
        "..#bbB#..#bbB#..",
        "..#YYB#..#YYB#..",
        "..#YbY#..#YbY#..",
        "..#bYB#..#bYB#..",
        ".##bbB#.##bbB#..",
        "#bBbbB##bbbBB#..",
        "#bbBBB##bbBBB#..",
        "#CCCCC##CCCCC#..",
        ".#####..#####...");
    icon("infused_fabric",
        "........##......",
        "......##ff##....",
        "....##ffgggf##..",
        "..##ffgggDDggf##",
        ".#ffgggDDgggggg#",
        "#fgfgDDgggggggD#",
        "#ggDDgggggggD#D#",
        "#DggggggggD#DfD#",
        "#ffgggggD#DfD#D#",
        "#DgffgD#DfD#ggD#",
        "#fgDg#DfD#ggD##.",
        ".#Dfg#D#ggD##...",
        "..#Dg#ggD##.....",
        "...##DD##.......",
        ".....##.........");
  }
}

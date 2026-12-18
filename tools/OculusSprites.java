import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import javax.imageio.ImageIO;

/** Run with "java tools/OculusSprites.java" from the project root to rebuild the Oculus sprites. */
public final class OculusSprites {
  private static final int WINDOWS = 7;
  private static final int INK = 0x231225, BRONZE = 0x774025, GOLD = 0xeaa443, HIGHLIGHT = 0xffdf86;
  private static final int GLASS = 0xa453e7;
  private static final double STEP = Math.PI * 2 / WINDOWS;

  private static int gold(double edge, double light) {
    if (edge < 1) return INK;
    if (edge < 2) return light > .2 ? HIGHLIGHT : BRONZE;
    if (edge < 4) return light > .66 ? 0xffedac : light > -.4 ? GOLD : 0xc47b32;
    return light > .1 ? 0xb86b2e : BRONZE;
  }

  private static int rim(double x, double y, double r) {
    double light = (x-y)/(r*1.414);
    double edge = Math.min(77-r,r-56);
    if (edge < 5) return gold(edge,r > 66 ? light : -light);
    if (edge < 6) return INK;
    double angle = Math.atan2(x,-y);
    double t = Math.abs(Math.IEEEremainder(angle,STEP))*66;
    // Pair of recessed chevrons between neighboring settings on the enamel band.
    if (Math.abs(t - 15 - Math.abs(r-66.5)) < 1.05) return light > 0 ? GOLD : 0xb37445;
    if (edge < 7.5) return r < 66 ? 0x38184f : 0x774399;
    return light > .4 ? 0x56257a : light > -.5 ? 0x40175e : 0x30123e;
  }

  private static void save(BufferedImage img, String path) throws IOException {
    ImageIO.write(img, "png", new File("src/main/resources/assets/luminancy/textures/"+path+".png"));
  }

  private static void overlay() throws IOException {
    int size = 1024, cx = 512, cy = 512;
    double scale = 6.4;
    var frame = new BufferedImage(size,size,BufferedImage.TYPE_INT_ARGB);
    var glass = new BufferedImage(size,size,BufferedImage.TYPE_INT_ARGB);
    for (int j=0;j<size;j++) for (int i=0;i<size;i++) {
      double x=(i+.5-cx)/scale, y=(j+.5-cy)/scale, r=Math.hypot(x,y);
      if (r < 56) {
        glass.setRGB(i,j,0x26000000 | GLASS);
        continue;
      }
      int rgb = r < 77 ? rim(x,y,r) : -1;
      for (int k=0;k<WINDOWS;k++) {
        double dx=x-Math.round(66*Math.sin(k*STEP)), dy=y+Math.round(66*Math.cos(k*STEP));
        double bezel=Math.hypot(dx,dy);
        if (bezel>11.5) continue;
        rgb = bezel < 8.7 ? INK : gold(11.5-bezel,(dx-dy)/13);
      }
      if (rgb>=0) frame.setRGB(i,j,0xff000000|rgb);
    }
    save(frame,"gui/oculus");
    save(glass,"gui/oculus_glass");
  }

  // One lens for both 16px item icons. Only the raised HUD has Spectra windows.
  private static final String[] LENS = {
    "....####....",
    "..##HHGG##..",
    ".#HGllllGG#.",
    ".#HlWWvvvb#.",
    "#HlWWvvvvvb#",
    "#Hlwvvvvvvb#",
    "#Glvvvvvvpb#",
    "#Gvvvvvvvpb#",
    ".#Gvvvvvpb#.",
    ".#bGppppbb#.",
    "..##bbbb##..",
    "....####...."
  };
  private static final String[] HANDLE = {
    ".....##.",
    "....#HG#",
    "...#sGH#",
    "..#rsb#.",
    ".#rsb#..",
    "#Grb#...",
    "#Gb#....",
    ".##....."
  };

  private static void draw(BufferedImage icon, String[] rows, int left, int top) {
    for (int y=0; y<rows.length; y++) for (int x=0; x<rows[y].length(); x++) {
      int color = switch (rows[y].charAt(x)) {
        case '.' -> 0;
        case '#' -> 0xff35202a;
        case 'H' -> 0xffffe098;
        case 'G' -> 0xffe7a342;
        case 'b' -> 0xff9e5426;
        case 'r' -> 0xffb07140;
        case 's' -> 0xff663523;
        case 'W' -> 0xf5fff7ff;
        case 'w' -> 0xbde7d9ff;
        case 'l' -> 0xa8d2baff;
        case 'v' -> 0x689e6fe4;
        case 'p' -> 0xb4734cb1;
        default -> throw new IllegalArgumentException(rows[y]);
      };
      if (color != 0) icon.setRGB(left+x,top+y,color);
    }
  }

  public static void main(String[] args) throws IOException {
    overlay();
    var lens = new BufferedImage(16,16,BufferedImage.TYPE_INT_ARGB);
    draw(lens,LENS,2,2);
    save(lens,"item/oculus_lens");
    var oculus = new BufferedImage(16,16,BufferedImage.TYPE_INT_ARGB);
    draw(oculus,HANDLE,0,8);
    draw(oculus,LENS,4,0);
    save(oculus,"item/oculus");
  }
}

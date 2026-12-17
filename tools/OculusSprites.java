import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import javax.imageio.ImageIO;

/** Run with "java tools/OculusSprites.java" from the project root to rebuild the Oculus sprites. */
public final class OculusSprites {
  private static final int[] SPECTRA = {0xff465e,0xff912d,0xffe158,0x50f298,0x26e8ff,0x4084ff,0xbf75ff};
  private static final int INK = 0x231225, BRONZE = 0x774025, GOLD = 0xeaa443, HIGHLIGHT = 0xffdf86;
  private static final int GLASS = 0xa453e7;
  private static final double STEP = Math.PI * 2 / SPECTRA.length;

  private static int blend(int a, int b, double t) {
    int out = 0;
    for (int shift = 0; shift <= 16; shift += 8)
      out |= (int)Math.round(((a >> shift) & 255)*(1-t) + ((b >> shift) & 255)*t) << shift;
    return out;
  }

  // An octagonal brilliant cut, with a table, alternating crown facets and a reflected lower edge.
  private static int jewel(double x, double y, int hue, boolean lit) {
    double u = Math.abs(x), v = Math.abs(y);
    double r = Math.max(Math.max(u,v), (u+v)/1.38);
    if (r > 8) return -1;
    int rgb;
    if (r > 7.3) rgb = blend(INK,hue,.28);
    else if (x > -5 && x < -1 && y > -6 && y < -2 && Math.abs(x+y+7) < 1.9)
      rgb = blend(hue,0xffffff,.94);
    else if (r <= 4.1) rgb = blend(hue,0xffffff, y < -1 ? .35 : x+y < 1 ? .17 : .03);
    else if (v > u*1.65) rgb = y < 0 ? blend(hue,0xffffff,.63) : blend(hue,0xffffff,r>6 ? .46 : .05);
    else if (u > v*1.65) rgb = x < 0 ? hue : blend(INK,hue,.54);
    else if (x*y > 0) rgb = y < 0 ? blend(hue,0xffffff,.38) : blend(INK,hue,.32);
    else rgb = blend(INK,hue, y < 0 ? .78 : .55);
    return lit ? rgb : blend(0x120921,rgb,.54);
  }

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

  private static int grip(double x, double y) {
    double angle = 2.5*STEP;
    double d = -Math.sin(angle)*x - Math.cos(angle)*y;
    double w = Math.cos(angle)*x - Math.sin(angle)*y;
    if (d < 69 || d > 194) return -1;
    double breadth = d < 84 ? 15 : d < 91 || d >= 184 ? 12.5 : 10.5;
    double edge = Math.min(breadth-Math.abs(w),194-d);
    if (edge < 0) return -1;
    if (edge < 1.5 || Math.abs(d-84)<1 || Math.abs(d-91)<1 || Math.abs(d-184)<1) return INK;
    if (d < 91 || d >= 184) return gold(edge,w/12);
    double wrap = (d+200-w*.35)%12;
    if (wrap < 1.7) return 0x351927;
    int leather = w < -3 ? 0x542525 : w < 4 ? 0x90432b : 0xad6039;
    return wrap < 3.3 ? blend(leather,0xffc482,.29) : leather;
  }

  private static void save(BufferedImage img, String path) throws IOException {
    ImageIO.write(img, "png", new File("src/main/resources/assets/luminancy/textures/"+path+".png"));
  }

  private static void instrument(String path, int size, int cx, int cy, double scale, boolean handle) throws IOException {
    var frame = new BufferedImage(size,size,BufferedImage.TYPE_INT_ARGB);
    var glass = new BufferedImage(size,size,BufferedImage.TYPE_INT_ARGB);
    boolean gui = size == 256;
    for (int j=0;j<size;j++) for (int i=0;i<size;i++) {
      double x=(i+.5-cx)/scale, y=(j+.5-cy)/scale, r=Math.hypot(x,y);
      if (r < 56) {
        glass.setRGB(i,j,(gui ? 0x26000000 : 0x44000000) | GLASS);
        continue;
      }
      int rgb = r < 77 ? rim(x,y,r) : handle ? grip(x,y) : -1;
      for (int k=0;k<SPECTRA.length;k++) {
        double dx=x-Math.round(66*Math.sin(k*STEP)), dy=y+Math.round(66*Math.cos(k*STEP));
        double bezel=Math.max(Math.max(Math.abs(dx),Math.abs(dy)),(Math.abs(dx)+Math.abs(dy))/1.38);
        if (bezel>11.5) continue;
        rgb = bezel < 8.7 ? INK : gold(11.5-bezel,(dx-dy)/13);
        if (!gui) {
          int stone=jewel(dx,dy,SPECTRA[k],true);
          if (stone>=0) rgb=stone;
        }
      }
      if (rgb>=0) frame.setRGB(i,j,0xff000000|rgb);
    }
    save(frame,path);
    save(glass,path+"_glass");
  }

  public static void main(String[] args) throws IOException {
    instrument("gui/oculus",256,160,88,1,true);
    instrument("item/oculus",64,42,22,.272,true);
    instrument("item/oculus_lens",64,32,32,.392,false);
    // Row zero is the resting cut. Row one is the same stone illuminated by a discovery.
    var stones = new BufferedImage(128,32,BufferedImage.TYPE_INT_ARGB);
    for (int k=0;k<SPECTRA.length;k++) for (int state=0;state<2;state++)
      for (int y=0;y<16;y++) for (int x=0;x<16;x++) {
        int rgb=jewel(x-7.5,y-7.5,SPECTRA[k],state==1);
        if (rgb>=0) stones.setRGB(k*16+x,state*16+y,0xff000000|rgb);
      }
    save(stones,"gui/oculus_gems");
  }
}

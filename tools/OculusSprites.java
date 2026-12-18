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

  // The inventory icon is a still of the same material and phase offsets used on the HUD.
  private static int spectra(BufferedImage strip, double x, double y, int index) {
    int size = strip.getWidth();
    int frame = ((index+1)*23/3) % (strip.getHeight()/size);
    int u = Math.min(size-1,(int)((x+8)*size/16));
    int v = Math.min(size-1,(int)((y+8)*size/16));
    int intensity = strip.getRGB(u,v+frame*size) & 255;
    return blend(0,SPECTRA[index],intensity/255.0);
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
    boolean gui = path.startsWith("gui/");
    var strip = ImageIO.read(new File("src/main/resources/assets/luminancy/textures/misc/bound_spectra.png"));
    for (int j=0;j<size;j++) for (int i=0;i<size;i++) {
      double x=(i+.5-cx)/scale, y=(j+.5-cy)/scale, r=Math.hypot(x,y);
      if (r < 56) {
        glass.setRGB(i,j,(gui ? 0x26000000 : 0x44000000) | GLASS);
        continue;
      }
      int rgb = r < 77 ? rim(x,y,r) : handle ? grip(x,y) : -1;
      for (int k=0;k<SPECTRA.length;k++) {
        double dx=x-Math.round(66*Math.sin(k*STEP)), dy=y+Math.round(66*Math.cos(k*STEP));
        double bezel=Math.hypot(dx,dy);
        if (bezel>11.5) continue;
        rgb = bezel < 8.7 ? INK : gold(11.5-bezel,(dx-dy)/13);
        if (!gui && bezel <= 8) rgb = spectra(strip,dx,dy,k);
      }
      if (rgb>=0) frame.setRGB(i,j,0xff000000|rgb);
    }
    save(frame,path);
    save(glass,path+"_glass");
  }

  public static void main(String[] args) throws IOException {
    instrument("gui/oculus",1024,512,512,6.4,false);
    instrument("item/oculus",256,168,88,1.055,true);
    instrument("item/oculus_lens",64,32,32,.392,false);
  }
}

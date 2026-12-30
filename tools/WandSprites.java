import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Original pixel layers. Local y runs from the crystal point (0) to the cap (80).
 * Run java tools/WandSprites.java from the mod root. */
class WandSprites {
  static final String[] names={"pronged_housing","crown_housing","crescent_housing","halo_housing","claw_housing","spiral_housing","chalice_housing","floating_housing",
      "classic_handle","wrapped_handle","twisted_handle","carved_handle","segmented_handle","natural_handle","runic_handle","metallic_handle",
      "flat_cap","rounded_cap","pointed_cap","ring_cap","weighted_cap","jeweled_cap","crown_cap","banded_cap"};
  static final File root=new File("src/main/resources/assets/luminancy/textures/item");
  static final int[] iron={0x333342,0x606378,0xbac8d6,0xffffff,0x8792a9},
      gold={0x673016,0xb6610e,0xffbf29,0xfff5a0,0xdc860f},
      steel={0x1c1927,0x434153,0x83879e,0xdbe5f6,0x5a5769},
      copper={0x51201b,0x9b4020,0xf58c46,0xffcc80,0xc36127},
      wood={0x3b1d13,0x713b1a,0xc7762a,0xffcc67,0xb66822},
      leather={0x321611,0x612b1d,0xb14a23,0xec924b,0x88391e},
      dark={0x1c1014,0x361c1a,0x693323,0xa35834,0x48221d},
      purple={0x1a1230,0x382855,0x794d96,0xd7afff,0x523079};
  static BufferedImage image;
  static Graphics2D g;
  static void start(int size,double a,double center,double zoom){
    image=new BufferedImage(size,size,BufferedImage.TYPE_INT_ARGB);
    g=image.createGraphics();
    g.translate(size*.5,size*.5);g.rotate(a);g.scale(zoom,zoom);g.translate(0,-center);
  }
  static void save(String name)throws Exception{
    g.dispose();var file=new File(root,name+".png");file.getParentFile().mkdirs();ImageIO.write(image,"png",file);
  }
  static void poly(int c,int... pts){
    var p=new Polygon();for(int i=0;i<pts.length;i+=2)p.addPoint(pts[i],pts[i+1]);
    g.setColor(new Color(c));g.fillPolygon(p);
  }
  static void line(int c,float w,int... pts){
    g.setColor(new Color(c));g.setStroke(new BasicStroke(w,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
    var p=new Path2D.Double();p.moveTo(pts[0],pts[1]);for(int i=2;i<pts.length;i+=2)p.lineTo(pts[i],pts[i+1]);g.draw(p);
  }
  static void rod(int[] a,float w,int... pts){
    line(a[0],w+1.3f,pts);line(a[2],w-.35f,pts);
  }
  static void bar(int[] a,int r,int t,int b){
    g.setColor(new Color(a[0]));g.fillRect(-r,t,r*2,b-t);
    g.setColor(new Color(a[1]));g.fillRect(1-r,t,2*r-2,b-t-1);
    g.setColor(new Color(a[2]));g.fillRect(1-r,t,r-1,b-t-1);
    if(r>3){g.setColor(new Color(a[3]));g.fillRect(1-r,t,2,Math.min(2,b-t-1));}
  }
  static void ring(int[] a,int y,int radius){
    for(int i=0;i<3;i++){
      g.setStroke(new BasicStroke(new float[]{2.9f,2,1}[i]));
      g.setColor(new Color(a[i==0?0:i==1?2:3]));
      double r=radius-.3*i;
      g.draw(new Ellipse2D.Double(-r,y-r-.25*i,2*r,2*r));
    }
  }
  static void gem(boolean light,boolean loose){
    if(light){
      poly(0xffffff,0,1,-1,9,-3,11,-1,11,0,17,1,10,3,8,1,8);
      poly(0xe6fbff,-4,8,-2,5,-2,8);
      return;
    }
    poly(0x686868,0,0,5,8,4,13,0,20,-5,12,-5,8);
    poly(0xdbdbdb,0,0,-1,10,-5,12,-5,8);
    poly(0xffffff,0,0,4,8,-1,10);
    poly(0xb2b2b2,4,8,4,13,0,19,-1,10);
    poly(0x898989,-5,12,-1,10,0,20);
    if(loose){g.setComposite(AlphaComposite.SrcAtop);g.setColor(new Color(0x99ba61ff,true));g.fillRect(-6,0,12,21);g.setComposite(AlphaComposite.SrcOver);}
  }
  static void housing(int n){
    switch(n){
      case 0 -> {rod(iron,2.4f,-6,10,-6,17,-3,20,3,20,6,17,6,10);bar(iron,3,20,25);}
      case 1 -> {
        poly(gold[0],-9,11,-4,16,0,10,4,16,9,11,6,21,-6,21);
        poly(gold[2],-8,12,-4,17,0,11,4,17,8,12,5,20,-5,20);
        poly(gold[3],0,11,0,19,-3,18);bar(gold,6,19,22);bar(gold,3,22,25);
      }
      case 2 -> {
        poly(iron[0],2,2,-5,4,-9,9,-8,16,-4,21,3,22,8,17,2,19,-4,16,-6,10,-4,6);
        poly(iron[2],2,2,-5,4,-9,10,-7,16,-3,20,3,20,8,17,1,19,-5,16,-7,10,-4,5);
        line(iron[3],1,-8,10,-5,5,0,3);bar(iron,3,20,25);
      }
      case 3 -> {ring(gold,11,10);bar(gold,3,21,25);}
      case 4 -> {
        for(int side:new int[]{-1,1}){
          rod(steel,2,side*4,17,side*9,14,side*9,9,side*5,5);
          rod(steel,2.7f,0,21,side*5,18,side*5,13,side*4,11);
        }bar(steel,3,20,25);
      }
      case 5 -> {
        rod(copper,2.7f,-6,13,-7,10,-5,8,6,4);
        rod(copper,2.7f,-3,21,-6,19,-5,17,6,13,7,10);
        bar(copper,3,20,25);
      }
      case 6 -> {
        poly(gold[0],-10,14,10,14,3,22,-3,22);
        poly(gold[2],-8,15,7,15,2,22,-2,22);
        poly(gold[3],-5,14,-2,15,-1,21);bar(gold,10,13,16);bar(gold,3,21,25);
      }
      case 7 -> {bar(steel,3,23,26);bar(purple,6,22,24);bar(purple,8,21,23);
        line(0xde8dff,1,-6,21,6,21);line(0xb653ef,1,-4,18,-4,18);line(0xbb87ff,1,5,16,5,16);}
    }
  }
  static void handle(int n){
    switch(n){
      case 0 -> bar(wood,2,24,70);
      case 1 -> {
        bar(dark,2,24,70);
        for(int y=28;y<67;y+=10){
          poly(leather[0],-3,y,3,y+4,3,y+9,-3,y+5);
          poly(leather[2],-3,y,3,y+4,3,y+7,-3,y+4);
        }
      }
      case 2 -> {
        for(int y=24;y<69;y+=15){
          rod(dark,2,0,y,-2,y+4,0,y+8,2,y+11,0,y+15);
          rod(wood,2,0,y,2,y+4,0,y+8,-2,y+11,0,y+15);
          rod(dark,2,-2,y+4,0,y+8,2,y+11);
        }
      }
      case 3 -> {
        bar(leather,3,24,69);
        for(int y=29;y<66;y+=12){
          line(dark[0],2,0,y-2,-2,y+2,1,y+7,2,y+2,0,y-2);
          line(copper[2],1,-2,y+3,1,y+7);
        }
      }
      case 4 -> {bar(wood,2,24,70);for(int y:new int[]{33,46,59})bar(iron,3,y,y+4);}
      case 5 -> {
        rod(wood,3.3f,0,24,-2,32,1,39,-1,51,2,63,0,69);
        for(int y:new int[]{32,45,60}){
          int d=y==45?1:-1;
          line(wood[1],1,0,y+5,7*d,y);
          poly(0x337210,d*4,y+2,d*7,y-4,d*10,y-4,d*9,y);
          line(0x9ed22f,1,5*d,y+1,9*d,y-4);
        }
      }
      case 6 -> bar(dark,3,24,69);
      case 7 -> {bar(iron,3,24,70);bar(steel,4,34,60);
        for(int y=39;y<57;y+=8)line(steel[0],1,-3,y,3,y);
        bar(iron,4,32,35);bar(iron,4,59,62);}
    }
  }
  static void runes(int c){
    for(int y:new int[]{32,45,58}){line(c,1.6f,-1,y+4,-1,y-3,2,y,0,y+1);}
  }
  static void cap(int n){
    bar(n==3||n==5||n==6?gold:n==7?copper:iron,3,68,72);
    switch(n){
      case 0 -> bar(iron,4,71,75);
      case 1 -> {g.setColor(new Color(iron[0]));g.fillOval(-5,71,10,10);
        g.setColor(new Color(iron[2]));g.fillOval(-4,71,8,8);g.setColor(Color.WHITE);g.fillOval(-3,72,4,3);}
      case 2 -> {poly(steel[1],-5,74,0,81,5,74,0,70);poly(iron[2],-5,74,0,71,0,81);line(iron[3],1,-4,74,3,74);}
      case 3 -> ring(gold,76,4);
      case 4 -> {bar(gold,4,70,73);poly(steel[0],-3,72,-6,77,-3,81,3,81,6,77,3,72);
        poly(steel[2],-3,72,-6,77,6,77,2,72);poly(steel[1],-2,77,3,77,2,81,-2,81);}
      case 5 -> {poly(gold[1],-3,71,-5,75,0,81,5,75,3,71);line(gold[3],1,-5,75,-3,71,3,71,5,75);}
      case 6 -> {bar(gold,5,71,75);poly(gold[2],-6,73,-6,79,-3,75,0,81,3,75,6,79,6,73);line(gold[3],1,0,74,0,80);}
      case 7 -> {bar(copper,4,70,79);bar(iron,5,71,73);bar(iron,5,76,78);}
    }
  }
  static void jewel(int c){poly(c,-2,72,-3,75,0,79,3,75,2,72);line(0xffffff,1,-1,73,0,73);}
  static void part(int i,boolean loose){
    if(i<8)housing(i);else if(i<16){handle(i-8);if(i==14&&loose)runes(0xdf89ff);}
    else {cap(i-16);if(i==21&&loose)jewel(0xd65aff);}
  }
  public static void main(String[] args)throws Exception{
    double a=Math.PI/4;
    for(int i=0;i<names.length;i++){
      start(64,a,40,1);part(i,false);save("wand/"+names[i]);
      if(i<8)start(32,0,13,1.15);else if(i<16)start(32,a,47,.78);else start(32,0,74,1.85);
      part(i,true);save("parts/"+names[i]);
    }
    for(boolean light:new boolean[]{false,true}){
      String name=light?"glints":"crystal";
      start(64,a,40,1);gem(light,false);save("wand/"+name);
    }
    // Rotate the same full-color point used by the loose item into the shared seat.
    for(String color:new String[]{"red","orange","yellow","green","cyan","blue","violet"}){
      String name=color+"_wand_crystal";
      var prism=ImageIO.read(new File(root,name+".png"));
      start(64,a,40,1);
      g.drawImage(prism,-10,0,20,21,null);
      save("wand/"+name);
    }
    start(64,a,40,1);runes(0xffffff);save("wand/runes");
    start(64,a,40,1);jewel(0xffffff);save("wand/jewel");
    start(32,a,13,1.45);gem(false,true);gem(true,false);housing(0);save("parts/novice_head");
    start(64,a,40,1);handle(1);cap(0);gem(false,true);gem(true,false);housing(0);save("wand/basic");
  }
}

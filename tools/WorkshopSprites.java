import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.Random;
import javax.imageio.ImageIO;

/** Small tileable material swatches for the workshop models and panels. */
public class WorkshopSprites {
  static final Random random = new Random(50);
  interface Pixel { int at(int x,int y); }

  static void sprite(String name,int size,Pixel fn) throws Exception {
    var image=new BufferedImage(size,size,BufferedImage.TYPE_INT_RGB);
    for(int y=0;y<size;y++) for(int x=0;x<size;x++) image.setRGB(x,y,fn.at(x,y));
    var path=Path.of("src/main/resources/assets/luminancy/textures/"+name+".png");
    Files.createDirectories(path.getParent());
    ImageIO.write(image,"png",path.toFile());
  }

  static void material(String name, int rgb,int noise) throws Exception {
    sprite("block/workshop/"+name,16,(x,y)->rgb+0x10101*(random.nextInt(noise)-noise/2));
  }

  public static void main(String[] args) throws Exception {
    sprite("gui/walnut",128,(x,y)->{
      double grain=Math.sin(y*.45+Math.sin(x*.06+y*.07)) + .5*Math.sin(y*1.75+.08*x);
      int light=(int)(6*Math.sin(x*Math.PI/128)+grain+random.nextDouble()*2);
      return 0x30170a+light*0x20101;
    });
    sprite("block/workshop/oak",16,(x,y)->{
      int grain=(int)(Math.sin(.4*x+2*y)*5)+random.nextInt(5);
      return (y%4==0 ? 0x452713 : y%4==1 ? 0x70401d : 0x5c3216)+grain*0x10101;
    });
    sprite("block/workshop/cloth",16,(x,y)->0xd8d8d8+0x10101*(random.nextInt(16)-8+((x+y)%2)*7));
    sprite("block/workshop/roll",16,(x,y)->{
      int r=Math.max(Math.abs(x-7),Math.abs(y-7));
      int shade=r>5?151:r>3?238:r>1?133:207;
      if(x>6 && x<10 && y>=4 && y<10) shade=213;
      return 0x10101*shade;
    });
    material("leg",0x512c13,12);
    material("joinery",0x381d0c,8);
    material("brass",0xc18a43,14);
    material("steel",0xb7b3bd,12);
    material("grip",0xa32b24,10);
    material("stone",0x544b57,19);
    material("iron",0x302b34,8);
    material("rim",0x716474,11);
    material("bolt",0x948398,9);
    sprite("block/workshop/fire",16,(x,y)->0xffffff);
    material("soot",0x1e1317,9);
    material("inlay",0x35133e,7);
    material("lumite",0xad29eb,16);
    material("spark",0xf09cfa,8);
  }
}

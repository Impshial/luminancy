import java.awt.image.BufferedImage;
import java.nio.file.*;
import javax.imageio.ImageIO;

/** Pixel sources for the ritual kit. Run java tools/RitualSprites.java at the repository root. */
class RitualSprites {
  static final Path ROOT=Path.of("src/main/resources/assets/luminancy/textures");
  interface Pixel { int at(int x,int y); }
  static void sprite(String name,int size,Pixel pixel)throws Exception{
    var image=new BufferedImage(size,size,BufferedImage.TYPE_INT_ARGB);
    for(int y=0;y<size;y++)for(int x=0;x<size;x++){
      int rgb=pixel.at(x,y);
      image.setRGB(x,y,rgb<0?0:0xff000000|rgb);
    }
    ImageIO.write(image,"png",ROOT.resolve(name+".png").toFile());
  }
  static int noise(int x,int y,int levels){return Math.floorMod(7919*x+131*y+3457*x*y+113*x*x-17*y*y,levels);}
  static int shade(int base,int value){return base+0x010101*value;}
  static int brick(int x,int y){
    int u=(x+(y/4%2)*4)%8, v=y%4;
    if(u==0||v==0)return shade(0x100d15,noise(x,y,3));
    return shade(0x251f2c,noise(x,y,6)+noise((x+(y/4%2)*4)/8,y/4,6)
        +(v==1?6:v==3?-4:0)+(u==1?2:u==7?-3:0));
  }
  static int cornerstone(int x,int y,boolean lit){
    // Mirror the diamond and four-point star around the central 2x2 pixels.
    int u=Math.abs(2*x-15)/2,v=Math.abs(2*y-15)/2;
    if(u==0 && v==0)return lit?(y==7?0xe1c2fc:0xd8aefc):0x96759d;
    if(u+v==6 || Math.min(u,v)==0 && Math.max(u,v)<=4 || u==1 && v==1)
      return lit?0x9e1ffd:0x684572;
    return brick(x,y);
  }
  static int stone(int x,int y){return shade(0x1b1428,noise(x/2,y/2,14)+noise(x,y,6));}
  static int edge(int x,int y,int size){return Math.min(Math.min(x,y),size-1-Math.max(x,y));}
  static int carving(int x,int y){
    int u=Math.min(x,15-x);
    int v=Math.min(y,7-y);
    if(v==0)return y==0?0x51435d:0x100d1c;
    if(u==0||v==1)return 0x191324;
    if(u>=6&&v>=2)return u==7&&v==3?(y==3?0xbe70e4:0x863cb1):0x472557;
    if((u==2&&y<=4)||(u<3&&y==5)||(u>=2&&u<=4&&y==2)||(u==4&&y>=3))
      return shade(0x40364f,noise(x,y,8));
    return 0x21192f;
  }
  // Pylon side atlas, in half-pixel rows. The status light is rendered separately.
  static int pillar(int x,int y){
    int grain=noise(x/2,y/2,6)+noise(x,y,4)-4;
    int u=Math.min(x,31-x);
    int base;
    if(y<5){ // carved outer steps
      base=y==0?0x503758:y==4?0x140e1f:u==0?0x45304d:0x251a30;
    }else if(y<9){ // alternating blocks under the shoulder
      base=(x/4%2==0 ^ x>=16)?0x452954:0x271932;
      if(y==5)base+=0x170e19;
      if(y==8)base-=0x0c0910;
    }else if(y<21){ // three upright ribs per side and the shadowed channels
      base=switch(x){
        case 0 -> 0x70417b;
        case 1 -> 0x522c64;
        case 2 -> 0x3d234c;
        case 3 -> 0x2f1d41;
        default -> y==9||y==20?0x100b18:0x1e112e;
      };
    }else if(y<26){ // lifting plate
      base=y==21?0x493352:y==25?0x130e19:u==0?0x392644:0x211729;
    }else{
      base=y==26?0x392747:0x191020;
    }
    return shade(base,grain);
  }
  static void pylon() throws Exception{
    sprite("block/pylon_side",32,RitualSprites::pillar);
    sprite("block/pylon_plate",16,(x,y)->shade(x%7==1?0xf0c36c:x%5==2?0xc88939:0xddaa51,noise(x,y,9)-4));
    sprite("block/pylon_inner",32,(x,y)->{
      int depth=edge(x,y,32);
      int base=switch(depth){
        case 0 -> 0x543b5c;
        case 1 -> 0x392646;
        case 2 -> 0x18101e;
        case 5 -> 0x98569e;
        case 6 -> 0x49284f;
        default -> 0x2b2034;
      };
      return shade(base,noise(x/2,y/2,7)+noise(x,y,4)-4);
    });
  }
  static int wood(int x,int y){
    return shade(0x48261a,noise(x/2,y,12)+noise(x,y,5)+(y%5==0?-12:0));
  }
  static int desk(int x,int y){
    int u=x-2,v=y-2;
    if(edge(x,y,16)==0)return (x==0||y==0)?0xd48c51:0x763823;
    if(edge(x,y,16)==1)return 0x382019;
    if(u==11||v==11||u%4==3||v%4==3)return 0x462015;
    return shade(0x985637,noise(x,y,10)+(u%4==0||v%4==0?27:0));
  }
  static final String[] CRYSTAL={
    "................",".......00.......","......0560......",".....045660.....",
    "....03466550....","...0234655530...","...0245665430...","..023346543210..",
    "..012235432110..","...0123543210...","....01243210....",".....013210.....",
    "......0120......",".......00.......","................","................"};
  static void crystal(String name,int[] colors)throws Exception{
    sprite("item/"+name,16,(x,y)->{
      int code=CRYSTAL[y].charAt(x)-48;
      if(code<0)return -1;
      if((x==5&&y==6)||(x==10&&y==8)||(x==7&&y==11))return colors[5];
      return colors[code];
    });
  }
  // One flat inlay per enabled ability. Coordinates are inside the common
  // silhouette of all six tiers. Keep the rim, cutting edge and grip visible.
  static void inlay(String path,int color,int... xy)throws Exception{
    sprite("item/imbuement/"+path,16,(x,y)->{
      for(int i=0;i<xy.length;i+=2)if(x==xy[i]&&y==xy[i+1])return color;
      return -1;
    });
  }
  static void inlays()throws Exception{
    final int cyan=0x29c9de,blue=0x426ddd,orange=0xf08a32,violet=0xb478e6,
        yellow=0xf0c44b,green=0x42bc72,red=0xe04a55;
    // Keep shaft marks on the centre diagonal. Leave one wood pixel between colors.
    for(String folder:new String[]{"","shovel/","axe/","hoe/"})
      inlay(folder+"magnetism",cyan,3,12,4,11);

    inlay("excavation",blue,6,3,7,3,8,3);
    inlay("auto_smelt",orange,13,8,13,9,13,10);
    inlay("vein_mining",violet,11,4,12,4,12,5);
    inlay("compression",yellow,6,9,7,8);

    inlay("shovel/excavation",blue,9,5,10,5,10,4);
    inlay("shovel/auto_smelt",orange,12,3,13,3,13,4);
    inlay("shovel/sifting",violet,11,6,12,6);
    inlay("shovel/pathfinding",green,6,9,7,8);

    inlay("axe/tree_felling",blue,7,4,7,5,8,5);
    inlay("axe/auto_smelt",orange,9,2,10,2,10,3);
    inlay("axe/barkcraft",violet,11,5,11,6,12,6);
    inlay("axe/replanting",green,6,9,7,8);

    inlay("hoe/harvest",red,7,2,8,2);
    inlay("hoe/pollination",yellow,10,3,10,4);
    inlay("hoe/cultivation",blue,12,4,12,5);
    inlay("hoe/resowing",green,6,9,7,8);

    inlay("sword/afterimage",blue,4,8,4,9,7,11,8,12);
    inlay("sword/siphon",green,2,13,3,12);
    inlay("sword/frostbind",orange,9,6,10,5);
    inlay("sword/chain_lightning",yellow,6,9,7,8);
    inlay("sword/execution",red,12,3,13,2);
  }
  public static void main(String[] args)throws Exception{
    if(args.length==1 && args[0].equals("--pylon")){pylon();return;}
    if(args.length==1 && args[0].equals("--inlays")){inlays();return;}
    sprite("block/ritual_platform",16,RitualSprites::brick);
    sprite("block/ritual_cornerstone",16,(x,y)->cornerstone(x,y,false));
    sprite("block/ritual_cornerstone_lit",16,(x,y)->cornerstone(x,y,true));
    if(args.length==1 && args[0].equals("--bricks"))return;
    inlays();
    sprite("block/altar_top",32,(x,y)->{
      double a=Math.abs(x-15.5),b=Math.abs(y-15.5),r=Math.hypot(a,b);
      if(edge(x,y,32)==0)return 0x514263;
      if(edge(x,y,32)==1)return 0x130e20;
      if(Math.abs(r-11)<.62||Math.abs(r-2.9)<.6||Math.min(a,b)<1&&r>3&&r<14)
        return shade(0xbab5cf,noise(x,y,24));
      if(Math.abs(a-b)<.8&&r>10&&r<12.7)return 0xe2e4ef;
      return r<1.2?0xcb85ff:stone(x/2,y/2);
    });
    sprite("block/altar_side",16,(x,y)->y<4||y>=12?stone(x,y):carving(x,y-4));
    sprite("block/foundation_side",16,(x,y)->carving(x,y%8));
    sprite("block/foundation_top",16,(x,y)->edge(x,y,16)==0?0x150f20:stone(x,y));
    pylon();
    sprite("block/artisan_top",16,RitualSprites::desk);
    sprite("block/artisan_drawer",16,(x,y)->{
      if(edge(x,y,16)==0||y==8)return 0x25100d;
      if(x>4&&x<11&&(y==4||y==11))return x==5||x==10?0x834023:0xf5aa5a;
      return wood(x,y);
    });
    crystal("catalyst_base",new int[]{0x504359,0x797389,0xa39cb3,0xc5bcd4,0xd7d8ed,0xefeef9,0xfffffb});
    crystal("attraction_catalyst",new int[]{0x102d4a,0x005d83,0x009ac0,0x0acde9,0x26e8ff,0x85f5ff,0xf1ffff});
    crystal("expansion_catalyst",new int[]{0x11163c,0x192e82,0x234eca,0x3968ee,0x4084ff,0x8abfff,0xedf6ff});
    crystal("combustion_catalyst",new int[]{0x48182a,0x992a10,0xcc4518,0xf5681e,0xff912d,0xffcd68,0xfff9d6});
  }
}

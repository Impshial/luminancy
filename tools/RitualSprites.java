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
    if(u==0||v==0)return shade(0x27202c,noise(x,y,5));
    return shade(0x483b4e,noise(x,y,8)+noise((x+(y/4%2)*4)/8,y/4,9)
        +(v==1?8:v==3?-7:0)+(u==1?3:u==7?-5:0));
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
  // Hand-routed, branching fissures on a single continuous 12 by 16 shaft.
  static final int[][] cracks={{14,3,14,7,11,10,12,15,8,19,8,24,5,27,6,31},
      {11,10,7,9,5,6,2,5},{8,19,13,18,17,14,20,14,23,10},{8,23,5,21,3,21,0,18},
      {17,14,16,10,18,8},{5,27,10,28,12,31}};
  static int fissure(int x,int y){
    if(x>=24||y<3)return -1;
    double min=100;
    for(var branch:cracks)for(int i=2;i<branch.length;i+=2){
      int dx=branch[i]-branch[i-2],dy=branch[i+1]-branch[i-1],a=x-branch[i-2],b=y-branch[i-1];
      double t=Math.min(1,Math.max(0,(double)(dx*a+dy*b)/(dx*dx+dy*dy)));
      min=Math.min(min,Math.hypot(a-t*dx,b-t*dy));
    }
    return min<.52?(noise(x,y,4)==0?0xffe5ff:0xe896ff):min<1?0xba39fa:min<1.55?0x8421c1:min<2.2?0x501376:-1;
  }
  static int gold(int x,int y){
    int e=edge(x,y,16);
    return shade(switch(e){case 0->0xba6821;case 1->0xffde81;case 2->0x9e5014;case 3->0xe19728;default->0xe9ac38;},noise(x,y,9)-8);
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
  public static void main(String[] args)throws Exception{
    sprite("item/imbuement/magnetism",16,(x,y)->switch(y*16+x){
      case 13*16+2,12*16+3->0x00697e;
      case 13*16+3->0x92ffff;
      case 14*16+2,13*16+4->0x0397b2;
      case 14*16+3->0x004759;
      default->-1;
    });
    sprite("block/ritual_platform",16,RitualSprites::brick);
    sprite("block/ritual_cornerstone",16,(x,y)->cornerstone(x,y,false));
    sprite("block/ritual_cornerstone_lit",16,(x,y)->cornerstone(x,y,true));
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
    sprite("block/pylon_side",32,(x,y)->{
      if(y<3)return shade(y==0?0xffda71:y==1?0xdf9027:0x7b380d,noise(x,y,9)-8);
      int f=fissure(x,y);
      return f>=0?f:shade(stone(x,y),noise(x/3,y/3,11)-10);
    });
    sprite("block/pylon_seams",32,RitualSprites::fissure);
    sprite("block/pylon_plate",16,RitualSprites::gold);
    sprite("block/pylon_inner",16,(x,y)->{
      int a=Math.abs(x-8),b=Math.abs(y-8);
      return a+b==5||a+b<2?0xce81fc:a+b==6?0x592576:stone(x,y);
    });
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

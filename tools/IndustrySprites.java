import java.awt.image.BufferedImage;
import java.io.File;
import java.util.*;
import javax.imageio.ImageIO;

/** Rebuild the original 16px machine and steel-chain assets with java tools/IndustrySprites.java. */
class IndustrySprites {
  static final BufferedImage image = new BufferedImage(16,16,BufferedImage.TYPE_INT_ARGB);
  static void save(String name)throws Exception{
    ImageIO.write(image,"png",new File("src/main/resources/assets/luminancy/textures/"+name+".png"));
    rect(0,0,16,16,0);
  }
  static void rect(int x,int y,int w,int h,int c){
    for(int i=x;i<x+w;i++)for(int j=y;j<y+h;j++) image.setRGB(i,j,c);
  }
  static void sprite(String name,String colors,String... rows)throws Exception{
    String[] palette=colors.split(" ");
    for(int y=0;y<rows.length;y++)for(int x=0;x<rows[y].length();x++){
      int i=Character.digit(rows[y].charAt(x),16);
      if(i>=0)image.setRGB(x,y,(int)Long.parseLong(palette[i],16));
    }
    save("item/"+name);
  }
  static void casing(){
    var rng=new Random(437);
    int[] stone={0xff45404b,0xff4a4550,0xff413b45,0xff49434e,0xff3c3842};
    for(int y=0;y<16;y++)for(int x=0;x<16;x++) {
      int shade=stone[rng.nextInt(stone.length)];
      if(x==0||x==15||y==0||y==15)shade=y==0?0xff5c5664:0xff302d36;
      if((x<3||x>12)&&(y<3||y>12))shade=(x==1||x==14)&&(y==1||y==14)?0xff56505c:0xff27242d;
      if(y==8&&x>0&&x<15)shade=0xff38343d;
      image.setRGB(x,y,shade);
    }
  }
  static void sigil(int y){
    rect(7,y-1,2,4,0xff271631);rect(6,y,4,2,0xff361844);
    rect(7,y-1,1,3,0xff9e29ed);rect(6,y,3,1,0xff9e29ed);rect(7,y,1,1,0xffe2aaff);
  }
  static void tankFrames()throws Exception{
    var dir=new File("src/main/resources/assets/luminancy/textures/block");
    var metal=ImageIO.read(new File(dir,"dark_frame.png"));
    for(int scale:new int[]{1,2}){
      // Keep the regular tank's metal grain at 16px. Only the gold rim is finer.
      int size=16*scale;
      var frame=new BufferedImage(size,size,BufferedImage.TYPE_INT_ARGB);
      for(int y=0;y<size;y++)for(int x=0;x<size;x++){
        if(x!=0 && x!=size-1 && y!=0 && y!=size-1)continue;
        int shade=metal.getRGB(x/scale,y/scale)&255;
        int color=scale==1 ? (shade*10/65)*0x010101
            : (shade*240/65<<16) | (shade*178/65<<8) | (shade*70/65);
        frame.setRGB(x,y,0xff000000|color);
      }
      ImageIO.write(frame,"png",new File(dir,scale==1?"tank_frame.png":"spectra_tank_frame.png"));
    }
  }
  static void mortar()throws Exception{
    var grain=new Random(124);
    int[] stone={0xff4c4a4c,0xff606063,0xff666669,0xff777579,0xff848486,0xffa2a1a3,0xffb4b3b4};
    int[] wood={0xff5f2f13,0xff82421b,0xffa55e2d,0xffbd753a,0xffdd9952};
    for(int y=0;y<16;y++)for(int x=0;x<16;x++){
      int base=switch(y){case 10 -> 5;case 11 -> 3;case 12,13 -> 2;case 14 -> 1;case 15 -> 0;default -> 4;};
      image.setRGB(x,y,stone[base+grain.nextInt(2)]);
    }
    save("block/mortar_stone");
    for(int x=0;x<16;x++)for(int y=0;y<16;y++){
      int base=y==1 || y==11 ? 0 : y==0 || y==10 ? 3 : 1+(x%2);
      image.setRGB(x,y,wood[base+(grain.nextInt(4)==0?1:0)]);
    }
    save("block/pestle_wood");
  }
  static void flux()throws Exception{
    sprite("astral_flux","ff47265f ff69419a ff9556d9 ffbf81fb ffe2baff fffff3ff " +
      "ff713513 ffad5414 ffd68113 fff7ac1d ffffd552 fffff298 ffffffe0",
      "................",
      "..........00....",
      ".........050....",
      "........05430...",
      "...00..044320...",
      "...0430543210...",
      "...054043210.00.",
      "....03243210640.",
      "...68b91216b320.",
      "..6acba89ba9076.",
      ".69ba349acb9886.",
      ".6a93228a9832176",
      "689a87b987721876",
      "678867787986676.",
      ".66..66666..66..",
      "................");
  }
  // Three 8px lavender faces. The last tile stays neutral for creature colors.
  static void binder()throws Exception{
    sprite("binder_shell","ffffffff fffaf7ff fff2ebff ffe9dfff ffe1d3fa fff7f7f7 ffeeeeee",
      "0112032110012011",
      "0023121032011122",
      "1101120022110342",
      "2210012100110121",
      "1432012312101000",
      "1221001223200121",
      "0012131112001232",
      "2110321001012110",
      "1231100105500050",
      "0120012300500565",
      "1012122105500550",
      "2101110056005000",
      "0100321065000055",
      "1012432100055055",
      "3210210050556000",
      "2100121100065050");
  }
  public static void main(String[] args)throws Exception{
    if(args.length==1 && args[0].equals("--binder")){binder();return;}
    binder();
    if(args.length==1 && args[0].equals("--tank-frame")){tankFrames();return;}
    if(args.length==1 && args[0].equals("--mortar")){mortar();return;}
    flux();
    if(args.length==1 && args[0].equals("--flux"))return;
    mortar();
    casing();save("block/athanor_back");
    casing();rect(4,4,8,8,0xff332f39);rect(5,5,6,6,0xff413e4b);sigil(7);save("block/athanor_side");
    casing();rect(4,4,8,8,0xff59515d);rect(5,5,6,6,0xff2a2633);rect(6,6,4,4,0xff100e16);
    rect(6,9,4,1,0xff1d1923);save("block/athanor_top");
    casing();sigil(4);
    for(int y=7;y<16;y++){
      int margin=Math.max(2,11-y);rect(margin,y,16-margin*2,1,0xff251e24);
      if(y>7&&y<15)rect(margin+1,y,14-margin*2,1,y>12?0xff28171a:0xff140f14);
    }
    rect(3,15,10,1,0xff362f35);rect(4,14,8,1,0xff412226); save("block/athanor_front");
    // Both steel items use the game's iron ingot sprite with client-side tints.
    sprite("carbonized_iron","ff111018 ff222127 ff333137 ff44424b ff777883 ffc6c7cb fff5f4f6",
      "................","................",".......000......",".....0032300....","....023542130...","...0324411320...","..021202345230..","..0121132564210.",".03234211032110.",".01256302113320.",".01344213421210.","..011120451110..","....001122000...","......0000......");
    sprite("transference_vial","ff473020 ff985c34 ffc78c51 ffd8b177 ff6295a9 ffb2e2e9 fff0fdff 339ddcff",
      "......0000......","......1321......","......1211......",".....466554.....","......5774......","......6774......","......6775......","......5775......","......5774......","......5774......","......5775......","......6775......","......5774......","......5774......",".......55.......");
    for(int y=6;y<14;y++){rect(7,y,1,1,y==6?0xffffffff:0xffdddddd);rect(8,y,1,1,y==6?0xffeeeeee:0xff999999);}
    save("item/transference_vial_fill");
    var rng=new Random(105);
    for(int y=0;y<16;y++)for(int x=0;x<16;x++){
      int c=208+rng.nextInt(39);image.setRGB(x,y,0xff000000|c*0x010101);
    }
    save("block/tempered_metal");
    // Baked item models use the same gray as the runtime metal multiplied by #444444.
    rng.setSeed(105);
    for(int y=0;y<16;y++)for(int x=0;x<16;x++){
      int c=(208+rng.nextInt(39))*0x44/255;
      image.setRGB(x,y,0xff000000|c*0x010101);
    }
    save("block/dark_frame");
    tankFrames();
    rect(0,0,16,16,0x26b2dbe9);rect(2,2,1,2,0x84efffff);rect(3,1,1,1,0x6befffff);
    rect(13,12,1,2,0x52efffff);save("block/clear_panel");
  }
}

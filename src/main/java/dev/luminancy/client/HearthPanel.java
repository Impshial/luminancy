package dev.luminancy.client;

import dev.luminancy.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;

public final class HearthPanel {
  private HearthPanel() {}
  public static final int FLUID=10, SPECTRA=78, ARROW_X=103, ARROW_Y=52, ARROW_W=35, ARROW_H=14;

  public static void luminall(GuiGraphics g,int amount,int capacity){
    gauge(g,FLUID,amount,capacity,null);
    var font=Minecraft.getInstance().font;
    g.drawCenteredString(font,""+amount,19,85,Walnut.TEXT);
    g.fill(7,96,31,97,0xffa76839);
    g.drawCenteredString(font,""+capacity,19,101,Walnut.TEXT);
    g.drawCenteredString(font,"mB",19,113,Walnut.GOLD);
  }

  public static void gauge(GuiGraphics g,int x,int amount,int capacity,Optics.Color type){
    gauge(g,x,25,54,amount,capacity,type);
  }

  /** The frame is 18 pixels wide, with one 16-pixel fluid tile inside. */
  public static void gauge(GuiGraphics g,int x,int y,int height,int amount,int capacity,Optics.Color type){
    var minecraft=Minecraft.getInstance();
    Walnut.inset(g,x,y,18,height);
    int inner=height-2;
    int filled=(int)Math.ceil(inner*Math.min(1,Math.max(0,amount/(double)capacity)));
    if(filled>0){
      int c=type==null?Luminall.COLOR:type.rgb;
      g.setColor((c>>16&255)/255f,(c>>8&255)/255f,(c&255)/255f,1);
      try{
        if(type==null){
          var sprite=minecraft.getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(
              IClientFluidTypeExtensions.of(Luminall.SOURCE.get()).getStillTexture());
          // Use a 16px virtual tile even with resource packs. Crop the last row instead of stretching it.
          int aw=Math.round(16/(sprite.getU1()-sprite.getU0()));
          int ah=Math.round(16/(sprite.getV1()-sprite.getV0()));
          for(int i=0;i<filled;i+=16){
            int h=Math.min(16,filled-i);
            g.blit(InventoryMenu.BLOCK_ATLAS,x+1,y+height-1-i-h,0,sprite.getU0()*aw,sprite.getV0()*ah+16-h,16,h,aw,ah);
          }
        }else{
          int frame=SpectraReservoirRenderer.frame(minecraft.level.getGameTime(),0);
          for(int i=0;i<filled;i+=16){
            int h=Math.min(16,filled-i);
            g.blit(SpectraReservoirRenderer.TEXTURE,x+1,y+height-1-i-h,0,frame*16,16,h,16,16*SpectraReservoirRenderer.FRAMES);
          }
        }
      }finally{g.setColor(1,1,1,1);}
    }
    for(int i=1;i<4;i++){
      int mark=y+1+inner*i/4;
      g.fill(x+14,mark,x+18,mark+1,0xff29252d);
    }
  }

  public static void progress(GuiGraphics g, int elapsed, int duration, Optics.Color color) {
    boolean lit=duration>0;
    int wave=(int)(Minecraft.getInstance().level.getGameTime()/3%4);
    int edge=lit && color!=null ? 0xff000000|color.rgb : 0xff78523a;
    for(int i=0;i<12;i++) {
      int x=114+i;
      int height=9-Math.abs(6-i)+(lit?(i*7+wave)%4:0);
      if(i==5 || i==6) height+=3;
      int bottom=47-Math.max(0,Math.abs(6-i)-3);
      g.fill(x,47-height,x+1,bottom,edge);
      if(lit && i>1 && i<10) g.fill(x,49-height/2-2,x+1,bottom,0xffffc136);
      if(lit && i>3 && i<8) g.fill(x,43+(i+wave)%2,x+1,47,0xfffff5ac);
    }
    int fill=lit ? Math.min(35,elapsed*35/duration) : 0;
    for(int i=0;i<35;i++) {
      int h=i<28 ? 3 : 35-i;
      g.fill(103+i,59-h,104+i,59+h,0xff1b0e07);
      if(h>1) g.fill(103+i,60-h,104+i,58+h,i<fill?0xfff3a338:0xff806246);
    }
  }
}

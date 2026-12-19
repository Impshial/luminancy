package dev.luminancy.client;

import dev.luminancy.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;

public final class HearthPanel {
  private HearthPanel() {}
  public static final int FLUID=10, SPECTRA=78, ARROW_X=103, ARROW_Y=52, ARROW_W=35, ARROW_H=14;

  public static void gauge(GuiGraphics g,int x,int amount,int capacity,Optics.Color type){
    var minecraft=Minecraft.getInstance();
    Walnut.inset(g,x,25,18,54);
    int height=(int)Math.ceil(52.0*amount/capacity);
    if(height>0){
      if(type==null){
        var sprite=minecraft.getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(
            IClientFluidTypeExtensions.of(Luminall.SOURCE.get()).getStillTexture());
        int c=Luminall.COLOR;
        g.setColor((c>>16&255)/255f,(c>>8&255)/255f,(c&255)/255f,1);
        for(int i=0;i<height;i+=16){
          int h=Math.min(16,height-i);g.blit(x+1,78-i-h,0,16,h,sprite);
        }
      }else{
        int c=type.rgb,frame=SpectraReservoirRenderer.frame(minecraft.level.getGameTime(),0);
        g.setColor((c>>16&255)/255f,(c>>8&255)/255f,(c&255)/255f,1);
        for(int i=0;i<height;i+=16){
          int h=Math.min(16,height-i);g.blit(SpectraReservoirRenderer.TEXTURE,x+1,78-i-h,0,frame*16,16,h,16,16*SpectraReservoirRenderer.FRAMES);
        }
      }
      g.setColor(1,1,1,1);
    }
    for(int i=1;i<4;i++)g.fill(x+14,26+i*13,x+18,27+i*13,0xff29252d);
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

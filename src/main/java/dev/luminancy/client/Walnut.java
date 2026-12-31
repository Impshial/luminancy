package dev.luminancy.client;

import dev.luminancy.Luminancy;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.AbstractContainerMenu;

/** Shared machine and workbench chrome. Coordinates are in scaled GUI pixels. */
public final class Walnut {
  public static final int TEXT=0xfff9e8, GOLD=0xffcc76, WIDTH=184, HEIGHT=202;
  static final ResourceLocation WOOD=Luminancy.id("textures/gui/walnut.png");
  private static final int INK=0xff160b07, EDGE=0xff9c5323, LIGHT=0xffdd9348;

  private Walnut() {}

  private static void cornerRect(GuiGraphics g,int x,int y,int w,int h,int c) {
    g.fill(x+2,y,x+w-2,y+h,c);
    g.fill(x,y+2,x+w,y+h-2,c);
    g.fill(x+1,y+1,x+w-1,y+h-1,c);
  }

  private static void diamond(GuiGraphics g,int x,int y) {
    for(int i=-3;i<=3;i++) {
      int r=3-Math.abs(i);
      g.fill(x-r,y+i,x+r+1,y+i+1,INK);
      if(r>0) g.fill(x-r+1,y+i,x+r,y+i+1,i<=0?0xffffc164:0xffc97422);
    }
    g.fill(x-1,y-1,x+1,y+1,0xfffff2a1);
  }

  static void rule(GuiGraphics g,int x,int y,int w) {
    g.fill(x,y,x+w,y+1,0xffc17a32);
    g.fill(x,y+1,x+w,y+2,0xff582b11);
  }

  public static void panel(GuiGraphics g,int x,int y,int w,int h) {
    cornerRect(g,x,y,w,h,INK);
    cornerRect(g,x+1,y+1,w-2,h-2,EDGE);
    cornerRect(g,x+2,y+2,w-4,h-4,0xff51240e);
    cornerRect(g,x+3,y+3,w-6,h-6,LIGHT);
    g.blit(WOOD,x+4,y+4,w-8,h-8,0f,0f,128,128,128,128);
    for(int cx:new int[]{x+6,x+w-7}) for(int cy:new int[]{y+6,y+h-7}) {
      cornerRect(g,cx-4,cy-4,9,9,EDGE);
      cornerRect(g,cx-3,cy-3,7,7,0xff44210d);
      diamond(g,cx,cy);
    }
  }

  static void inventory(GuiGraphics g,AbstractContainerMenu menu,int w,int h,int split) {
    if(w>WIDTH) {
      panel(g,(w-WIDTH)/2,split-6,WIDTH,h-split+6);
      panel(g,0,0,w,split+2);
    } else {
      panel(g,0,0,w,h);
      rule(g,5,split,w-10);
    }
    diamond(g,w/2,split);
    for(var s:menu.slots) if(s.isActive()) {
      int pad=s.index<menu.slots.size()-36 && !(menu instanceof dev.luminancy.BenchMenu) && !(menu instanceof dev.luminancy.StationMenu)
          && (menu instanceof dev.luminancy.OpticMenu || (menu instanceof dev.luminancy.ArtisanMenu ? s.index==0 : s.index==6)) ? 5 : 1;
      inset(g,s.x-pad,s.y-pad,16+2*pad,16+2*pad);
    }
  }

  public static void inset(GuiGraphics g,int x,int y,int w,int h) {
    g.fill(x,y,x+w,y+h,0xff996032);
    g.fill(x,y,x+w-1,y+h-1,INK);
    g.fillGradient(x+1,y+1,x+w-1,y+h-1,0xff1f0e06,0xff301808);
  }

  static class Control extends Button {
    Control(int x,int y,int w,int h,Component text,OnPress press) {
      super(x,y,w,h,text,press,DEFAULT_NARRATION);
    }
    boolean selected() { return active; }
    @Override protected void renderWidget(GuiGraphics g,int mx,int my,float partial) {
      int x=getX(),y=getY(),w=getWidth(),h=getHeight();
      inset(g,x,y,w,h);
      if(selected() || isHoveredOrFocused()) {
        g.fill(x+1,y+1,x+w-1,y+h-1,active && isHoveredOrFocused()?0xffffda79:0xffab6c31);
        g.fillGradient(x+2,y+2,x+w-2,y+h-2,selected()?0xffd88a2e:0xff633414,selected()?0xff8c4313:0xff48220f);
      }
      drawLabel(g,x,y,w,h);
    }
    void drawLabel(GuiGraphics g,int x,int y,int w,int h) {
      g.drawCenteredString(Minecraft.getInstance().font,getMessage(),x+w/2,y+(h-8)/2,active?TEXT:0xb3967e);
    }
  }
}

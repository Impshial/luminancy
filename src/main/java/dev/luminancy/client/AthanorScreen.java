package dev.luminancy.client;

import dev.luminancy.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;

public final class AthanorScreen extends AbstractContainerScreen<AthanorMenu> {
  public AthanorScreen(AthanorMenu menu,Inventory inv,Component title){
    super(menu,inv,title);imageWidth=176;imageHeight=176;inventoryLabelY=81;
  }
  @Override public void render(GuiGraphics g,int x,int y,float tick){
    renderBackground(g);super.render(g,x,y,tick);renderTooltip(g,x,y);
    if(isHovering(8,19,18,54,x,y))
      g.renderTooltip(font,Component.translatable("luminancy.storage.fluid",Luminall.SOURCE.get().getFluidType().getDescription(),menu.value(0),Athanor.MB),x,y);
    if(isHovering(77,19,18,54,x,y))g.renderTooltip(font,SpectraContents.label(color(),menu.value(1),Athanor.SU),x,y);
  }
  private Optics.Color color(){return menu.value(2)>0?Optics.Color.values()[menu.value(2)]:null;}
  private static void inset(GuiGraphics g,int x,int y,int w,int h,int bg){
    g.fill(x,y,x+w,y+h,0xffffffff);g.fill(x,y,x+w-1,y+h-1,0xff373737);
    g.fill(x+1,y+1,x+w-1,y+h-1,bg);
  }
  private void gauge(GuiGraphics g,int x,int amount,int capacity,Optics.Color type){
    inset(g,x,19,18,54,0xff444444);
    int height=(int)Math.ceil(52.0*amount/capacity);
    if(height>0){
      if(type==null){
        var sprite=minecraft.getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(
            IClientFluidTypeExtensions.of(Luminall.SOURCE.get()).getStillTexture());
        int c=Luminall.COLOR;
        g.setColor((c>>16&255)/255f,(c>>8&255)/255f,(c&255)/255f,1);
        for(int i=0;i<height;i+=16){
          int h=Math.min(16,height-i);g.blit(x+1,72-i-h,0,16,h,sprite);
        }
      }else{
        int c=type.rgb,frame=SpectraReservoirRenderer.frame(minecraft.level.getGameTime(),0);
        g.setColor((c>>16&255)/255f,(c>>8&255)/255f,(c&255)/255f,1);
        for(int i=0;i<height;i+=16){
          int h=Math.min(16,height-i);g.blit(SpectraReservoirRenderer.TEXTURE,x+1,72-i-h,0,frame*16,16,h,16,16*SpectraReservoirRenderer.FRAMES);
        }
      }
      g.setColor(1,1,1,1);
    }
    for(int i=1;i<4;i++)g.fill(x+14,20+i*13,x+18,21+i*13,0xff29252d);
  }
  @Override protected void renderBg(GuiGraphics g,float tick,int mx,int my){
    g.pose().pushPose();g.pose().translate(leftPos,topPos,0);
    g.fill(0,2,176,174,0xff151318);g.fill(2,0,174,176,0xff151318);
    g.fill(1,2,175,174,0xff555555);g.fill(2,1,174,175,0xff555555);
    g.fill(1,2,172,172,0xffffffff);g.fill(2,1,172,172,0xffffffff);
    g.fill(4,4,172,172,0xffc6c6c6);
    for(var slot:menu.slots){
      if(slot.index==6)inset(g,slot.x-4,slot.y-4,24,24,0xff8b8b8b);
      else inset(g,slot.x-1,slot.y-1,18,18,0xff8b8b8b);
    }
    gauge(g,8,menu.value(0),Athanor.MB,null);
    gauge(g,77,menu.value(1),Athanor.SU,color());
    int c=color()==null?0xff72697a:0xff000000|color().rgb;
    boolean active=menu.value(4)>0;
    int wave=active?(int)(minecraft.level.getGameTime()/4%3):0;
    int fire=active?c:0xff808080;
    g.fill(113,36,123,42,fire);g.fill(115,33+wave,121,43,fire);g.fill(118,29+wave,120,37,fire);
    g.fill(116,38,120,42,active?0xffffefaa:0xffb0b0b0);g.fill(118,36,119,40,active?0xffffffff:0xffb0b0b0);
    g.fill(102,48,129,52,0xff59555e);
    for(int i=0;i<6;i++)g.fill(128+i,44+i,129+i,56-i,0xff59555e);
    if(active)g.fill(103,49,103+menu.value(3)*25/menu.value(4),51,c);
    g.pose().popPose();
  }
}

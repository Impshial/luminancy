package dev.luminancy.client;

import dev.luminancy.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public final class AthanorScreen extends AbstractContainerScreen<AthanorMenu> {
  public AthanorScreen(AthanorMenu menu,Inventory inv,Component title){
    super(menu,inv,title);imageWidth=StationMenu.WIDTH;imageHeight=StationMenu.HEIGHT;
  }
  @Override public void render(GuiGraphics g,int x,int y,float tick){
    renderBackground(g);super.render(g,x,y,tick);renderTooltip(g,x,y);
    if(isHovering(HearthPanel.FLUID,25,18,54,x,y))
      g.renderTooltip(font,Component.translatable("luminancy.storage.fluid",Luminall.SOURCE.get().getFluidType().getDescription(),menu.value(0),Athanor.MB),x,y);
    if(isHovering(HearthPanel.SPECTRA+64,25,18,54,x,y))g.renderTooltip(font,SpectraContents.label(color(),menu.value(1),Athanor.SU),x,y);
  }
  private Optics.Color color(){return menu.value(2)>0?Optics.Color.values()[menu.value(2)]:null;}
  @Override protected void renderLabels(GuiGraphics g,int x,int y) {
    g.drawString(font,title,13,7,Walnut.GOLD);
    g.drawCenteredString(font,menu.value(1)+" SU",151,85,Walnut.TEXT);
    if(color()!=null)g.drawCenteredString(font,color().spectrumName(),151,98,Walnut.GOLD);
    g.drawString(font,playerInventoryTitle,79,148,Walnut.TEXT);
  }
  @Override protected void renderBg(GuiGraphics g,float tick,int mx,int my) {
    g.pose().pushPose();
    g.pose().translate(leftPos,topPos,0);
    Walnut.inventory(g,menu,imageWidth,imageHeight,StationMenu.SPLIT);
    Walnut.rule(g,10,17,298);
    HearthPanel.luminall(g,menu.value(0),Athanor.MB);
    HearthPanel.gauge(g,HearthPanel.SPECTRA+64,menu.value(1),Athanor.SU,color());
    g.pose().translate(86,13,0);
    HearthPanel.progress(g,menu.value(3),menu.value(4),color());
    g.pose().popPose();
  }
}

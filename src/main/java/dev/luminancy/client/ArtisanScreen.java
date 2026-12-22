package dev.luminancy.client;

import dev.luminancy.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public final class ArtisanScreen extends AbstractContainerScreen<ArtisanMenu> {
  public ArtisanScreen(ArtisanMenu menu,Inventory inv,Component title){
    super(menu,inv,title);imageWidth=220;imageHeight=214;
  }
  @Override public void render(GuiGraphics g,int x,int y,float tick){
    renderBackground(g);super.render(g,x,y,tick);renderTooltip(g,x,y);
    if(isHovering(14,25,18,54,x,y))g.renderTooltip(font,Component.translatable("luminancy.storage.fluid",
        Luminall.SOURCE.get().getFluidType().getDescription(),menu.fluid(),ArtisanBench.CAPACITY),x,y);
    if(isHovering(117,44,16,16,x,y)&&!menu.getSlot(10).hasItem())
      g.renderTooltip(font,SpectraEquipment.VIAL.get().getDescription(),x,y);
  }
  @Override protected void renderLabels(GuiGraphics g,int x,int y){
    g.drawString(font,title,14,10,Walnut.TEXT);
    g.drawString(font,playerInventoryTitle,29,118,Walnut.TEXT);
    var recipe=menu.recipe();
    var stored=menu.contents();
    var type=stored.color()==null?Component.translatable("luminancy.artisan.empty"):stored.color().spectrumName();
    if(recipe==null){
      g.drawString(font,menu.fluid()+" / 1000 mB",14,89,Walnut.TEXT);
      g.drawString(font,Component.translatable("luminancy.athanor.cost",stored.units(),type),113,89,Walnut.TEXT);
    }else{
      int red=0xff9784;
      g.drawString(font,Component.translatable("luminancy.artisan.fluid",menu.fluid(),recipe.fluid()),
          14,84,menu.fluid()>=recipe.fluid()?Walnut.TEXT:red);
      g.drawString(font,Component.translatable("luminancy.artisan.spectra",stored.units(),type,recipe.units(),recipe.color().spectrumName()),
          14,96,stored.color()==recipe.color()&&stored.units()>=recipe.units()?Walnut.TEXT:red);
    }
  }
  @Override protected void renderBg(GuiGraphics g,float partial,int mx,int my){
    g.pose().pushPose();g.pose().translate(leftPos,topPos,0);
    Walnut.inventory(g,menu,imageWidth,imageHeight,111);
    HearthPanel.gauge(g,14,menu.fluid(),ArtisanBench.CAPACITY,null);
    g.drawCenteredString(font,Component.translatable("luminancy.artisan.vial"),125,29,Walnut.GOLD);
    int color=menu.getSlot(0).hasItem()?0xffffbd5a:0xff8b5938;
    g.fill(143,51,162,54,color);
    for(int i=0;i<7;i++)g.fill(156+i,46+i,157+i,59-i,color);
    g.pose().popPose();
  }
}

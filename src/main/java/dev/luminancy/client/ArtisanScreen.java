package dev.luminancy.client;

import dev.luminancy.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public final class ArtisanScreen extends AbstractContainerScreen<ArtisanMenu> {
  public ArtisanScreen(ArtisanMenu menu,Inventory inv,Component title){
    super(menu,inv,title);imageWidth=StationMenu.WIDTH;imageHeight=StationMenu.HEIGHT;
  }
  @Override public void render(GuiGraphics g,int x,int y,float tick){
    renderBackground(g);super.render(g,x,y,tick);renderTooltip(g,x,y);
    if(isHovering(10,25,18,54,x,y))g.renderTooltip(font,Component.translatable("luminancy.storage.fluid",
        Luminall.SOURCE.get().getFluidType().getDescription(),menu.fluid(),ArtisanBench.CAPACITY),x,y);
    if(isHovering(156,57,16,16,x,y)&&!menu.getSlot(10).hasItem())
      g.renderTooltip(font,SpectraEquipment.VIAL.get().getDescription(),x,y);
  }
  @Override protected void renderLabels(GuiGraphics g,int x,int y){
    g.drawString(font,title,13,7,Walnut.GOLD);
    g.drawString(font,playerInventoryTitle,79,148,Walnut.TEXT);
    var recipe=menu.recipe();
    var stored=menu.contents();
    var type=stored.color()==null?Component.translatable("luminancy.artisan.empty"):stored.color().spectrumName();
    g.drawCenteredString(font,Component.translatable("luminancy.athanor.cost",stored.units(),type),164,82,Walnut.TEXT);
    if(recipe!=null){
      boolean enough=stored.color()==recipe.color()&&stored.units()>=recipe.units();
      g.drawCenteredString(font,Component.translatable("luminancy.magic.required",recipe.fluid(),recipe.units(),recipe.color().spectrumName()),
          164,111,menu.fluid()>=recipe.fluid()&&enough?Walnut.TEXT:0xff9784);
    }
  }
  @Override protected void renderBg(GuiGraphics g,float partial,int mx,int my){
    g.pose().pushPose();g.pose().translate(leftPos,topPos,0);
    Walnut.inventory(g,menu,imageWidth,imageHeight,StationMenu.SPLIT);
    Walnut.rule(g,10,17,298);
    HearthPanel.luminall(g,menu.fluid(),ArtisanBench.CAPACITY);
    g.drawCenteredString(font,Component.translatable("luminancy.artisan.vial"),164,42,Walnut.GOLD);
    int color=menu.getSlot(0).hasItem()?0xffffbd5a:0xff8b5938;
    g.fill(204,64,233,67,color);
    for(int i=0;i<7;i++)g.fill(227+i,59+i,228+i,72-i,color);
    g.pose().popPose();
  }
}

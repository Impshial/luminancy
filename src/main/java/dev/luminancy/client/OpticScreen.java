package dev.luminancy.client;

import dev.luminancy.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public final class OpticScreen extends AbstractContainerScreen<OpticMenu> {
  private Button simulate;
  public OpticScreen(OpticMenu menu, Inventory inv, Component title) {
    super(menu,inv,title); imageHeight=186; inventoryLabelY=92;
  }
  @Override protected void init() {
    super.init();
    if(menu.sockets==1) simulate=addRenderableWidget(Button.builder(toggleLabel(), b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId,0))
        .bounds(leftPos+8,topPos+63,76,20).build());
    if(menu.sockets==1)addRenderableWidget(Button.builder(Component.translatable("luminancy.optics.extract"),b->minecraft.gameMode.handleInventoryButtonClick(menu.containerId,1)).bounds(leftPos+89,topPos+63,78,20).build());
  }
  private Component toggleLabel() { return Component.translatable(menu.device.simulating()?"luminancy.optics.sim_on":"luminancy.optics.sim_off"); }
  @Override protected void containerTick() { if(simulate!=null)simulate.setMessage(toggleLabel()); }
  @Override protected void renderBg(GuiGraphics g,float partial,int mx,int my) {
    int x=leftPos,y=topPos;
    g.fill(x,y,x+imageWidth,y+imageHeight,0xff332c3c);
    g.fill(x+1,y+1,x+imageWidth-2,y+imageHeight-2,0xffd3ccd6);
    for(var slot:menu.slots) {
      int sx=x+slot.x, sy=y+slot.y;
      g.fill(sx-1,sy-1,sx+17,sy+17,0xfff5eef9);
      g.fill(sx-1,sy-1,sx+16,sy+16,0xff494151);
      g.fill(sx,sy,sx+16,sy+16,0xff949099);
    }
  }
  @Override protected void renderLabels(GuiGraphics g,int mx,int my) {
    super.renderLabels(g,mx,my); var d=menu.device;
    var angle=d.angleText(); g.drawString(font,angle,imageWidth-8-font.width(angle),6,0x403749,false);
    g.drawString(font,I18n.get(menu.sockets==1?"luminancy.optics.white_lens":"luminancy.optics.lens"),8,22,0x403749,false);
    if(menu.sockets==1) g.drawString(font,I18n.get("luminancy.optics.fluid",d.tank.getFluidAmount(),d.tank.getCapacity()),8,53,0x403749,false);
    else {
      g.drawString(font,I18n.get("item.luminancy.dampener"),96,22,0x403749,false);
      var lens=d.parts.getStackInSlot(0);
      String selection=lens.isEmpty()?I18n.get("luminancy.optics.strongest"):lens.getHoverName().getString();
      g.drawString(font,I18n.get("luminancy.optics.left",selection),8,56,0x403749,false);
      g.drawString(font,I18n.get(d.dampened()?"luminancy.optics.capped":"luminancy.optics.open"),8,70,0x403749,false);
    }
  }
  @Override public void render(GuiGraphics g,int mx,int my,float partial) {
    renderBackground(g);super.render(g,mx,my,partial);renderTooltip(g,mx,my);
  }
}

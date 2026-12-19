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
    super(menu,inv,title); imageWidth=Walnut.WIDTH; imageHeight=Walnut.HEIGHT;
  }
  @Override protected void init() {
    super.init();
    if(menu.sockets==1) {
      simulate=addRenderableWidget(new Walnut.Control(leftPos+12,topPos+79,160,18,toggleLabel(),
          b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId,0)));
      simulate.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("luminancy.optics.trigger")));
    }
  }
  private Component toggleLabel() { return Component.translatable(menu.device.simulating()?"luminancy.optics.sim_on":"luminancy.optics.sim_off"); }
  @Override protected void containerTick() { if(simulate!=null)simulate.setMessage(toggleLabel()); }
  @Override protected void renderBg(GuiGraphics g,float partial,int mx,int my) {
    g.pose().pushPose();
    g.pose().translate(leftPos,topPos,0);
    Walnut.inventory(g,menu,imageWidth,imageHeight,103);
    g.pose().popPose();
  }
  @Override protected void renderLabels(GuiGraphics g,int mx,int my) {
    g.drawString(font,title,13,8,Walnut.TEXT);
    g.drawString(font,playerInventoryTitle,11,107,Walnut.TEXT);
    var d=menu.device;
    var angle=d.angleText(); g.drawString(font,angle,imageWidth-13-font.width(angle),8,Walnut.TEXT);
    g.drawString(font,I18n.get(menu.sockets==1?"luminancy.optics.white_lens":"luminancy.optics.lens"),12,23,Walnut.TEXT);
    if(menu.sockets==1) g.drawString(font,I18n.get("luminancy.optics.fluid",d.tank.getFluidAmount(),d.tank.getCapacity()),12,65,Walnut.TEXT);
    else {
      g.drawString(font,I18n.get("item.luminancy.dampener"),100,23,Walnut.TEXT);
      var lens=Optics.lens(d.parts.getStackInSlot(0));
      var selection=lens==null?Component.translatable("luminancy.optics.strongest"):lens.spectrumName();
      g.drawString(font,Component.translatable("luminancy.optics.left",selection),12,65,Walnut.TEXT);
      g.drawString(font,I18n.get(d.dampened()?"luminancy.optics.capped":"luminancy.optics.open"),12,80,Walnut.TEXT);
    }
  }
  @Override public void render(GuiGraphics g,int mx,int my,float partial) {
    renderBackground(g);super.render(g,mx,my,partial);renderTooltip(g,mx,my);
  }
}

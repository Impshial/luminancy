package dev.luminancy.client;

import dev.luminancy.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.*;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.item.*;
import org.joml.Quaternionf;

public final class BenchScreen extends AbstractContainerScreen<BenchMenu> {
  private RemotePlayer preview;
  private Walnut.Control craft;
  private boolean rotating;
  private float yaw = 166;

  public BenchScreen(BenchMenu menu, Inventory inv, Component title) {
    super(menu, inv, title);
    imageWidth = BenchMenu.WIDTH;
    imageHeight = BenchMenu.HEIGHT;
  }

  private void send(int id) { minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id); }

  @Override protected void init() {
    super.init();
    var player = minecraft.player;
    preview = new RemotePlayer(minecraft.level, player.getGameProfile()) {
      @Override public boolean isModelPartShown(PlayerModelPart part) { return player.isModelPartShown(part); }
    };
    for (var garment : Garment.values()) {
      int id = garment.ordinal();
      var icon = new ItemStack(garment.item());
      var button = addRenderableWidget(new Walnut.Control(leftPos+11, topPos+21+id*22, 21, 21,
          Component.empty(), b -> send(id)) {
        @Override boolean selected() { return !menu.upgrading()&&menu.garment() == garment; }
        @Override protected void renderWidget(GuiGraphics g, int x, int y, float tick) {
          super.renderWidget(g,x,y,tick);
          g.renderItem(icon,getX()+2,getY()+2);
        }
      });
      button.setTooltip(Tooltip.create(icon.getHoverName()));
    }
    var upgrade=addRenderableWidget(new Walnut.Control(leftPos+11,topPos+110,21,21,Component.literal("↑"),b->send(BenchMenu.UPGRADE)){
      @Override boolean selected(){return menu.upgrading();}
    });
    upgrade.setTooltip(Tooltip.create(MagicClient.text("upgrade")));
    craft = addRenderableWidget(new Walnut.Control(leftPos+208, topPos+122, 49, 18,
        Component.translatable("luminancy.bench.craft"), b -> send(BenchMenu.CRAFT)));
    craft.active = menu.ready();
  }

  private void drawPlayer(GuiGraphics g) {
    // A detached player shares the skin, never the live inventory or pose.
    for (var slot : EquipmentSlot.values()) {
      var stack = slot == menu.garment().slot() ? menu.preview() : minecraft.player.getItemBySlot(slot).copy();
      if (slot.getType() == EquipmentSlot.Type.ARMOR) preview.getInventory().armor.set(slot.getIndex(),stack);
      else if (slot == EquipmentSlot.MAINHAND) preview.getInventory().items.set(0,stack);
      else preview.getInventory().offhand.set(0,stack);
    }
    preview.yBodyRot = preview.yBodyRotO = preview.yHeadRot = preview.yHeadRotO = preview.yRotO = yaw;
    preview.setYRot(yaw);
    g.enableScissor(leftPos+38,topPos+18,leftPos+147,topPos+139);
    InventoryScreen.renderEntityInInventory(g,leftPos+92,topPos+135,50,
        new Quaternionf().rotateZ((float)Math.PI),null,preview);
    g.disableScissor();
  }

  @Override public boolean mouseClicked(double x,double y,int button) {
    rotating = button == 0 && isHovering(38,22,109,117,x,y);
    return rotating || super.mouseClicked(x,y,button);
  }
  @Override public boolean mouseDragged(double x,double y,int button,double dx,double dy) {
    if (!rotating) return super.mouseDragged(x,y,button,dx,dy);
    yaw = (yaw + (float)dx*2.5f) % 360f;
    return true;
  }
  @Override public boolean mouseReleased(double x,double y,int button) {
    if (rotating) { rotating=false; return true; }
    return super.mouseReleased(x,y,button);
  }

  private Item functionItem(int i) {
    var garment = menu.garment();
    var other = menu.getSlot(1-i).getItem();
    if (!garment.gold) return Items.LEATHER;
    return other.isEmpty() ? (i==0 ? garment.material() : Items.GOLD_INGOT)
        : other.is(Items.GOLD_INGOT) ? garment.material() : Items.GOLD_INGOT;
  }

  @Override protected void renderBg(GuiGraphics g,float tick,int mx,int my) {
    g.pose().pushPose();
    g.pose().translate(leftPos,topPos,0);
    Walnut.inventory(g,menu,imageWidth,imageHeight,BenchMenu.DIVIDER);
    Walnut.rule(g,10,17,298);
    Walnut.inset(g,37,21,111,119);
    Walnut.rule(g,157,119,148);
    for(int i=0;!menu.upgrading()&&i<2;i++) {
      var slot=menu.getSlot(i);
      if (!slot.hasItem() && (i==0 || menu.garment().gold) && (menu.garment().gold || !menu.getSlot(1).hasItem())) {
        g.renderFakeItem(new ItemStack(functionItem(i)),slot.x,slot.y);
        g.pose().pushPose();
        g.pose().translate(0,0,170);
        g.fill(slot.x,slot.y,slot.x+16,slot.y+16,0x9c200f08);
        g.pose().popPose();
      }
    }
    g.pose().popPose();
    drawPlayer(g);
  }

  @Override protected void renderLabels(GuiGraphics g,int mx,int my) {
    g.drawString(font,title,13,7,Walnut.GOLD);
    g.drawString(font,playerInventoryTitle,79,148,Walnut.TEXT);
    if(menu.upgrading()){
      var rank=menu.rank();
      g.drawString(font,MagicClient.text("piece"),157,29,Walnut.TEXT);
      if(!menu.getSlot(0).hasItem())return;
      if(rank==Rank.MASTER){g.drawString(font,MagicClient.text("max"),157,72,Walnut.GOLD);return;}
      g.drawString(font,rank.label().copy().append(" > ").append(rank.next().label()),157,72,Walnut.GOLD);
      g.drawString(font,menu.threads()+"x "+Magic.THREAD.get(rank.next()).get().getDescription().getString(),157,87,Walnut.TEXT);
      g.drawString(font,menu.cores()+"x "+Luminancy.LUMINA_CORE.get().getDescription().getString(),157,101,Walnut.TEXT);
      return;
    }
    g.drawString(font,Component.translatable("luminancy.bench.function"),158,30,Walnut.TEXT);
    var garment=menu.garment();
    for(int i=0;!menu.upgrading()&&i<2;i++) {
      var slot=menu.getSlot(i);
      var item=slot.hasItem()?slot.getItem().getItem():functionItem(i);
      if(garment.gold || i==0)
        g.drawString(font,String.valueOf(item==garment.material()?garment.count:1),slot.x-8,slot.y+4,Walnut.GOLD);
    }
    for(int i=0;i<garment.rows.size();i++) {
      var region=garment.rows.get(i);
      int y=menu.getSlot(i+2).y+4;
      g.drawString(font,region.label(),158,y,Walnut.TEXT);
      g.drawString(font,String.valueOf(region.count),275,y,Walnut.GOLD);
    }
  }

  @Override public void render(GuiGraphics g,int mx,int my,float tick) {
    craft.setMessage(menu.upgrading()?MagicClient.text("upgrade"):Component.translatable("luminancy.bench.craft"));
    craft.active=menu.ready();
    renderBackground(g);
    super.render(g,mx,my,tick);
    if(menu.upgrading()){renderTooltip(g,mx,my);return;}
    if(hoveredSlot==null || hoveredSlot.index<2 || hoveredSlot.index>=6) renderTooltip(g,mx,my);
    var garment=menu.garment();
    for(int i=0;i<garment.rows.size();i++) {
      var slot=menu.getSlot(i+2);
      if(!isHovering(157,slot.y,145,16,mx,my)) continue;
      var row=garment.rows.get(i);
      var detail=Component.translatable("luminancy.bench.region",row.label(),row.count);
      var lines=new java.util.ArrayList<Component>();
      lines.add(detail);
      if(slot.hasItem()) lines.add(slot.getItem().getHoverName());
      g.renderComponentTooltip(font,lines,mx,my);
    }
    if (isHovering(158,24,125,20,mx,my) && (hoveredSlot==null || !hoveredSlot.hasItem())) {
      var lines=new java.util.ArrayList<Component>();
      lines.add(Component.translatable("luminancy.bench.required",garment.count,garment.material().getDescription()));
      if(garment.gold) lines.add(Component.translatable("luminancy.bench.required",1,Items.GOLD_INGOT.getDescription()));
      g.renderComponentTooltip(font,lines,mx,my);
    }
  }
}

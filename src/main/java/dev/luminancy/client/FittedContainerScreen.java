package dev.luminancy.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;

/** A centered container with local slot coordinates and screen-space bounds for Forge overlays. */
public abstract class FittedContainerScreen<M extends AbstractContainerMenu> extends AbstractContainerScreen<M> {
  private final int margin;
  protected float scale=1;
  private float offsetX,offsetY;

  protected FittedContainerScreen(M menu,Inventory inv,Component title,int margin){
    super(menu,inv,title);
    this.margin=margin;
  }

  @Override protected void init(){
    super.init();
    leftPos=topPos=0;
    scale=Math.min(1,Math.min((width-2f*margin)/imageWidth,(height-2f*margin)/imageHeight));
    offsetX=(width-imageWidth*scale)/2;
    offsetY=(height-imageHeight*scale)/2;
  }

  protected final double localX(double x){return (x-offsetX)/scale;}
  protected final double localY(double y){return (y-offsetY)/scale;}
  protected final int screenX(int x){return Math.round(offsetX+x*scale);}
  protected final int screenY(int y){return Math.round(offsetY+y*scale);}

  // Round outwards so JEI never uses even a partially covered GUI pixel.
  @Override public int getGuiLeft(){return Mth.floor(offsetX);}
  @Override public int getGuiTop(){return Mth.floor(offsetY);}
  @Override public int getXSize(){return Mth.ceil(offsetX+imageWidth*scale)-getGuiLeft();}
  @Override public int getYSize(){return Mth.ceil(offsetY+imageHeight*scale)-getGuiTop();}

  @Override public void render(GuiGraphics g,int mx,int my,float partial){
    // Forge fires the background event here. Leave JEI and other overlays at window scale.
    renderBackground(g);
    var pose=g.pose();
    pose.pushPose();
    try {
      pose.translate(offsetX,offsetY,0);
      pose.scale(scale,scale,1);
      super.render(g,Mth.floor(localX(mx)),Mth.floor(localY(my)),partial);
    } finally {
      pose.popPose();
    }
  }

  @Override public boolean mouseClicked(double x,double y,int button){
    return super.mouseClicked(localX(x),localY(y),button);
  }
  @Override public boolean mouseReleased(double x,double y,int button){
    return super.mouseReleased(localX(x),localY(y),button);
  }
  @Override public boolean mouseDragged(double x,double y,int button,double dx,double dy){
    return super.mouseDragged(localX(x),localY(y),button,dx/scale,dy/scale);
  }
}

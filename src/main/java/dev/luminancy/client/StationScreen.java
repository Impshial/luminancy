package dev.luminancy.client;

import java.util.*;
import dev.luminancy.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import static dev.luminancy.Magic.Kind.*;
import static dev.luminancy.StationMenu.WIDTH;
import static dev.luminancy.StationMenu.HEIGHT;
import static dev.luminancy.StationMenu.SPLIT;
import static dev.luminancy.client.MagicClient.text;
import static dev.luminancy.client.Walnut.*;

final class StationScreen extends AbstractContainerScreen<StationMenu> {
  private int scroll;
  private float scale=1;
  private Walnut.Control action;
  private Component tooltip;
  StationScreen(StationMenu menu,Inventory inv,Component title){
    super(menu,inv,title);imageWidth=WIDTH;imageHeight=menu.split()+94;
  }
  private int value(String key){return menu.state.getInt(key);}
  private boolean busy(){return !menu.state.getString("Work").isEmpty();}
  private void send(int id){minecraft.gameMode.handleInventoryButtonClick(menu.containerId,id);}
  private void act(){
    if(busy()){send(8);return;}
    send(7);
  }
  @Override protected void init(){
    scale=Math.min(1f,Math.min(width/(float)imageWidth,height/(float)imageHeight));
    width=(int)(width/scale);height=(int)(height/scale);
    super.init();
    if(menu.kind==ORRERY)return;
    action=addRenderableWidget(new Walnut.Control(leftPos+209,topPos+171,65,17,text("transmute"),b->act()));
  }
  private void fit(GuiGraphics g,Component label,int x,int y,int width,int color){
    float s=Math.min(1,width/(float)Math.max(1,font.width(label)));
    g.pose().pushPose();g.pose().translate(x,y+(1-s)*4,0);g.pose().scale(s,s,1);g.drawString(font,label,0,0,color);g.pose().popPose();
  }
  private void line(GuiGraphics g,String str,int x,int y,int w,int color){fit(g,Component.literal(str),x,y,w,color);}
  private int rgb(Optics.Color c){return c==Optics.Color.CYAN?0x33d9c8:c.rgb;}
  private void progress(GuiGraphics g,int x,int y,int w){
    int n=value("Duration"),t=value("Ticks");
    inset(g,x,y,w,6);g.fill(x+1,y+1,x+1+(w-2)*t/Math.max(n,1),y+4,0xffefb54e);
    String seconds=n>0?"  "+String.format(Locale.ROOT,"%.1fs",Math.max(0,n-t)/20f):"";
    String key=menu.state.getString("Status");
    if(!key.isEmpty())fit(g,text(key).copy().append(seconds),x,y+8,w,menu.kind==ORRERY||key.equals("running")?TEXT:GOLD);
  }
  private Component name(String key){
    var stack=Station.material(key);
    if(stack.isEmpty()&&key.startsWith("block/")){
      var b=net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(new net.minecraft.resources.ResourceLocation(key.substring(6)));
      if(b!=null)return b.getName();
    }
    return stack.getHoverName();
  }
  private void orrery(GuiGraphics g,int mx,int my){
    fit(g,Component.translatable("item.luminancy.librum"),32,50,33,GOLD);
    fit(g,text("queue").copy().append("  "+menu.queue.size()),73,23,89,GOLD);
    inset(g,69,34,98,102);
    scroll=Math.min(scroll,Math.max(0,menu.queue.size()-5));
    boolean visible=menu.state.contains("Last");
    if(visible)for(int i=0;i<5&&scroll+i<menu.queue.size();i++){
      var key=menu.queue.get(i+scroll);int y=36+i*20;
      if(scroll+i==0)g.fill(71,y,165,y+18,0xff87451a);
      g.renderItem(Station.material(key),72,y+1);
      fit(g,name(key),91,y+5,71,TEXT);
    }
    if(visible&&!menu.queue.isEmpty()){
      fit(g,name(menu.queue.get(0)),175,23,130,GOLD);
      int x=176;
      for(var c:LibrumCatalog.COLORS)if((value("Mask")&1<<c.ordinal())!=0){
        g.drawString(font,"?",x,37,rgb(c));
        if(mx>=x&&mx<x+17&&my>=34&&my<48)tooltip=c.spectrumName();
        x+=17;
      }
    }
    progress(g,175,51,130);
    if(value("Duration")>0)line(g,value("Paid")+" / "+value("Cost")+" mB Luminall",175,71,130,TEXT);
    rule(g,173,84,133);
    String last=menu.state.getString("Last");
    fit(g,text("last"),175,90,130,GOLD);
    if(!last.isEmpty()){
      g.renderItem(Station.material(last),175,101);fit(g,name(last),195,105,111,TEXT);
      int x=174;
      for(var c:LibrumCatalog.COLORS){
        int n=menu.state.getCompound("Result").getInt(c.id());
        if(n>0){
          line(g,""+n,x,123,16,rgb(c));
          if(mx>=x&&mx<x+17&&my>=117&&my<135)tooltip=c.spectrumName().copy().append("  "+n+" SU");
          x+=17;
        }
      }
      line(g,"SU",295,123,13,GOLD);
    }
  }
  private int cell(int x,int y){return x>=37&&x<177&&y>=139&&y<169&&(x-37)%20<18?(x-37)/20:-1;}
  private void tanks(GuiGraphics g,int mx,int my){
    int hovered=cell(mx,my);
    for(int i=0;i<7;i++){
      int x=37+20*i;var cell=menu.station.tanks.get(i);
      inset(g,x,139,18,30);
      if(cell.units()>0){
        int color=rgb(cell.color());
        g.fill(x+1,168-28*cell.units()/100,x+16,168,0xff000000|color);
        g.fill(x+2,140,x+5,167,0x50ffffff);
        line(g,""+cell.units(),x+2,150,13,TEXT);
      }
      if(i==hovered)tooltip=cell.units()==0?text("empty_cell"):text("cell",cell.color().spectrumName(),cell.units(),menu.station.tanks.total(cell.color()));
    }
    g.drawCenteredString(font,text("spectra"),106,175,GOLD);
  }
  private void alchemy(GuiGraphics g){
    var p=minecraft.player;var rank=Rank.outfit(p);var low=Rank.limiting(p);
    fit(g,rank==null?text("incomplete"):rank.label(),186,23,116,GOLD);
    fit(g,text("limit",low.item().getDescription()),186,34,116,TEXT);
    inset(g,40,36,39,64);
    int i=0;
    for(var c:LibrumCatalog.COLORS){
      int n=menu.station.tanks.total(c);if(n==0)continue;
      int y=97-i*8;
      g.fill(43,y-7,43+Math.min(33,5+n/4),y,0xff000000|rgb(c));i++;
    }
    for(int j=0;j<8;j++){
      var s=menu.getSlot(j).getItem();
      if(!s.isEmpty()){
        g.pose().pushPose();g.pose().translate(47+(j%2)*13,43+j/2*12+Math.sin((minecraft.level.getGameTime()+j*5)*.14)*2,0);
        g.pose().scale(.65f,.65f,1);g.renderItem(s,0,0);g.pose().popPose();
      }
    }
    fit(g,text("mix"),40,103,42,GOLD);
    progress(g,187,99,117);
    if(value("Cost")>0)line(g,value("Cost")+" mB Luminall",187,124,117,TEXT);
  }
  @Override protected void renderBg(GuiGraphics g,float pt,int mx,int my){
    g.pose().pushPose();g.pose().translate(leftPos,topPos,0);
    inventory(g,menu,WIDTH,imageHeight,menu.split());rule(g,10,17,298);
    int n=value("Fuel");
    HearthPanel.luminall(g,n,Station.CAPACITY);
    if(isHovering(10,25,18,54,mx,my))tooltip=Component.translatable("luminancy.storage.fluid",
        Luminall.SOURCE.get().getFluidType().getDescription(),n,Station.CAPACITY);
    if(menu.kind==ORRERY)orrery(g,mx-leftPos,my-topPos);
    else{
      tanks(g,mx-leftPos,my-topPos);
      alchemy(g);
    }
    g.pose().popPose();
  }
  @Override protected void renderLabels(GuiGraphics g,int x,int y){
    g.drawString(font,title,13,7,GOLD);fit(g,playerInventoryTitle,79,menu.split()+2,150,TEXT);
  }
  @Override public boolean mouseScrolled(double x,double y,double n){
    int count=menu.queue.size()-5;
    scroll=Math.max(0,Math.min(count,scroll-(int)Math.signum(n)));return true;
  }
  @Override public boolean mouseClicked(double x,double y,int button){
    x/=scale;y/=scale;
    int a=(int)x-leftPos,b=(int)y-topPos,i=cell(a,b);
    if(menu.kind!=ORRERY&&i>=0){if(!busy())send(i);return true;}
    return super.mouseClicked(x,y,button);
  }
  @Override public boolean mouseReleased(double x,double y,int b){return super.mouseReleased(x/scale,y/scale,b);}
  @Override public boolean mouseDragged(double x,double y,int b,double dx,double dy){return super.mouseDragged(x/scale,y/scale,b,dx/scale,dy/scale);}
  @Override public void render(GuiGraphics g,int x,int y,float pt){
    x=(int)(x/scale);y=(int)(y/scale);
    g.pose().pushPose();g.pose().scale(scale,scale,1);
    tooltip=null;
    if(action!=null)action.setMessage(text(busy()?"cancel":"transmute"));
    renderBackground(g);super.render(g,x,y,pt);renderTooltip(g,x,y);
    if(tooltip!=null)g.renderTooltip(font,tooltip,x,y);
    g.pose().popPose();
  }
}

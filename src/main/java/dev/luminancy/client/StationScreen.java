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
  private Walnut.Control action,lock;
  private Component tooltip;
  StationScreen(StationMenu menu,Inventory inv,Component title){
    super(menu,inv,title);imageWidth=WIDTH;imageHeight=menu.split()+94;
  }
  private int value(String key){return menu.state.getInt(key);}
  private AlchemyMist mist;
  private int outcome,crystalRGB;
  private double finished=-100;
  private boolean running;
  @Override protected void init(){
    scale=Math.min(1f,Math.min(width/(float)imageWidth,height/(float)imageHeight));
    width=(int)(width/scale);height=(int)(height/scale);
    super.init();
    if(menu.kind!=ALCHEMY_TABLE)return;
    action=addRenderableWidget(new Walnut.Control(leftPos+139,topPos+136,76,16,text("transmute"),
        b->minecraft.gameMode.handleInventoryButtonClick(menu.containerId,locked()?StationMenu.STOP:StationMenu.TRANSMUTE)));
    lock=addRenderableWidget(new Walnut.Control(leftPos+219,topPos+136,16,16,text("lock"),
        b->minecraft.gameMode.handleInventoryButtonClick(menu.containerId,locked()?StationMenu.UNLOCK:StationMenu.LOCK)){
      @Override boolean selected(){return locked();}
      @Override void drawLabel(GuiGraphics g,int x,int y,int w,int h){
        boolean closed=locked();
        int metal=closed?0xff321606:active?0xffffcd78:0xff957b64;
        int left=x+(closed?5:8);
        g.fill(left+1,y+3,left+5,y+4,metal);
        g.fill(left,y+4,left+2,y+8,metal);
        g.fill(left+4,y+4,left+6,y+(closed?8:6),metal);
        g.fill(x+4,y+7,x+12,y+13,metal);
        g.fill(x+7,y+9,x+9,y+11,closed?0xffffd583:0xff331806);
      }
    });
  }
  private boolean locked(){return menu.state.getBoolean("Locked");}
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
  @Override protected boolean isHovering(int x,int y,int w,int h,double mx,double my){
    if(menu.kind==ALCHEMY_TABLE&&y==65&&w==16&&h==16){
      int radius=x==169?48:17;
      return super.isHovering(x+8-radius,y+8-radius,radius*2,radius*2,mx,my);
    }
    return super.isHovering(x,y,w,h,mx,my);
  }
  private void icon(GuiGraphics g,ItemStack stack,int x,float y,float size,boolean count){
    if(stack.isEmpty()||size<=0)return;
    g.pose().pushPose();
    g.pose().translate(x-size/2,y-size/2,0);g.pose().scale(size/16,size/16,1);
    g.renderItem(stack,0,0);
    g.pose().popPose();
    if(count&&stack.getCount()>1)g.renderItemDecorations(font,stack,x,(int)y);
  }
  private void fragments(GuiGraphics g,ItemStack stack,int from,int to,float t,boolean fracture){
    if(t<0||t>=1)return;
    var sprite=minecraft.getItemRenderer().getModel(stack,minecraft.level,minecraft.player,0).getParticleIcon();
    for(int i=0;i<42;i++){
      float phase=Math.min(1,Math.max(0,t*1.3f-(i%9)*.036f));
      double angle=i*2.4+phase*4;
      double radius=fracture?phase*41:(.4+Math.sin(phase*Math.PI))*(6+i%17);
      int x=(int)(from+(to-from)*phase+Math.cos(angle)*radius);
      int y=(int)(73+Math.sin(angle)*radius);
      int color=crystalRGB;
      if(!fracture&&!stack.isEmpty()){
        int pixel=sprite.getPixelRGBA(0,i*7%sprite.contents().width(),i*11%sprite.contents().height());
        if((pixel>>>24)==0)continue;
        color=(pixel&255)<<16|pixel&0xff00|(pixel>>16&255);
      }
      int size=fracture?3:2;
      g.fill(x,y,x+size,y+size,(int)(220*Math.sin(phase*Math.PI))<<24|color&0xffffff);
    }
  }
  private void alchemy(GuiGraphics g,float pt){
    long tick=minecraft.level.getGameTime();double now=tick+pt;
    var src=menu.getSlot(0).getItem();var gem=menu.getSlot(1).getItem();var dst=menu.getSlot(2).getItem();
    boolean active=value("Duration")>0;
    if(running&&!active&&outcome!=value("Outcome"))finished=now;
    running=active;outcome=value("Outcome");
    if(active)finished=-100;
    float end=(float)(now-finished)/8;
    float t=active?Math.min(1,(value("Ticks")+pt)/value("Duration")):0;
    g.fill(54,25,55,146,0xffa45e27);
    HearthPanel.gauge(g,21,29,90,value("Fuel"),Station.CAPACITY,null);
    for(int i=0;i<5;i++)g.fill(39,37+i*18,44,38+i*18,0xffc88537);
    g.drawCenteredString(font,text("fuel_label"),30,124,TEXT);
    g.drawCenteredString(font,text("source_label"),93,43,TEXT);
    g.drawCenteredString(font,text("output_label"),271,43,TEXT);
    inset(g,75,55,36,36);inset(g,253,55,36,36);inset(g,127,23,100,100);
    if(mist==null)mist=new AlchemyMist();
    if(gem.getItem() instanceof TransmutationCrystal crystal)crystalRGB=crystal.color.rgb;
    mist.draw(g,tick,crystalRGB,gem.isEmpty()?0:.31f+.55f*t);
    icon(g,src,93,73,27*(src.getCount()==1&&active?Math.max(0,1-3*t):1),true);
    icon(g,dst,271,73,27*(outcome>0?Math.min(1,end*1.3f):1),true);
    if(active)fragments(g,src,93,177,t*1.25f,false);
    else fragments(g,dst,177,271,end,outcome<0);
    if(!gem.isEmpty()){
      float y=72+(float)Math.sin(now*.115)*1.8f;
      icon(g,gem,177,y,29,false);
      int bar=(int)y+16;
      g.fill(166,bar,188,bar+3,0xff0b0609);
      int n=TransmutationCrystal.remaining(gem);
      g.fill(167,bar+1,167+Math.max(1,n*20/(100*TransmutationCrystal.LIFE)),bar+2,
          n<1000?0xffff594e:0xff92e72c);
    }
  }
  @Override public void removed(){
    if(mist!=null){mist.close();mist=null;}
    super.removed();
  }
  @Override protected void renderBg(GuiGraphics g,float pt,int mx,int my){
    g.pose().pushPose();g.pose().translate(leftPos,topPos,0);
    if(menu.kind==ALCHEMY_TABLE)alchemyInventory(g);
    else inventory(g,menu,WIDTH,imageHeight,menu.split());
    rule(g,10,17,298);
    int n=value("Fuel");
    if(menu.kind==ORRERY){
      HearthPanel.luminall(g,n,Station.CAPACITY);
      orrery(g,mx-leftPos,my-topPos);
    }else alchemy(g,pt);
    if(menu.kind==ORRERY?isHovering(10,25,18,54,mx,my):isHovering(21,29,18,90,mx,my))
      tooltip=Component.translatable("luminancy.storage.fluid",Luminall.SOURCE.get().getFluidType().getDescription(),n,Station.CAPACITY);
    g.pose().popPose();
  }
  private void alchemyInventory(GuiGraphics g){
    int split=menu.split(),width=220,ruleX=StationMenu.ALCHEMY_GRID_X-9;
    panel(g,(WIDTH-width)/2,split,width,imageHeight-split);
    panel(g,0,0,WIDTH,split+2);
    g.fill(ruleX,split+5,ruleX+1,imageHeight-6,0xffc17a32);
    g.fill(ruleX+1,split+5,ruleX+2,imageHeight-6,0xff582b11);
    for(var slot:menu.slots)if(slot.index>=StationMenu.GEAR_START){
      int pad=slot.index<StationMenu.GEAR_END?2:1;
      inset(g,slot.x-pad,slot.y-pad,16+2*pad,16+2*pad);
    }
  }
  @Override protected void renderLabels(GuiGraphics g,int x,int y){
    if(menu.kind==ALCHEMY_TABLE)for(int i=0;i<3;i++){
      var slot=menu.getSlot(i);
      if(isHovering(slot.x,slot.y,16,16,x,y)){
        hoveredSlot=slot;
        int r=i==1?49:17;
        g.renderOutline(slot.x+8-r,slot.y+8-r,2*r,2*r,0xffe6aa57);
        if(i==1&&!slot.hasItem())tooltip=text("crystal_missing");
      }
    }
    g.drawString(font,title,13,7,GOLD);
    var first=menu.firstStorageSlot();
    fit(g,playerInventoryTitle,first.x,first.y-(menu.kind==ALCHEMY_TABLE?11:10),150,TEXT);
  }
  @Override public boolean mouseScrolled(double x,double y,double n){
    int count=menu.queue.size()-5;
    scroll=Math.max(0,Math.min(count,scroll-(int)Math.signum(n)));return true;
  }
  @Override public boolean mouseClicked(double x,double y,int button){
    x/=scale;y/=scale;
    return super.mouseClicked(x,y,button);
  }
  @Override public boolean mouseReleased(double x,double y,int b){return super.mouseReleased(x/scale,y/scale,b);}
  @Override public boolean mouseDragged(double x,double y,int b,double dx,double dy){return super.mouseDragged(x/scale,y/scale,b,dx/scale,dy/scale);}
  @Override public void render(GuiGraphics g,int x,int y,float pt){
    x=(int)(x/scale);y=(int)(y/scale);
    g.pose().pushPose();g.pose().scale(scale,scale,1);
    tooltip=null;
    var status=menu.state.getString("Status");
    if(action!=null){
      boolean other=menu.state.getBoolean("Other");
      action.active=!other && (locked() || status.equals("ready"));
      action.setMessage(text(locked()?"stop":"transmute"));
      lock.active=!other;
      lock.setMessage(text(other?"in_use":locked()?"unlock":"lock"));
    }
    renderBackground(g);
    menu.drawingChamber=menu.kind==ALCHEMY_TABLE;
    try{super.render(g,x,y,pt);}finally{menu.drawingChamber=false;}
    renderTooltip(g,x,y);
    if(action!=null&&action.isHovered()&&!status.isEmpty()){
      List<Component> lines=new ArrayList<>();
      if(locked())lines.add(text("stop_repeat"));
      if(menu.state.getBoolean("Other"))lines.add(text("in_use"));
      else if(!locked() || !status.equals("ready"))lines.add(text(status));
      if(menu.state.contains("Rank"))lines.add(text("requirements",value("Input"),Rank.valueOf(menu.state.getString("Rank")).label(),
          value("Cost"),TransmutationCrystal.points(value("Wear"))));
      g.renderComponentTooltip(font,lines,x,y);
    }
    if(lock!=null && lock.isHovered())g.renderTooltip(font,lock.getMessage(),x,y);
    if(tooltip!=null)g.renderTooltip(font,tooltip,x,y);
    g.pose().popPose();
  }
}

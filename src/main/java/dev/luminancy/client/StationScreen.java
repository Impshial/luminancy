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
  private int mode,scroll,selectedSlot,offset;
  private float scale=1;
  private Walnut.Control clear;
  private MagicRecipe selected;
  private Walnut.Control action;
  private Component tooltip;
  private List<MagicRecipe> choices=List.of();
  StationScreen(StationMenu menu,Inventory inv,Component title){
    super(menu,inv,title);imageWidth=WIDTH;imageHeight=menu.split()+94;
  }
  private int value(String key){return menu.state.getInt(key);}
  private boolean busy(){return !menu.state.getString("Work").isEmpty();}
  private void send(int id){minecraft.gameMode.handleInventoryButtonClick(menu.containerId,id);}
  private void act(){
    if(busy()){send(8);return;}
    if(menu.kind==ALCHEMY_TABLE){send(7);return;}
    if(mode==0&&!menu.canLearn(selected))return;
    if(mode==2)send(9);
    else if(selected!=null)LuminaNetwork.workstation(menu,mode==1?StationMenu.Action.PREPARE:StationMenu.Action.LEARN,
        selected.spell().ordinal(),mode==1?selectedSlot:-1);
  }
  @Override protected void init(){
    scale=Math.min(1f,Math.min(width/(float)imageWidth,height/(float)imageHeight));
    width=(int)(width/scale);height=(int)(height/scale);
    super.init();
    if(menu.kind==ORRERY)return;
    if(menu.kind==WAND_CRAFTER)for(int i=0;i<3;i++){
      int tab=i;
      addRenderableWidget(new Walnut.Control(leftPos+32+i*48,topPos+21,47,15,text(List.of("learn","prepare","upgrade").get(i)),
          b->{mode=tab;scroll=offset=0;selected=null;selectedSlot=0;}){@Override boolean selected(){return mode==tab;}});
    }
    if(menu.kind==WAND_CRAFTER)clear=addRenderableWidget(new Walnut.Control(leftPos+246,topPos+171,64,17,
        text("clear_slot"),b->LuminaNetwork.workstation(menu,StationMenu.Action.CLEAR_SLOT,-1,selectedSlot)));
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
  private void wandCrafter(GuiGraphics g,int mx,int my){
    g.drawString(font,">",60,68,GOLD);g.drawString(font,">",134,68,GOLD);
    if(!menu.wand().isEmpty())fit(g,Rank.of(menu.wand()).label(),34,90,50,GOLD);
    if(mode==1&&!menu.wand().isEmpty()&&!busy()){
      for(int i=0;i<Rank.of(menu.wand()).slots;i++){
        int x=35+i*18;
        inset(g,x,111,17,16);var s=Spell.slot(menu.wand(),i);
        if(i==selectedSlot)g.fill(x+1,112,x+15,126,0xff965526);
        line(g,""+(i+1),x+5,115,10,s==null?0xaaa099:rgb(s.color));
        if(mx>=x&&mx<x+17&&my>=111&&my<127)tooltip=s==null?text("empty"):s.title();
      }
    }else progress(g,37,108,137);
    if(choices.size()>4){
      int y=21+34*scroll/(choices.size()-4);
      g.fill(306,21,309,69,0xff2d170c);g.fill(306,y,309,y+14,0xffd78b44);
    }
    if(mode!=2)for(int i=0;i<4&&i+scroll<choices.size();i++){
      var r=choices.get(i+scroll);int y=21+i*12;
      boolean hover=mx>=183&&mx<305&&my>=y&&my<y+12;
      g.fill(183,y,305,y+11,selected==r?0xff914b19:hover?0xff633414:0xff281007);
      g.drawString(font,r.spell().title(),187,y+2,rgb(r.spell().color));
      if(hover)tooltip=r.spell().description();
    }
    if(choices.isEmpty())fit(g,text(menu.wand().isEmpty()?"wand":mode==2?"max":"none"),184,32,120,GOLD);
    if(selected==null)return;
    if(mode==1){
      var current=Spell.slot(menu.wand(),selectedSlot);
      fit(g,current==null?text("empty"):current.title(),186,84,115,GOLD);
      g.drawString(font,selected.spell().title(),186,101,TEXT);
      costs(g,112);return;
    }
    if(mode==2)fit(g,selected.rank().label().copy().append(" > ").append(selected.rank().next().label()),184,27,118,GOLD);
    int y=mode==2?45:73,rows=mode==2?6:4;
    var header=text("have_need");
    g.drawString(font,header,304-font.width(header),y,GOLD);
    int count=selected.items().size()+selected.spectra().size();
    offset=Math.min(offset,Math.max(0,count-rows));
    if(count>rows){
      int top=y+11,bar=rows*13;
      g.fill(306,top,309,top+bar,0xff2d170c);
      int thumb=top+offset*(bar-12)/(count-rows);
      g.fill(306,thumb,309,thumb+12,0xffd78b44);
    }
    int index=-offset;
    for(var e:selected.items().entrySet()){
      int row=index++;
      if(row<0||row>=rows)continue;
      var item=new ItemStack(e.getKey());int yy=y+11+row*13;
      g.pose().pushPose();g.pose().translate(182,yy,0);g.pose().scale(.75f,.75f,1);g.renderItem(item,0,0);g.pose().popPose();
      requirement(g,mx,my,196,yy,item.getHoverName(),TEXT,selected.count(menu.station.inventory,e.getKey()),e.getValue(),"");
    }
    for(var e:selected.spectra().entrySet()){
      int row=index++;
      if(row<0||row>=rows)continue;
      var c=e.getKey();
      requirement(g,mx,my,183,y+11+row*13,c.spectrumName(),rgb(c),menu.station.tanks.total(c),e.getValue()," SU");
    }
    if(!busy()&&value("Fuel")<selected.fluid()){
      g.drawCenteredString(font,"!",19,126,0xff7464);
      if(mx<33&&my>=25&&my<=136)tooltip=text("low_fuel");
    }
    g.drawString(font,text("time",MagicRecipe.seconds(selected.ticks())),183,137,GOLD);
    if(mode==0)costs(g,148);
  }
  private void requirement(GuiGraphics g,int mx,int my,int x,int y,Component name,int color,int have,int need,String unit){
    String count=have+" / "+need+unit;
    int end=304-font.width(count);
    g.drawString(font,font.plainSubstrByWidth(name.getString(),end-x-3),x,y+2,color);
    g.drawString(font,count,end,y+2,have<need?0xff786e:TEXT);
    if(mx>=181&&mx<=305&&my>=y&&my<y+13)tooltip=name.copy().append("  "+count);
  }
  private void costs(GuiGraphics g,int y){
    g.drawString(font,text("cast_cost",selected.lumina()),183,y,TEXT);
    g.drawString(font,text("cooldown",MagicRecipe.seconds(selected.cooldown())),183,y+11,TEXT);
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
      if(menu.kind==ALCHEMY_TABLE)alchemy(g);else wandCrafter(g,mx-leftPos,my-topPos);
    }
    g.pose().popPose();
  }
  @Override protected void renderLabels(GuiGraphics g,int x,int y){
    g.drawString(font,title,13,7,GOLD);fit(g,playerInventoryTitle,79,menu.split()+2,150,TEXT);
  }
  @Override public boolean mouseScrolled(double x,double y,double n){
    if(menu.kind==WAND_CRAFTER&&mode!=1&&selected!=null&&x/scale-leftPos>=181&&y/scale-topPos>=70){
      offset=Math.max(0,offset-(int)Math.signum(n));return true;
    }
    int count=menu.kind==ORRERY?menu.queue.size()-5:choices.size()-4;
    scroll=Math.max(0,Math.min(count,scroll-(int)Math.signum(n)));return true;
  }
  @Override public boolean mouseClicked(double x,double y,int button){
    x/=scale;y/=scale;
    int a=(int)x-leftPos,b=(int)y-topPos,i=cell(a,b);
    if(menu.kind!=ORRERY&&i>=0){if(!busy())send(i);return true;}
    if(menu.kind==WAND_CRAFTER&&button==0){
      if(mode!=2&&a>=183&&a<305&&b>=21&&b<69){
        int k=scroll+(b-21)/12;if(k<choices.size()){selected=choices.get(k);offset=0;}return true;
      }
      if(mode==1&&a>=35&&a<35+18*Rank.of(menu.wand()).slots&&b>=111&&b<127){selectedSlot=(a-35)/18;return true;}
    }
    return super.mouseClicked(x,y,button);
  }
  @Override public boolean mouseReleased(double x,double y,int b){return super.mouseReleased(x/scale,y/scale,b);}
  @Override public boolean mouseDragged(double x,double y,int b,double dx,double dy){return super.mouseDragged(x/scale,y/scale,b,dx/scale,dy/scale);}
  @Override public void render(GuiGraphics g,int x,int y,float pt){
    x=(int)(x/scale);y=(int)(y/scale);
    g.pose().pushPose();g.pose().scale(scale,scale,1);
    tooltip=null;
    if(menu.kind==WAND_CRAFTER){
      choices=menu.options(mode);scroll=Math.min(scroll,Math.max(0,choices.size()-4));
      if(selected==null||!choices.contains(selected))selected=choices.isEmpty()?null:choices.get(0);
      selectedSlot=Math.min(Rank.of(menu.wand()).slots-1,selectedSlot);
    }
    if(action!=null){
      if(clear!=null){
        clear.visible=mode==1&&!busy();
        clear.active=clear.visible&&!menu.wand().isEmpty()&&Spell.slot(menu.wand(),selectedSlot)!=null;
        action.setX(leftPos+(clear.visible?179:209));
      }
      action.setMessage(text(busy()?"cancel":menu.kind==ALCHEMY_TABLE?"transmute":mode==0?"learn":mode==2?"upgrade":"prepare"));
      action.active=busy()||menu.kind==ALCHEMY_TABLE||selected!=null&&(mode!=0||menu.canLearn(selected));
    }
    renderBackground(g);super.render(g,x,y,pt);renderTooltip(g,x,y);
    if(tooltip!=null)g.renderTooltip(font,tooltip,x,y);
    g.pose().popPose();
  }
}

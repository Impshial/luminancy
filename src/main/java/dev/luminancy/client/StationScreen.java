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
  private int mode,scroll,selectedSlot;
  private MagicRecipe selected;
  private Walnut.Control action;
  private Component tooltip;
  private List<MagicRecipe> choices=List.of();
  StationScreen(StationMenu menu,Inventory inv,Component title){
    super(menu,inv,title);imageWidth=WIDTH;imageHeight=HEIGHT;
  }
  private int value(String key){return menu.state.getInt(key);}
  private boolean busy(){return !menu.state.getString("Work").isEmpty();}
  private void send(int id){minecraft.gameMode.handleInventoryButtonClick(menu.containerId,id);}
  private void act(){
    if(busy()){send(8);return;}
    if(menu.kind==ALCHEMY_TABLE){send(7);return;}
    if(mode==2)send(9);
    else send(10+(mode==1?10*(selectedSlot+1):0)+(selected==null?9:selected.spell().ordinal()));
  }
  @Override protected void init(){
    super.init();
    if(menu.kind==ORRERY)return;
    if(menu.kind==WANDCRAFTING_CRADLE)for(int i=0;i<3;i++){
      int tab=i;
      addRenderableWidget(new Walnut.Control(leftPos+32+i*48,topPos+21,47,15,text(List.of("learn","prepare","upgrade").get(i)),
          b->{mode=tab;scroll=0;selected=null;selectedSlot=0;}){@Override boolean selected(){return mode==tab;}});
    }
    action=addRenderableWidget(new Walnut.Control(leftPos+209,topPos+121,76,17,text("transmute"),b->act()));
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
  private int cell(int x,int y){return x>=37&&x<177&&y>=108&&y<140?(x-37)/20:-1;}
  private void tanks(GuiGraphics g,int mx,int my){
    int hovered=cell(mx,my);
    for(int i=0;i<7;i++){
      int x=37+20*i;var cell=menu.station.tanks.get(i);
      inset(g,x,108,18,30);
      if(cell.units()>0){
        int color=rgb(cell.color());
        g.fill(x+1,137-28*cell.units()/100,x+16,137,0xff000000|color);
        g.fill(x+2,109,x+5,136,0x50ffffff);
        line(g,""+cell.units(),x+2,119,13,TEXT);
      }
      if(i==hovered)tooltip=cell.units()==0?text("empty_cell"):text("cell",cell.color().spectrumName(),cell.units(),menu.station.tanks.total(cell.color()));
    }
    int y=154;
    int types=(int)LibrumCatalog.COLORS.stream().filter(c->menu.station.tanks.total(c)>0).count();
    if(types>0)panel(g,0,145,69,14+(types+1)*11);
    for(var c:LibrumCatalog.COLORS){
      int amount=menu.station.tanks.total(c);
      if(amount>0){
        fit(g,c.spectrumName().copy().append(" "+amount),5,y,58,rgb(c));y+=11;
      }
    }
    if(y>154)line(g,"mB",5,y,56,GOLD);
  }
  private void alchemy(GuiGraphics g){
    var p=minecraft.player;var rank=Rank.outfit(p);var low=Rank.limiting(p);
    fit(g,rank==null?text("incomplete"):rank.label(),186,23,116,GOLD);
    fit(g,text("limit",low.item().getDescription()),186,34,116,TEXT);
    inset(g,35,29,39,64);
    int i=0;
    for(var c:LibrumCatalog.COLORS){
      int n=menu.station.tanks.total(c);if(n==0)continue;
      int y=90-i*8;
      g.fill(38,y-7,38+Math.min(33,5+n/4),y,0xff000000|rgb(c));i++;
    }
    for(int j=0;j<8;j++){
      var s=menu.getSlot(j).getItem();
      if(!s.isEmpty()){
        g.pose().pushPose();g.pose().translate(42+(j%2)*13,36+j/2*12+Math.sin((minecraft.level.getGameTime()+j*5)*.14)*2,0);
        g.pose().scale(.65f,.65f,1);g.renderItem(s,0,0);g.pose().popPose();
      }
    }
    fit(g,text("mix"),35,96,42,GOLD);
    progress(g,187,73,117);
    if(value("Cost")>0)line(g,value("Cost")+" mB Luminall",187,97,117,TEXT);
  }
  private void cradle(GuiGraphics g,int mx,int my){
    g.drawString(font,">",60,60,GOLD);g.drawString(font,">",134,60,GOLD);
    if(!menu.wand().isEmpty())fit(g,Rank.of(menu.wand()).label(),34,78,40,GOLD);
    if(mode==1&&!menu.wand().isEmpty()&&!busy()){
      for(int i=0;i<Rank.of(menu.wand()).slots;i++){
        int x=35+i*18;
        inset(g,x,88,17,16);var s=Spell.slot(menu.wand(),i);
        if(i==selectedSlot)g.fill(x+1,89,x+15,103,0xff965526);
        line(g,""+(i+1),x+5,92,10,s==null?0xaaa099:rgb(s.color));
        if(mx>=x&&mx<x+17&&my>=88&&my<104)tooltip=s==null?text("empty"):s.title();
      }
    }else progress(g,75,86,101);
    if(choices.size()>4){
      int y=21+34*scroll/(choices.size()-4);
      g.fill(306,21,309,69,0xff2d170c);g.fill(306,y,309,y+14,0xffd78b44);
    }
    if(mode!=2)for(int i=0;i<4&&i+scroll<choices.size();i++){
      var r=choices.get(i+scroll);int y=21+i*12;
      g.fill(183,y,305,y+11,selected==r?0xff914b19:mx>=183&&mx<305&&my>=y&&my<y+12?0xff633414:0xff281007);
      fit(g,r.spell().title(),187,y+2,112,rgb(r.spell().color));
      if(mx>=183&&mx<305&&my>=y&&my<y+12)tooltip=r.spell().description();
    }
    if(choices.isEmpty())fit(g,text(menu.wand().isEmpty()?"wand":mode==2?"max":"none"),184,32,120,GOLD);
    if(selected==null)return;
    if(mode==1){
      var current=Spell.slot(menu.wand(),selectedSlot);
      fit(g,current==null?text("empty"):current.title(),186,79,115,GOLD);
      fit(g,selected.spell().title().copy().append("  "+selected.lumina()+" Lumina"),186,94,115,TEXT);
      return;
    }
    if(mode==2)fit(g,selected.rank().label().copy().append(" > ").append(selected.rank().next().label()),184,27,118,GOLD);
    int x=185,y=mode==2?46:72;
    for(var entry:selected.items().entrySet()){
      var item=new ItemStack(entry.getKey(),entry.getValue());g.renderItem(item,x,y);
      g.renderItemDecorations(font,item,x,y,""+entry.getValue());
      if(selected.count(menu.station.inventory,entry.getKey())<entry.getValue())g.fill(x,y+16,x+16,y+18,0xfff9634b);
      if(mx>=x&&mx<x+18&&my>=y&&my<y+18)tooltip=item.getHoverName();
      x+=20;
    }
    x=185;
    for(var entry:selected.spectra().entrySet()){
      var c=entry.getKey();int need=entry.getValue();
      line(g,""+need,x,y+21,16,rgb(c));
      if(menu.station.tanks.total(c)<need)g.fill(x,y+30,x+14,y+31,0xfff9634b);
      if(mx>=x&&mx<x+17&&my>=y+20&&my<y+32)tooltip=text("total",c.spectrumName(),menu.station.tanks.total(c),need);
      x+=17;
    }
    line(g,selected.fluid()+" mB    "+selected.ticks()/20f+"s",185,y+34,118,value("Fuel")<selected.fluid()?0xff735d:TEXT);
  }
  @Override protected void renderBg(GuiGraphics g,float pt,int mx,int my){
    g.pose().pushPose();g.pose().translate(leftPos,topPos,0);
    inventory(g,menu,WIDTH,HEIGHT,SPLIT);rule(g,10,17,298);
    int n=value("Fuel");
    HearthPanel.gauge(g,10,n,Station.CAPACITY,null);
    g.drawCenteredString(font,""+n,19,85,TEXT);
    g.fill(7,96,31,97,0xffa76839);
    g.drawCenteredString(font,""+Station.CAPACITY,19,101,TEXT);
    g.drawCenteredString(font,"mB",19,113,GOLD);
    if(isHovering(10,25,18,54,mx,my))tooltip=Component.translatable("luminancy.storage.fluid",
        Luminall.SOURCE.get().getFluidType().getDescription(),n,Station.CAPACITY);
    if(menu.kind==ORRERY)orrery(g,mx-leftPos,my-topPos);
    else{
      tanks(g,mx-leftPos,my-topPos);
      if(menu.kind==ALCHEMY_TABLE)alchemy(g);else cradle(g,mx-leftPos,my-topPos);
    }
    g.pose().popPose();
  }
  @Override protected void renderLabels(GuiGraphics g,int x,int y){
    g.drawString(font,title,13,7,GOLD);fit(g,playerInventoryTitle,79,148,150,TEXT);
  }
  @Override public boolean mouseScrolled(double x,double y,double n){
    int count=menu.kind==ORRERY?menu.queue.size()-5:choices.size()-4;
    scroll=Math.max(0,Math.min(count,scroll-(int)Math.signum(n)));return true;
  }
  @Override public boolean mouseClicked(double x,double y,int button){
    int a=(int)x-leftPos,b=(int)y-topPos,i=cell(a,b);
    if(menu.kind!=ORRERY&&i>=0){if(!busy())send(i);return true;}
    if(menu.kind==WANDCRAFTING_CRADLE&&button==0){
      if(mode!=2&&a>=183&&a<305&&b>=21&&b<69){
        int k=scroll+(b-21)/12;if(k<choices.size())selected=choices.get(k);return true;
      }
      if(mode==1&&a>=35&&a<35+18*Rank.of(menu.wand()).slots&&b>=88&&b<104){selectedSlot=(a-35)/18;return true;}
    }
    return super.mouseClicked(x,y,button);
  }
  @Override public void render(GuiGraphics g,int x,int y,float pt){
    tooltip=null;
    if(menu.kind==WANDCRAFTING_CRADLE){
      choices=menu.options(mode);scroll=Math.min(scroll,Math.max(0,choices.size()-4));
      if(selected==null||!choices.contains(selected))selected=choices.isEmpty()?null:choices.get(0);
      selectedSlot=Math.min(Rank.of(menu.wand()).slots-1,selectedSlot);
    }
    if(action!=null){
      action.setMessage(text(busy()?"cancel":menu.kind==ALCHEMY_TABLE?"transmute":mode==0?"learn":mode==2?"upgrade":"prepare"));
      action.active=busy()||menu.kind==ALCHEMY_TABLE||selected!=null;
    }
    renderBackground(g);super.render(g,x,y,pt);renderTooltip(g,x,y);
    if(tooltip!=null)g.renderTooltip(font,tooltip,x,y);
  }
}

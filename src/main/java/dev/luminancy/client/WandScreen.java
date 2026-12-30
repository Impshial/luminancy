package dev.luminancy.client;

import com.mojang.math.Axis;
import dev.luminancy.*;
import dev.luminancy.StationMenu.Tab;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import static dev.luminancy.client.MagicClient.text;
import static dev.luminancy.client.Walnut.*;

final class WandScreen extends AbstractContainerScreen<StationMenu> {
  private static final int LIST=82, TOP=24, PITCH=13;
  private Tab shown;
  private int scroll,slot=-1;
  private boolean dragging;
  private float angle,scale=1;
  private List<MagicRecipe> choices=List.of();
  private MagicRecipe selection;
  private Walnut.Control action,clear;
  private Component tip;
  private ItemStack hover=ItemStack.EMPTY,previous=ItemStack.EMPTY;

  WandScreen(StationMenu menu,Inventory inv,Component title){
    super(menu,inv,title);imageWidth=350;imageHeight=244;
  }
  private boolean busy(){return !menu.state.getString("Work").isEmpty();}
  private void send(int id){minecraft.gameMode.handleInventoryButtonClick(menu.containerId,id);}
  private boolean craft(){return menu.tab()==Tab.CRAFT;}
  private boolean learn(){return menu.tab()==Tab.LEARN;}
  private int rows(){return learn()?6:8;}
  private void submit(){
    if(craft()){if(menu.canCraft())LuminaNetwork.craftWand(menu);return;}
    if(learn()&&busy()){send(8);return;}
    if(selection!=null && (learn()?menu.canLearn(selection):slot>=0))
      LuminaNetwork.workstation(menu,learn()?StationMenu.Action.LEARN:StationMenu.Action.PREPARE,
          selection.spell().ordinal(),learn()?-1:slot);
  }
  private Walnut.Control button(int x,int y,int w,Component label,Tab tab,Runnable click){
    return addRenderableWidget(new Walnut.Control(leftPos+x,topPos+y,w,17,label,b->click.run()){
      @Override boolean selected(){return tab==null?active:tab==menu.tab();}
      @Override protected void renderWidget(GuiGraphics g,int mx,int my,float pt){
        int x=getX(),y=getY(),w=getWidth();
        inset(g,x,y,w,17);
        boolean hot=active&&isHoveredOrFocused();
        g.fill(x+1,y+1,x+w-1,y+16,hot?0xffffdf81:selected()?0xffe19736:0xff74401f);
        g.fillGradient(x+2,y+2,x+w-2,y+15,selected()?0xffd88723:hot?0xff77401b:0xff43210d,
            selected()?0xff883909:0xff200f06);
        int pad=Math.max(3,(w-WandScreen.this.font.width(getMessage()))/2);
        fit(g,getMessage(),x+pad,y+5,w-6,active?TEXT:0xaa907c);
      }
    });
  }
  @Override protected void init(){
    scale=Math.min(1,Math.min(width/(float)imageWidth,height/(float)imageHeight));
    width=(int)(width/scale);height=(int)(height/scale);
    super.init();
    for(var tab:Tab.values())button(0,23+tab.ordinal()*19,42,text(tab.name().toLowerCase(Locale.ROOT)),tab,
        ()->{if(tab!=menu.tab())send(StationMenu.TAB_BUTTON+tab.ordinal());});
    action=button(259,113,80,text("craft"),null,this::submit);
    clear=button(183,113,73,text("clear_slot"),null,
        ()->LuminaNetwork.workstation(menu,StationMenu.Action.CLEAR_SLOT,-1,slot));
    update();
  }
  private void update(){
    if(shown!=menu.tab()||!ItemStack.matches(menu.wand(),previous)){
      if(shown!=menu.tab() || previous.isEmpty() || menu.wand().isEmpty()
          || Rank.of(previous)!=Rank.of(menu.wand())){
        slot=-1;scroll=0;selection=null;dragging=false;angle=0;
      }
      shown=menu.tab();previous=menu.wand().copy();
    }
    choices=menu.options();
    scroll=Math.min(scroll,Math.max(0,choices.size()-rows()));
    if(selection==null||!choices.contains(selection))selection=choices.isEmpty()?null:choices.get(scroll);
    if(busy()&&learn())for(var r:choices)if(r.id().toString().equals(menu.state.getString("Work")))selection=r;
    boolean attune=shown==Tab.ATTUNE;
    clear.visible=attune;
    clear.active=attune&&!busy()&&slot>=0&&menu.prepared(slot)!=null;
    action.setMessage(text(craft()?(menu.wand().isEmpty()?"craft":"apply_changes"):learn()?(busy()?"cancel":"learn"):"attune"));
    action.active=craft()?menu.canCraft():learn()?busy()||menu.canLearn(selection):
        !busy() && selection!=null && slot>=0 && menu.prepared(slot)!=selection.spell();
  }
  private void fit(GuiGraphics g,Component c,int x,int y,int w,int color){
    float k=Math.min(1,w/(float)Math.max(1,font.width(c)));
    var pose=g.pose();pose.pushPose();pose.translate(x,y+4*(1-k),0);pose.scale(k,k,1);
    g.drawString(font,c,0,0,color);pose.popPose();
  }
  private void value(GuiGraphics g,String key,Component c,int y){
    fit(g,text(key),258,y,34,TEXT);
    if(c!=null)fit(g,c,338-Math.min(41,font.width(c)),y,41,GOLD);
  }
  private static boolean inside(int mx,int my,int x,int y,int w,int h){
    return mx>=x&&my>=y&&mx<x+w&&my<y+h;
  }
  private void parts(GuiGraphics g,int mx,int my){
    var edit=menu.edit;
    g.fill(88,26,89,130,0xffa86129);g.fill(250,26,251,130,0xffa86129);
    for(int i=0;i<4;i++){
      int y=29+27*i;
      if(edit.changed(i)){
        g.fill(98,y-2,118,y+18,0xffffbc47);inset(g,99,y-1,18,18);
      }
      if(edit.getItem(i).isEmpty()&&!menu.wand().isEmpty()){
        var part=edit.part(i);
        g.renderItem(part,100,y);
        if(inside(mx,my,100,y,16,16))hover=part;
      }
      fit(g,text(List.of("crystal","housing","handle","cap").get(i)),122,y+4,39,TEXT);
    }
    inset(g,166,35,78,78);
    var candidate=edit.preview();
    if(!candidate.isEmpty()){
      var pose=g.pose();pose.pushPose();pose.translate(205,74,0);
      pose.mulPose(Axis.ZP.rotationDegrees(angle));
      float factor=4.85f/(float)Math.max(1,1.42*Math.abs(Math.sin(Math.toRadians(2*angle))));
      pose.scale(factor,factor,1);g.renderItem(candidate,-8,-8);pose.popPose();
    }
    rule(g,258,34,80);
    var rank=edit.rank();
    value(g,"wand_rank",rank==null?null:rank.label(),46);
    value(g,"capacity",rank==null?null:text("stored",rank.capacity),60);
    fit(g,text("slots"),258,74,60,TEXT);
    if(rank!=null){String n=""+rank.slots;g.drawString(font,n,338-font.width(n),74,GOLD);}
    if(!action.active && !busy() && !candidate.isEmpty() && !menu.wand().isEmpty()
        && java.util.stream.IntStream.range(0,4).anyMatch(edit::changed))
      fit(g,text("return_space"),258,94,80,0xff9785);
  }
  private void spells(GuiGraphics g,int mx,int my){
    int h=rows()*PITCH;
    inset(g,LIST-2,TOP-2,98,h+4);
    if(choices.isEmpty())fit(g,text(menu.wand().isEmpty()?"wand":"none"),86,30,85,GOLD);
    for(int i=0;i<rows()&&scroll+i<choices.size();i++){
      var r=choices.get(i+scroll);int y=TOP+i*PITCH;
      boolean hot=inside(mx,my,LIST,y,90,PITCH);
      g.fill(LIST,y,LIST+90,y+PITCH-1,r==selection?0xff8b4414:hot?0xff62381e:0xff251307);
      g.fill(LIST+1,y+2,LIST+3,y+10,0xff000000|r.spell().color.rgb);
      fit(g,r.spell().title(),LIST+6,y+2,82,r==selection?GOLD:TEXT);
    }
    if(choices.size()>rows()){
      int y=TOP+(h-12)*scroll/(choices.size()-rows());
      g.fill(173,y,176,y+12,0xffe39749);
    }
    if(selection!=null){
      var r=selection;
      fit(g,r.spell().title(),184,23,96,GOLD);
      fit(g,r.rank().label(),339-Math.min(54,font.width(r.rank().label())),23,54,TEXT);
      rule(g,184,34,155);
      var description=r.spell().description();
      int available=learn()?19:31;
      float k=1;
      // Reflow as we reduce the type size so long descriptions stay as legible as possible.
      while(k>.4f && font.split(description,(int)(155/k)).size()*font.lineHeight*k>available)k-=.025f;
      var pose=g.pose();pose.pushPose();pose.translate(184,38,0);pose.scale(k,k,1);
      int y=0;
      for(var line:font.split(description,(int)(155/k))){g.drawString(font,line,0,y,TEXT);y+=font.lineHeight;}
      pose.popPose();
      fit(g,text("cast_cost",r.lumina()).copy().append("   ").append(text("cooldown",MagicRecipe.seconds(r.cooldown()))),
          184,learn()?58:71,155,GOLD);
    }
    if(learn())supplies(g,mx,my);else attune(g,mx,my);
  }
  private void supplies(GuiGraphics g,int mx,int my){
    int fluid=menu.state.getInt("Fuel");
    inset(g,54,88,21,41);
    g.fill(55,128-39*fluid/Station.CAPACITY,74,128,Luminall.COLOR);
    fit(g,Component.literal(""+fluid),56,105,17,TEXT);
    if(inside(mx,my,54,88,21,41))tip=Component.translatable("luminancy.storage.fluid",
        Luminall.SOURCE.get().getFluidType().getDescription(),fluid,Station.CAPACITY);
    for(int i=0;i<7;i++){
      int x=81+14*i;var c=menu.station.tanks.get(i);
      inset(g,x,107,13,23);
      if(c.units()>0){
        g.fill(x+1,129-21*c.units()/100,x+12,129,0xff000000|c.color().rgb);
        fit(g,Component.literal(""+c.units()),x+1,115,11,TEXT);
      }
      if(inside(mx,my,x,107,13,23))tip=c.units()==0?text("empty_cell"):
          text("cell",c.color().spectrumName(),c.units(),menu.station.tanks.total(c.color()));
    }
    g.drawString(font,">",306,95,GOLD);
    if(selection==null)return;
    var r=selection;int i=0;
    for(var entry:r.items().entrySet()){
      int x=186+18*i++;
      var item=new ItemStack(entry.getKey(),entry.getValue());
      var pose=g.pose();pose.pushPose();pose.translate(x,69,0);pose.scale(.9f,.9f,1);
      g.renderItem(item,0,0);g.renderItemDecorations(font,item,0,0);pose.popPose();
      int have=r.count(menu.station.inventory,entry.getKey());
      g.fill(x,85,x+15,86,have<entry.getValue()?0xffbf5339:0xff88ba54);
      if(inside(mx,my,x,69,16,17))tip=item.getHoverName().copy().append("  "+have+" / "+entry.getValue());
    }
    fit(g,Component.literal(r.fluid()+" mB"),298,69,42,fluid>=r.fluid()?TEXT:0xff8877);
    fit(g,Component.literal(r.timing()),298,79,42,GOLD);
    int n=r.spectra().size(),w=72/Math.max(1,(n+1)/2);i=0;
    for(var entry:r.spectra().entrySet()){
      var c=entry.getKey();int need=entry.getValue(),have=menu.station.tanks.total(c);
      int x=184+i/2*w,y=112+i%2*10;i++;
      g.fill(x,y+1,x+5,y+7,0xff000000|c.rgb);
      fit(g,Component.literal(need+" SU"),x+7,y,w-9,have<need?0xff9984:TEXT);
      if(inside(mx,my,x,y,w,10))tip=text("total",c.spectrumName(),have,need);
    }
    if(busy()){
      int done=menu.state.getInt("Ticks"),total=Math.max(1,menu.state.getInt("Duration"));
      g.fill(258,131,339,134,0xff2f180d);g.fill(258,131,258+81*done/total,134,0xfff7b546);
      if(inside(mx,my,258,130,82,6))tip=text(menu.state.getString("Status")).copy().append(" "+done+"/"+total);
    }
  }
  private void attune(GuiGraphics g,int mx,int my){
    if(menu.wand().isEmpty())return;
    for(int i=0;i<Rank.of(menu.wand()).slots;i++){
      var spell=menu.prepared(i);int x=184+15*i;
      inset(g,x,83,15,15);
      if(i==slot)g.fill(x+1,84,x+14,97,0xff914914);
      if(spell!=null)g.fill(x+2,95,x+13,97,0xff000000|spell.color.rgb);
      g.drawCenteredString(font,""+(i+1),x+7,86,spell==null?0xb5a798:TEXT);
      if(inside(mx,my,x,83,15,15))tip=spell==null?text("empty"):spell.title();
    }
    if(slot>=0)fit(g,Component.literal((slot+1)+"  ").append(menu.prepared(slot)==null?text("empty"):menu.prepared(slot).title()),184,101,155,GOLD);
  }
  @Override protected void renderBg(GuiGraphics g,float pt,int mx,int my){
    var pose=g.pose();pose.pushPose();pose.translate(leftPos,topPos,0);
    panel(g,32,0,318,141);rule(g,42,17,298);
    panel(g,99,144,184,100);
    for(var s:menu.slots)if(s.isActive()){
      int pad=s.index==0?3:1;
      inset(g,s.x-pad,s.y-pad,16+pad*2,16+pad*2);
    }
    fit(g,text("wand_label"),52,47,26,TEXT);
    if(craft())parts(g,mx-leftPos,my-topPos);else spells(g,mx-leftPos,my-topPos);
    pose.popPose();
  }
  @Override protected void renderLabels(GuiGraphics g,int x,int y){
    fit(g,title,45,7,290,TEXT);fit(g,playerInventoryTitle,111,150,155,TEXT);
  }
  @Override public boolean mouseScrolled(double x,double y,double delta){
    if(!craft())scroll=Math.max(0,Math.min(choices.size()-rows(),scroll-(int)Math.signum(delta)));
    return true;
  }
  @Override public boolean mouseClicked(double x,double y,int button){
    x/=scale;y/=scale;int mx=(int)x-leftPos,my=(int)y-topPos;
    if(craft()&&button==0&&inside(mx,my,166,35,78,78)){dragging=true;return true;}
    if(!craft()&&button==0){
      if(inside(mx,my,LIST,TOP,90,rows()*PITCH)){
        int i=scroll+(my-TOP)/PITCH;
        if(i<choices.size()&&!busy())selection=choices.get(i);
        return true;
      }
      if(learn()&&inside(mx,my,81,107,98,23)){
        if(!busy())send((mx-81)/14);return true;
      }
      if(!learn()&&!menu.wand().isEmpty()&&inside(mx,my,184,83,Rank.of(menu.wand()).slots*15,15)){
        slot=(mx-184)/15;
        if(menu.prepared(slot)!=null && selection==null)for(var r:choices)if(r.spell()==menu.prepared(slot))selection=r;
        return true;
      }
    }
    return super.mouseClicked(x,y,button);
  }
  @Override public boolean mouseDragged(double x,double y,int b,double dx,double dy){
    if(dragging){angle+=(float)(dx*2/scale);return true;}
    return super.mouseDragged(x/scale,y/scale,b,dx/scale,dy/scale);
  }
  @Override public boolean mouseReleased(double x,double y,int b){
    if(dragging){dragging=false;return true;}
    return super.mouseReleased(x/scale,y/scale,b);
  }
  @Override public void render(GuiGraphics g,int mx,int my,float partial){
    update();tip=null;hover=ItemStack.EMPTY;
    int x=(int)(mx/scale),y=(int)(my/scale);
    g.pose().pushPose();g.pose().scale(scale,scale,1);
    renderBackground(g);super.render(g,x,y,partial);renderTooltip(g,x,y);
    if(!hover.isEmpty())g.renderTooltip(font,hover,x,y);
    else if(tip!=null)g.renderTooltip(font,tip,x,y);
    g.pose().popPose();
  }
}

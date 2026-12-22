package dev.luminancy.client;

import dev.luminancy.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import static dev.luminancy.client.Walnut.*;

public final class AltarScreen extends AbstractContainerScreen<AltarMenu> {
  private static final int GOOD=0x96f59c,BAD=0xff9c89;
  private final Control[] rows=new Control[Imbuement.LEARNED.size()];
  private Control select;
  private Imbuement preview;
  private long revision=Long.MIN_VALUE;

  public AltarScreen(AltarMenu menu,Inventory inventory,Component title){
    super(menu,inventory,title);imageWidth=304;imageHeight=198;
  }
  private static Component label(String key,Object... args){
    return Component.translatable("gui.luminancy.altar."+key,args);
  }
  @Override protected void init(){
    super.init();
    for(var choice:Imbuement.LEARNED){
      int row=choice.ordinal();
      rows[row]=addRenderableWidget(new Control(leftPos+12,topPos+33+row*33,92,21,choice.title(),b->preview=choice){
        @Override boolean selected(){return preview==choice && active;}
      });
    }
    select=addRenderableWidget(new Control(leftPos+223,topPos+165,68,20,label("select"),b->{
      if(preview!=null)LuminaNetwork.select(menu,revision,preview);
    }));
  }
  @Override public void render(GuiGraphics g,int x,int y,float partial){
    var be=menu.altar();
    if(be==null){onClose();return;}
    if(revision!=be.revision() || preview==null){
      revision=be.revision();preview=be.selected();
      if(preview==null)preview=Imbuement.LEARNED.stream().filter(i->!i.installed(be.stack())).findFirst().orElse(Imbuement.MAGNETISM);
    }
    var area=RitualView.at(be.getBlockPos().below());
    boolean formed=area!=null && area.formed() && !area.running(be.getLevel().getGameTime());
    for(var choice:Imbuement.LEARNED)rows[choice.ordinal()].active=formed && !choice.installed(be.stack());
    select.active=rows[preview.ordinal()].active && preview!=be.selected();
    renderBackground(g);super.render(g,x,y,partial);
    if(isHovering(116,31,16,16,x,y))g.renderTooltip(font,be.stack(),x,y);
    if(isHovering(116,139,16,16,x,y))g.renderTooltip(font,preview.catalyst().getDefaultInstance(),x,y);
  }
  @Override protected void renderBg(GuiGraphics g,float partial,int mx,int my){
    panel(g,leftPos,topPos,imageWidth,imageHeight);
  }
  @Override protected void renderLabels(GuiGraphics g,int mx,int my){
    var be=menu.altar();
    var area=RitualView.at(be.getBlockPos().below());
    var quote=RitualPlan.quote(be,preview,area!=null && area.formed());
    g.drawString(font,title,14,12,GOLD);
    rule(g,11,24,282);
    g.fill(109,30,110,186,0xff98532b);
    for(var choice:Imbuement.LEARNED){
      boolean installed=choice.installed(be.stack());
      if(installed || choice==be.selected())g.drawCenteredString(font,label(installed?"installed":"selected"),58,
          55+choice.ordinal()*33,installed?GOOD:GOLD);
    }
    g.drawString(font,label("pylons"),14,144,GOLD);
    for(int i=0;i<8;i++){
      int x=13+11*i;
      inset(g,x,158,10,16);
      int rgb=quote.indicator(i+9,be.getLevel().getGameTime()%400);
      if(rgb!=0)g.fill(x+2,160,x+8,172,0xff000000|rgb);
    }
    g.renderItem(be.stack(),116,31);
    g.drawString(font,font.plainSubstrByWidth(be.stack().getHoverName().getString(),154),137,35,TEXT);
    g.drawWordWrap(font,preview.description(),116,51,175,TEXT);
    rule(g,116,75,175);
    g.drawString(font,label("amounts"),116,81,GOLD);
    int y=94;
    for(var cost:preview.costs){
      var color=cost.color();
      g.renderItem(Optics.LENSES.get(color).get().getDefaultInstance(),116,y);
      g.drawString(font,color.spectrumName(),137,y+4,TEXT);
      int need=cost.units(quote.installed()),have=quote.total(color);
      String value=need+" / "+have+(have<need?" !":"");
      g.drawString(font,value,290-font.width(value),y+4,have<need?BAD:GOOD);
      y+=19;
    }
    rule(g,116,134,175);
    var catalyst=preview.catalyst().getDefaultInstance();
    g.renderItem(catalyst,116,139);
    g.drawString(font,catalyst.getHoverName(),137,143,TEXT);
    boolean ok=quote.catalyst()>=0;
    g.drawString(font,ok?"1/1":"0/1",272,143,ok?GOOD:BAD);
    Component status=quote.ready()?label(preview==be.selected()?"start":"ready"):label(quote.failure());
    g.drawWordWrap(font,status,116,166,104,quote.ready()?GOOD:BAD);
  }
}

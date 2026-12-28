package dev.luminancy.client;

import dev.luminancy.*;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import static dev.luminancy.client.Walnut.*;

public final class AltarScreen extends AbstractContainerScreen<AltarMenu> {
  private static final int GOOD=0x96f59c,BAD=0xff9c89;
  private Control select;
  private Imbuement preview;
  private Imbuement.Family tabs;
  private long revision=Long.MIN_VALUE;
  private int catalystY;

  public AltarScreen(AltarMenu menu,Inventory inventory,Component title){
    super(menu,inventory,title);
  }
  private static Component label(String key,Object... args){
    return Component.translatable("gui.luminancy.altar."+key,args);
  }
  @Override protected void init(){
    imageWidth=Math.min(width-4,340);
    imageHeight=Math.min(height-4,272);
    super.init();
    var altar=menu.altar();
    if(altar==null)return;
    tabs=Imbuement.family(altar.stack());
    List<Imbuement> choices=tabs==null?List.of():tabs.choices;
    int pitch=(imageHeight-40)/5;
    for(int i=0;i<choices.size();i++)
      addRenderableWidget(new Tab(topPos+31+i*pitch,pitch-2,choices.get(i)));
    select=addRenderableWidget(new Control(leftPos+imageWidth-79,topPos+imageHeight-32,66,20,label("select"),b->{
      if(preview!=null)LuminaNetwork.select(menu,revision,preview);
    }));
    select.visible=false;
  }

  private final class Tab extends AbstractWidget {
    private final Imbuement choice;
    Tab(int y,int h,Imbuement choice){
      super(leftPos+11,y,102,h,choice.title());
      this.choice=choice;
    }
    @Override public void onClick(double x,double y){preview=choice;}
    @Override public boolean keyPressed(int key,int scan,int mods){
      if(key!=32 && key!=257 && key!=335)return false;
      preview=choice;
      return true;
    }
    @Override protected void updateWidgetNarration(NarrationElementOutput out){defaultButtonNarrationText(out);}
    @Override protected void renderWidget(GuiGraphics g,int mx,int my,float delta){
      var altar=menu.altar();
      if(altar==null)return;
      boolean current=preview==choice,hot=isHoveredOrFocused(),installed=choice.installed(altar.stack());
      int x=getX(),y=getY(),r=x+width,b=y+height;
      int edge=current?0xffffca70:hot?0xffd99245:0xff713917;
      g.fill(x+2,y,r,y+1,edge);
      g.fill(x+2,b-1,r,b,edge);
      g.fill(x,y+2,x+2,b-2,edge);
      g.fillGradient(x+2,y+1,r+(current?1:0),b-1,current?0xff79411d:hot?0xff572a12:0xff30180c,
          current?0xff57280e:hot?0xff42200e:0xff241008);
      g.fill(x+3,y+3,x+5,b-3,0xff000000|choice.accent.rgb);
      int mid=y+height/2;
      g.drawString(font,getMessage(),x+10,mid-(installed || altar.selected()==choice?10:4),current||hot?GOLD:TEXT);
      if(installed || altar.selected()==choice)
        g.drawString(font,label(installed?"installed":"selected"),x+10,mid+2,installed?GOOD:GOLD);
    }
  }

  @Override public void render(GuiGraphics g,int x,int y,float partial){
    var be=menu.altar();
    if(be==null || select==null){onClose();return;}
    // The menu can arrive before the block update for a just-deposited tool.
    if(tabs!=Imbuement.family(be.stack())){
      revision=Long.MIN_VALUE;
      rebuildWidgets();
    }
    if(revision!=be.revision()){
      revision=be.revision();preview=be.selected();
    }
    var area=RitualView.at(be.getBlockPos().below());
    boolean formed=area!=null && area.formed() && !area.running(be.getLevel().getGameTime());
    select.visible=preview!=null && tabs!=null;
    select.active=formed && preview!=null && dev.luminancy.Rank.altar(be.getBlockState()).meets(dev.luminancy.Rank.required(preview)) && !preview.installed(be.stack()) && preview!=be.selected();
    renderBackground(g);super.render(g,x,y,partial);
    if(preview!=null){
      if(isHovering(120,30,16,16,x,y))g.renderTooltip(font,be.stack(),x,y);
      if(isHovering(120,catalystY,16,16,x,y))g.renderTooltip(font,preview.catalyst().getDefaultInstance(),x,y);
    }
  }
  @Override protected void renderBg(GuiGraphics g,float partial,int mx,int my){
    panel(g,leftPos,topPos,imageWidth,imageHeight);
  }
  @Override protected void renderLabels(GuiGraphics g,int mx,int my){
    g.drawString(font,title,14,12,GOLD);
    rule(g,11,24,imageWidth-22);
    g.fill(113,30,114,imageHeight-11,0xff98532b);
    if(preview==null)return;
    var be=menu.altar();
    var area=RitualView.at(be.getBlockPos().below());
    var quote=RitualPlan.quote(be,preview,area!=null && area.formed());
    int right=imageWidth-13,w=right-120;
    g.renderItem(be.stack(),120,30);
    g.drawString(font,font.plainSubstrByWidth(be.stack().getHoverName().getString(),w-20),140,34,TEXT);
    var desc=preview.description(be.stack());
    g.drawWordWrap(font,desc,120,48,w,TEXT);
    int head=51+font.wordWrapHeight(desc,w);
    rule(g,120,head,w);
    g.drawString(font,label("amounts"),120,head+5,GOLD);
    int y=head+16;
    int step=Math.min(19,(imageHeight-58-y)/preview.costs.size());
    for(var cost:preview.costs){
      var color=cost.color();
      int size=Math.min(16,step);
      g.pose().pushPose();
      g.pose().translate(128-size/2,y,0);
      g.pose().scale(size/16f,size/16f,1);
      g.renderItem(Optics.LENSES.get(color).get().getDefaultInstance(),0,0);
      g.pose().popPose();
      int line=y+(size-8)/2;
      g.drawString(font,color.spectrumName(),140,line,TEXT);
      int need=cost.units(quote.installed()),have=quote.total(color);
      String value=need+" / "+have+(have<need?" !":"");
      g.drawString(font,value,right-font.width(value),line,have<need?BAD:GOOD);
      y+=step;
    }
    rule(g,120,y,w);
    catalystY=y+4;
    var catalyst=preview.catalyst().getDefaultInstance();
    g.renderItem(catalyst,120,catalystY);
    g.drawString(font,catalyst.getHoverName(),140,catalystY+4,TEXT);
    boolean ok=quote.catalyst()>=0;
    g.drawString(font,ok?"1/1":"0/1",right-18,catalystY+4,ok?GOOD:BAD);
    boolean installed=preview.installed(be.stack());
    Component status=installed?label("installed"):quote.ready()?label(preview==be.selected()?"start":"ready"):label(quote.failure());
    if(!installed && !dev.luminancy.Rank.altar(be.getBlockState()).meets(dev.luminancy.Rank.required(preview)))
      status=Component.translatable("luminancy.rank.altar",dev.luminancy.Rank.required(preview).label());
    g.drawWordWrap(font,status,120,imageHeight-31,w-70,installed||quote.ready()?GOOD:BAD);
  }
}

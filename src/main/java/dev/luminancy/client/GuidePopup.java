package dev.luminancy.client;

import dev.luminancy.*;
import dev.luminancy.client.LibrumLayout.Rect;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import static dev.luminancy.client.LibrumArt.*;
import static dev.luminancy.client.LibrumGuide.*;
import static dev.luminancy.client.GuideDetails.text;

/** Opaque detail card with a fixed header and a separately clipped body. */
final class GuidePopup {
  private final LibrumLayout layout;
  private final GuideDetails info;
  private final Rect box;
  private Rect body;
  private int offset,max;
  ItemStack ingredient=ItemStack.EMPTY;
  private final Map<String,ItemStack> tiles=new HashMap<>();
  GuidePopup(LibrumLayout layout,GuideDetails info){
    this.layout=layout;this.info=info;box=layout.popup();
  }
  void scroll(double x,double y,double delta){
    if(body!=null&&body.contains(x,y))offset=Math.max(0,Math.min(max,offset-(int)Math.round(delta*23)));
  }
  private static Component bold(String s){return Component.literal(s).withStyle(ChatFormatting.BOLD);}
  private static List<String> wrap(Font font,String value,int width,float scale){
    var lines=new ArrayList<String>();
    int limit=Math.max(1,(int)(width/scale));
    while(!value.isEmpty()){
      int len=Math.max(1,font.plainSubstrByWidth(value,limit).length());
      int space=value.lastIndexOf(' ',len);
      if(len<value.length()&&space>0)len=space;
      lines.add(value.substring(0,len));
      value=value.substring(len).stripLeading();
    }
    return lines;
  }
  private void frame(GuiGraphics g,LibrumArt art,int mx,int my){
    int x=box.x(),y=box.y(),r=box.right(),b=box.bottom();
    g.fill(x+2,y+4,r+3,b+4,0x880c0210);
    art.fill(box,0xff1c0c16);
    art.fill(inset(box,2),0xff681748);
    art.fill(inset(box,4),0xff3b0829);
    art.fill(inset(box,6),0xffc88424);
    art.fill(inset(box,7),0xffffde9c);
    g.fillGradient(x+8,y+8,r-8,b-8,0xfff3d8b4,0xffe9c89e);
    for(int i=0;i<12;i++)for(int a:new int[]{1,-1})for(int c:new int[]{1,-1}){
      int u=a==1?x+2:r-2,v=c==1?y+2:b-2;
      g.fill(u,v+c*i,u+a*(12-i),v+c*(i+1),i==0?0xffffef73:0xffefa417);
    }
    Rect close=layout.closePopup();
    art.fill(close,0xff3e231a);
    art.fill(inset(close,1),0xffffe9bd);
    art.fill(inset(close,3),close.contains(mx,my)?GOLD:0xffe1bd99);
    for(int i=-7;i<=7;i++)for(int s:new int[]{-1,1})
      g.fill(close.cx()+i-1,close.cy()+i*s-1,close.cx()+i+2,close.cy()+i*s+2,0xff481b31);
  }
  void draw(GuiGraphics g,LibrumArt art,Font font,ItemStack icon,int mx,int my){
    g.flush();
    g.pose().pushPose();
    g.pose().translate(0,0,270);
    g.fill(-5,-15,layout.width()+48,layout.height()+15,0x850b0612);
    g.pose().translate(0,0,5);
    frame(g,art,mx,my);
    int x=box.x(),y=box.y(),w=box.w(),left=x+110;
    art.item(icon,x+59,y+55,80);
    art.text(bold(text(info.topic.id()+".title")),left,y+33,w-166,2.7f,INK,false);
    int space=w-140;
    float size=1.62f;
    var lines=wrap(font,info.purpose,space,art.textScale(size));
    if(lines.size()>3){size=1.35f;lines=wrap(font,info.purpose,space,art.textScale(size));}
    int line=(int)Math.ceil(art.textScale(size)*10);
    int split=y+Math.max(103,56+line*Math.min(3,lines.size()));
    for(int i=0;i<Math.min(3,lines.size());i++)
      art.text(Component.literal(lines.get(i)),left,y+61+line*i,space,size,INK,false);
    g.fill(x+19,split,box.right()-19,split+2,0xff573220);
    body=new Rect(x+18,split+6,w-36,box.bottom()-split-21);
    ingredient=ItemStack.EMPTY;
    clip(g,layout,body);
    try{
      g.pose().pushPose();g.pose().translate(0,-offset,0);
      int mid=body.cx(),top=body.y();
      boolean dual=info.crafting||info.floor;
      int start=dual?mid+9:body.x()+10,available=body.right()-start-8;
      int cell=Math.min(54,(body.h()-34)/3),center=body.x()+body.w()/4;
      if(dual){
        art.text(bold(info.floor?text("floor"):info.heading),center,top+13,body.w()/2-8,1.84f,INK,true);
        if(info.floor)floor(g,art,center,top+33,cell/3,mx,my);
        else grid(g,art,center,top+33,cell,mx,my);
      }
      art.text(bold(text("use")),start+available/2,top+13,available,1.84f,INK,true);
      int cursor=top+42;
      var paragraphs=new ArrayList<>(info.paragraphs);
      if(lines.size()>3)paragraphs.add(0,String.join(" ",lines.subList(3,lines.size())));
      for(String value:paragraphs){
        for(String part:wrap(font,value,available,art.textScale(1.65f))){
          art.text(Component.literal(part),start,cursor,available,1.65f,INK,false);
          cursor+=(int)Math.ceil(art.textScale(1.65f)*10.5);
        }
        cursor+=12;
      }
      for(String cost:info.costs){
        for(String part:wrap(font,cost,(int)(available*.83),art.textScale(1.48f))){
          art.text(bold(part),start,cursor,available,1.48f,0xff622548,false);
          cursor+=(int)Math.ceil(art.textScale(1.48f)*11);
        }
      }
      max=Math.max(0,cursor-10-body.bottom());
      offset=Math.min(offset,max);
    }finally{g.flush();g.pose().popPose();g.disableScissor();}
    if(max>0){
      int at=body.y()+(body.h()-15)*offset/max;
      g.fill(body.right()-2,at,body.right(),at+15,0xff9e6538);
    }
    g.pose().popPose();
  }
  private void grid(GuiGraphics g,LibrumArt art,int cx,int y,int cell,int mx,int my){
    for(int i=0;i<9;i++){
      int u=cx-3*cell/2+i%3*cell,v=y+i/3*cell;
      var rect=new Rect(u,v,cell,cell);
      art.fill(rect,0xff402419);
      art.fill(inset(rect,1),0xfffae5bd);
      g.fill(u+1,v+1,u+cell-2,v+cell-2,0xff6a5547);
      g.fill(u+3,v+3,u+cell-2,v+cell-2,0xffaf947e);
      if(!info.grid[i].isEmpty())art.item(info.grid[i],rect.cx(),rect.cy(),cell-10);
      if(body.contains(mx,my)&&rect.contains(mx,my+offset))ingredient=info.grid[i];
    }
  }
  private void floor(GuiGraphics g,LibrumArt art,int cx,int top,int cell,int mx,int my){
    for(int z=-4;z<=4;z++)for(int x=-4;x<=4;x++){
      int u=cx+x*cell,v=top+(z+4)*cell;
      int index=Ritual.OFFSETS.indexOf(new net.minecraft.core.BlockPos(x,1,z));
      var tileOffset=RitualLayout.CELLS.get((z+4)*9+x+4);
      boolean corner=RitualAreas.CORNERS.contains(tileOffset);
      boolean stair=RitualLayout.uphill(tileOffset)!=null;
      int bg=index==0?0xffe0a84f:index>8?0xffb173bb:index>0?0xff9681a9:corner?0xff582261:0xff674e51;
      g.fill(u-cell/2,v,u-cell/2+cell-1,v+cell-1,bg);
      if(index>=0||corner||stair){
        String id=stair?"ritual_platform_stairs":corner?"ritual_cornerstone":index==0?"imbuement_altar":index>8?"pylon":"ring_foundation";
        ItemStack tile=tiles.computeIfAbsent(id,GuideDetails::icon);
        art.item(tile,u,v+cell/2,cell-1);
        if(body.contains(mx,my)&&new Rect(u-cell/2,v,cell,cell).contains(mx,my+offset))ingredient=tile;
      }
    }
  }
}

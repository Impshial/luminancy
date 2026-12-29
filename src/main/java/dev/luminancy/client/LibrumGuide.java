package dev.luminancy.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.luminancy.client.GuideBook.*;
import dev.luminancy.client.LibrumLayout.Rect;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import static dev.luminancy.client.LibrumArt.*;
import static dev.luminancy.client.GuideDetails.text;

/** Guide input belongs to the existing screen, including while a detail is open. */
final class LibrumGuide {
  private static final int EDGE=0xff412516;
  private final LibrumScreen.Position position;
  private final Map<String,ItemStack> icons=new HashMap<>();
  private LibrumLayout layout;
  private Rect view;
  private Node hover,opened;
  private GuidePopup popup;
  private static ResourceLocation grain;

  LibrumGuide(LibrumScreen.Position position){this.position=position;}
  private Chapter chapter(){return GuideBook.CHAPTERS.get(position.chapter);}
  private GuideMap map(){return position.maps.computeIfAbsent(chapter().id(),id->new GuideMap(chapter()));}
  private ItemStack icon(String name){return icons.computeIfAbsent(name,GuideDetails::icon);}
  void resize(LibrumLayout layout,boolean lectern){
    cancel();invalidate();
    this.layout=layout;
    view=inset(layout.viewport(lectern),2);
    map().fit(view);
  }
  void invalidate(){icons.clear();popup=null;}
  void cancel(){map().cancel();hover=null;}
  boolean modal(){return opened!=null;}
  boolean captured(){return map().captured();}
  void dismiss(){opened=null;popup=null;hover=null;}
  boolean click(double x,double y,int button){
    if(button!=0||captured())return true;
    if(modal()){
      if(layout.closePopup().contains(x,y))dismiss();
      return true;
    }
    for(int i=0;i<GuideBook.CHAPTERS.size();i++)if(layout.chapter(i).contains(x,y)){
      position.chapter=i;
      hover=null;
      map().fit(view);
      return true;
    }
    map().press(x,y);
    return true;
  }
  void drag(double x,double y){map().drag(x,y);}
  void release(double x,double y){opened=map().release(x,y);hover=null;}
  boolean scroll(double x,double y,double delta){
    if(modal()){
      if(popup!=null)popup.scroll(x,y,delta);
      return true;
    }
    if(!view.contains(x,y))return false;
    map().zoom(x,y,delta);
    return true;
  }
  void popup(GuiGraphics g,LibrumArt art,Font font,int mx,int my){
    if(popup==null)popup=new GuidePopup(layout,new GuideDetails(opened.topic(),Minecraft.getInstance().level));
    popup.draw(g,art,font,icon(opened.topic().icon()),mx,my);
  }
  void ingredientHint(GuiGraphics g,Font font,int x,int y){
    if(popup.ingredient.isEmpty())return;
    g.pose().pushPose();
    g.pose().translate(0,0,275);
    g.renderTooltip(font,popup.ingredient.getHoverName(),x,y);
    g.pose().popPose();
  }
  void hint(GuiGraphics g,Font font,int x,int y){
    if(hover==null)return;
    var lines=new ArrayList<FormattedCharSequence>();
    int minX=(int)Math.ceil(view.x()*layout.scale())+7;
    int maxX=(int)(view.right()*layout.scale())-7;
    int limit=Math.max(1,Math.min(254,maxX-minX));
    for(var line:List.of(
        Component.literal(text(hover.id()+".title")).withStyle(s->s.withColor(0xe983ff)),
        Component.literal(text(hover.id()+".hover")).withStyle(s->s.withColor(0xefe7ee)),
        Component.literal(text("details")).withStyle(s->s.withColor(0xc399ec))))
      lines.addAll(font.split(line,limit));
    // Keep the icon visible even when the pointer is at the bottom or right edge.
    int left=(int)(map().x(hover.x()-GuideMap.HALF)*layout.scale());
    int top=(int)((map().y(hover.y()-GuideMap.HALF)+10)*layout.scale());
    int below=(int)((map().y(hover.y()+GuideMap.HALF)+10)*layout.scale());
    g.renderTooltip(font,lines,(sw,sh,mx,my,w,h)->new org.joml.Vector2i(
        Math.max(minX,Math.min(left+4,maxX-w)),
        Math.max(6,Math.min(sh-h-6,top>h+17?top-h-11:below+11))),x,y);
  }
  static Rect inset(Rect r,int n){return new Rect(r.x()+n,r.y()+n,r.w()-2*n,r.h()-2*n);}
  static void clip(GuiGraphics g,LibrumLayout layout,Rect r){
    // 1.20.1 GuiGraphics takes untransformed GUI units and applies framebuffer scale itself.
    float s=layout.scale();
    g.enableScissor((int)Math.ceil(s*r.x()),(int)Math.ceil(s*(r.y()+10)),
        (int)(s*r.right()),(int)(s*(r.bottom()+10)));
  }
  static void bookIcon(GuiGraphics g,int x,int y){
    g.fill(x-15,y-9,x+15,y+12,0xff361528);
    g.fill(x-14,y-8,x+14,y+10,0xffa96435);
    for(int side:new int[]{-1,1}){
      for(int i=0;i<12;i++){
        int left=x+(side<0?-i-1:i),dy=i<3?2-i:0;
        g.fill(left,y-11+dy,left+1,y+8+dy,0xff572933);
        g.fill(left,y-10+dy,left+1,y+6+dy,i==0?0xffbd8656:0xffffebbb);
      }
      for(int v=-6;v<=2;v+=4)g.fill(x+side*3,y+v,x+side*9,y+v+1,0xffc7996c);
    }
  }
  // One small, tiled sheet for the entire client. No per-frame noise or texture uploads.
  private static ResourceLocation grain(){
    if(grain==null){
      var png=new NativeImage(256,256,false);
      var random=new Random(9183);
      for(int y=0;y<256;y++)for(int x=0;x<256;x++){
        int d=random.nextInt(13)-6;
        if(random.nextInt(120)==0)d-=random.nextInt(26);
        if(x%32/2==4&&y%32/2==2||x%32/2==12&&y%32/2==10)d-=52;
        png.setPixelRGBA(x,y,0xff000000|(107+d)<<16|(171+d)<<8|216+d);
      }
      grain=Minecraft.getInstance().getTextureManager().register("librum_ochre",new DynamicTexture(png));
    }
    return grain;
  }

  void draw(GuiGraphics g,LibrumArt art,Font font,int mx,int my){
    for(int i=0;i<GuideBook.CHAPTERS.size();i++){
      var chapter=GuideBook.CHAPTERS.get(i);
      Rect r=layout.chapter(i);
      boolean selected=i==position.chapter;
      if(selected||r.contains(mx,my)&&!captured()&&!modal())art.fill(r,selected?0xb5f2bc66:0x50ffdd8d);
      g.fill(r.x(),r.y(),r.right(),r.y()+1,RULE);
      if(selected)for(int k=0;k<7;k++)
        g.fill(r.right()-16+k,r.cy()-6+k,r.right()-15+k,r.cy()+7-k,0xff59105b);
      if(i==GuideBook.CHAPTERS.size()-1)g.fill(r.x(),r.bottom(),r.right(),r.bottom()+1,RULE);
      art.item(icon(chapter.icon()),r.x()+24,r.cy(),Math.min(25,r.h()-2));
      art.text(Component.literal(text("chapter."+chapter.id())),r.x()+51,r.cy(),r.w()-75,1.65f,INK,false);
    }
    art.text(Component.literal(text("chapter."+chapter().id())).withStyle(ChatFormatting.BOLD),view.cx(),43,
        view.w()-5,1.75f,INK,true);
    art.fill(inset(view,-2),EDGE);
    g.blit(grain(),view.x(),view.y(),0,0,view.w(),view.h(),256,256);
    g.fillGradient(view.x(),view.y(),view.right(),view.y()+18,0x60502b14,0x00502b14);
    g.fill(view.x(),view.y(),view.x()+1,view.bottom(),0x99502b14);

    var camera=map();
    hover=modal()||camera.dragging()?null:camera.hit(mx,my);
    clip(g,layout,view);
    g.pose().pushPose();
    try{
      g.pose().translate(camera.x(0),camera.y(0),0);
      g.pose().scale((float)camera.scale(),(float)camera.scale(),1);
      for(var n:chapter().nodes())for(String id:n.from())link(g,chapter().find(id),n);
      for(var n:chapter().nodes()){
        double pad=25*camera.scale(),x=camera.x(n.x()),y=camera.y(n.y());
        if(x+pad<view.x()||x-pad>view.right()||y+pad<view.y()||y-pad>view.bottom())continue;
        tile(g,art,n,chapter().status(n,LibrumClient.done));
      }
    }finally{
      g.flush();g.pose().popPose();g.disableScissor();
      RenderSystem.setShaderColor(1,1,1,1);RenderSystem.disableBlend();RenderSystem.enableDepthTest();
    }
  }
  private static void line(GuiGraphics g,int x,int y,int u,int v){
    g.fill(Math.min(x,u)-1,Math.min(y,v)-1,Math.max(x,u)+1,Math.max(y,v)+1,EDGE);
  }
  private static void link(GuiGraphics g,Node a,Node b){
    int x=a.x(),y=a.y(),u=b.x(),v=b.y();
    int end=u-GuideMap.HALF;
    if(b.column()==a.column()+1){
      int mid=(x+u)/2;
      line(g,x,y,mid,y);line(g,mid,y,mid,v);line(g,mid,v,end,v);
    }else{
      // Long routes follow a clear lane between rows, then enter from above or below.
      int dir=y<v?-1:1, lane=y+(y==v?-35:-dir*35);
      if(y==v)dir=-1;
      line(g,x,y,x,lane);line(g,x,lane,u,lane);
      int tip=v+dir*GuideMap.HALF;
      line(g,u,lane,u,tip);
      for(int k=0;k<6;k++)g.fill(u-k,tip+dir*(k+1),u+k+1,tip+dir*(k+2),EDGE);
      return;
    }
    for(int k=0;k<6;k++)g.fill(end-k-1,v-k,end-k,v+k+1,EDGE);
  }
  private void tile(GuiGraphics g,LibrumArt art,Node n,Status state){
    int x=n.x(),y=n.y(),w=GuideMap.HALF;
    var box=new Rect(x-w,y-w,2*w,2*w);
    boolean complete=state==Status.COMPLETE;
    int rim=switch(state){case COMPLETE->0xff51c92a;case READY->0xffffc233;case FUTURE->0xffc5baad;};
    if(n==hover)art.fill(inset(box,-2),0xffffeb98);
    g.fill(x-w+1,y-w+1,x+w-1,y+w-1,EDGE);
    g.fill(x-w+2,y-w,x+w-2,y+w,EDGE);
    g.fill(x-w,y-w+2,x+w,y+w-2,EDGE);
    art.fill(inset(box,1),rim);
    art.fill(inset(box,3),0xff543623);
    g.fillGradient(x-w+4,y-w+4,x+w-4,y+w-4,0xff917560,0xffd3b693);
    g.fill(x-w+4,y-w+4,x+w-4,y-w+5,0xffffe4b1);
    art.item(icon(n.topic().icon()),x,y,36);
    if(complete||state==Status.FUTURE){
      g.pose().pushPose();g.pose().translate(0,0,220);
      if(complete){
        for(int k=0;k<9;k++){
          int px=x+9+k,py=y-14+(k<3?k:6-k);
          g.fill(px-2,py-2,px+3,py+3,0xff233d0c);
        }
        for(int k=0;k<9;k++){
          int px=x+9+k,py=y-14+(k<3?k:6-k);
          g.fill(px-1,py-1,px+2,py+2,0xff6fff23);
        }
      }else art.fill(inset(box,4),0x53867770);
      g.pose().popPose();
    }
  }
}

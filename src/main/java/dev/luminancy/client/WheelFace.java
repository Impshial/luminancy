package dev.luminancy.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import dev.luminancy.WheelEntry;
import java.io.IOException;
import java.util.List;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import static dev.luminancy.client.WheelLayout.*;

/** A single textured batch. The wood grain stays horizontal across all of the radial cuts. */
final class WheelFace implements AutoCloseable {
  private final DynamicTexture grain;
  private final BufferBuilder mesh=Tesselator.getInstance().getBuilder();
  private Matrix4f pose;
  private double cx,cy,r;

  WheelFace(){
    var image=new NativeImage(128,128,false);
    // Normalize the existing panel's luminance so blue and cyan stains retain the same grain.
    try(var stream=Minecraft.getInstance().getResourceManager().open(Walnut.WOOD);
        var wood=NativeImage.read(stream)){
      // Short, staggered horizontal streaks keep the grain readable at larger GUI scales.
      var random=new Random(1642);
      for(int y=0;y<128;y++){
        int band=random.nextInt(37)-18,streak=0;
        for(int x=0;x<128;x++){
          if(x==0 || random.nextInt(9)==0)streak=random.nextInt(29)-14;
          int pixel=wood.getPixelRGBA(x*wood.getWidth()/128,y*wood.getHeight()/128);
          int value=Mth.clamp(210+((pixel&255)-50)*4+band+streak,150,255);
          image.setPixelRGBA(x,y,0xff000000|value*0x010101);
        }
      }
    }catch(IOException ex){image.fillRect(0,0,128,128,0xffffffff);}
    grain=new DynamicTexture(image);
  }
  @Override public void close(){grain.close();}

  private void point(double x,double y,int color){
    mesh.vertex(pose,(float)x,(float)y,0)
        .uv((float)(.5+(x-cx)/(2.04*r)),(float)(.5+(y-cy)/(2.04*r)))
        .color(color>>16&255,color>>8&255,color&255,255).endVertex();
  }
  private void rect(double x,double y,double width,double height,int top,int bottom){
    point(x,y,top);point(x,y+height,bottom);
    point(x+width,y+height,bottom);point(x+width,y,top);
  }
  private void arc(double inner,double outer,double start,double end,int mid,int edge){
    int n=(int)Math.ceil((end-start)*48);
    double sx=Math.sin(start),sy=-Math.cos(start);
    for(int i=1;i<=n;i++){
      double next=start+(end-start)*i/n,ex=Math.sin(next),ey=-Math.cos(next);
      point(cx+sx*inner,cy+sy*inner,mid);point(cx+ex*inner,cy+ey*inner,mid);
      point(cx+ex*outer,cy+ey*outer,edge);point(cx+sx*outer,cy+sy*outer,edge);
      sx=ex;sy=ey;
    }
  }
  private void spoke(double angle,double half,int color){
    double x=Math.sin(angle),y=-Math.cos(angle),dx=y*half,dy=-x*half;
    point(cx+x*HUB*r+dx,cy+y*HUB*r+dy,color);
    point(cx+x*HUB*r-dx,cy+y*HUB*r-dy,color);
    point(cx+x*r-dx,cy+y*r-dy,color);
    point(cx+x*r+dx,cy+y*r+dy,color);
  }
  private static int tint(int color,double scale,int lift){
    int red=Math.min(255,(int)((color>>16&255)*scale+lift));
    int green=Math.min(255,(int)((color>>8&255)*scale+lift));
    int blue=Math.min(255,(int)((color&255)*scale+lift));
    return red<<16|green<<8|blue;
  }
  private static int stain(int color){
    int red=color>>16&255,green=color>>8&255,blue=color&255;
    return (int)(10+red*red*.00162)<<16 | (int)(6+green*green*.00155)<<8 | (int)(6+blue*blue*.00159);
  }
  void draw(GuiGraphics g,WheelLayout layout,List<WheelEntry> entries,int disabled,int hover,net.minecraft.world.item.ItemStack wand){
    g.flush();
    pose=g.pose().last().pose();
    cx=layout.x();cy=layout.y();r=layout.radius();
    double pixel=1/Minecraft.getInstance().getWindow().getGuiScale();
    double line=Math.max(pixel,Math.min(1,r*.008));
    double slice=TAU/Math.max(1,entries.size());
    RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
    RenderSystem.setShaderTexture(0,grain.getId());
    RenderSystem.disableCull();
    mesh.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_TEX_COLOR);
    int copper=0xe09c6d,ink=0x170b07;
    arc(0,r+line,0,TAU,ink,ink);
    for(int i=0;i<entries.size();i++){
      var power=entries.get(i);
      boolean on=power.spell()!=null?dev.luminancy.Spell.enabled(wand,power.spell()):(disabled&power.bit())==0;
      int color=power.accent().rgb;
      // Deepen the stain while keeping the actual Spectra hue for text and rim.
      int stain=on?stain(color):0x3c3c3c;
      double start=(i-.5)*slice,end=(i+.5)*slice;
      int glow=hover==i?19:0;
      arc(HUB*r,r,start,end,tint(stain,.83,glow),tint(stain,1.07,glow));
      if(on)arc(r-Math.max(2*line,.021*r),r,start,end,tint(color,1.2,0),tint(color,1.35,0));
    }
    if(entries.size()>1)for(int i=0;i<entries.size();i++){
      double angle=(i-.5)*slice;
      spoke(angle,.89*line,ink);
      spoke(angle,.43*line,copper);
    }
    arc(r-line,r,0,TAU,copper,0xffba79);
    arc(0,HUB*r+line,0,TAU,0x382820,0x21140f);
    arc(HUB*r-.5*line,HUB*r+.5*line,0,TAU,0xffb170,copper);
    if(!entries.isEmpty())for(boolean enable:new boolean[]{true,false}){
      var b=layout.button(enable);
      boolean hot=hover==(enable?ENABLE:DISABLE);
      double x=b.left(),y=b.top(),w=b.width(),h=b.height();
      rect(x-line,y-line,w+2*line,h+2*line,ink,ink);
      rect(x,y,w,h,hot?0xffde9e:0xffb467,hot?0xff9950:0xbd602d);
      rect(x+line,y+line,w-2*line,h-2*line,hot?0x91512c:0x59362a,hot?0x522c1c:0x301c17);
    }
    BufferUploader.drawWithShader(mesh.end());
    RenderSystem.enableCull();
  }
}

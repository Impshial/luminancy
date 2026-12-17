package dev.luminancy.client.light;

import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.*;
import net.minecraft.util.Mth;

public final class TerrainLight extends LitVertices {
  private final Long2ObjectOpenHashMap<LightField.Page> pages;
  private final int ox,oy,oz;
  private final float strength,day;
  private float red,green,blue,spectralShare;
  private int brightness;
  private TerrainLight(VertexConsumer out,BlockPos p,Long2ObjectOpenHashMap<LightField.Page> pages){
    super(out);this.pages=pages;ox=p.getX()&~15;oy=p.getY()&~15;oz=p.getZ()&~15;
    strength=ClientLighting.strength;day=ClientLighting.day;
  }
  public static VertexConsumer wrap(VertexConsumer out,BlockPos p){
    var pages=ClientLighting.pages;if(pages.isEmpty()||out instanceof TerrainLight)return out;
    int x=p.getX(),y=p.getY(),z=p.getZ();
    for(int sy=(y-1)>>4;sy<=((y+1)>>4);sy++)for(int sz=(z-1)>>4;sz<=((z+1)>>4);sz++)
      for(int sx=(x-1)>>4;sx<=((x+1)>>4);sx++)if(pages.containsKey(SectionPos.asLong(sx,sy,sz)))return new TerrainLight(out,p,pages);
    return out;
  }
  private void sample(double x,double y,double z){
    x+=ox-.5;y+=oy-.5;z+=oz-.5;int ix=Mth.floor(x),iy=Mth.floor(y),iz=Mth.floor(z);
    float wx=(float)(x-ix),wy=(float)(y-iy),wz=(float)(z-iz);
    red=green=blue=spectralShare=0;float light=0;
    for(int dy=0;dy<2;dy++)for(int dz=0;dz<2;dz++)for(int dx=0;dx<2;dx++){
      int bx=ix+dx,by=iy+dy,bz=iz+dz;
      var page=pages.get(SectionPos.asLong(bx>>4,by>>4,bz>>4));if(page==null)continue;
      float weight=(dx==0?1-wx:wx)*(dy==0?1-wy:wy)*(dz==0?1-wz:wz);
      int i=((by&15)<<8)|((bz&15)<<4)|(bx&15),t=page.tint()[i];
      red+=weight*(t>>16&255);green+=weight*(t>>8&255);blue+=weight*(t&255);light+=weight*page.moving()[i];
      spectralShare+=weight*(t>>>24);
    }
    brightness=Math.round(light);
  }
  @Override public void vertex(float x,float y,float z,float r,float g,float b,float alpha,float u,float v,
      int overlay,int light,float nx,float ny,float nz){
    sample(x+.49*nx,y+.49*ny,z+.49*nz);
    int visual=LightField.visualLight(light,brightness),block=visual&255;float sky=(light>>>16&255)*day;
    float f=LightField.tintFactor(strength,block,sky,spectralShare);
    parent.vertex(x,y,z,r*(1-red*f),g*(1-green*f),b*(1-blue*f),alpha,u,v,overlay,visual,nx,ny,nz);
  }
  @Override public VertexConsumer vertex(double x,double y,double z){
    sample(x,y,z);return super.vertex(x,y,z);
  }
  @Override int movingLight(){return brightness;}
  @Override void applyColor(int r,int g,int b,int a,int block,int sky){
    float f=LightField.tintFactor(strength,block,sky*day,spectralShare);
    parent.color(Math.round(r*(1-red*f)),Math.round(g*(1-green*f)),Math.round(b*(1-blue*f)),a);
  }
}

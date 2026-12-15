package dev.luminancy.client.light;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraftforge.client.model.pipeline.VertexConsumerWrapper;

/** Minecraft writes color before packed light. Defer that portion of chained lit vertices until both are known. */
abstract class LitVertices extends VertexConsumerWrapper {
  private boolean pending,hasUv,hasOverlay;
  private int red,green,blue,alpha,overlayU,overlayV;
  private float u,v;
  LitVertices(VertexConsumer parent){super(parent);}
  abstract int movingLight();
  abstract void applyColor(int red,int green,int blue,int alpha,int block,int sky);
  @Override public VertexConsumer color(int r,int g,int b,int a){
    red=r;green=g;blue=b;alpha=a;pending=true;return this;
  }
  @Override public VertexConsumer uv(float x,float y){
    if(!pending)return super.uv(x,y);u=x;v=y;hasUv=true;return this;
  }
  @Override public VertexConsumer overlayCoords(int x,int y){
    if(!pending)return super.overlayCoords(x,y);overlayU=x;overlayV=y;hasOverlay=true;return this;
  }
  private void flush(int block,int sky){
    if(!pending)return;
    if(block<0)parent.color(red,green,blue,alpha);else applyColor(red,green,blue,alpha,block,sky);
    if(hasUv)parent.uv(u,v);if(hasOverlay)parent.overlayCoords(overlayU,overlayV);
    pending=hasUv=hasOverlay=false;
  }
  @Override public VertexConsumer uv2(int block,int sky){
    int visual=Math.max(block,movingLight());flush(visual,sky);return super.uv2(visual,sky);
  }
  @Override public void endVertex(){flush(-1,0);super.endVertex();}
}

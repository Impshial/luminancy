package dev.luminancy.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/** Advect two layers of periodic noise through a vortex. One upload per visible tick. */
final class AlchemyMist implements AutoCloseable {
  private static final int N=144;
  private final DynamicTexture texture=new DynamicTexture(N,N,false);
  private final ResourceLocation id=Minecraft.getInstance().getTextureManager().register("luminancy_mist",texture);
  private final float[] cloud=new float[N*N],u=new float[N*N],v=new float[N*N],radius=new float[N*N];
  private long frame=-1;

  AlchemyMist(){
    var random=new java.util.Random(93472);
    for(int scale:new int[]{4,8,16,32,64}){
      float[] noise=new float[scale*scale];
      for(int i=0;i<noise.length;i++)noise[i]=random.nextFloat()-.5f;
      float weight=(float)Math.pow(4.0/scale,.56);
      for(int i=0;i<cloud.length;i++)
        cloud[i]+=weight*sample(noise,scale,(i%N)*scale/(float)N,(i/N)*scale/(float)N);
    }
    for(int i=0;i<cloud.length;i++){
      double x=i%N+.5-N*.5,y=i/N+.5-N*.5,r=Math.hypot(x,y);
      double a=Math.atan2(y,x)+5*r/N+.42*cloud[i];
      u[i]=(float)(r*Math.cos(a));v[i]=(float)(r*Math.sin(a));radius[i]=(float)(r/N);
    }
  }
  private static float sample(float[] noise,int n,float x,float y){
    int ix=(int)x,iy=(int)y;
    float a=x-ix,b=y-iy;a*=a*(3-2*a);b*=b*(3-2*b);
    int l=ix%n,r=(ix+1)%n,t=iy%n*n,d=(iy+1)%n*n;
    return (1-b)*((1-a)*noise[t+l]+a*noise[t+r])+b*((1-a)*noise[d+l]+a*noise[d+r]);
  }
  void draw(GuiGraphics g,long tick,int rgb,float energy){
    if(frame!=tick){
      frame=tick;
      double time=tick%360*Math.PI/180;
      float c=(float)Math.cos(time),s=(float)Math.sin(time);
      var pixels=texture.getPixels();
      for(int i=0;i<cloud.length;i++){
        float x=u[i],y=v[i],r=radius[i];
        float w=sample(cloud,N,N+c*x+s*y,N+c*y-s*x)+.61f*sample(cloud,N,N+c*y+s*x,N+c*x-s*y);
        float edge=Math.max(0,1-Math.abs(r-.37f)*2.8f);
        float f=Math.min(1,Math.max(0,w+.37f))*edge;
        float glow=Math.max(0,1-r*3.8f)*energy;
        int red=(int)(10+113*f*f+glow*(rgb>>16&255));
        int green=(int)(4+43*f*f+glow*(rgb>>8&255));
        int blue=(int)(19+181*f+glow*(rgb&255));
        pixels.setPixelRGBA(i%N,i/N,0xff000000|Math.min(255,blue)<<16|Math.min(255,green)<<8|Math.min(255,red));
      }
      texture.upload();
    }
    g.blit(id,128,24,98,98,0,0,N,N,N,N);
  }
  public void close(){Minecraft.getInstance().getTextureManager().release(id);}
}

package dev.luminancy.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import dev.luminancy.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Centered cuboids. Six faces share a small patch of the hand-tinted material atlas.
 * The same geometry is used for live mobs, Binder miniatures and transfers. */
final class WildMesh {
  static final ResourceLocation SKIN=Luminancy.id("textures/entity/wildlife.png");
  private static final int[][] FACES={
      {0,4,6,2,-1,0,0},{5,1,3,7,1,0,0},{0,1,5,4,0,-1,0},
      {6,7,3,2,0,1,0},{1,0,2,3,0,0,-1},{4,5,7,6,0,0,1}};
  final PoseStack p;
  final MultiBufferSource buffers;
  int light;
  double opacity=1;
  WildMesh(PoseStack p,MultiBufferSource out,int light){this.p=p;buffers=out;this.light=light;}
  void push(double x,double y,double z){p.pushPose();p.translate(x,y,z);}
  void pop(){p.popPose();}
  void scale(double s){p.scale((float)s,(float)s,(float)s);}
  void rx(double r){p.mulPose(Axis.XP.rotation((float)r));}
  void ry(double r){p.mulPose(Axis.YP.rotation((float)r));}
  void rz(double r){p.mulPose(Axis.ZP.rotation((float)r));}
  void cube(double x,double y,double z,double d,int c){box(x,y,z,d,d,d,c);}
  void box(double x,double y,double z,double w,double h,double d,int c){draw(x,y,z,w,h,d,c,1,false);}
  void glow(double x,double y,double z,double w,double h,double d,int c,double a){draw(x,y,z,w,h,d,c,a,true);}
  void link(Vec3 a,Vec3 b,double w,int color,boolean glow,double alpha){
    var v=b.subtract(a);
    push((a.x+b.x)*.5,(a.y+b.y)*.5,(a.z+b.z)*.5);
    p.mulPose(new org.joml.Quaternionf().rotationTo(0,1,0,(float)v.x,(float)v.y,(float)v.z));
    draw(0,0,0,w,v.length()+w*.14,w,color,alpha,glow);pop();
  }
  void draw(double x,double y,double z,double w,double h,double d,int c,double alpha,boolean glow){
    int a=(int)(255*Mth.clamp(alpha*opacity,0,1));if(a<2)return;
    var out=buffers.getBuffer(a==255?RenderType.entityCutout(SKIN):RenderType.entityTranslucentCull(SKIN));
    var mat=p.last();
    int brightness=glow?LightTexture.FULL_BRIGHT:light;
    for(int[] f:FACES){
      float u=(float)Math.min(.5,Math.max(.03125,(f[4]==0?w:d)*.5));
      float v=(float)Math.min(.5,Math.max(.03125,(f[5]==0?h:d)*.5));
      for(int i=0;i<4;i++){
        int k=f[i];
        float px=(float)(x+((k&1)-.5)*w),py=(float)(y+(((k>>1)&1)-.5)*h),pz=(float)(z+((k>>2)-.5)*d);
        out.vertex(mat.pose(),px,py,pz).color(c>>16&255,c>>8&255,c&255,a)
            .uv((glow?.5f:0)+(i==1||i==2?u-.0001f:0),i<2?v-.0001f:0)
            .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(brightness).normal(mat.normal(),f[4],f[5],f[6]).endVertex();
      }
    }
  }
  private static final ResourceLocation MOTE=Luminancy.id("textures/entity/wisp.png");
  // Only the light's center belongs to the model. Build a screen-facing sprite
  // at that center, even inside the item transform or a transfer animation.
  void orb(int color,double time,double amount){
    if(amount<=0)return;
    var mat=p.last().pose();
    double scale=Math.sqrt(mat.m00()*mat.m00()+mat.m01()*mat.m01()+mat.m02()*mat.m02())*amount;
    double pulse=1+.075*Math.sin(time*.15);
    var out=buffers.getBuffer(RenderType.entityTranslucentEmissive(MOTE));
    for(int i=6;i>0;i--){
      double x=i*.083*scale,y=.056*Math.sin(time*.14-i*.72)*scale;
      mote(out,x,y,scale*(.105-i*.011),color,1-i*.115,false);
    }
    mote(out,0,0,scale*pulse*.61,color,1,false);
    mote(out,0,0,scale*pulse*.61,0xffffff,1,true);
  }
  private void mote(VertexConsumer out,double x,double y,double size,int rgb,double a,boolean center){
    var matrix=p.last().pose();
    for(int i=0;i<4;i++){
      int u=i==1||i==2?1:0,v=i<2?0:1;
      out.vertex(matrix.m30()+x+(u-.5)*size,matrix.m31()+y+(v-.5)*size,matrix.m32())
          .color(rgb>>16&255,rgb>>8&255,rgb&255,(int)(a*255)).uv((center?.5f:0)+u*.4999f,1-v)
          .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(0,0,1).endVertex();
    }
  }
}

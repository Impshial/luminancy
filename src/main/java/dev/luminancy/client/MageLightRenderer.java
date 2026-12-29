package dev.luminancy.client;

import com.mojang.blaze3d.vertex.*;
import dev.luminancy.MageLight;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import org.joml.Matrix4f;

final class MageLightRenderer implements BlockEntityRenderer<MageLight> {
  @Override public void render(MageLight orb,float partial,PoseStack stack,MultiBufferSource buffers,int light,int overlay){
    if(orb.isRemoved() || orb.getLevel()==null)return;
    double time=orb.getLevel().getGameTime()+(double)partial;
    var p=orb.position(time);
    var pos=orb.getBlockPos();
    float pulse=(float)(.5+.5*Math.sin(time*.11));
    stack.pushPose();
    stack.translate(p.x-pos.getX(),p.y-pos.getY()+.038*Math.sin(time*.09),p.z-pos.getZ());
    stack.mulPose(Minecraft.getInstance().gameRenderer.getMainCamera().rotation());
    var matrix=stack.last().pose();
    // Camera-space latitude rings form the visible hemisphere. The falloff is
    // radial in view space, including when looking straight up or down.
    var core=buffers.getBuffer(SpectraBeamMaterial.PYLON_BAND);
    for(int i=0;i<9;i++){
      double a=i*Math.PI/18,b=(i+1)*Math.PI/18;
      band(core,matrix,.16*Math.sin(a),.16*Math.sin(b),.16*Math.cos(a),.16*Math.cos(b),
          pulse,1,1,(float)Math.cos(a),(float)Math.cos(b));
    }
    var glow=buffers.getBuffer(SpectraBeamMaterial.SAMPLE_GLOW);
    for(int i=0;i<10;i++){
      float a=i*.1f,b=(i+1)*.1f;
      double radius=.36+.06*pulse;
      band(glow,matrix,.155+radius*a,.155+radius*b,0,0,.88f,.48f*(1-a)*(1-a),.48f*(1-b)*(1-b),0,0);
    }
    stack.popPose();
  }
  private static void band(VertexConsumer out,Matrix4f pose,double r,double s,double z,double w,
                           float pulse,float a,float b,float h,float k){
    for(int j=0;j<32;j++){
      point(out,pose,r,z,j,pulse,a,h);point(out,pose,s,w,j,pulse,b,k);
      point(out,pose,s,w,j+1,pulse,b,k);point(out,pose,r,z,j+1,pulse,a,h);
    }
  }
  private static void point(VertexConsumer out,Matrix4f pose,double r,double z,int i,float pulse,float alpha,float height){
    double angle=i*Math.PI/16;
    float tint=pulse*(1-.63f*height)+.14f*(1-height);
    out.vertex(pose,(float)(r*Math.cos(angle)),(float)(r*Math.sin(angle)),(float)z)
        .color(1-.42f*tint,1-.83f*tint,1f,alpha).endVertex();
  }
}

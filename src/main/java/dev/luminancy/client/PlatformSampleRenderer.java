package dev.luminancy.client;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.luminancy.PlatformSample;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.world.item.ItemDisplayContext;
public final class PlatformSampleRenderer implements BlockEntityRenderer<PlatformSample>{
  public PlatformSampleRenderer(BlockEntityRendererProvider.Context c){}
  @Override public void render(PlatformSample s,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay){
    var cycle=OpticalEffects.sampleCycle(s.getBlockPos());
    var impact=OpticalEffects.impact(s);
    var stack=cycle!=null?cycle.sample():impact!=null?impact.beam().sample():s.stack();
    if(stack.isEmpty())return;
    double time=s.getLevel().getGameTime()+(double)partial;
    double erosion=impact==null?0:impact.erosion(time);
    if(stack.getItem() instanceof dev.luminancy.SampleJar){
      pose.pushPose();
      pose.translate(.5,1,.5);
      pose.scale(.375f,.375f,.375f);
      JarRenderer.draw(stack,time,erosion,pose,buffers,light);
      pose.popPose();
      return;
    }
    if(erosion>=1)return;
    if(impact!=null)cycle=impact.beam();
    pose.pushPose();pose.translate(.5,1.25,.5);
    orient(pose,stack,time);
    if(cycle!=null) light=LightTexture.FULL_BRIGHT;
    if(erosion>0 && SampleImpact.render(stack,erosion,pose,buffers,light)){pose.popPose();return;}
    if(erosion>0){float remaining=(float)(1-erosion);pose.scale(remaining,remaining,remaining);}
    Minecraft.getInstance().getItemRenderer().renderStatic(stack,ItemDisplayContext.FIXED,cycle==null?LevelRenderer.getLightColor(s.getLevel(),s.getBlockPos().above()):light,overlay,pose,buffers,s.getLevel(),0);
    pose.popPose();
  }
  static void orient(PoseStack pose,net.minecraft.world.item.ItemStack stack,double time){
    rotateSample(pose,time);
    float scale=stack.getItem() instanceof net.minecraft.world.item.BlockItem ? .62f : .468f;
    pose.scale(scale,scale,scale);
  }
  static void rotateSample(PoseStack pose,double time){
    pose.translate(0,.025*Math.sin(time/24),0);
    pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees((float)(time*2%360)));
  }
}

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
    double erosion=impact==null?0:Math.max(0,(time-impact.ended()-OpticalEffects.IMPACT_DELAY)/OpticalEffects.IMPACT_TICKS);
    if(erosion>=1)return;
    pose.pushPose();pose.translate(.5,1.25+.025*Math.sin(time/24),.5);
    pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees((float)(time*2%360)));
    float scale=stack.getItem() instanceof net.minecraft.world.item.BlockItem ? .62f : .72f;
    pose.scale(scale,scale,scale);
    if(impact!=null)cycle=impact.beam();
    if(cycle!=null) light=LightTexture.pack(15,LightTexture.sky(light));
    if(cycle!=null && SampleImpact.render(stack,cycle,time,erosion,pose,buffers,light)){pose.popPose();return;}
    if(erosion>0){float remaining=(float)(1-erosion);pose.scale(remaining,remaining,remaining);}
    Minecraft.getInstance().getItemRenderer().renderStatic(stack,ItemDisplayContext.FIXED,cycle==null?LevelRenderer.getLightColor(s.getLevel(),s.getBlockPos().above()):light,overlay,pose,buffers,s.getLevel(),0);
    pose.popPose();
  }
}

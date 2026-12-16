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
    var stack=OpticalEffects.sample(s);if(stack.isEmpty())return;
    double time=s.getLevel().getGameTime()+(double)partial;
    pose.pushPose();pose.translate(.5,1.25+.025*Math.sin(time/24),.5);
    pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees((float)(time*2%360)));
    float scale=stack.getItem() instanceof net.minecraft.world.item.BlockItem ? .62f : .72f;
    pose.scale(scale,scale,scale);
    var cycle=OpticalEffects.sampleCycle(s.getBlockPos());
    if(cycle!=null) light=LightTexture.pack(15,LightTexture.sky(light));
    if(cycle!=null && SampleImpact.render(stack,cycle,time,pose,buffers,light)){pose.popPose();return;}
    Minecraft.getInstance().getItemRenderer().renderStatic(stack,ItemDisplayContext.FIXED,cycle==null?LevelRenderer.getLightColor(s.getLevel(),s.getBlockPos().above()):light,overlay,pose,buffers,s.getLevel(),0);
    pose.popPose();
  }
}

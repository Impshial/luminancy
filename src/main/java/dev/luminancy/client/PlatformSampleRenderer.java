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
    pose.pushPose();pose.translate(.5,1.25,.5);pose.scale(.56f,.56f,.56f);
    Minecraft.getInstance().getItemRenderer().renderStatic(stack,ItemDisplayContext.FIXED,LevelRenderer.getLightColor(s.getLevel(),s.getBlockPos().above()),overlay,pose,buffers,s.getLevel(),0);
    pose.popPose();
  }
}

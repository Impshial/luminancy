package dev.luminancy.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import dev.luminancy.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.Vec3;

public final class OpticRenderer implements BlockEntityRenderer<OpticDevice> {
  public OpticRenderer(BlockEntityRendererProvider.Context context) {}
  @Override public void render(OpticDevice d,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay) {
    var mc=Minecraft.getInstance();
    var model=mc.getModelManager().getModel(Luminancy.id("block/"+d.model()));
    pose.pushPose();pose.translate(.5,0,.5);pose.mulPose(Axis.YP.rotationDegrees(-45f*d.heading()));pose.translate(-.5,0,-.5);
    mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(),buffers.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS)),
        d.getBlockState(),model,1,1,1,light,overlay);pose.popPose();
    if(d.path().isEmpty())return;
    var buffer=buffers.getBuffer(RenderType.lines());var start=new Vec3(.5,.25,.5);
    var origin=d.getBlockPos();
    for(var point:d.path()){
      var end=new Vec3(.5+point.getX()-origin.getX(),.25,.5+point.getZ()-origin.getZ());
      var normal=end.subtract(start).normalize();
      for(var v:new Vec3[]{start,end}) buffer.vertex(pose.last().pose(),(float)v.x,(float)v.y,(float)v.z)
          .color(244,231,255,245).normal(pose.last().normal(),(float)normal.x,(float)normal.y,(float)normal.z).endVertex();
      start=end;
    }
  }
  @Override public int getViewDistance(){return 160;}
}

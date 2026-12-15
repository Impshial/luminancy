package dev.luminancy.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import dev.luminancy.*;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Luminancy.MOD_ID, value = Dist.CLIENT)
public final class CollectorRange {
  @SubscribeEvent
  public static void render(RenderLevelStageEvent event) {
    var mc = Minecraft.getInstance();
    if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS
        && mc.level != null
        && mc.player != null
        && (LuminaHooks.get().packingTool(mc.player.getMainHandItem())
            || LuminaHooks.get().packingTool(mc.player.getOffhandItem())
            || mc.player.isShiftKeyDown() && mc.player.getMainHandItem().isEmpty()
                && mc.player.getOffhandItem().isEmpty())
        && mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit
        && mc.level.getBlockEntity(hit.getBlockPos()) instanceof LuminallTankBlockEntity machine
        && machine.collector) {
      var pose = event.getPoseStack();
      var camera = event.getCamera().getPosition();
      pose.pushPose();
      pose.translate(-camera.x, -camera.y, -camera.z);
      RenderSystem.enableBlend();
      RenderSystem.defaultBlendFunc();
      RenderSystem.disableDepthTest();
      RenderSystem.depthMask(false);
      RenderSystem.setShader(GameRenderer::getPositionColorShader);
      var lines = Tesselator.getInstance().getBuilder();
      lines.begin(VertexFormat.Mode.DEBUG_LINES, DefaultVertexFormat.POSITION_COLOR);
      var bounds = LuminaCollection.bounds(hit.getBlockPos(), LuminaConfig.COLLECTOR_HEIGHT.get());
      lineBox(pose, lines, bounds, .85f, .73f, .96f, .9f);
      lineBox(
          pose,
          lines,
          new net.minecraft.world.phys.AABB(
              bounds.minX,
              hit.getBlockPos().getY() + .03,
              bounds.minZ,
              bounds.maxX,
              hit.getBlockPos().getY() + .03,
              bounds.maxZ),
          .85f,
          .73f,
          .96f,
          1);
      BufferUploader.drawWithShader(lines.end());
      RenderSystem.depthMask(true);
      RenderSystem.enableDepthTest();
      RenderSystem.disableBlend();
      pose.popPose();
    }
  }

  private static void lineBox(
      PoseStack pose,
      BufferBuilder b,
      net.minecraft.world.phys.AABB box,
      float r,
      float g,
      float blue,
      float a) {
    double[][] corners = {
      {box.minX, box.minY, box.minZ},
      {box.maxX, box.minY, box.minZ},
      {box.minX, box.maxY, box.minZ},
      {box.maxX, box.maxY, box.minZ},
      {box.minX, box.minY, box.maxZ},
      {box.maxX, box.minY, box.maxZ},
      {box.minX, box.maxY, box.maxZ},
      {box.maxX, box.maxY, box.maxZ}
    };
    for (int i = 0; i < 8; i++)
      for (int bit : new int[] {1, 2, 4})
        if ((i & bit) == 0) {
          for (int index : new int[] {i, i | bit}) {
            double[] p = corners[index];
            b.vertex(pose.last().pose(), (float) p[0], (float) p[1], (float) p[2])
                .color(r, g, blue, a)
                .endVertex();
          }
        }
  }

}

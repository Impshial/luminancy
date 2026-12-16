package dev.luminancy.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.luminancy.BeamState;
import java.util.SplittableRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

final class SampleFlare {
  private static final double BIRTH_INTERVAL = 1.25;
  private static final int MAX_LIFE = 18;

  static void render(BeamState cycle, Vec3 center, double time, double remaining, PoseStack pose, MultiBufferSource buffers) {
    pose.pushPose();
    pose.translate(center.x, center.y, center.z);
    pose.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
    float scale = (float)remaining;
    pose.scale(scale, scale, scale);
    var matrix = pose.last().pose();
    var out = buffers.getBuffer(RenderType.debugQuads());
    double age = time - cycle.start();
    long seed = cycle.id().getMostSignificantBits() ^ Long.rotateLeft(cycle.id().getLeastSignificantBits(), 27);

    glow(matrix, out, .27 + .023 * Math.sin(age * .36 + (seed & 255)), (int)(155 * remaining));
    // Reconstruct only the live spikes, including when a player first sees a cycle in progress.
    int newest = (int)Math.floor(age / BIRTH_INTERVAL);
    for (int birth = newest; birth * BIRTH_INTERVAL > age - MAX_LIFE; birth--) {
      var random = new SplittableRandom(seed + birth * 0x9e3779b97f4a7c15L);
      double phase = (age - birth * BIRTH_INTERVAL) / random.nextDouble(8, MAX_LIFE);
      if (phase < 1) spike(matrix, out, random, phase, remaining);
    }
    pose.popPose();
  }

  private static void spike(Matrix4f matrix, VertexConsumer out, SplittableRandom random, double phase, double remaining) {
    double pulse = Math.sin(Math.PI * Math.pow(phase, .72));
    double angle = random.nextDouble(2 * Math.PI) + random.nextDouble(-.18, .18) * phase;
    double reach = .13 + random.nextDouble(.29, .62) * pulse;
    double width = random.nextDouble(.024, .095) * pulse;
    double shoulder = reach * random.nextDouble(.35, .65);
    double bend = reach * random.nextDouble(-.22, .22) * pulse;
    double left = width * random.nextDouble(.6, 1.4), right = 2 * width - left;
    double dx = Math.cos(angle), dy = Math.sin(angle);
    double rootX = .08 * dx, rootY = .08 * dy;
    double midX = shoulder * dx, midY = shoulder * dy;
    double tipX = reach * dx - bend * dy, tipY = reach * dy + bend * dx;
    int alpha = (int)(255 * pulse * remaining);

    // Two feathered faces meet at a bright ridge and taper to one bent tip.
    point(out, matrix, midX - left * dy, midY + left * dx, 0);
    point(out, matrix, rootX, rootY, alpha);
    point(out, matrix, midX, midY, alpha);
    point(out, matrix, tipX, tipY, alpha / 10);
    point(out, matrix, midX + right * dy, midY - right * dx, 0);
    point(out, matrix, tipX, tipY, alpha / 10);
    point(out, matrix, midX, midY, alpha);
    point(out, matrix, rootX, rootY, alpha);
  }

  private static void glow(Matrix4f matrix, VertexConsumer out, double radius, int alpha) {
    double x = radius, y = 0;
    for (int i = 1; i <= 24; i++) {
      double angle = i * Math.PI / 12;
      double nextX = radius * Math.cos(angle), nextY = radius * Math.sin(angle);
      point(out, matrix, 0, 0, alpha);
      point(out, matrix, x, y, 0);
      point(out, matrix, nextX, nextY, 0);
      point(out, matrix, 0, 0, alpha);
      x = nextX;
      y = nextY;
    }
  }

  private static void point(VertexConsumer out, Matrix4f matrix, double x, double y, int alpha) {
    out.vertex(matrix, (float)x, (float)y, 0).color(255, 255, 255, alpha).endVertex();
  }
}

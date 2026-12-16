package dev.luminancy.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.luminancy.Luminancy;
import dev.luminancy.Optics;
import dev.luminancy.PlatformProfile;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderHighlightEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Highlight the machined edges rather than the boxes that approximate them for collisions. */
@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID, value=Dist.CLIENT)
public final class PlatformOutline {
  private record Edge(Vec3 a, Vec3 b, Vec3 firstNormal, Vec3 secondNormal, Vec3 tangent, boolean crease) {}
  private static final List<Edge> EDGES = buildEdges();

  private static List<Edge> buildEdges() {
    List<Vec3[]> rings = new ArrayList<>();
    for (var ring : PlatformProfile.OUTSIDE) rings.add(PlatformModel.contour(ring));
    rings.add(PlatformModel.socket(16));
    rings.add(PlatformModel.socket(PlatformProfile.SOCKET_FLOOR));
    int count = PlatformProfile.POINTS;
    Vec3[][] normals = new Vec3[rings.size()-1][count];
    for (int row = 0; row < normals.length; row++) {
      Vec3[] a = rings.get(row), b = rings.get(row+1);
      for (int i = 0; i < count; i++)
        normals[row][i] = b[i].subtract(a[i]).cross(a[(i+1)%count].subtract(a[i])).normalize();
    }
    List<Edge> edges = new ArrayList<>();
    for (int row = 0; row < rings.size(); row++) {
      Vec3[] ring = rings.get(row);
      for (int i = 0; i < count; i++) {
        Vec3 below = row == 0 ? new Vec3(0,-1,0) : normals[row-1][i];
        Vec3 above = row == normals.length ? new Vec3(0,1,0) : normals[row][i];
        add(edges, ring[i], ring[(i+1)%count], below, above);
        if (row < normals.length)
          add(edges, ring[i], rings.get(row+1)[i], normals[row][(i+count-1)%count], above);
      }
    }
    return List.copyOf(edges);
  }

  private static void add(List<Edge> edges, Vec3 a, Vec3 b, Vec3 n, Vec3 m) {
    double angle = n.dot(m);
    if (angle < .9999) edges.add(new Edge(a,b,n,m,b.subtract(a).normalize(),angle < .1));
  }

  @SubscribeEvent public static void highlight(RenderHighlightEvent.Block event) {
    var level = Minecraft.getInstance().level;
    var pos = event.getTarget().getBlockPos();
    if (level == null || !level.getBlockState(pos).is(Optics.PLATFORM.get()) || !level.getWorldBorder().isWithinBounds(pos)) return;
    event.setCanceled(true);
    Vec3 offset = Vec3.atLowerCornerOf(pos).subtract(event.getCamera().getPosition());
    Vec3 eye = offset.scale(-16);
    var pose = event.getPoseStack();
    var out = event.getMultiBufferSource().getBuffer(RenderType.lines());
    pose.pushPose();
    pose.translate(offset.x, offset.y, offset.z);
    for (Edge edge : EDGES) {
      Vec3 view = eye.subtract(edge.a);
      boolean first = view.dot(edge.firstNormal) > 0, second = view.dot(edge.secondNormal) > 0;
      if (first != second || edge.crease && first) {
        vertex(out, pose.last(), edge.a, edge.tangent);
        vertex(out, pose.last(), edge.b, edge.tangent);
      }
    }
    pose.popPose();
  }

  private static void vertex(VertexConsumer out, PoseStack.Pose pose, Vec3 p, Vec3 n) {
    out.vertex(pose.pose(), (float)p.x/16, (float)p.y/16, (float)p.z/16)
        .color(0,0,0,102).normal(pose.normal(), (float)n.x, (float)n.y, (float)n.z).endVertex();
  }
}

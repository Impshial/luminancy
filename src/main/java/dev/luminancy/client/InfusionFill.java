package dev.luminancy.client;

import com.mojang.blaze3d.vertex.*;
import dev.luminancy.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.*;

/** Clip the actual empty/full item meshes at a shared height; never overlay coplanar faces. */
final class InfusionFill {
  private BakedModel emptyModel, fullModel;
  private record Mesh(List<BakedQuad> raw, List<BakedQuad> filled) {}
  private final Map<Integer, Mesh> meshes = new HashMap<>();

  void render(Item input, Item output, int charge, int capacity, PoseStack pose, MultiBufferSource buffers, int light) {
    var mc = Minecraft.getInstance();
    var renderer = mc.getItemRenderer();
    var raw = input.getDefaultInstance();
    var filled = output.getDefaultInstance();
    BakedModel empty = renderer.getModel(raw, mc.level, null, 0);
    BakedModel full = renderer.getModel(filled, mc.level, null, 0);
    if (emptyModel != empty || fullModel != full) {
      emptyModel = empty; fullModel = full; meshes.clear();
    }
    var mesh = meshes.computeIfAbsent(charge, paid -> mesh(empty, full, paid, capacity));
    pose.pushPose();
    empty.applyTransform(ItemDisplayContext.FIXED, pose, false);
    pose.translate(-.5, -.5, -.5);
    VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS));
    draw(pose, out, mesh.raw(), raw, light);
    draw(pose, out, mesh.filled(), filled, light);
    pose.popPose();
  }

  // Clipping bypasses ItemRenderer. Resolve the tint for each half independently,
  // even when the two items share the same atlas sprite (such as steel).
  private static void draw(PoseStack pose, VertexConsumer out, List<BakedQuad> quads, ItemStack stack, int light) {
    var colors = Minecraft.getInstance().getItemColors();
    for (var quad : quads) {
      int tint = quad.isTinted() ? colors.getColor(stack, quad.getTintIndex()) : -1;
      out.putBulkData(pose.last(), quad, (tint >> 16 & 255) / 255f, (tint >> 8 & 255) / 255f,
          (tint & 255) / 255f, light, OverlayTexture.NO_OVERLAY);
    }
  }

  private static List<BakedQuad> quads(BakedModel model) {
    List<BakedQuad> result = new ArrayList<>();
    for (int side = 0; side <= 6; side++)
      result.addAll(model.getQuads(null, side == 6 ? null : Direction.from3DDataValue(side),
          RandomSource.create(42)));
    return result;
  }

  private static Mesh mesh(BakedModel empty, BakedModel full, int charge, int capacity) {
    var raw = quads(empty); var filled = quads(full);
    if (charge <= 0) return new Mesh(raw, List.of());
    if (charge >= capacity) return new Mesh(List.of(), filled);
    float low = Float.POSITIVE_INFINITY, high = Float.NEGATIVE_INFINITY;
    // Generated sprites have full-canvas front and back quads, including transparent
    // padding. Their upper and lower edge quads delimit the visible pile of dust.
    var bounds = new ArrayList<BakedQuad>(raw);
    bounds.addAll(filled);
    boolean hasCaps = bounds.stream().anyMatch(q -> q.getDirection().getAxis() == Direction.Axis.Y);
    for (var quad : bounds) {
      if (hasCaps && quad.getDirection().getAxis() != Direction.Axis.Y) continue;
      int[] data = quad.getVertices(); int stride = data.length / 4;
      for (int i = 0; i < 4; i++) {
        float y = Float.intBitsToFloat(data[i * stride + 1]);
        low = Math.min(low, y); high = Math.max(high, y);
      }
    }
    float cut = low + (high - low) * charge / capacity;
    List<BakedQuad> above = new ArrayList<>(), below = new ArrayList<>();
    for (var quad : raw) QuadClip.clip(quad, cut, false, above);
    for (var quad : filled) QuadClip.clip(quad, cut, true, below);
    return new Mesh(List.copyOf(above), List.copyOf(below));
  }
}

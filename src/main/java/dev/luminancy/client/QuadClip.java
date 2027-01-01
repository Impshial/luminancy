package dev.luminancy.client;

import java.util.*;
import net.minecraft.client.renderer.block.model.BakedQuad;

/** Split a baked face at a horizontal plane while preserving its texture coordinates. */
final class QuadClip {
  private QuadClip() {}

  static void clip(BakedQuad quad, float cut, boolean below, List<BakedQuad> out) {
    int[] data = quad.getVertices(); int stride = data.length / 4;
    List<int[]> polygon = new ArrayList<>();
    int[] previous = Arrays.copyOfRange(data, 3 * stride, 4 * stride);
    for (int i = 0; i < 4; i++) {
      int[] current = Arrays.copyOfRange(data, i * stride, (i + 1) * stride);
      float a = Float.intBitsToFloat(previous[1]), b = Float.intBitsToFloat(current[1]);
      boolean wasInside = below ? a <= cut : a >= cut;
      boolean inside = below ? b <= cut : b >= cut;
      if (wasInside != inside) {
        float fraction = (cut - a) / (b - a);
        int[] edge = previous.clone();
        // Interpolate positions and texture coordinates; color/light/normal remain unchanged.
        for (int slot : new int[] {0, 1, 2, 4, 5}) {
          float av = Float.intBitsToFloat(previous[slot]), bv = Float.intBitsToFloat(current[slot]);
          edge[slot] = Float.floatToRawIntBits(av + (bv - av) * fraction);
        }
        polygon.add(edge);
      }
      if (inside) polygon.add(current);
      previous = current;
    }
    if (polygon.size() < 3) return;
    if (polygon.size() <= 4) emit(quad, polygon, out);
    else for (int i = 1; i < polygon.size() - 1; i++)
      emit(quad, List.of(polygon.get(0), polygon.get(i), polygon.get(i + 1)), out);
  }

  private static void emit(BakedQuad source, List<int[]> vertices, List<BakedQuad> out) {
    int stride = vertices.get(0).length;
    int[] data = new int[stride * 4];
    for (int i = 0; i < 4; i++)
      System.arraycopy(vertices.get(Math.min(i, vertices.size() - 1)), 0, data, i * stride, stride);
    out.add(new BakedQuad(data, source.getTintIndex(), source.getDirection(), source.getSprite(), source.isShade()));
  }
}

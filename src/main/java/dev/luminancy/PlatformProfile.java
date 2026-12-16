package dev.luminancy;

import java.util.List;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Cross-sections of the extraction Platform, measured in model pixels from the block origin. */
public final class PlatformProfile {
  // A regular octagon has an axis-aligned face of this half-length for each unit of apothem.
  private static final double FACE_RATIO = Math.sqrt(2) - 1;
  public static final int POINTS = 12;
  public static final double SOCKET_FLOOR = 12, SOCKET_HALF = 1;

  public record Ring(double y, double halfWidth) {
    public Vec3 point(int index) {
      int quadrant = index / 3;
      double end = halfWidth * FACE_RATIO;
      // The midpoint on each diagonal lines up with a corner of the square socket.
      double midpoint = (halfWidth + end) / 2;
      double x = switch (index % 3) { case 0 -> halfWidth; case 1 -> midpoint; default -> end; };
      double z = halfWidth + end - x;
      return switch (quadrant) {
        case 0 -> new Vec3(8 + x, y, 8 + z);
        case 1 -> new Vec3(8 - z, y, 8 + x);
        case 2 -> new Vec3(8 - x, y, 8 - z);
        default -> new Vec3(8 + z, y, 8 - x);
      };
    }
  }

  // From the ground up. Rings at the same height form the flat ledges.
  public static final List<Ring> OUTSIDE = List.of(
      new Ring(0, 7.6), new Ring(.4, 8), new Ring(1.6, 8), new Ring(2, 7.6),
      new Ring(2, 6.9), new Ring(3.6, 6.9), new Ring(4, 6.5), new Ring(4, 5),
      new Ring(12, 5), new Ring(12, 6.5), new Ring(12.4, 6.9), new Ring(14, 6.9),
      new Ring(14, 7.6), new Ring(14.4, 8), new Ring(15.6, 8), new Ring(16, 7.6));

  public static VoxelShape collision() {
    VoxelShape shape = Shapes.empty();
    for (int i = 1; i < OUTSIDE.size(); i++) {
      Ring bottom = OUTSIDE.get(i - 1), top = OUTSIDE.get(i);
      if (top.y == bottom.y) continue;
      double half = (bottom.halfWidth + top.halfWidth) / 2;
      double outer = 8 - half, inner = 8 - half * FACE_RATIO;
      shape = addRow(shape, bottom.y, top.y, outer, inner, 16 - inner);
      for (double z0 = outer; z0 < inner; z0 += .5) {
        double z1 = Math.min(z0 + .5, inner);
        double x = outer + inner - (z0 + z1) / 2;
        shape = addRow(shape, bottom.y, top.y, x, z0, z1);
        shape = addRow(shape, bottom.y, top.y, x, 16 - z1, 16 - z0);
      }
    }
    var socket = Block.box(8-SOCKET_HALF, SOCKET_FLOOR, 8-SOCKET_HALF, 8+SOCKET_HALF, 16, 8+SOCKET_HALF);
    return Shapes.join(shape, socket, BooleanOp.ONLY_FIRST);
  }

  private static VoxelShape addRow(VoxelShape shape, double bottom, double top, double x, double z0, double z1) {
    // Half-pixel grid for Minecraft's axis-aligned collision boxes.
    x = Math.round(2*x) / 2.0;
    z0 = Math.round(2*z0) / 2.0;
    z1 = Math.round(2*z1) / 2.0;
    if (z1 <= z0) return shape;
    return Shapes.joinUnoptimized(shape, Block.box(x,bottom,z0,16-x,top,z1), BooleanOp.OR);
  }
}

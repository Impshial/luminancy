package dev.luminancy.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/** Blockbench model pixels and native 32x32 UVs. Only topology is cached. */
class ConduitMesh {
  record Vertex(Vec3 point, float u, float v) {}
  record Quad(Vec3 normal, boolean stripe, Vertex a, Vertex b, Vertex c, Vertex d) {
    int tint(int rgb) { return stripe ? rgb : 0xffffff; }
  }

  private static final ConduitMesh[] CACHE = new ConduitMesh[64 * 64];
  final List<Quad> frame = new ArrayList<>(), glass = new ArrayList<>(), contents = new ArrayList<>();

  static ConduitMesh get(int faces, int pulls) {
    int key = faces << 6 | pulls;
    if (CACHE[key] == null) CACHE[key] = new ConduitMesh(faces, pulls);
    return CACHE[key];
  }

  static Direction side(int axis, boolean positive) {
    return Direction.fromAxisAndDirection(Direction.Axis.values()[axis],
        positive ? Direction.AxisDirection.POSITIVE : Direction.AxisDirection.NEGATIVE);
  }

  static boolean has(int bits, Direction d) { return (bits & 1 << d.ordinal()) != 0; }

  ConduitMesh() {}

  private ConduitMesh(int faces, int pulls) {
    // A single axis (including a stub) uses one continuous slice of the master.
    boolean branch = true;
    for (int axis = 2; axis >= 0; axis--) {
      Direction low = side(axis, false), high = side(axis, true);
      if ((faces & ~(1 << low.ordinal() | 1 << high.ordinal())) != 0) continue;
      branch = false;
      boolean left = has(faces, low), right = has(faces, high);
      int lo = !left ? 5 : has(pulls, low) ? 3 : 0;
      int hi = !right ? 11 : has(pulls, high) ? 13 : 16;
      body(axis, lo, hi);
      if (!left) rect(frame, low, 5, 5, 5, 11, 11, 6, 16, 12, 22, false, false);
      if (!right) rect(frame, high, 11, 5, 5, 11, 11, 12, 22, 18, 16, false, false);
      break;
    }
    for (Direction d : Direction.values()) {
      int axis = d.getAxis().ordinal();
      boolean high = d.getAxisDirection() == Direction.AxisDirection.POSITIVE;
      if (has(faces, d)) {
        boolean pull = has(pulls, d);
        if (branch) {
          int inset = pull ? 3 : 0;
          if (high) body(axis, 11, 16-inset);
          else body(axis, inset, 5);
        }
        if (pull) fitting(axis, high ? 13 : 0);
      } else {
        if (branch) junction(faces, d, high ? 11 : 5);
      }
    }
    interior(faces, 2);
  }

  final void interior(int faces, int radius) {
    int lo = 8-radius, hi = 8+radius;
    for (Direction d : Direction.values()) {
      boolean high = d.getAxisDirection() == Direction.AxisDirection.POSITIVE;
      if (has(faces, d)) tube(contents, d.getAxis().ordinal(), high ? hi : 0, high ? 16 : lo, radius);
      else rect(contents, d, high ? hi : lo, lo, lo, hi, hi, 0, 0, 1, 1, false, false);
    }
  }

  // Partition at the actual white texel boundaries. The two black end rows
  // stay untinted, even where they cross the two otherwise white columns.
  private static final int[] CUTS = {0, 1, 2, 4, 5, 6};
  private void body(int axis, int lo, int hi) {
    if (lo == 0) strip(axis, 0, 6, 0, 1, false);
    for (int i = 0; i < CUTS.length - 1; i++)
      strip(axis, CUTS[i], CUTS[i+1], Math.max(1, lo), Math.min(15, hi), i == 1 || i == 3);
    if (hi == 16) strip(axis, 0, 6, 15, 16, false);
  }

  // The FBX's -90 degree X rotation places its length along Z. Rotate the
  // transverse axes cyclically for X and Y runs, retaining all four UV flips.
  private void strip(int axis, int a, int b, int lo, int hi, boolean stripe) {
    int x = (axis+1)%3, y = (axis+2)%3;
    rect(frame, side(x, true), 11, 5+a, lo, 5+b, hi, 6-a, lo, 6-b, hi, false, stripe);
    rect(frame, side(x, false), 5, 5+a, lo, 5+b, hi, 6+a, lo, 6+b, hi, false, stripe);
    rect(frame, side(y, true), 11, lo, 5+a, hi, 5+b, 12+a, lo, 12+b, hi, true, stripe);
    rect(frame, side(y, false), 5, lo, 5+a, hi, 5+b, 6-a, 16+lo, 6-b, 16+hi, true, stripe);
  }

  // On each exposed face of a junction, follow the outline with a one-pixel
  // rail and its inset stripe. At two open edges the outline turns a corner.
  private void junction(int faces, Direction normal, int depth) {
    int axis = normal.getAxis().ordinal(), x = (axis+1)%3, y = (axis+2)%3;
    boolean west = has(faces, side(x,false)), east = has(faces, side(x,true));
    boolean bottom = has(faces, side(y,false)), top = has(faces, side(y,true));
    for (int j = 0; j < 6; j++) {
      int start = 0, last = -1;
      for (int i = 0; i <= 6; i++) {
        int dx = Math.min(i, 5-i), dy = Math.min(j, 5-j);
        int edge = Math.max(dx, dy);
        if (!west) edge = Math.min(edge, i);
        if (!east) edge = Math.min(edge, 5-i);
        if (!bottom) edge = Math.min(edge, j);
        if (!top) edge = Math.min(edge, 5-j);
        // Retain the two center texels of the crossbars at rows 5 and 10.
        if (edge == 2 && (dx == 0 || dy == 0)) edge = 0;
        if (i == 6 || edge != last) {
          if (last == 0 || last == 1) patch(normal, depth, 5+start, 5+j, 5+i, 6+j, last == 1);
          last = edge;
          start = i;
        }
      }
    }
  }

  private static final int[] RIM_CUTS = {3, 4, 5, 11, 12, 13};
  private void fitting(int axis, int lo) {
    for (int base : new int[]{lo, lo+2}) {
      for (boolean high : new boolean[]{false,true}) {
        Direction end = side(axis, high);
        int depth = high ? base+1 : base;
        // Four non-overlapping rectangles leave the bore open.
        patch(end, depth, 3, 3, 13, 5, false);
        patch(end, depth, 3, 11, 13, 13, false);
        patch(end, depth, 3, 5, 5, 11, false);
        patch(end, depth, 11, 5, 13, 11, false);
        int edge = high ? 13 : 3;
        for (int i = 0; i < RIM_CUTS.length-1; i++) {
          int a = RIM_CUTS[i], b = RIM_CUTS[i+1];
          boolean stripe = i == 1 || i == 3;
          patch(side((axis+1)%3, high), edge, a, base, b, base+1, stripe);
          patch(side((axis+2)%3, high), edge, base, a, base+1, b, stripe);
        }
      }
    }
    tube(glass, axis, lo+1, lo+2, 5);
  }

  // Derived parts use the centers of solid black/white texels on the master.
  final void patch(Direction n, int depth, int x, int y, int x1, int y1, boolean stripe) {
    float uv = stripe ? 1.5f : .5f;
    rect(frame, n, depth, x, y, x1, y1, uv, uv, uv, uv, false, stripe);
  }

  private static void tube(List<Quad> out, int axis, int a, int b, int r) {
    for (boolean high : new boolean[]{false,true}) {
      int depth = high ? 8+r : 8-r;
      rect(out, side((axis+1)%3, high), depth, 8-r, a, 8+r, b, 0, 0, 1, 1, false, false);
      rect(out, side((axis+2)%3, high), depth, a, 8-r, b, 8+r, 0, 0, 1, 1, true, false);
    }
  }

  static Vec3 at(int axis,double depth,double a,double b){
    return switch(axis){case 0->new Vec3(depth,a,b);case 1->new Vec3(b,depth,a);default->new Vec3(a,b,depth);};
  }

  static void rect(List<Quad> out, Direction n, double depth, float x, float y, float x1, float y1,
                           float u, float v, float u1, float v1, boolean swap, boolean stripe) {
    int axis = n.getAxis().ordinal();
    Vertex a = new Vertex(at(axis, depth, x, y), u, v);
    Vertex b = new Vertex(at(axis, depth, x1, y), swap ? u : u1, swap ? v1 : v);
    Vertex c = new Vertex(at(axis, depth, x1, y1), u1, v1);
    Vertex d = new Vertex(at(axis, depth, x, y1), swap ? u1 : u, swap ? v : v1);
    Vec3 normal = Vec3.atLowerCornerOf(n.getNormal());
    out.add(n.getAxisDirection() == Direction.AxisDirection.POSITIVE
        ? new Quad(normal, stripe, a, b, c, d) : new Quad(normal, stripe, a, d, c, b));
  }
}

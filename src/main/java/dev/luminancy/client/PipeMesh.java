package dev.luminancy.client;

import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/** Eight-pixel Luminall body. The four flat pixels of each conduit face
 * meet two-pixel quarter rounds in place of the square outside rails. */
final class PipeMesh extends ConduitMesh {
  private static final PipeMesh[] CACHE = new PipeMesh[64 * 64];
  private static final int STEPS = 4;
  private static final double[] ARC = {0, Math.sin(Math.PI/8), Math.sqrt(.5), Math.cos(Math.PI/8), 1};
  private static final int[] SIGNS = {-1, 1};
  static final PipeMesh ITEM = new PipeMesh(12, 0, true);

  static PipeMesh get(int faces, int pulls) {
    int key = faces << 6 | pulls;
    if (CACHE[key] == null) CACHE[key] = new PipeMesh(faces, pulls, false);
    return CACHE[key];
  }

  private PipeMesh(int faces, int pulls, boolean item) {
    boolean branch = true;
    for (int axis = 2; axis >= 0; axis--) {
      Direction low = side(axis, false), high = side(axis, true);
      if ((faces & ~(1 << low.ordinal() | 1 << high.ordinal())) != 0) continue;
      int lo = !has(faces,low) ? 4 : has(pulls,low) ? 3 : 0;
      int hi = !has(faces,high) ? 12 : has(pulls,high) ? 13 : 16;
      for (int sx : SIGNS) {
        flat(axis, (axis+1)%3, sx, lo, hi);
        flat(axis, (axis+2)%3, sx, lo, hi);
        for (int sy : SIGNS) round(axis, sx, sy, lo, hi, 0, 0);
      }
      if (item || !has(faces,low)) ring(axis, lo, -1, 4, 3, 0);
      if (item || !has(faces,high)) ring(axis, hi, 1, 4, 3, 0);
      branch = false;
      break;
    }
    if (branch) joint(faces, pulls);
    for (Direction d : Direction.values()) if (has(pulls,d))
      fitting(d.getAxis().ordinal(), d.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 13 : 0, pulls);
    if (!item) interior(faces, 3);
  }

  // Crop the native side strip along the length. Its black end rows and the
  // center crossbars never receive the lavender multiplier.
  private void flat(int axis, int normal, int sign, int lo, int hi) {
    if (lo == 0) band(axis, normal, sign, 1, 5, 0, 1, false);
    if (hi == 16) band(axis, normal, sign, 1, 5, 15, 16, false);
    lo = Math.max(lo, 1);
    hi = Math.min(hi, 15);
    band(axis, normal, sign, 1, 2, lo, hi, true);
    band(axis, normal, sign, 2, 4, lo, hi, false);
    band(axis, normal, sign, 4, 5, lo, hi, true);
  }

  private void band(int axis, int normal, int sign, int a, int b, int lo, int hi, boolean stripe) {
    Direction n = side(normal, sign > 0);
    int depth = 8+sign*4;
    if (normal == (axis+1)%3)
      rect(frame, n, depth, 5+a, lo, 5+b, hi, a, lo, b, hi, false, stripe);
    else
      rect(frame, n, depth, lo, 5+a, hi, 5+b, a, lo, b, hi, true, stripe);
  }

  private static boolean open(int faces, int axis, int s) {
    return has(faces, side(axis, s > 0));
  }

  private void joint(int faces, int pulls) {
    for (int axis = 0; axis < 3; axis++) {
      int x = (axis+1)%3, y = (axis+2)%3;
      for (int sign : SIGNS) {
        if (!open(faces,axis,sign)) {
          center(faces, axis, sign);
          continue;
        }
        int end = open(pulls,axis,sign) ? 5 : 8;
        for (int s : SIGNS) {
          for (int n : new int[]{x,y}) {
            int start = open(faces,n,s) ? 4 : 2;
            flat(axis, n, s, sign > 0 ? 8+start : 8-end, sign > 0 ? 8+end : 8-start);
          }
          for (int t : SIGNS) round(axis, s, t, 8, 8+sign*end, sign, faces);
        }
      }
      // Each edge between two exposed faces belongs to the center just once.
      for (int sx : SIGNS) for (int sy : SIGNS)
        if (!open(faces,x,sx) && !open(faces,y,sy)) round(axis, sx, sy, 6, 10, 0, 0);
    }
    for (int x : SIGNS) for (int y : SIGNS) for (int z : SIGNS)
      if (!open(faces,0,x) && !open(faces,1,y) && !open(faces,2,z)) corner(x,y,z);
  }

  private void center(int faces, int axis, int sign) {
    int x = (axis+1)%3, y = (axis+2)%3;
    Direction n = side(axis, sign > 0);
    int depth = 8+4*sign;
    // The four corner pixels turn the stripes. Close the stripe along each
    // missing arm, keeping the middle clear through every junction.
    for (int sx : SIGNS) {
      int a = sx < 0 ? 6 : 9;
      for (int sy : SIGNS) {
        int b = sy < 0 ? 6 : 9;
        patch(n, depth, a, b, a+1, b+1, true);
      }
      if (!open(faces,x,sx)) patch(n, depth, a, 7, a+1, 9, true);
      if (!open(faces,y,sx)) patch(n, depth, 7, a, 9, a+1, true);
    }
  }

  // Adjacent arms share the same curved miter. The farthest intersecting
  // profile wins at a three-axis crossing, leaving no internal end walls.
  private void round(int axis, int sx, int sy, int from, int to, int sign, int faces) {
    Vec3 a = null, b = null;
    for (int i = 0; i <= STEPS; i++) {
      double x = 2+2*ARC[i], y = 2+2*ARC[STEPS-i];
      double start = 2;
      if (open(faces,(axis+1)%3,sx)) start = x;
      if (open(faces,(axis+2)%3,sy)) start = Math.max(start,y);
      Vec3 c = at(axis, from+sign*start, 8+sx*x, 8+sy*y);
      Vec3 d = at(axis, to, 8+sx*x, 8+sy*y);
      if (i > 0) solid(a, b, d, c, at(axis, 0, sx, sy), false);
      a = c;
      b = d;
    }
  }

  private void corner(int sx, int sy, int sz) {
    Vec3 normal = new Vec3(sx,sy,sz);
    for (int i = 0; i < STEPS; i++) for (int k = 0; k < STEPS; k++) {
      solid(octant(normal,i,k), octant(normal,i,k+1), octant(normal,i+1,k+1),
          octant(normal,i+1,k), normal, false);
    }
  }

  private static Vec3 octant(Vec3 sign, int i, int k) {
    double r = 2*ARC[STEPS-i];
    return new Vec3(8+sign.x*(2+r*ARC[k]), 8+sign.y*(2+r*ARC[STEPS-k]), 8+sign.z*(2+2*ARC[i]));
  }

  // Leave room for a perpendicular Pull collar where two fittings meet.
  private static int extent(int pulls, int axis, int sign, int radius) {
    return radius == 6 && open(pulls,axis,sign) ? 5 : radius;
  }

  private static Vec3 profile(int axis, int depth, int corner, int i, int radius, int pulls) {
    int sx = corner == 0 || corner == 1 ? 1 : -1;
    int sy = corner == 1 || corner == 2 ? 1 : -1;
    int r = radius == 3 ? 1 : 2;
    int k = corner % 2 == 0 ? i : STEPS-i;
    double x = extent(pulls,(axis+1)%3,sx,radius)-r+r*ARC[k];
    double y = extent(pulls,(axis+2)%3,sy,radius)-r+r*ARC[STEPS-k];
    return at(axis,depth,8+sx*x,8+sy*y);
  }

  private void ring(int axis, int depth, int sign, int outer, int inner, int pulls) {
    Vec3 normal = at(axis,sign,0,0);
    for (int k = 0; k < 4; k++) for (int i = 0; i <= STEPS; i++) {
      int next = i == STEPS ? (k+1)%4 : k, j = i == STEPS ? 0 : i+1;
      solid(profile(axis,depth,k,i,outer,pulls), profile(axis,depth,next,j,outer,pulls),
          profile(axis,depth,next,j,inner,pulls), profile(axis,depth,k,i,inner,pulls), normal, false);
    }
  }

  private void fitting(int axis, int lo, int pulls) {
    for (int rim : new int[]{lo,lo+2}) {
      ring(axis,rim,-1,6,4,pulls);
      ring(axis,rim+1,1,6,4,pulls);
    }
    Vec3 along = at(axis,1,0,0);
    for (int k = 0; k < 4; k++) for (int i = 0; i <= STEPS; i++) {
      Vec3 a = profile(axis,lo,k,i,6,pulls);
      Vec3 b = i == STEPS ? profile(axis,lo,(k+1)%4,0,6,pulls) : profile(axis,lo,k,i+1,6,pulls);
      Vec3 normal = b.subtract(a).cross(along).normalize();
      for (int offset : new int[]{0,2}) {
        Vec3 p = a.add(along.scale(offset)), q = b.add(along.scale(offset));
        if (i == STEPS) {
          Vec3 step = q.subtract(p).normalize();
          Vec3 l = p.add(step), r = q.subtract(step);
          solid(p,l,l.add(along),p.add(along),normal,true);
          solid(l,r,r.add(along),l.add(along),normal,false);
          solid(r,q,q.add(along),r.add(along),normal,true);
        } else solid(p,q,q.add(along),p.add(along),normal,false);
      }
      Vec3 u = a.add(along), v = b.add(along);
      glass.add(new Quad(normal, false, new Vertex(u,0,0), new Vertex(v,1,0),
          new Vertex(v.add(along),1,1), new Vertex(u.add(along),0,1)));
    }
  }

  private void solid(Vec3 a, Vec3 b, Vec3 c, Vec3 d, Vec3 outside, boolean stripe) {
    Vec3 normal = b.subtract(a).cross(d.subtract(a)).normalize();
    if (normal.dot(outside) < 0) {
      Vec3 tmp = b;
      b = d;
      d = tmp;
      normal = normal.scale(-1);
    }
    float t = stripe ? 1.5f : .5f;
    frame.add(new Quad(normal, stripe, new Vertex(a,t,t), new Vertex(b,t,t), new Vertex(c,t,t), new Vertex(d,t,t)));
  }
}

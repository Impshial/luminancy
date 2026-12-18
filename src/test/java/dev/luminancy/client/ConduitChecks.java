package dev.luminancy.client;

import dev.luminancy.Optics;
import java.awt.image.BufferedImage;
import java.io.IOException;
import javax.imageio.ImageIO;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

public final class ConduitChecks {
  private static void check(boolean ok, String msg) {
    if (!ok) throw new AssertionError(msg);
  }

  public static void run() {
    BufferedImage atlas;
    try (var stream = ConduitChecks.class.getResourceAsStream("/assets/luminancy/textures/block/spectra_conduit.png")) {
      atlas = ImageIO.read(stream);
    } catch (IOException e) {
      throw new AssertionError(e);
    }
    int white = 0, black = 0, clear = 0;
    check(atlas.getWidth() == 32 && atlas.getHeight() == 32, "native conduit texture");
    for (int y = 0; y < 32; y++) for (int x = 0; x < 32; x++) {
      int argb = atlas.getRGB(x,y);
      if (argb == 0xffffffff) white++;
      else if (argb == 0xff101010) black++;
      else if ((argb >>> 24) == 0) clear++;
    }
    check(white == 112 && black == 216 && clear == 696, "conduit palette and transparency");
    int cases = 0;
    for (int faces = 0; faces < 64; faces++) {
      for (int pulls = faces; ; pulls = (pulls-1) & faces) {
        var mesh = ConduitMesh.get(faces, pulls);
        check(mesh.glass.size() == 4 * Integer.bitCount(pulls), "glass outside Pull");
        boolean[] occupied = new boolean[3 * 17 * 16 * 16];
        int[] counts = new int[3];
        for (var q : mesh.frame) {
          check(q.tint(null) == 0xffffff, "non-neutral base");
          for (var color : Optics.Color.values())
            check(q.tint(color) == (q.stripe() ? color.rgb : 0xffffff), "palette mismatch");
          raster(q, occupied, atlas, counts);
        }
        for (var q : mesh.glass) {
          check(q.b().point().distanceTo(q.a().point()) * q.d().point().distanceTo(q.a().point()) == 10,
              "Pull glass band must be one by ten");
          raster(q, occupied, null, null);
        }
        for (var q : mesh.contents) raster(q, occupied, null, null);
        check(counts[0] > 0 && counts[1] > 0 && counts[2] > 0, "missing rails, stripes or windows");
        if (pulls == 0 && (faces == 3 || faces == 12 || faces == 48))
          check(counts[0] == 176 && counts[1] == 112 && counts[2] == 96, "straight master or hidden end");
        for (var dir : Direction.values()) {
          int axis = dir.getAxis().ordinal(), depth = dir.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 16 : 0;
          boolean pull = (pulls & 1 << dir.ordinal()) != 0;
          for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) {
            int edge = Math.min(Math.min(x, 15-x), Math.min(y, 15-y));
            check(occupied[index(axis, depth, x, y)] == (pull && edge >= 3 && edge < 5), "end obstruction");
          }
        }
        cases++;
        if (pulls == 0) break;
      }
    }
    check(cases == 729, "missing connection states");
    System.out.println("Conduit checks passed: 64 face masks, 729 endpoint layouts, all Spectra assignments.");
  }

  private static int index(int axis, int depth, int x, int y) {
    return ((axis * 17 + depth) * 16 + x) * 16 + y;
  }

  // Sample each model pixel at its center, before the world light and diffuse shading.
  private static void raster(ConduitMesh.Quad q, boolean[] occupied, BufferedImage atlas, int[] counts) {
    var a = q.a();
    var ab = q.b().point().subtract(a.point());
    var ad = q.d().point().subtract(a.point());
    check(ab.cross(ad).dot(Vec3.atLowerCornerOf(q.normal().getNormal())) > 0, "wrong winding");
    int axis = q.normal().getAxis().ordinal();
    int width = (int)ab.length(), height = (int)ad.length();
    for (int j = 0; j < height; j++) for (int i = 0; i < width; i++) {
      double f = (i+.5)/width, g = (j+.5)/height;
      Vec3 p = a.point().add(ab.scale(f)).add(ad.scale(g));
      int key = index(axis, (int)p.get(Direction.Axis.values()[axis]),
          (int)p.get(Direction.Axis.values()[(axis+1)%3]), (int)p.get(Direction.Axis.values()[(axis+2)%3]));
      check(!occupied[key], "coplanar conduit surfaces");
      occupied[key] = true;
      if (atlas == null) continue;
      int u = (int)(a.u()+f*(q.b().u()-a.u())+g*(q.d().u()-a.u()));
      int v = (int)(a.v()+f*(q.b().v()-a.v())+g*(q.d().v()-a.v()));
      int pixel = atlas.getRGB(u, v);
      if (q.normal().getAxis().choose(p.x,p.y,p.z) == 5 || q.normal().getAxis().choose(p.x,p.y,p.z) == 11) {
        double x = p.get(Direction.Axis.values()[(axis+1)%3]), y = p.get(Direction.Axis.values()[(axis+2)%3]);
        if (x >= 7 && x < 9 && y >= 7 && y < 9) check((pixel >>> 24) == 0, "central window blocked");
      }
      check(q.stripe() == (pixel == 0xffffffff), "tint mask does not match white source texels");
      counts[pixel == 0xff101010 ? 0 : q.stripe() ? 1 : 2]++;
    }
  }
}

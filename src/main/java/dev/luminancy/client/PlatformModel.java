package dev.luminancy.client;

import dev.luminancy.PlatformProfile;
import dev.luminancy.PlatformProfile.Ring;
import java.util.function.Function;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.model.IModelBuilder;
import net.minecraftforge.client.model.QuadTransformers;
import net.minecraftforge.client.model.geometry.IGeometryBakingContext;
import net.minecraftforge.client.model.geometry.IGeometryLoader;
import net.minecraftforge.client.model.geometry.SimpleUnbakedGeometry;
import net.minecraftforge.client.model.pipeline.QuadBakingVertexConsumer;

/** One baked mesh shared by the placed Platform and its inventory model. */
final class PlatformModel extends SimpleUnbakedGeometry<PlatformModel> {
  static final IGeometryLoader<PlatformModel> LOADER = (json, context) -> new PlatformModel();
  private enum Surface { STONE, SIDE, GOLD, SOCKET }

  @Override protected void addQuads(IGeometryBakingContext context, IModelBuilder<?> builder, ModelBaker baker,
                                    Function<Material, TextureAtlasSprite> sprites, ModelState state, ResourceLocation location) {
    var transform = QuadTransformers.applying(state.getRotation().compose(context.getRootTransform()).blockCenterToCorner());
    var out = new QuadBakingVertexConsumer(q -> {
      transform.processInPlace(q);
      builder.addUnculledFace(q);
    });
    out.setTintIndex(-1);
    out.setShade(true);
    out.setHasAmbientOcclusion(true);
    var side = sprites.apply(context.getMaterial("side"));
    var stone = sprites.apply(context.getMaterial("stone"));

    var profile = PlatformProfile.OUTSIDE;
    Vec3[] bottom = contour(profile.get(0));
    Vec3[] footCenter = socket(0);
    cap(out, footCenter, stone, false);
    band(out, footCenter, bottom, stone, Surface.STONE);
    for (int i = 1; i < profile.size(); i++) {
      Vec3[] top = contour(profile.get(i));
      boolean ledge = bottom[0].y == top[0].y;
      band(out, bottom, top, ledge ? stone : side, ledge ? Surface.STONE : Surface.SIDE);
      bottom = top;
    }

    // Flush inlay follows the actual bevel. It has shared edges with the stone on both sides.
    Vec3[] goldOuter = contour(new Ring(16, 6.85)), goldInner = contour(new Ring(16, 6.25));
    Vec3[] lip = socket(16), floor = socket(PlatformProfile.SOCKET_FLOOR);
    band(out, bottom, goldOuter, stone, Surface.STONE);
    band(out, goldOuter, goldInner, side, Surface.GOLD);
    band(out, goldInner, lip, stone, Surface.STONE);
    band(out, lip, floor, side, Surface.SOCKET);
    cap(out, floor, stone, true);
  }

  static Vec3[] contour(Ring ring) {
    Vec3[] loop = new Vec3[PlatformProfile.POINTS];
    for (int i = 0; i < loop.length; i++) loop[i] = ring.point(i);
    return loop;
  }

  static Vec3[] socket(double y) {
    Vec3[] loop = contour(new Ring(y, 1));
    for (int i = 0; i < loop.length; i++) {
      double dx = loop[i].x - 8, dz = loop[i].z - 8;
      double scale = PlatformProfile.SOCKET_HALF / Math.max(Math.abs(dx), Math.abs(dz));
      loop[i] = new Vec3(8 + dx * scale, y, 8 + dz * scale);
    }
    return loop;
  }

  private static void band(QuadBakingVertexConsumer out, Vec3[] a, Vec3[] b, TextureAtlasSprite sprite, Surface surface) {
    for (int i = 0; i < a.length; i++) {
      int next = (i + 1) % a.length;
      quad(out, sprite, surface, a[i], b[i], b[next], a[next]);
    }
  }

  private static void cap(QuadBakingVertexConsumer out, Vec3[] square, TextureAtlasSprite sprite, boolean up) {
    int q = square.length / 4, c = q / 2;
    Vec3 a = square[c], b = square[c+q], d = square[c+3*q];
    quad(out, sprite, Surface.STONE, a, up ? d : b, square[c+2*q], up ? b : d);
  }

  private static void quad(QuadBakingVertexConsumer out, TextureAtlasSprite sprite, Surface surface,
                           Vec3 a, Vec3 b, Vec3 c, Vec3 d) {
    Vec3 normal = b.subtract(a).cross(d.subtract(a)).normalize();
    out.setDirection(Direction.getNearest(normal.x, normal.y, normal.z));
    out.setSprite(sprite);
    boolean alongX = Math.abs(d.x-a.x) >= Math.abs(d.z-a.z);
    for (Vec3 p : new Vec3[]{a,b,c,d}) {
      double u = alongX ? p.x : p.z, v = 16 - p.y;
      if (surface == Surface.STONE) { u = p.x; v = p.z; }
      if (surface == Surface.GOLD) v = 3.5;
      if (surface == Surface.SOCKET) { u = 12.5; v = 8.5; }
      out.vertex(p.x/16, p.y/16, p.z/16).color(255,255,255,255)
          .uv(sprite.getU(u),sprite.getV(v)).normal((float)normal.x,(float)normal.y,(float)normal.z).endVertex();
    }
  }
}

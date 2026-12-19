package dev.luminancy.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import dev.luminancy.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;

public final class InfuserRenderer implements BlockEntityRenderer<Infuser> {
  private static Object visibleLevel;
  private static final Map<Long, double[]> visible = new HashMap<>();

  private static final int MAX_MOTES = 12;
  private static final float[][] QUAD = {
    {-1, -1, 0, .25f}, {1, -1, .25f, .25f}, {1, 1, .25f, 0}, {-1, 1, 0, 0}
  };
  private final Map<Infuser, Spray[]> sprays = new WeakHashMap<>();
  private final Map<net.minecraft.world.item.Item, InfusionFill> fills = new java.util.HashMap<>();

  private static final class Spray {
    Infuser.TransferSource source;
    long lastBurst = Long.MIN_VALUE;
    final List<Mote> motes = new ArrayList<>();
  }

  private record Mote(
      Vec3 origin,
      Vec3 launch,
      Vec3 approach,
      double born,
      double lifetime,
      double acceleration,
      float size,
      int color) {}

  public InfuserRenderer(BlockEntityRendererProvider.Context c) {}

  private boolean effects(Infuser s) {
    Minecraft mc = Minecraft.getInstance();
    if (mc.player == null) return false;
    if (visibleLevel != s.getLevel()) {
      visible.clear();
      visibleLevel = s.getLevel();
    }
    long now = s.getLevel().getGameTime(), key = s.getBlockPos().asLong();
    double distance = mc.player.distanceToSqr(Vec3.atCenterOf(s.getBlockPos()));
    visible.entrySet().removeIf(e -> now - e.getValue()[1] > 20);
    visible.put(key, new double[] {distance, now});
    return distance < 1024 && visible.values().stream().filter(v -> v[0] < distance).count() < 16;
  }

  @Override
  public void render(
      Infuser s, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
    if (s.getLevel() == null) return;
    for (int corner = 0; corner < 4; corner++) {
      if (s.shards[corner].isEmpty()) continue;
      double time = s.getLevel().getGameTime() + (double) partial;
      double bob = Math.sin(time / 24) * .025;
      Vec3 end = Infuser.offset(corner).add(0, bob, 0);
      var stack = s.shards[corner];
      var recipe = PedestalInfusion.forInput(stack);
      boolean completed = PedestalInfusion.isOutput(stack);
      int paid = recipe == null ? 0 : recipe.paid(stack);
      int brightness = completed ? 15 : 5 + (recipe == null ? 0 : 10 * paid / recipe.costThirds);
      int itemLight = LightTexture.pack(Math.max(LightTexture.block(light), brightness), LightTexture.sky(light));
      if (recipe == PedestalInfusion.OBSIDIAN || stack.is(Items.CRYING_OBSIDIAN)) itemLight = light;
      pose.pushPose();
      pose.translate(end.x, end.y, end.z);
      pose.mulPose(Axis.YP.rotationDegrees((float) (time * 2 % 360)));
      float scale = stack.getItem() instanceof BlockItem ? .28f : .45f;
      pose.scale(scale, scale, scale);
      if (recipe != null && paid > 0) {
        // Bound the obsidian cache to its sixteen texture rows on the long infusion.
        int steps = recipe == PedestalInfusion.OBSIDIAN ? 16 : recipe.costThirds;
        var fill = fills.computeIfAbsent(stack.getItem(), key -> new InfusionFill());
        fill.render(stack.getItem(), recipe.outputItem(stack), paid * steps / recipe.costThirds,
            steps, pose, buffers, itemLight);
      } else {
        Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemDisplayContext.FIXED,
            itemLight, OverlayTexture.NO_OVERLAY, pose, buffers, s.getLevel(), corner);
      }
      pose.popPose();
      if (!effects(s)) continue;
      spray(s, corner, partial, time, end, pose, buffers);
      // Two original tiny geometric runes at most, each fading over ten ticks.
      long epoch = (long) time / 12;
      double age = time - epoch * 12;
      if (age < LuminaConfig.RUNE_LIFETIME && corner == Math.floorMod(epoch, 4)
          && time - s.lastTransfer[corner] < 12) {
        float alpha = (float)(.55 * (1 - age / LuminaConfig.RUNE_LIFETIME));
        int color = ((int)(alpha * 255) << 24) | 0xc592ff;
        for (int glyph=0;glyph<LuminaConfig.RUNE_LIMIT;glyph++)
          for (int i=0;i<8;i++) {
            double a=i*Math.PI/4;
            dot(pose,buffers,end.add((glyph==0?-.23:.23)+Math.cos(a)*.045,.16+Math.sin(a)*.065,0),.008f,color);
          }
      }
      if (completed)
        for (int i = 0; i < 4; i++) {
          double a = time / 18 + i * Math.PI / 2;
          dot(
              pose,
              buffers,
              end.add(Math.cos(a) * .19, Math.sin(a * 2) * .05, Math.sin(a) * .19),
              .018f,
              0xff8df0a4);
        }
    }
  }

  public static int shardLight(int ambient, int charge) {
    int glow = 5 + 10 * charge / LumiteShardItem.CAPACITY;
    return LightTexture.pack(Math.max(LightTexture.block(ambient), glow), LightTexture.sky(ambient));
  }

  private void spray(
      Infuser s,
      int corner,
      float partial,
      double time,
      Vec3 end,
      PoseStack pose,
      MultiBufferSource buffers) {
    Spray spray =
        sprays
            .computeIfAbsent(
                s, key -> new Spray[] {new Spray(), new Spray(), new Spray(), new Spray()})[corner];
    Infuser.TransferSource source = s.transferSource(corner);
    if (!Objects.equals(spray.source, source)) {
      spray.motes.clear();
      spray.source = source;
      spray.lastBurst = Long.MIN_VALUE;
    }
    spray.motes.removeIf(mote -> time - mote.born >= mote.lifetime || time < mote.born);
    long burst = (long) Math.floor(time / 3);
    if (source != null
        && burst != spray.lastBurst
        && time - s.lastTransfer[corner] < Math.max(12, LuminaConfig.INFUSE_INTERVAL.get() + 2)) {
      spray.lastBurst = burst;
      emitBurst(s, corner, source, spray, burst, partial, time, end);
    }
    // Birth positions are fixed: moving the donor does not drag already-emitted particles around.
    for (Mote mote : spray.motes) {
      double age = (time - mote.born) / mote.lifetime,
          f = Math.pow(age, mote.acceleration),
          inv = 1 - f;
      Vec3 point =
          mote.origin
              .scale(inv * inv * inv)
              .add(mote.launch.scale(3 * inv * inv * f))
              .add(end.add(mote.approach).scale(3 * inv * f * f))
              .add(end.scale(f * f * f));
      int alpha = (int) (220 * Math.min(1, age * 8) * Math.min(1, (1 - age) * 6));
      float size = mote.size * (float) (.75 + .25 * Math.sin(age * Math.PI));
      dot(pose, buffers, point, size, (mote.color & 0xffffff) | (alpha << 24));
    }
  }

  private static void emitBurst(Infuser s, int corner, Infuser.TransferSource source, Spray spray,
      long burst, float partial, double time, Vec3 end) {
    Vec3 pedestal = Vec3.atLowerCornerOf(s.getBlockPos());
    Vec3 base, forward;
    double height;
    if (source.block() != null) {
      base = Vec3.atBottomCenterOf(source.block()).subtract(pedestal).add(0, 1.02, 0);
      forward = new Vec3(end.x - base.x, 0, end.z - base.z).normalize();
      height = 0;
    } else {
      if (!(s.getLevel().getEntity(source.entityId()) instanceof LivingEntity donor)) return;
      double range = donor instanceof Player ? LuminaConfig.INFUSE_RANGE.get() : 4;
      if (donor.distanceToSqr(s.shardPosition(corner)) > range * range) return;
      base = donor.getPosition(partial).subtract(pedestal);
      double yaw = Math.toRadians(net.minecraft.util.Mth.rotLerp(partial, donor.yBodyRotO, donor.yBodyRot));
      forward = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
      height = donor.getBbHeight();
    }
    Random random =
        new Random(
            s.getBlockPos().asLong()
                ^ (source.block() != null ? source.block().asLong() : source.entityId())
                ^ ((long) corner << 32)
                ^ burst * 0x9E3779B97F4A7C15L);
    Vec3 right = new Vec3(forward.z, 0, -forward.x);
    int count = 2 + random.nextInt(3);
    for (int i = 0; i < count && spray.motes.size() < MAX_MOTES; i++) {
      Vec3 origin =
          base.add(right.scale((random.nextDouble() - .5) * .5))
              .add(forward.scale(.18 + random.nextDouble() * .08))
              .add(0, height * (.72 + random.nextDouble() * .13), 0);
      Vec3 launch =
          origin
              .add(forward.scale(.15 + random.nextDouble() * .35))
              .add(right.scale((random.nextDouble() - .5) * 1.4))
              .add(0, .25 + random.nextDouble() * .65, 0);
      double angle = random.nextDouble() * Math.PI * 2, radius = .25 + random.nextDouble() * .65;
      Vec3 approach =
          new Vec3(
              Math.cos(angle) * radius,
              .12 + random.nextDouble() * .55,
              Math.sin(angle) * radius);
      double lifetime =
          net.minecraft.util.Mth.clamp(
              (9 + origin.distanceTo(end) * 3) / (.65 + random.nextDouble() * .9), 12, 32);
      int color =
          switch (random.nextInt(3)) {
            case 0 -> 0xfff5eeff;
            case 1 -> 0xffd7b3ff;
            default -> 0xffa66be1;
          };
      spray.motes.add(
          new Mote(
              origin,
              launch,
              approach,
              time,
              lifetime,
              .75 + random.nextDouble() * .6,
              .018f + random.nextFloat() * .04f,
              color));
    }
  }

  private static void dot(
      PoseStack pose, MultiBufferSource buffers, Vec3 p, float size, int color) {
    pose.pushPose();
    pose.translate(p.x, p.y, p.z);
    pose.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
    VertexConsumer out = buffers.getBuffer(RenderType.entityTranslucent(LuminaOrbRenderer.TEXTURE));
    int r = color >> 16 & 255, g = color >> 8 & 255, b = color & 255;
    for (float[] v : QUAD)
      out.vertex(pose.last().pose(), v[0] * size, v[1] * size, 0)
          .color(r, g, b, Math.min(220, color >>> 24))
          .uv(v[2], v[3])
          .overlayCoords(OverlayTexture.NO_OVERLAY)
          .uv2(15728880)
          .normal(pose.last().normal(), 0, 1, 0)
          .endVertex();
    pose.popPose();
  }

  @Override
  public int getViewDistance() {
    return 48;
  }
}

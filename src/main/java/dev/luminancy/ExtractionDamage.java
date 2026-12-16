package dev.luminancy;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** One exposure record per extraction. A later contact may upgrade a pending Spectra hit. */
final class ExtractionDamage {
  private static final ResourceKey<DamageType> TYPE =
      ResourceKey.create(Registries.DAMAGE_TYPE, Luminancy.id("extraction_beam"));
  private static final int WHITE_DAMAGE = 8;
  private final List<Segment> segments;
  private final Map<UUID, Integer> strongest = new HashMap<>();

  ExtractionDamage(List<BeamTrace.Segment> trace) {
    segments = trace.stream().map(Segment::new).toList();
  }

  void sample(ServerLevel world) {
    for (var segment : segments) {
      for (var entity : world.getEntitiesOfClass(LivingEntity.class, segment.bounds, ExtractionDamage::eligible)) {
        int damage = segment.damage;
        if (damage <= strongest.getOrDefault(entity.getUUID(), 0) || !segment.intersects(entity.getBoundingBox())) continue;
        strongest.put(entity.getUUID(), damage);
        if (damage == WHITE_DAMAGE) hurt(world, entity, damage);
      }
    }
  }

  void finish(ServerLevel world) {
    strongest.forEach((id, damage) -> {
      if (damage < WHITE_DAMAGE && world.getEntity(id) instanceof LivingEntity entity && eligible(entity))
        hurt(world, entity, damage);
    });
  }

  private static boolean eligible(LivingEntity entity) {
    return entity.isAlive() && !entity.isSpectator() && !(entity instanceof Player player && player.isCreative());
  }

  private static void hurt(ServerLevel world, LivingEntity entity, int damage) {
    var type = world.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(TYPE);
    entity.hurt(new DamageSource(type), damage);
  }

  static final class Segment {
    private final Vec3 center, direction;
    private final double halfLength;
    private final AABB bounds;
    private final int damage;

    Segment(BeamTrace.Segment ray) {
      var delta = ray.to().subtract(ray.from());
      direction = delta.normalize();
      halfLength = delta.length() / 2;
      center = ray.from().lerp(ray.to(), .5);
      bounds = new AABB(ray.from(), ray.to()).inflate(BeamTrace.CORE_RADIUS);
      damage = switch (ray.mix().size()) { case 0 -> WHITE_DAMAGE; case 1 -> 2; default -> 4; };
    }

    boolean intersects(AABB box) {
      double height = Math.max(0, Math.max(box.minY - center.y, center.y - box.maxY));
      if (height > BeamTrace.CORE_RADIUS) return false;
      // The horizontal beam's section nearest the box is a rectangle with flat end caps.
      // Test its two axes and the two world axes, including for diagonal reflections.
      double width = Math.sqrt(BeamTrace.CORE_RADIUS * BeamTrace.CORE_RADIUS - height * height);
      double hx = box.getXsize() / 2, hz = box.getZsize() / 2;
      double x = box.minX + hx - center.x, z = box.minZ + hz - center.z;
      double dx = direction.x, dz = direction.z, ax = Math.abs(dx), az = Math.abs(dz);
      return Math.abs(x) <= hx + ax * halfLength + az * width
          && Math.abs(z) <= hz + az * halfLength + ax * width
          && Math.abs(x * dx + z * dz) <= halfLength + hx * ax + hz * az
          && Math.abs(z * dx - x * dz) <= width + hx * az + hz * ax;
    }
  }
}

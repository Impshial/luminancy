package dev.luminancy;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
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

/** Contact damage is resolved on the server tick when the entity intersects an active beam. */
final class ExtractionDamage {
  private static final ResourceKey<DamageType> TYPE =
      ResourceKey.create(Registries.DAMAGE_TYPE, Luminancy.id("extraction_beam"));
  private static final int WHITE_DAMAGE = 8;
  private final List<Segment> segments;
  private static final int SPECTRA_INTERVAL = 20;
  private final Set<UUID> hitByWhite = new HashSet<>();
  private final Map<UUID, Long> nextSpectraHit = new HashMap<>();
  private final Map<LivingEntity, Integer> contacts = new HashMap<>();

  ExtractionDamage(List<BeamTrace.Segment> trace) {
    segments = trace.stream().map(Segment::new).toList();
  }

  void sample(ServerLevel world) {
    contacts.clear();
    for (var segment : segments) {
      for (var entity : world.getEntitiesOfClass(LivingEntity.class, segment.bounds, ExtractionDamage::eligible)) {
        if (segment.intersects(entity.getBoundingBox()))
          contacts.merge(entity, segment.damage, Math::max);
      }
    }
    long now = world.getGameTime();
    contacts.forEach((entity, damage) -> {
      UUID id = entity.getUUID();
      if (damage == WHITE_DAMAGE) {
        if (!hitByWhite.add(id)) return;
      } else if (now < nextSpectraHit.getOrDefault(id, Long.MIN_VALUE)) return;
      hurt(world, entity, damage);
      nextSpectraHit.put(id, now + SPECTRA_INTERVAL);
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
    private final double radius;
    private final AABB bounds;
    private final int damage;

    Segment(BeamTrace.Segment ray) {
      var delta = ray.to().subtract(ray.from());
      direction = delta.normalize();
      halfLength = delta.length() / 2;
      center = ray.from().lerp(ray.to(), .5);
      radius = ray.radius();
      bounds = new AABB(ray.from(), ray.to()).inflate(radius);
      damage = switch (ray.mix().size()) { case 0 -> WHITE_DAMAGE; case 1 -> 2; default -> 4; };
    }

    boolean intersects(AABB box) {
      double height = Math.max(0, Math.max(box.minY - center.y, center.y - box.maxY));
      if (height > radius) return false;
      // The horizontal beam's section nearest the box is a rectangle with flat end caps.
      // Test its two axes and the two world axes, including for diagonal reflections.
      double width = Math.sqrt(radius * radius - height * height);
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

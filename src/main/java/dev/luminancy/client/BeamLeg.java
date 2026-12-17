package dev.luminancy.client;

import dev.luminancy.BeamState;
import dev.luminancy.Optics.Color;
import java.util.ArrayDeque;
import java.util.Map;
import dev.luminancy.BeamTrace.Segment;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Connected legs share texture phase and a cross-section at each optical device. */
record BeamLeg(Segment ray, Vec3 axis, Vec3 side, double length, long seed, double offset,
               boolean reversed, Vec3 entry, Vec3 exit, End end, List<Color> colors, List<Color> lanes, BeamLeg splitFrom) {
  enum End { OPEN, SAMPLE, COLLECTOR }

  static List<BeamLeg> path(BeamState state) {
    return path(state.segments(), state.sampleAt(), state.gains());
  }

  static List<BeamLeg> path(List<Segment> rays, BlockPos platform, Map<BlockPos, BeamState.Gain> gains) {
    var legs = new ArrayList<BeamLeg>(rays.size());
    BlockPos sampleCell = platform.above();
    // BeamTrace emits each splitter subtree in depth-first order.
    var ancestors = new ArrayDeque<BeamLeg>();
    for (int i = 0; i < rays.size(); i++) {
      var ray = rays.get(i);
      while (!ancestors.isEmpty() && !ancestors.peek().ray.to().equals(ray.from())) ancestors.pop();
      var parent = ancestors.peek();
      if (parent != null && (parent.exit == null || !parent.ray.mix().keySet().containsAll(ray.mix().keySet()))) parent = null;
      Vec3 entry = parent == null ? null : parent.exit;
      boolean reversed = parent != null && (parent.reversed ^ parent.ray.reflected());
      double offset = parent == null ? 0 : parent.offset + parent.length;
      long seed = parent == null ? 31L * ray.from().hashCode() + ray.to().hashCode() : parent.seed;
      Vec3 delta = ray.to().subtract(ray.from()), axis = delta.normalize();
      Vec3 side = transverse(axis, reversed), exit = null;
      if (i + 1 < rays.size()) {
        var next = rays.get(i + 1);
        if (ray.to().equals(next.from())) {
          if (ray.reflected() && ray.mix().equals(next.mix())) {
            Vec3 reflected = transverse(next.to().subtract(next.from()).normalize(), !reversed);
            exit = side.add(reflected).scale(1 / (1 + side.dot(reflected)));
          } else if (!ray.mix().isEmpty() && ray.mix().keySet().containsAll(next.mix().keySet())) {
            exit = side;
          }
        }
      }
      var target = BlockPos.containing(ray.to());
      var gain = gains.get(target);
      End end = End.OPEN;
      if (ray.mix().isEmpty() && target.equals(sampleCell)) end = End.SAMPLE;
      else if (gain != null && ray.mix().size() == 1 && ray.mix().containsKey(gain.color())) end = End.COLLECTOR;
      double length = delta.length();
      var colors = ray.mix().isEmpty() ? List.of(Color.WHITE) : ray.mix().keySet().stream().sorted().toList();
      var lanes = parent == null ? colors : parent.lanes;
      var leg = new BeamLeg(ray, axis, side, length, seed, offset, reversed, entry, exit, end, colors, lanes,
          parent != null && !parent.ray.reflected() ? parent : null);
      legs.add(leg);
      ancestors.push(leg);
    }
    return List.copyOf(legs);
  }

  private static Vec3 transverse(Vec3 axis, boolean reversed) {
    return reversed ? new Vec3(axis.z, 0, -axis.x) : new Vec3(-axis.z, 0, axis.x);
  }

  Vec3 basis(double distance) {
    double span = Math.min(.4, length * .5);
    // A splitter starts a new tube perpendicular to its own outgoing axis.
    if (entry != null && splitFrom == null && distance < span) return entry.lerp(side, distance / span);
    if (exit != null && length - distance < span) return exit.lerp(side, (length - distance) / span);
    return side;
  }

  double envelope(double distance, double span) {
    double near = entry == null ? distance : span;
    double far = exit == null ? length - distance : span;
    return Mth.clamp(Math.min(near, far) / span, 0, 1);
  }

  double absorption(double distance) {
    if (end == End.OPEN) return 0;
    double span = end == End.SAMPLE ? Math.min(.65, length) : .32;
    return Mth.clamp(1 - (length - distance) / span, 0, 1);
  }
}

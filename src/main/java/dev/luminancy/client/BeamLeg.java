package dev.luminancy.client;

import dev.luminancy.BeamState;
import java.util.Map;
import dev.luminancy.BeamTrace.Segment;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** A reflected run shares its twist phase and a cross-section cut on each mirror plane. */
record BeamLeg(Segment ray, Vec3 axis, Vec3 side, double length, long seed, double offset,
               boolean reversed, Vec3 entry, Vec3 exit, boolean absorbing) {
  static List<BeamLeg> path(BeamState state) {
    return path(state.segments(), state.gains());
  }

  static List<BeamLeg> path(List<Segment> rays, Map<BlockPos, BeamState.Gain> gains) {
    var legs = new ArrayList<BeamLeg>(rays.size());
    Vec3 entry = null;
    double offset = 0;
    boolean reversed = false;
    long seed = 0;
    for (int i = 0; i < rays.size(); i++) {
      var ray = rays.get(i);
      Vec3 delta = ray.to().subtract(ray.from()), axis = delta.normalize();
      Vec3 side = transverse(axis, reversed), exit = null;
      if (entry == null) seed = 31L * ray.from().hashCode() + ray.to().hashCode();
      if (i + 1 < rays.size()) {
        var next = rays.get(i + 1);
        Vec3 outgoing = next.to().subtract(next.from()).normalize();
        // Mirrors turn 90 degrees or reverse. Splitters branch at 45 degrees.
        if (ray.to().equals(next.from()) && ray.mix().equals(next.mix()) && axis.dot(outgoing) < .001) {
          Vec3 reflected = transverse(outgoing, !reversed);
          exit = side.add(reflected).scale(1 / (1 + side.dot(reflected)));
        }
      }
      var gain = gains.get(BlockPos.containing(ray.to()));
      boolean absorbing = gain != null && ray.mix().size() == 1 && ray.mix().containsKey(gain.color());
      double length = delta.length();
      legs.add(new BeamLeg(ray, axis, side, length, seed, offset, reversed, entry, exit, absorbing));
      entry = exit;
      offset = exit == null ? 0 : offset + length;
      reversed = exit != null && !reversed;
    }
    return List.copyOf(legs);
  }

  private static Vec3 transverse(Vec3 axis, boolean reversed) {
    return reversed ? new Vec3(axis.z, 0, -axis.x) : new Vec3(-axis.z, 0, axis.x);
  }

  Vec3 basis(double distance) {
    double span = Math.min(.4, length * .5);
    if (entry != null && distance < span) return entry.lerp(side, distance / span);
    if (exit != null && length - distance < span) return exit.lerp(side, (length - distance) / span);
    return side;
  }

  double envelope(double distance, double span) {
    double near = entry == null ? distance : span;
    double far = exit == null ? length - distance : span;
    return Mth.clamp(Math.min(near, far) / span, 0, 1);
  }

  double absorption(double distance) {
    return absorbing ? Mth.clamp(1 - (length - distance) / .32, 0, 1) : 0;
  }
}

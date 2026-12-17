package dev.luminancy;

import java.util.*;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Finite optical centerlines. Damage radii and animated strands do not enter this calculation. */
final class BeamInterference {
  private static final double EPS = 1e-7;
  private record Line(Vec3 from, Vec3 to, Vec3 axis, double length, AABB bounds) {
    Line(BeamTrace.Segment ray) {
      this(ray.from(), ray.to(), ray.to().subtract(ray.from()).normalize(), ray.from().distanceTo(ray.to()),
          new AABB(ray.from(), ray.to()).inflate(EPS));
    }
    Vec3 endpointAt(Vec3 point) {
      if (from.distanceToSqr(point) < EPS*EPS) return from;
      return to.distanceToSqr(point) < EPS*EPS ? to : null;
    }
  }

  static final class Route {
    private final List<Line> lines;
    private final Set<Vec3> contacts;
    private final AABB bounds;

    Route(List<BeamTrace.Segment> segments, Set<Vec3> contacts) {
      lines = segments.stream().map(Line::new).toList();
      this.contacts = Set.copyOf(contacts);
      bounds = lines.stream().map(Line::bounds).reduce(AABB::minmax).orElse(null);
    }
  }

  private record PointKey(long x, long y, long z) {
    PointKey(Vec3 point) {
      this(Math.round(point.x / EPS), Math.round(point.y / EPS), Math.round(point.z / EPS));
    }
  }

  static List<Vec3> conflicts(Route proposed, Iterable<Route> live) {
    var points = new LinkedHashMap<PointKey, Vec3>();
    for (int i = 0; i < proposed.lines.size(); i++) {
      var line = proposed.lines.get(i);
      for (int j = 0; j < i; j++) compare(proposed, line, proposed, proposed.lines.get(j), points);
    }
    for (var other : live) {
      if (other.bounds == null || proposed.bounds == null || !other.bounds.intersects(proposed.bounds)) continue;
      for (var a : proposed.lines) for (var b : other.lines) compare(proposed, a, other, b, points);
    }
    return List.copyOf(points.values());
  }

  private static void compare(Route first, Line a, Route second, Line b, Map<PointKey, Vec3> points) {
    if (!a.bounds.intersects(b.bounds)) return;
    var offset = b.from.subtract(a.from);
    var normal = a.axis.cross(b.axis);
    double denominator = normal.lengthSqr();
    Vec3 hit;
    boolean overlap = false;
    if (denominator < EPS*EPS) {
      if (offset.cross(a.axis).lengthSqr() > EPS*EPS) return;
      double start = offset.dot(a.axis), end = b.to.subtract(a.from).dot(a.axis);
      double low = Math.max(0, Math.min(start, end));
      double high = Math.min(a.length, Math.max(start, end));
      if (low > high + EPS) return;
      overlap = high - low > EPS;
      hit = a.from.add(a.axis.scale((low + high) / 2));
    } else {
      double t = offset.cross(b.axis).dot(normal) / denominator;
      double u = offset.cross(a.axis).dot(normal) / denominator;
      if (t < -EPS || t > a.length + EPS || u < -EPS || u > b.length + EPS) return;
      hit = a.from.add(a.axis.scale(t));
      if (hit.distanceToSqr(b.from.add(b.axis.scale(u))) > EPS*EPS) return;
    }
    // Only the point where both legs terminate or originate at a routed device is a legal join.
    if (!overlap) {
      Vec3 firstEnd = a.endpointAt(hit), secondEnd = b.endpointAt(hit);
      if (firstEnd != null && secondEnd != null
          && first.contacts.contains(firstEnd) && second.contacts.contains(secondEnd)) return;
    }
    points.putIfAbsent(new PointKey(hit), hit);
  }
}

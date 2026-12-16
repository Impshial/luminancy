package dev.luminancy.client;

import net.minecraft.util.Mth;

/** A one-second turn, with velocity ramping over its first and last tenth. */
final class OpticTurn {
  private static final double TICKS = 20, RAMP = 0.1;
  private double from, to, initialSpeed, start, lastSeen;

  OpticTurn(double degrees, double now) {
    from = to = degrees;
    start = lastSeen = now;
  }

  float angle(double requested, double now) {
    if (now < lastSeen || now - lastSeen > TICKS) {
      from = to = requested;
      start = now;
      initialSpeed = 0;
    }
    lastSeen = now;
    double progress = Mth.clamp((now - start) / TICKS, 0, 1);
    double cruise = (to - from - RAMP * initialSpeed / 2) / (1 - RAMP);
    double position;
    double speed;
    if (progress < RAMP) {
      speed = Mth.lerp(progress / RAMP, initialSpeed, cruise);
      position = from + progress * (initialSpeed + speed) / 2;
    } else if (progress > 1 - RAMP) {
      speed = Mth.lerp((progress - (1 - RAMP)) / RAMP, cruise, 0);
      position = progress == 1 ? to : to - (1 - progress) * speed / 2;
    } else {
      speed = cruise;
      position = from + RAMP * initialSpeed / 2 + (progress - RAMP / 2) * cruise;
    }
    double step = Mth.wrapDegrees(requested - to);
    if (step != 0) {
      // Preserve the current position and speed when another scroll arrives mid-turn.
      start = now;
      from = position;
      initialSpeed = speed;
      to += step;
    }
    return (float) position;
  }
}

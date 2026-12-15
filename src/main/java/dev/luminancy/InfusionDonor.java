package dev.luminancy;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** An entity can pay for its own corner between player and Luminall tank payments. */
public interface InfusionDonor {
  Entity donorEntity();
  boolean sharesCornerWith(java.util.UUID donor);
  boolean canDonate(Vec3 corner);
  int transferRate();

  /** Pays one third-point. Returns the rounding credit for next time, or -1 if unpaid. */
  int payThird(int credit);
}

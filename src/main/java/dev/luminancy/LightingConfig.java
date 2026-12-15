package dev.luminancy;

import net.minecraftforge.common.ForgeConfigSpec;

public final class LightingConfig {
  public static final ForgeConfigSpec SPEC;
  public static final ForgeConfigSpec.BooleanValue STATIC, VANILLA, MOVING;
  public static final ForgeConfigSpec.DoubleValue STRENGTH;
  public static final ForgeConfigSpec.IntValue BUDGET;
  static {
    var b=new ForgeConfigSpec.Builder();
    STATIC=b.define("Color Luminancy light sources",true);
    VANILLA=b.define("Color vanilla light sources",true);
    MOVING=b.define("Moving light",true);
    STRENGTH=b.defineInRange("Tint strength",.62,0,1);
    BUDGET=b.defineInRange("Section rebuild budget",6,1,64);
    SPEC=b.build();
  }
  private LightingConfig() {}
}

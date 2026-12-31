package dev.luminancy;

import net.minecraftforge.common.ForgeConfigSpec;

public final class LightingConfig {
  public static final ForgeConfigSpec SPEC;
  public static final ForgeConfigSpec.BooleanValue SKIP_COOLING, STATIC, VANILLA, MOVING;
  public static final ForgeConfigSpec.DoubleValue STRENGTH;
  public static final ForgeConfigSpec.IntValue BUDGET;
  public enum Position { BOTTOM_LEFT, BOTTOM_RIGHT }
  public enum Orientation { HORIZONTAL, VERTICAL }
  public static final ForgeConfigSpec.EnumValue<Position> WAND_POSITION;
  public static final ForgeConfigSpec.EnumValue<Orientation> WAND_ORIENTATION;

  static {
    var b=new ForgeConfigSpec.Builder();
    STATIC=b.define("Color Luminancy light sources",true);
    VANILLA=b.define("Color vanilla light sources",true);
    MOVING=b.define("Moving light",true);
    STRENGTH=b.defineInRange("Tint strength",.62,0,1);
    BUDGET=b.defineInRange("Section rebuild budget",6,1,64);
    b.push("wandHud");
    SKIP_COOLING = b.define("skipCoolingSpells",false);
    WAND_POSITION = b.defineEnum("position", Position.BOTTOM_LEFT);
    WAND_ORIENTATION = b.defineEnum("orientation", Orientation.HORIZONTAL);
    b.pop();
    SPEC=b.build();
  }
  private LightingConfig() {}
}

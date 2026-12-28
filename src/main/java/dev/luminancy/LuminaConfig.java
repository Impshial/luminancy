package dev.luminancy;

import net.minecraftforge.common.ForgeConfigSpec;

public final class LuminaConfig {
  public static final int SCAN_HEIGHT = 25;
  public static final float INFUSION_VOLUME = .60f;
  public static final int RUNE_LIFETIME = 10, RUNE_LIMIT = 2;
  public static final ForgeConfigSpec SPEC;
  public static final ForgeConfigSpec.IntValue ANALYSIS_BASE, ANALYSIS_PER_SU, ANALYSIS_DIVISOR, GARMENT_PERCENT;
  public static final ForgeConfigSpec.IntValue PLANT_RESERVE, CROP_RESERVE, INFUSE_INTERVAL, INFUSE_RANGE;
  public static final ForgeConfigSpec.IntValue RESONATOR_CAPACITY, PREVIEW_RANGE, SPECTRA_CAPACITY, RESERVOIR_SU, VIAL_SU;
  public static final ForgeConfigSpec.IntValue COLLECTOR_HEIGHT,
      COLLECTOR_CAPACITY,
      TANK_CAPACITY,
      COLLECTOR_INTERVAL,
      COLLECTOR_MAX,
      BOTTLE_VOLUME,
      BOTTLE_LUMINA;
  public static final java.util.Map<String, ForgeConfigSpec.IntValue> COLLECTOR_YIELDS =
      new java.util.LinkedHashMap<>();
  public static final java.util.Map<String, ForgeConfigSpec.IntValue[]> YIELDS =
      new java.util.LinkedHashMap<>();

  static {
    var b = new ForgeConfigSpec.Builder();
    INFUSE_INTERVAL = b.defineInRange("infusionTicksPerPoint", 4, 1, 200);
    INFUSE_RANGE = b.defineInRange("infusionRange", 4, 1, 16);
    b.push("luminaYields");
    addYield(b, "logs", 6, 14);
    addYield(b, "crops", 4, 8);
    addYield(b, "fruit", 4, 8);
    addYield(b, "berries", 2, 6);
    addYield(b, "flowers", 2, 4);
    addYield(b, "stems", 0, 4);
    addYield(b, "leaves", 0, 2);
    addYield(b, "grass", 0, 2);
    b.pop();
    b.push("luminall");
    PLANT_RESERVE =
        b.comment(
                "Lifetime plant reserve units for an eligible non-tree plant. Two units yield one mB.")
            .defineInRange("plantLifetimeLumina", 400, 1, 2000000);
    CROP_RESERVE =
        b.comment("Lifetime plant reserve units for an eligible crop. Two units yield one mB.")
            .defineInRange("cropLifetimeLumina", 200, 1, 2000000);
    COLLECTOR_HEIGHT =
        b.comment(
                "Vertical reach above AND below the collector; horizontal radius is four blocks in"
                    + " every direction.")
            .defineInRange("verticalReach", 4, 1, 16);
    COLLECTOR_CAPACITY = b.defineInRange("collectorCapacityMb", 4000, 1000, 1000000);
    TANK_CAPACITY = b.defineInRange("tankCapacityMb", 8000, 1000, 1000000);
    COLLECTOR_INTERVAL = b.defineInRange("collectionIntervalTicks", 100, 20, 1200);
    COLLECTOR_MAX =
        b.comment("Maximum plant reserve units per collector per interval. Two units produce one mB.")
            .defineInRange("maximumMbPerCollection", 5, 1, 1000);
    BOTTLE_VOLUME =
        b.comment(
                "Volume for newly filled bottles. Existing bottles retain their volume and reward.")
            .defineInRange("bottleVolumeMb", 250, 250, 250);
    BOTTLE_LUMINA = b.defineInRange("luminaPerBottle", 250, 250, 250);
    b.push("producerMbPerCollection");
    for (String category : YIELDS.keySet())
      COLLECTOR_YIELDS.put(
          category,
          b.defineInRange(
              category,
              switch (category) {
                case "logs", "fruit", "crops" -> 3;
                case "flowers", "berries" -> 2;
                default -> 1;
              },
              0,
              1000));
    b.pop();
    b.pop();
    b.push("optics");
    SPECTRA_CAPACITY = b.defineInRange("spectraCollectorCapacitySu",2000,2000,1000000000);
    RESERVOIR_SU = b.defineInRange("reservoirCapacitySu",1000,1,1000000000);
    VIAL_SU = b.defineInRange("transferenceVialCapacitySu",100,1,1000000000);
    RESONATOR_CAPACITY = b.defineInRange("resonatorCapacityMb", 4000, 1000, 1000000);
    PREVIEW_RANGE = b.defineInRange("alignmentRange", 48, 1, 128);
    b.pop();
    b.push("progression");
    ANALYSIS_BASE=b.defineInRange("analysisBaseTicks",6,1,1200);
    ANALYSIS_PER_SU=b.defineInRange("analysisTicksPerSU",4,1,200);
    ANALYSIS_DIVISOR=b.defineInRange("analysisFuelRootDivisor",2,1,100);
    GARMENT_PERCENT=b.defineInRange("garmentBonusPercentPerRank",5,0,20);
    b.pop();
    SPEC = b.build();
  }

  private static void addYield(ForgeConfigSpec.Builder b, String name, int min, int max) {
    b.push(name);
    YIELDS.put(
        name,
        new ForgeConfigSpec.IntValue[] {
          b.defineInRange("minimum", min, 0, 20000), b.defineInRange("maximum", max, 0, 20000)
        });
    b.pop();
  }

  public static int roll(String category, net.minecraft.util.RandomSource random) {
    var range = YIELDS.get(category);
    if (range == null) return 0;
    int min = range[0].get(), max = range[1].get();
    if (min > max) {
      max = min;
      range[1].set(max);
      org.slf4j.LoggerFactory.getLogger("luminancy")
          .warn("Lumina maximum for {} was below minimum; corrected to {}", category, max);
    }
    return min + 2 * random.nextInt((max - min) / 2 + 1);
  }
}

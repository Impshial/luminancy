package dev.luminancy;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import javax.imageio.ImageIO;

public final class WandChecks {
  private static void check(boolean ok, String msg) {
    if (!ok) throw new AssertionError(msg);
  }

  public static void run() {
    check(Lumina.MAX_THIRDS == 1500, "Wand capacity");
    check(Lumina.format(2, 1).equals("2") && Lumina.format(2, 2).equals("3"),
        "Round thirds to the nearest whole Lumina");
    check(Lumina.formatThirds(7.49).equals("2") && Lumina.formatThirds(7.5).equals("3"),
        "Include partial bottle credit when rounding");
    check(Lumina.formatThirds(0).equals("0") && Lumina.formatThirds(1499).equals("500")
        && Lumina.formatThirds(1500).equals("500"), "Wand display bounds");
    for (int stored = 0; stored <= Lumina.MAX_THIRDS; stored++) {
      for (double tail : new double[] {0, .25, .5, .75}) {
        if (stored == Lumina.MAX_THIRDS && tail != 0) continue;
        int room = Lumina.wholeThirdsFree(stored, tail);
        check(room >= 0 && stored + tail + room <= 1500 && stored + tail + room > 1499,
            "Whole thirds must fit without losing fractional credit");
        for (double serving : new double[] {.25, .5, 1, 3, 750, 1500}) {
          check(Lumina.fits(stored, tail, serving) == (stored + tail + serving <= 1500),
              "Serving fit " + stored + " + " + tail + " + " + serving);
        }
      }
    }
    check(Lumina.wholeThirdsFree(1499, 0) == 1, "One third free at 499 and two thirds");
    check(!Lumina.fits(750, 1e-15, 750), "Tiny remainder must still reserve space");
    check(!Lumina.fits(0, 0, Double.NaN) && !Lumina.fits(0, 0, -1), "Invalid serving");
    try (var image = WandChecks.class.getResourceAsStream("/assets/luminancy/textures/gui/wand_gauge.png");
         var recipe = WandChecks.class.getResourceAsStream("/data/luminancy/recipes/lumina_collector.json")) {
      var atlas = ImageIO.read(image);
      check(atlas.getWidth() == 112 && atlas.getHeight() == 54, "Wand HUD atlas");
      for (int x = 0; x < 112; x++) {
        for (int y = 0; y < 24; y++) {
          check((atlas.getRGB(x,y) >>> 24) == (atlas.getRGB(x,y+30) >>> 24), "Pulse silhouette");
        }
        for (int y = 24; y < 30; y++)
          check((atlas.getRGB(x,y) != 0) == (x < 72), "Charge strip");
      }
      var data = JsonParser.parseReader(new InputStreamReader(recipe, StandardCharsets.UTF_8)).getAsJsonObject();
      var keys = data.getAsJsonObject("key");
      check(data.get("type").getAsString().equals("luminancy:collector")
          && keys.getAsJsonObject("C").get("item").getAsString().equals("luminancy:lumite_shard")
          && keys.getAsJsonObject("C").get("type").getAsString().equals("forge:nbt")
          && keys.getAsJsonObject("T").get("type").getAsString().equals("luminancy:empty_spectra_reservoir"),
          "First Collector must accept only uncharged shards and an empty Reservoir");
    } catch (IOException e) {
      throw new AssertionError(e);
    }
    System.out.println("Wand capacity, HUD atlas and Collector checks passed.");
  }
}

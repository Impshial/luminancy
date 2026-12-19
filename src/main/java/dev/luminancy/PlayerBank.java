package dev.luminancy;

import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Legacy save API retained for binary compatibility with older add-ons.
 * Luminancy never loads, credits or spends these balances.
 */
@Deprecated
public final class PlayerBank extends SavedData {
  public final Map<UUID, Integer> lumina = new HashMap<>();
  public final Map<UUID, Integer> luminaThirds = new HashMap<>();
  public final Map<UUID, Double> bottleFractions = new HashMap<>();

  public static PlayerBank get(MinecraftServer server) {
    return server.overworld().getDataStorage()
        .computeIfAbsent(PlayerBank::load, PlayerBank::new, "luminancy_players");
  }

  public static PlayerBank load(CompoundTag n) {
    PlayerBank data = new PlayerBank();
    for (Tag t : n.getList("Balances", 10)) {
      CompoundTag c = (CompoundTag) t;
      if (c.hasUUID("Player")) {
        data.lumina.put(c.getUUID("Player"), Math.max(0, c.getInt("Points")));
        data.luminaThirds.put(c.getUUID("Player"), Math.max(0, Math.min(2, c.getInt("Thirds"))));
        double fraction = c.getDouble("BottleFraction");
        data.bottleFractions.put(
            c.getUUID("Player"),
            Double.isFinite(fraction) ? Math.max(0, Math.min(.999999999, fraction)) : 0);
      }
    }
    return data;
  }

  @Override
  public CompoundTag save(CompoundTag n) {
    ListTag balances = new ListTag();
    lumina.forEach(
        (id, points) -> {
          CompoundTag c = new CompoundTag();
          c.putUUID("Player", id);
          c.putInt("Points", points);
          c.putInt("Thirds", luminaThirds.getOrDefault(id, 0));
          c.putDouble("BottleFraction", bottleFractions.getOrDefault(id, 0d));
          balances.add(c);
        });
    n.put("Balances", balances);
    return n;
  }
}

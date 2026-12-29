package dev.luminancy;

import net.minecraft.nbt.*;
import net.minecraft.world.entity.player.Player;

/** The player's persistent Forge compound is saved to disk and copied across respawns. */
final class Librum {
  private static final String KEY = "luminancy:librum";
  private static final String CRAFTED = "luminancy:crafted_librum";

  private static CompoundTag persisted(Player player, boolean create) {
    var root = player.getPersistentData();
    if (create && !root.contains(Player.PERSISTED_NBT_TAG, Tag.TAG_COMPOUND))
      root.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
    return root.getCompound(Player.PERSISTED_NBT_TAG);
  }

  static boolean unlocked(Player player) { return persisted(player, false).getBoolean(CRAFTED); }

  static void unlock(Player player) { persisted(player, true).putBoolean(CRAFTED, true); }

  static java.util.List<LibrumCatalog.Discovery> catalog(Player player) {
    return LibrumCatalog.read(records(player));
  }

  private static CompoundTag entries(Player player, boolean create) {
    var persistent = persisted(player, create);
    if (create && !persistent.contains(KEY, Tag.TAG_COMPOUND)) persistent.put(KEY, new CompoundTag());
    return persistent.getCompound(KEY);
  }

  static void clearLegacy(Player p){persisted(p,false).remove(KEY);}
  static CompoundTag legacy(Player p){return entries(p,false);}
  static CompoundTag records(Player p){
    return p instanceof net.minecraft.server.level.ServerPlayer sp ? Knowledge.get(sp.server).records(sp) : legacy(p);
  }

  static int recall(Player player, String material) {
    return recall(records(player), material);
  }

  static int recall(CompoundTag records, String material) {
    if (!records.contains(material, Tag.TAG_COMPOUND)) return -1;
    int mask = 0;
    var profile = records.getCompound(material).getCompound("Spectra");
    for (var color : Optics.Color.values())
      if (color != Optics.Color.WHITE && profile.getInt(color.id()) > 0) mask |= 1 << color.ordinal();
    return mask;
  }

  static int discover(Player player, String material, java.util.Map<Optics.Color,Integer> profile) {
    if(player instanceof net.minecraft.server.level.ServerPlayer sp)
      return Knowledge.get(sp.server).discover(sp,material,profile);
    return discover(entries(player,true),material,profile);
  }

  static int discover(CompoundTag records, String material, java.util.Map<Optics.Color,Integer> profile) {
    if (!records.contains(material)) {
      var entry = new CompoundTag();
      var spectra = new CompoundTag();
      profile.forEach((color, amount) -> spectra.putInt(color.id(), amount));
      entry.put("Spectra", spectra);
      records.put(material, entry);
    }
    return recall(records, material);
  }
}

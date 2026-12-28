package dev.luminancy;

import java.util.*;
import java.util.function.Function;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;

/** Safe view of the journal. An Oculus record authorizes presence alone. */
public final class LibrumCatalog {
  public static final List<Optics.Color> COLORS = Arrays.stream(Optics.Color.values())
      .filter(color -> color != Optics.Color.WHITE).toList();
  public record Discovery(String key, int mask, Map<Optics.Color,Integer> verified) {
    public Discovery(String key,int mask){this(key,mask,Map.of());}
    public Discovery {verified=Map.copyOf(verified);}
    public boolean has(Optics.Color color) { return (mask & 1 << color.ordinal()) != 0; }

    public String cell(Optics.Color color) { return cell(color, verified); }

    // Only callers with an explicitly verified, complete analysis can supply amounts.
    public String cell(Optics.Color color, Map<Optics.Color, Integer> verified) {
      if (!has(color)) return "";
      if (verified.isEmpty()) return "?";
      for (var channel : COLORS)
        if (has(channel) != (verified.getOrDefault(channel, 0) > 0)) return "?";
      return Integer.toString(verified.get(color));
    }
  }

  static Discovery row(CompoundTag entries,String key){
    var e=entries.getCompound(key);
    var values=new EnumMap<Optics.Color,Integer>(Optics.Color.class);
    if(e.getBoolean("Analyzed"))for(var c:COLORS){
      int n=e.getCompound("Spectra").getInt(c.id());
      if(n>0)values.put(c,n);
    }
    return new Discovery(key,Librum.recall(entries,key),values);
  }

  static List<Discovery> read(CompoundTag entries) {
    var discoveries = new ArrayList<Discovery>();
    for (String key : entries.getAllKeys()) {
      if (key.length() > 32767 || (!key.startsWith("item/") && !key.startsWith("block/"))) continue;
      if (!entries.getCompound(key).contains("Spectra", Tag.TAG_COMPOUND)) continue;
      String id = key.substring(key.indexOf('/') + 1);
      var location = ResourceLocation.tryParse(id);
      if (location == null || location.getPath().isEmpty() || !location.toString().equals(id)) continue;
      int mask = Librum.recall(entries, key);
      if (mask >= 0) discoveries.add(row(entries,key));
    }
    return discoveries;
  }

  public static <T> List<T> browse(List<T> rows, Function<T, String> label, Function<T, Discovery> discovery,
                                   String query, Optics.Color filter, boolean descending) {
    String search = query.strip().toLowerCase(Locale.ROOT);
    var order = Comparator.comparing(label, String.CASE_INSENSITIVE_ORDER);
    if (descending) order = order.reversed();
    return rows.stream()
        .filter(row -> filter == null || discovery.apply(row).has(filter))
        .filter(row -> label.apply(row).toLowerCase(Locale.ROOT).contains(search))
        .sorted(order.thenComparing(row -> discovery.apply(row).key())).toList();
  }

  public static int lastPage(int entries, int perPage) { return Math.max(0, entries - 1) / perPage; }

  public static <T> List<T> page(List<T> entries, int page, int perPage) {
    int start = Math.max(0, Math.min(page, lastPage(entries.size(), perPage))) * perPage;
    return entries.subList(start, Math.min(start + perPage, entries.size()));
  }

  private LibrumCatalog() {}
}

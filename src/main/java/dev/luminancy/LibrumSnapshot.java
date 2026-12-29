package dev.luminancy;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.network.FriendlyByteBuf;

/** Ordered chunks of one opening, with verified amounts only. */
public record LibrumSnapshot(UUID opening, int offset, boolean last, boolean canTake, List<LibrumCatalog.Discovery> rows) {
  public static final UUID REFRESH=new UUID(0,0);
  private static final int MAX_ROWS = 128;
  private static final int MAX_CHARS = 32767;

  static void send(UUID id, boolean canTake, List<LibrumCatalog.Discovery> rows, Consumer<LibrumSnapshot> sender) {
    int start = 0;
    do {
      int end = start;
      int chars = 0;
      while (end < rows.size() && end - start < MAX_ROWS) {
        int length = rows.get(end).key().length();
        if (chars + length > MAX_CHARS) break;
        chars += length;
        end++;
      }
      if (end == start && start < rows.size()) throw new IllegalArgumentException("Oversized material key");
      sender.accept(new LibrumSnapshot(id, start, end == rows.size(), canTake, List.copyOf(rows.subList(start, end))));
      start = end;
    } while (start < rows.size());
  }

  void write(FriendlyByteBuf buffer) {
    buffer.writeUUID(opening).writeVarInt(offset).writeBoolean(last).writeBoolean(canTake);
    buffer.writeVarInt(rows.size());
    for (var row : rows) {
      // Bit zero is unused by Spectra (white). Old presence-only entries keep their wire format.
      buffer.writeUtf(row.key(), MAX_CHARS).writeByte(row.mask() | (row.verified().isEmpty()?0:1));
      if(!row.verified().isEmpty())for(var color:LibrumCatalog.COLORS)if(row.has(color))buffer.writeVarInt(row.verified().get(color));
    }
  }

  static LibrumSnapshot read(FriendlyByteBuf buffer) {
    UUID id = buffer.readUUID();
    int offset = buffer.readVarInt();
    boolean last = buffer.readBoolean();
    boolean canTake = buffer.readBoolean();
    int count = buffer.readVarInt();
    if (count < 0 || count > MAX_ROWS || offset < 0) throw new IllegalArgumentException("Invalid Librum batch");
    var rows = new ArrayList<LibrumCatalog.Discovery>(count);
    for(int i=0;i<count;i++){
      var key=buffer.readUtf(MAX_CHARS);int mask=buffer.readUnsignedByte();
      var map=new java.util.EnumMap<Optics.Color,Integer>(Optics.Color.class);
      if((mask&1)!=0)for(var c:LibrumCatalog.COLORS)if((mask&(1<<c.ordinal()))!=0)map.put(c,buffer.readVarInt());
      rows.add(new LibrumCatalog.Discovery(key,mask&254,map));
    }
    return new LibrumSnapshot(id, offset, last, canTake, rows);
  }
}

package dev.luminancy;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.network.FriendlyByteBuf;

/** Ordered chunks of one opening, without player NBT or extraction amounts. */
public record LibrumSnapshot(UUID opening, int offset, boolean last, boolean canTake, List<LibrumCatalog.Discovery> rows) {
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
    for (var row : rows) buffer.writeUtf(row.key(), MAX_CHARS).writeByte(row.mask());
  }

  static LibrumSnapshot read(FriendlyByteBuf buffer) {
    UUID id = buffer.readUUID();
    int offset = buffer.readVarInt();
    boolean last = buffer.readBoolean();
    boolean canTake = buffer.readBoolean();
    int count = buffer.readVarInt();
    if (count < 0 || count > MAX_ROWS || offset < 0) throw new IllegalArgumentException("Invalid Librum batch");
    var rows = new ArrayList<LibrumCatalog.Discovery>(count);
    for (int i = 0; i < count; i++)
      rows.add(new LibrumCatalog.Discovery(buffer.readUtf(MAX_CHARS), buffer.readUnsignedByte()));
    return new LibrumSnapshot(id, offset, last, canTake, rows);
  }
}

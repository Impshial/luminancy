package dev.luminancy;

import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;

final class LuminaNetwork {
  private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
      Luminancy.id("main"), () -> "1", "1"::equals, "1"::equals);

  private record BalanceUpdate(int points, int thirds) {}
  private record Pickup(int orb, int player) {}

  static void init() {
    CHANNEL.registerMessage(0, BalanceUpdate.class,
        (m, b) -> b.writeVarInt(m.points).writeByte(m.thirds),
        b -> new BalanceUpdate(b.readVarInt(), b.readUnsignedByte()),
        (m, context) -> {
          context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
              () -> () -> dev.luminancy.client.LuminaHud.update(m.points, m.thirds)));
          context.get().setPacketHandled(true);
        }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    CHANNEL.registerMessage(1, Pickup.class,
        (m, b) -> b.writeVarInt(m.orb).writeVarInt(m.player),
        b -> new Pickup(b.readVarInt(), b.readVarInt()),
        (m, context) -> {
          context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
              () -> () -> dev.luminancy.client.LuminaHud.pickup(m.orb, m.player)));
          context.get().setPacketHandled(true);
        }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
  }

  static void balance(ServerPlayer player, int points, int thirds) {
    CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new BalanceUpdate(points, thirds));
  }

  static void pickup(LuminaOrb orb, Player player) {
    CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(() -> orb), new Pickup(orb.getId(), player.getId()));
  }
}

package dev.luminancy.client;

import dev.luminancy.LibrumCatalog;
import dev.luminancy.LibrumSnapshot;
import dev.luminancy.LuminaNetwork;
import dev.luminancy.Luminancy;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Luminancy.MOD_ID, value = Dist.CLIENT)
public final class LibrumClient {
  private static UUID opening;
  private record Reader(UUID world,UUID player){}
  private static final java.util.Map<Reader,LibrumScreen.Position> positions=new java.util.HashMap<>();
  private static Reader reader;
  static java.util.Set<String> done=java.util.Set.of();

  static void progress(net.minecraft.nbt.CompoundTag packet){
    var player=Minecraft.getInstance().player;
    if(player==null||!packet.hasUUID("World"))return;
    reader=new Reader(packet.getUUID("World"),player.getUUID());
    done=java.util.Set.copyOf(packet.getCompound("Done").getAllKeys());
  }
  static LibrumScreen.Position position(){
    return reader==null?new LibrumScreen.Position():positions.computeIfAbsent(reader,r->new LibrumScreen.Position());
  }

  @SubscribeEvent public static void recipes(net.minecraftforge.client.event.RecipesUpdatedEvent event){
    if(Minecraft.getInstance().screen instanceof LibrumScreen screen)screen.recipesChanged();
  }
  private static final List<LibrumCatalog.Discovery> pending = new ArrayList<>();

  @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event) {
    if (event.phase != TickEvent.Phase.END) return;
    var mc = Minecraft.getInstance();
    while (LuminancyKeys.LIBRUM.consumeClick()) {
      if (mc.screen == null && mc.player != null && mc.getOverlay() == null && opening == null)
        LuminaNetwork.requestLibrum();
    }
  }

  public static void receive(LibrumSnapshot packet) {
    var mc = Minecraft.getInstance();
    boolean refresh=packet.opening().equals(LibrumSnapshot.REFRESH);
    if (mc.player == null || mc.level == null || (refresh ? !(mc.screen instanceof LibrumScreen) : mc.screen!=null)) return;
    if (packet.offset() == 0) {
      pending.clear();
      opening = packet.opening();
    }
    if (!packet.opening().equals(opening) || packet.offset() != pending.size()) return;
    pending.addAll(packet.rows());
    if (packet.last()) {
      if(refresh){
        ((LibrumScreen)mc.screen).replaceCatalog(pending);
        clear();
        return;
      }
      var screen = new LibrumScreen(List.copyOf(pending), packet.canTake() ? packet.opening() : null);
      clear();
      mc.setScreen(screen);
    }
  }

  private static void clear() {
    opening = null;
    pending.clear();
  }

  @SubscribeEvent public static void screen(ScreenEvent.Opening event) { clear(); }
  @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { clear(); reader=null; done=java.util.Set.of(); dev.luminancy.Spell.clientAccess(java.util.Set.of()); MagicClient.notes=new net.minecraft.nbt.CompoundTag(); }
  @SubscribeEvent public static void unload(LevelEvent.Unload event) {
    if (event.getLevel().isClientSide()) clear();
  }
}

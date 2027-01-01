package dev.luminancy;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.*;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.*;

public final class LuminaHarvest {
  private record Pending(
      ServerLevel level, BlockPos pos, BlockState before, BlockEvent.BreakEvent event, String category) {}

  private static final Map<String, Pending> pending = new LinkedHashMap<>();

  // Some protection hooks (including Luminancy Automatons) post a nested Forge break event
  // to query claims. That probe is not another harvest.
  private static final Set<String> checkingPermission = new HashSet<>();

  private static boolean authorized(ServerLevel level, BlockPos pos, Player player, String key) {
    if (!level.mayInteract(player, pos) || !checkingPermission.add(key)) return false;
    try {
      return LuminaHooks.get().canProcess(level, pos, player.getUUID());
    } finally {
      checkingPermission.remove(key);
    }
  }

  public static boolean tagged(BlockState s, String category) {
    return s.is(TagKey.create(Registries.BLOCK, Luminancy.id("lumina/" + category)));
  }

  public static String category(ServerLevel l, BlockPos p, BlockState s) {
    if (DeadVegetation.isDead(s)) return "";
    SourceReserves d = SourceReserves.get(l);
    if (d.isPlacedLog(p.asLong()) || d.isPlacedPlant(p.asLong())) return "";
    if (tagged(s, "logs")) {
      if (!d.isNaturalLog(p.asLong()) && !NaturalTrees.recognizeNatural(l, p)) return "";
      return "logs";
    }
    if (tagged(s, "crops")) {
      if (s.getBlock() instanceof CropBlock c && c.isMaxAge(s)) return "crops";
      if (s.is(Blocks.NETHER_WART) && s.getValue(NetherWartBlock.AGE) == 3) return "crops";
      return "";
    }
    if (tagged(s, "fruit")) return "fruit";
    if (tagged(s, "berries"))
      return s.hasProperty(SweetBerryBushBlock.AGE) && s.getValue(SweetBerryBushBlock.AGE) == 3
          ? "berries"
          : "";
    if (tagged(s, "flowers")) return "flowers";
    if (tagged(s, "stems")) return "stems";
    if (tagged(s, "leaves"))
      return s.hasProperty(LeavesBlock.PERSISTENT) && !s.getValue(LeavesBlock.PERSISTENT)
          ? "leaves"
          : "";
    if (tagged(s, "grass")) return "grass";
    return "";
  }

  public record Drop(int largeValue, boolean small) {}

  public static List<Drop> drops(String category, int largeValue, int percentile) {
    if (largeValue <= 0) return List.of();
    return switch (category) {
      case "flowers", "grass" -> List.of(new Drop(largeValue, true));
      case "crops" -> List.of(new Drop(largeValue, percentile >= 10));
      case "logs" -> percentile < 40
          ? List.of(
              new Drop(largeValue, true), new Drop(largeValue, true), new Drop(largeValue, false))
          : List.of(new Drop(largeValue, true), new Drop(largeValue, true));
      default -> List.of(new Drop(largeValue, false));
    };
  }

  public static int playerYield(int rolled, net.minecraft.util.RandomSource random) {
    // Default rolls are even. Round odd custom yields up or down with equal probability.
    return rolled / 2 + (rolled % 2 != 0 && random.nextBoolean() ? 1 : 0);
  }

  public static void award(ServerLevel level, Vec3 position, String category) {
    int amount = playerYield(LuminaConfig.roll(category, level.random), level.random);
    for (Drop drop : drops(category, amount, level.random.nextInt(100)))
      LuminaOrb.drop(level, position, drop.largeValue(), drop.small());
  }

  @SubscribeEvent(priority = EventPriority.LOWEST)
  public static void broken(BlockEvent.BreakEvent event) {
    if (event.isCanceled()
        || !(event.getLevel() instanceof ServerLevel l)) return;
    BlockPos p = event.getPos().immutable();
    BlockState before = event.getState();
    if (!l.hasChunkAt(p) || !l.getBlockState(p).equals(before)) return;
    boolean automated = event.getPlayer() instanceof FakePlayer;
    if (automated && !tagged(before, "crops")) return;
    String source = category(l, p, before);
    BlockPos logical =
        before.hasProperty(DoublePlantBlock.HALF)
                && before.getValue(DoublePlantBlock.HALF) == DoubleBlockHalf.UPPER
            ? p.below()
            : p;
    String key = l.dimension().location() + ":" + logical.asLong();
    if (automated && (!source.equals("crops")
        || LuminaCollection.nearest(l, Vec3.atCenterOf(p), false) == null
        || !authorized(l, p, event.getPlayer(), key))) return;
    pending.putIfAbsent(key, new Pending(l, p, before, event, source));
  }

  @SubscribeEvent(priority = EventPriority.LOWEST)
  public static void placed(BlockEvent.EntityPlaceEvent event) {
    if (event.isCanceled()
        || !(event.getLevel() instanceof ServerLevel l)
        || !(event.getEntity() instanceof Player)) return;
    if (event instanceof BlockEvent.EntityMultiPlaceEvent multi) {
      // Forge captures bonemeal's entire tree growth as a player multi-place transaction.
      // Only newly grown vegetation is natural; any pre-existing structural wood stays protected.
      boolean treeGrowth = multi.getReplacedBlockSnapshots().stream()
          .anyMatch(s -> s.getReplacedBlock().getBlock() instanceof SaplingBlock
              || s.getReplacedBlock().is(Blocks.MANGROVE_PROPAGULE));
      for (var snapshot : multi.getReplacedBlockSnapshots()) {
        BlockPos pos = snapshot.getPos();
        BlockState state = l.getBlockState(pos);
        if (treeGrowth && !snapshot.getReplacedBlock().is(net.minecraft.tags.BlockTags.LOGS)
            && (state.is(net.minecraft.tags.BlockTags.LOGS) || state.is(net.minecraft.tags.BlockTags.LEAVES)
                || state.is(Blocks.MANGROVE_ROOTS) || state.is(Blocks.MUDDY_MANGROVE_ROOTS))) {
          SourceReserves data = SourceReserves.get(l);
          data.setNaturalLog(pos.asLong(), false);
          data.setPlacedLog(pos.asLong(), false); data.setPlacedPlant(pos.asLong(), false);
          LuminaHooks.get().placed(l, pos, true);
        } else markPlaced(l, pos, state);
      }
    } else markPlaced(l, event.getPos(), event.getPlacedBlock());
  }

  public static void markPlaced(ServerLevel l, BlockPos p, BlockState state) {
    SourceReserves.get(l).forget(p);
    LuminaHooks.get().placed(l, p, false);
    SourceReserves d = SourceReserves.get(l);
    d.setNaturalLog(p.asLong(), false);
    if (state.is(net.minecraft.tags.BlockTags.LOGS)) d.setPlacedLog(p.asLong(), true);
    else d.setPlacedLog(p.asLong(), false);
    boolean eligible =
        state.is(Blocks.MOSS_CARPET)
            || state.is(Blocks.MANGROVE_PROPAGULE)
            || state.is(Blocks.VINE)
            || state.is(Blocks.MANGROVE_ROOTS)
            || state.is(Blocks.MUDDY_MANGROVE_ROOTS);
    for (String category : List.of("logs", "fruit", "flowers", "stems", "leaves", "grass"))
      eligible |= tagged(state, category);
    if (eligible) d.setPlacedPlant(p.asLong(), true);
    else d.setPlacedPlant(p.asLong(), false);
  }

  @SubscribeEvent
  public static void growth(BlockEvent.CropGrowEvent.Post e) {
    if (e.getLevel() instanceof ServerLevel l) {
      SourceReserves d = SourceReserves.get(l);
      if (!e.getOriginalState().equals(e.getState())) {
        d.setPlacedPlant(e.getPos().asLong(), false);
      }
    }
  }

  @SubscribeEvent
  public static void tick(TickEvent.ServerTickEvent e) {
    if (e.phase != TickEvent.Phase.END) return;
    for (Pending p : pending.values()) {
      if (p.event.isCanceled() || !p.level.hasChunkAt(p.pos) || p.level.getBlockState(p.pos).equals(p.before)) continue;
      // Only a completed removal pays. The event's pre-break state decided eligibility.
      SourceReserves.get(p.level).forget(p.pos);
      award(p.level, Vec3.atCenterOf(p.pos), p.category);
      if(!p.category.isEmpty()&&p.event.getPlayer() instanceof net.minecraft.server.level.ServerPlayer player
          && !(player instanceof FakePlayer))GuideProgress.mark(player,"sources");
      SourceReserves d = SourceReserves.get(p.level);
      d.setPlacedLog(p.pos.asLong(), false);
      d.setPlacedPlant(p.pos.asLong(), false);
      d.setNaturalLog(p.pos.asLong(), false);
      LuminaHooks.get().removed(p.level, p.pos, p.before);
    }
    pending.clear();
  }

  @SubscribeEvent
  public static void reload(net.minecraftforge.event.AddReloadListenerEvent event) {
    event.addListener(new TreeSpecies());
  }

  @SubscribeEvent
  public static void stopped(net.minecraftforge.event.server.ServerStoppedEvent e) {
    pending.clear();
  }
}

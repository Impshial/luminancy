package dev.luminancy;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** One shared production budget per producer per interval, across all active collectors. */
public final class LuminaCollection {
  public static final int RADIUS = 4;
  private static final Set<LuminallTankBlockEntity> loaded = Collections.newSetFromMap(new WeakHashMap<>());

  public static void loaded(LuminallTankBlockEntity machine) {
    if (!machine.getLevel().isClientSide) loaded.add(machine);
  }

  public static void unloaded(LuminallTankBlockEntity machine) {
    loaded.remove(machine);
  }

  public static AABB bounds(BlockPos p, int reach) {
    return new AABB(
        p.getX() - RADIUS,
        p.getY() - reach,
        p.getZ() - RADIUS,
        p.getX() + RADIUS + 1,
        p.getY() + reach + 1,
        p.getZ() + RADIUS + 1);
  }

  public static boolean includes(BlockPos collector, BlockPos producer, int reach) {
    int x = producer.getX() - collector.getX(), z = producer.getZ() - collector.getZ();
    return x >= -RADIUS
        && x <= RADIUS
        && z >= -RADIUS
        && z <= RADIUS
        && Math.abs(producer.getY() - collector.getY()) <= reach;
  }

  /** The 9x9 footprint overlaps at most four chunks. Never request a missing chunk. */
  static LuminallTankBlockEntity nearest(ServerLevel level, Vec3 at, boolean requireSpace) {
    BlockPos origin = BlockPos.containing(at);
    int reach = LuminaConfig.COLLECTOR_HEIGHT.get();
    LuminallTankBlockEntity nearest = null;
    double best = Double.POSITIVE_INFINITY;
    for (int x = (origin.getX() - RADIUS) >> 4; x <= (origin.getX() + RADIUS) >> 4; x++) {
      for (int z = (origin.getZ() - RADIUS) >> 4; z <= (origin.getZ() + RADIUS) >> 4; z++) {
        var chunk = level.getChunkSource().getChunkNow(x, z);
        if (chunk == null) continue;
        for (var entity : chunk.getBlockEntities().values()) {
          if (!(entity instanceof LuminallTankBlockEntity tank) || !tank.collector
              || tank.isRemoved() || !includes(tank.getBlockPos(), origin, reach)
              || (requireSpace && !tank.canCollectOrb())) continue;
          double distance = tank.getBlockPos().distToCenterSqr(at);
          if (distance < best || (distance == best
              && tank.getBlockPos().asLong() < nearest.getBlockPos().asLong())) {
            nearest = tank;
            best = distance;
          }
        }
      }
    }
    return nearest;
  }

  public static String category(ServerLevel level, BlockPos pos, BlockState state) {
    if (DeadVegetation.isDead(state)) return "";
    if (state.hasProperty(DoublePlantBlock.HALF)
        && state.getValue(DoublePlantBlock.HALF) == DoubleBlockHalf.UPPER) return "";
    if (LuminaHarvest.tagged(state, "logs"))
      return NaturalTrees.recognizeNatural(level, pos) ? "logs" : "";
    if (LuminaHarvest.tagged(state, "crops")) {
      if (state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state)) return "crops";
      if (state.is(Blocks.NETHER_WART) && state.getValue(NetherWartBlock.AGE) == 3) return "crops";
      return "";
    }
    if (LuminaHarvest.tagged(state, "berries"))
      return state.hasProperty(SweetBerryBushBlock.AGE)
              && state.getValue(SweetBerryBushBlock.AGE) == 3
          ? "berries"
          : "";
    for (String category : List.of("fruit", "flowers", "stems"))
      if (LuminaHarvest.tagged(state, category)) return category;
    if (LuminaHarvest.tagged(state, "leaves"))
      return state.hasProperty(LeavesBlock.PERSISTENT)
              && !state.getValue(LeavesBlock.PERSISTENT)
              && state.getValue(LeavesBlock.DISTANCE) < 7
          ? "leaves"
          : "";
    return LuminaHarvest.tagged(state, "grass") ? "grass" : "";
  }

  @SubscribeEvent
  public static void tick(TickEvent.LevelTickEvent event) {
    if (event.phase != TickEvent.Phase.END
        || !(event.level instanceof ServerLevel level)
        || level.getGameTime() % LuminaConfig.COLLECTOR_INTERVAL.get() != 0) return;
    List<LuminallTankBlockEntity> active =
        loaded.stream()
            .filter(
                machine ->
                    !machine.isRemoved()
                        && machine.getLevel() == level
                        && machine.lastTick == level.getGameTime()
                        && level.hasChunkAt(machine.getBlockPos())
                        && machine.canCollectPlant())
            .sorted(Comparator.comparingLong(machine -> machine.getBlockPos().asLong()))
            .toList();
    collect(level, active, level.getGameTime() / LuminaConfig.COLLECTOR_INTERVAL.get());
  }

  public static void collect(ServerLevel level, List<LuminallTankBlockEntity> machines, long cycle) {
    Map<BlockPos, List<LuminallTankBlockEntity>> producers =
        new TreeMap<>(Comparator.comparingLong(BlockPos::asLong));
    Map<LuminallTankBlockEntity, Integer> budgets = new HashMap<>();
    int height = LuminaConfig.COLLECTOR_HEIGHT.get();
    for (LuminallTankBlockEntity machine : machines) {
      if (!machine.canCollectPlant() || machine.isRemoved()) continue;
      budgets.put(machine, LuminaConfig.COLLECTOR_MAX.get());
      BlockPos origin = machine.getBlockPos();
      for (BlockPos pos :
          BlockPos.betweenClosed(origin.offset(-RADIUS, -height, -RADIUS), origin.offset(RADIUS, height, RADIUS))) {
        if (!level.hasChunkAt(pos) || level.isOutsideBuildHeight(pos)) continue;
        producers.computeIfAbsent(pos.immutable(), ignored -> new ArrayList<>()).add(machine);
      }
    }
    // The volume is refreshed once per configurable interval, never every tick. A shared
    // position is inspected once even when several collectors overlap it.
    for (var entry : producers.entrySet()) {
      BlockPos pos = entry.getKey();
      BlockState before = level.getBlockState(pos);
      String category = category(level, pos, before);
      var configured = LuminaConfig.COLLECTOR_YIELDS.get(category);
      if (configured == null) {
        if (before.isAir() || DeadVegetation.isDead(before)) SourceReserves.get(level).forget(pos);
        continue;
      }
      if (entry.getValue().stream().noneMatch(m -> budgets.getOrDefault(m, 0) > 0 && m.canCollectPlant()))
        continue;
      int available = SourceReserves.get(level).available(pos, before, category, configured.get());
      int collectedUnits = 0;
      List<LuminallTankBlockEntity> candidates = entry.getValue();
      int start = SourceReserves.get(level).recipient(pos, before, category, candidates.size());
      int next = start;
      while (available > 0) {
        boolean accepted = false;
        for (int i = 0; i < candidates.size() && available > 0; i++) {
          LuminallTankBlockEntity machine = candidates.get((start + i) % candidates.size());
          int budget = budgets.getOrDefault(machine, 0);
          if (budget <= 0 || !machine.canCollectPlant()) continue;
          if (!machine.collectPlantUnit()) continue;
          budgets.put(machine, budget - 1);
          available--;
          collectedUnits++;
          next = (start + i + 1) % candidates.size();
          accepted = true;
          machine.lastProducer = pos;
          machine.lastCollection = level.getGameTime();
        }
        if (!accepted) break;
      }
      if (collectedUnits > 0) SourceReserves.get(level).nextRecipient(pos, before, category, next);
      SourceReserves.get(level).debit(level, pos, before, category, collectedUnits);
    }
    for (LuminallTankBlockEntity machine : machines) machine.synchronize();
  }

  @SubscribeEvent
  public static void stopped(net.minecraftforge.event.server.ServerStoppedEvent event) {
    loaded.clear();
  }
}

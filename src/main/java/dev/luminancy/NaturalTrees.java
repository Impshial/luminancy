package dev.luminancy;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;

/** Species and canopy checks shared by harvesting, collectors and felling. */
public final class NaturalTrees {
  public record Tree(BlockPos root, List<BlockPos> logs, List<BlockPos> leaves, int baseCount) {}

  public record Result(Tree tree, String reason, BlockPos blocker) {
    public Result(Tree tree, String reason) {
      this(tree, reason, null);
    }
  }

  public static boolean supported(BlockState s) {
    return TreeSpecies.forLog(s.getBlock()) != null;
  }

  public static boolean soil(BlockState s) {
    return s.is(BlockTags.DIRT) || s.is(Blocks.MUD) || s.is(Blocks.MUDDY_MANGROVE_ROOTS);
  }

  private static boolean mangrove(BlockState state) {
    var d = TreeSpecies.forLog(state.getBlock());
    return d != null && d.logs().contains(Blocks.MANGROVE_LOG);
  }

  public static boolean isRoot(ServerLevel l, BlockPos p) {
    if (!l.hasChunkAt(p) || !supported(l.getBlockState(p))) return false;
    // A branch can rotate upright when it lands.
    if (SourceReserves.get(l).isFallenLog(p.asLong())) return false;
    BlockState baseState = l.getBlockState(p);
    if (baseState.hasProperty(RotatedPillarBlock.AXIS)
        && baseState.getValue(RotatedPillarBlock.AXIS) != Direction.Axis.Y) return false;
    if (soil(l.getBlockState(p.below()))) return true;
    // A standing crown can survive a missing first/second log. Keep it a whole-tree job.
    for (int down = 1; down <= LuminaConfig.SCAN_HEIGHT; down++) {
      BlockPos below = p.below(down);
      if (!l.hasChunkAt(below)) return false;
      BlockState state = l.getBlockState(below);
      if (soil(state)) return true;
      if (!state.isAir() && !state.canBeReplaced()) break;
    }
    if (!mangrove(l.getBlockState(p)) || !l.getBlockState(p.below()).is(Blocks.MANGROVE_ROOTS))
      return false;
    ArrayDeque<BlockPos> pending = new ArrayDeque<>();
    Set<BlockPos> seen = new HashSet<>();
    pending.add(p.below());
    while (!pending.isEmpty() && seen.size() < 160) {
      BlockPos q = pending.removeFirst();
      if (!seen.add(q)
          || !l.hasChunkAt(q)
          || Math.abs(q.getX() - p.getX()) > 6
          || Math.abs(q.getZ() - p.getZ()) > 6
          || p.getY() - q.getY() > 8) continue;
      BlockState state = l.getBlockState(q);
      if (soil(state)) return true;
      if (!state.is(Blocks.MANGROVE_ROOTS)) continue;
      pending.add(q.below());
      for (Direction direction : Direction.Plane.HORIZONTAL) pending.add(q.relative(direction));
    }
    return false;
  }

  public static Result inspect(ServerLevel l, BlockPos candidate,
      java.util.function.Function<BlockPos, String> exclusion) {
    BlockPos root = candidate.immutable();
    if (!isRoot(l, root)) return new Result(null, "Not a rooted tree");
    var definition = TreeSpecies.forLog(l.getBlockState(root).getBlock());
    if (definition == null || !definition.supported())
      return new Result(null, "Unsupported tree species");
    boolean mangrove = definition.logs().contains(Blocks.MANGROVE_LOG);
    Set<BlockPos> logs = new HashSet<>(), leaves = new HashSet<>();
    List<BlockPos> roots = new ArrayList<>();
    ArrayDeque<BlockPos> pending = new ArrayDeque<>();
    pending.add(root);
    SourceReserves data = SourceReserves.get(l);
    while (!pending.isEmpty()) {
      BlockPos pos = pending.removeFirst();
      if (logs.contains(pos)) continue;
      if (!l.hasChunkAt(pos)) return new Result(null, "Tree crosses unloaded chunks", pos);
      BlockState log = l.getBlockState(pos);
      if (!definition.logs().contains(log.getBlock()) || data.isFallenLog(pos.asLong())) continue;
      // Older saves marked landed trunks only as natural wood. Recognize sideways logs
      // resting on soil at the base, without discarding horizontal canopy branches.
      if (pos.getY() <= root.getY() && data.isNaturalLog(pos.asLong())
          && !data.isPlacedLog(pos.asLong()) && log.hasProperty(RotatedPillarBlock.AXIS)
          && log.getValue(RotatedPillarBlock.AXIS).isHorizontal()
          && soil(l.getBlockState(pos.below()))) continue;
      if (pos.getY() < root.getY() - (mangrove ? 3 : 0)
          || pos.getY() > root.getY() + definition.height()
          || Math.abs(pos.getX() - root.getX()) > definition.spread()
          || Math.abs(pos.getZ() - root.getZ()) > definition.spread()
          || logs.size() >= definition.maximumLogs())
        return new Result(null, "Connected wood exceeds species bounds", pos);
      if (data.isPlacedLog(pos.asLong()))
        return new Result(null, "Player-placed structural wood", pos);
      String reason = exclusion.apply(pos);
      if (reason != null) return new Result(null, reason, pos);
      if (isRoot(l, pos)) roots.add(pos);
      logs.add(pos.immutable());
      for (int x = -1; x <= 1; x++)
        for (int y = -1; y <= 1; y++)
          for (int z = -1; z <= 1; z++)
            if (x != 0 || y != 0 || z != 0) pending.add(pos.offset(x, y, z));
      for (BlockPos q : BlockPos.betweenClosed(pos.offset(-2, -1, -2), pos.offset(2, 2, 2))) {
        if (!l.hasChunkAt(q)) return new Result(null, "Canopy crosses unloaded chunks", q);
        BlockState state = l.getBlockState(q);
        if (definition.leaves().contains(state.getBlock())
            && state.hasProperty(LeavesBlock.PERSISTENT)
            && !state.getValue(LeavesBlock.PERSISTENT)
            && !data.isPlacedPlant(q.asLong())) leaves.add(q.immutable());
      }
    }
    if (logs.size() < 3 || leaves.size() < 4 || roots.isEmpty())
      return new Result(null, "No convincing natural canopy");
    // An angled branch can have air all the way down to soil. It is not another
    // trunk. Prefer grounded roots; a severed crown uses only its lowest log level.
    var grounded = roots.stream().filter(p -> soil(l.getBlockState(p.below()))).toList();
    if (!mangrove) {
      int lowest = logs.stream().mapToInt(BlockPos::getY).min().orElse(root.getY());
      roots.removeIf(p -> grounded.isEmpty() ? p.getY() != lowest : !grounded.contains(p));
    }
    if (roots.isEmpty()) return new Result(null, "No rooted trunk");
    roots.sort(
        Comparator.comparingInt((BlockPos p) -> p.getY())
            .thenComparingInt(BlockPos::getX)
            .thenComparingInt(BlockPos::getZ));
    BlockPos canonical = roots.get(0);
    if (!mangrove && roots.size() > 1) {
      int minX = roots.stream().mapToInt(BlockPos::getX).min().orElse(0),
          minZ = roots.stream().mapToInt(BlockPos::getZ).min().orElse(0);
      if (!definition.largeTrunk()
          || roots.size() != 4
          || roots.stream()
              .anyMatch(p -> p.getY() != root.getY() || p.getX() > minX + 1 || p.getZ() > minZ + 1))
        return new Result(null, "Separate rooted trunks touch");
      canonical = new BlockPos(minX, canonical.getY(), minZ);
    }
    if (mangrove
        && roots.stream()
            .anyMatch(
                p -> Math.abs(p.getX() - root.getX()) > 2 || Math.abs(p.getZ() - root.getZ()) > 2))
      return new Result(null, "Separate mangrove trunks touch");
    List<BlockPos> ordered = new ArrayList<>(logs);
    ordered.sort(
        Comparator.comparingInt((BlockPos p) -> p.getY()).thenComparingLong(BlockPos::asLong));
    // Vanilla crowns can extend six leaf connections from their supporting logs.
    // Collect the full crown before testing the rigid sweep; exclusivity is checked separately.
    Set<BlockPos> frontier = new HashSet<>(logs), visited = new HashSet<>(logs);
    for (int depth = 0; depth < 6; depth++) {
      Set<BlockPos> next = new HashSet<>();
      for (BlockPos from : frontier)
        for (Direction direction : Direction.values()) {
          BlockPos at = from.relative(direction);
          if (!visited.add(at)) continue;
          if (!l.hasChunkAt(at)) return new Result(null, "Canopy crosses unloaded chunks", at);
          BlockState state = l.getBlockState(at);
          if (definition.leaves().contains(state.getBlock())
              && !state.getValue(LeavesBlock.PERSISTENT)
              && !data.isPlacedPlant(at.asLong())) {
            leaves.add(at);
            next.add(at);
          }
        }
      if (leaves.size() > 4096) return new Result(null, "Canopy too large");
      frontier = next;
    }
    leaves.addAll(attachments(l, logs, leaves, definition.logs().contains(Blocks.MANGROVE_LOG)));
    Tree tree = new Tree(canonical, List.copyOf(ordered), List.copyOf(leaves), roots.size());
    return new Result(tree, "Available");
  }

  public static boolean naturalAttachment(ServerLevel level, BlockPos pos) {
    SourceReserves data = SourceReserves.get(level);
    if (data.isPlacedPlant(pos.asLong()) || data.isPlacedLog(pos.asLong()))
      return false;
    BlockState state = level.getBlockState(pos);
    if (state.is(BlockTags.LEAVES)) return !state.getValue(LeavesBlock.PERSISTENT);
    return state.is(Blocks.VINE)
        || state.is(Blocks.MANGROVE_ROOTS)
        || state.is(Blocks.MUDDY_MANGROVE_ROOTS)
        || state.is(Blocks.MOSS_CARPET)
        || state.is(Blocks.MANGROVE_PROPAGULE) && state.getValue(MangrovePropaguleBlock.HANGING);
  }

  private static Set<BlockPos> attachments(
      ServerLevel level, Set<BlockPos> logs, Set<BlockPos> foliage, boolean mangrove) {
    Set<BlockPos> result = new HashSet<>();
    SourceReserves data = SourceReserves.get(level);
    ArrayDeque<BlockPos> roots = new ArrayDeque<>();
    for (BlockPos log : logs) for (Direction d : Direction.values()) roots.add(log.relative(d));
    for (BlockPos leaf : foliage)
      for (Direction d : Direction.values()) roots.add(leaf.relative(d));
    Set<BlockPos> seen = new HashSet<>();
    int minY = logs.stream().mapToInt(BlockPos::getY).min().orElse(0);
    while (!roots.isEmpty() && result.size() < 512) {
      BlockPos p = roots.removeFirst();
      if (!seen.add(p)
          || !level.hasChunkAt(p)
          || data.isPlacedPlant(p.asLong())
          || data.isPlacedLog(p.asLong())) continue;
      BlockState state = level.getBlockState(p);
      boolean root =
          mangrove && (state.is(Blocks.MANGROVE_ROOTS) || state.is(Blocks.MUDDY_MANGROVE_ROOTS));
      boolean vine = state.is(Blocks.VINE);
      boolean decoration =
          mangrove
              && (state.is(Blocks.MOSS_CARPET)
                      && (result.contains(p.below())
                          || level.getBlockState(p.below()).is(Blocks.MANGROVE_ROOTS))
                  || state.is(Blocks.MANGROVE_PROPAGULE)
                      && state.getValue(MangrovePropaguleBlock.HANGING)
                      && foliage.contains(p.above()));
      if (!root && !vine && !decoration) continue;
      if (p.getY() < minY - 10
          || logs.stream()
              .noneMatch(
                  log ->
                      Math.abs(log.getX() - p.getX()) <= 6 && Math.abs(log.getZ() - p.getZ()) <= 6))
        continue;
      result.add(p.immutable());
      if (root) for (Direction d : Direction.values()) roots.add(p.relative(d));
      else roots.add(p.below());
    }
    return result;
  }

  /** Shared structural recognition for player log rewards, before the source is removed. */
  public static boolean recognizeNatural(ServerLevel level, BlockPos source) {
    if (!supported(level.getBlockState(source))) return false;
    var definition = TreeSpecies.forLog(level.getBlockState(source).getBlock());
    java.util.Set<BlockPos> seen = new java.util.HashSet<>();
    java.util.ArrayDeque<BlockPos> queue = new java.util.ArrayDeque<>();
    SourceReserves data = SourceReserves.get(level);
    queue.add(source);
    while (!queue.isEmpty() && seen.size() < definition.maximumLogs()) {
      BlockPos pos = queue.removeFirst();
      if (!seen.add(pos)
          || !level.hasChunkAt(pos)
          || data.isFallenLog(pos.asLong())
          || !definition.logs().contains(level.getBlockState(pos).getBlock())) continue;
      if (isRoot(level, pos)) {
        Tree tree = inspect(level, pos,
            at -> LuminaHooks.get().structure(level, at) ? "Worksite structure" : null).tree();
        if (tree != null && tree.logs().contains(source)) {
          for (BlockPos log : tree.logs()) data.setNaturalLog(log.asLong(), true);
          data.setDirty();
          return true;
        }
      }
      for (int x = -1; x <= 1; x++)
        for (int z = -1; z <= 1; z++)
          for (int y = -1; y <= 1; y++)
            if (x != 0 || y != 0 || z != 0) {
              BlockPos q = pos.offset(x, y, z);
              if (level.hasChunkAt(q)
                  && definition.logs().contains(level.getBlockState(q).getBlock())) queue.add(q);
            }
    }
    return false;
  }

}

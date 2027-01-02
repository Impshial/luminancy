package dev.luminancy.felling;

import dev.luminancy.SourceReserves;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.*;

/** Convert only after vanilla confirms the selected trunk log was actually removed. */
public final class PlayerFelling {
  private record Pending(
      ServerLevel level,
      ServerPlayer player,
      TreeFinder.Tree tree,
      BlockPos cut,
      Map<BlockPos, BlockState> logs,
      ItemStack tool) {}

  private static final Map<String, Pending> pending = new LinkedHashMap<>();

  public static boolean eligible(ItemStack tool) {
    return Felling.axe(tool)
        && tool.getItem() instanceof TieredItem t
        && t.getTier().getLevel() >= Tiers.STONE.getLevel();
  }

  @SubscribeEvent(priority = EventPriority.LOWEST)
  public static void broken(BlockEvent.BreakEvent event) {
    if (event.isCanceled()
        || !(event.getLevel() instanceof ServerLevel level)
        || !(event.getPlayer() instanceof ServerPlayer player)
        || player instanceof FakePlayer
        || player.isCreative()
        || dev.luminancy.Imbuement.TREE_FELLING.enabled(player.getMainHandItem())
        || !eligible(player.getMainHandItem())) return;
    var tree = TreeFinder.atTrunkCut(level, event.getPos(), null).tree();
    if (tree == null) return;
    if (tree.logs().stream().anyMatch(p -> Felling.reserved(level, p))) return;
    Map<BlockPos, BlockState> states = new LinkedHashMap<>();
    for (BlockPos p : tree.logs()) states.put(p, level.getBlockState(p));
    pending.putIfAbsent(
        level.dimension().location() + ":" + tree.root().asLong(),
        new Pending(
            level,
            player,
            tree,
            event.getPos().immutable(),
            states,
            player.getMainHandItem().copy()));
  }

  @SubscribeEvent
  public static void tick(TickEvent.ServerTickEvent event) {
    if (event.phase != TickEvent.Phase.END) return;
    for (Pending job : pending.values()) finish(job);
    pending.clear();
  }

  private static void finish(Pending job) {
    ServerLevel l = job.level;
    BlockPos root = job.tree.root();
    if (!l.hasChunkAt(root)
        || !TreeFinder.clearTimberSpace(l.getBlockState(job.cut))
        || job.player.isRemoved()
        || job.player.level() != l) return;
    for (var entry : job.logs.entrySet()) {
      BlockPos p = entry.getKey();
      if (p.equals(job.cut)) continue;
      if (!l.hasChunkAt(p)
          || !l.getBlockState(p).equals(entry.getValue())
          || SourceReserves.get(l).isPlacedLog(p.asLong())
          || SourceReserves.get(l).isFallenLog(p.asLong())
          || Felling.reserved(l, p)) return;
    }
    // Vanilla already paid for the initiating log and damaged the axe once.
    var tree =
        new TreeFinder.Tree(
            root,
            job.tree.logs().stream().filter(p -> p.getY() >= job.cut.getY() && !p.equals(job.cut)).toList(),
            job.tree.leaves(),
            job.tree.baseCount());
    var landing = TreeFinder.landing(l, tree, null, job.player.getUUID(), job.player);
    if (landing != null) Timber.commitPlayer(l, tree, landing, job.player, job.tool);
  }

  @SubscribeEvent
  public static void stopped(net.minecraftforge.event.server.ServerStoppedEvent event) {
    pending.clear();
  }
}

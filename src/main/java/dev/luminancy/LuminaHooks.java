package dev.luminancy;

import java.util.Objects;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/** Optional access checks and notifications. Vanilla interaction checks apply independently. */
public class LuminaHooks {
  private static LuminaHooks current = new LuminaHooks();

  public static void install(LuminaHooks hooks) {
    current = Objects.requireNonNull(hooks);
  }

  public static LuminaHooks get() { return current; }

  /** Optional sealed container supplied by an add-on. */
  public boolean acceptsStandItem(ItemStack item) { return false; }
  public ItemStack fillServing(net.minecraftforge.fluids.capability.IFluidHandler source) { return ItemStack.EMPTY; }

  public UUID owner(ServerLevel level, UUID donor) { return donor; }
  public boolean canProcess(ServerLevel level, BlockPos pos, UUID player) { return true; }
  public boolean canPack(ServerLevel level, BlockPos pos, UUID player) { return canProcess(level, pos, player); }

  /** PASS when the platform is empty. A mounted device handles its own removal first. */
  public net.minecraft.world.InteractionResult removePedestalAttachment(ServerPlayer player, BlockPos pos) {
    return net.minecraft.world.InteractionResult.PASS;
  }
  public boolean canDraw(ServerLevel level, BlockPos pos, UUID owner) { return true; }
  public boolean structure(ServerLevel level, BlockPos pos) { return false; }
  public boolean packingTool(ItemStack stack) { return stack.is(Luminancy.LUMINANCE_WAND.get()); }
  public void placed(ServerLevel level, BlockPos pos, boolean grown) {}
  public void removed(ServerLevel level, BlockPos pos, BlockState before) {}
  public void harvested(ServerPlayer player) {}
  public void infused(ServerPlayer player) {}
}

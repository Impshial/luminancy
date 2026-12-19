package dev.luminancy;

import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.capabilities.*;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandlerItem;
import org.jetbrains.annotations.Nullable;

/** Sealed servings: new bottles are empty glass or a full serving, never divisible. */
public final class LuminallBottle extends Item {
  public LuminallBottle() {
    super(new Properties().stacksTo(1));
  }

  public static ItemStack create(int amount) {
    if (amount == 0) return new ItemStack(Items.GLASS_BOTTLE);
    if (amount != LuminaConfig.BOTTLE_VOLUME.get())
      throw new IllegalArgumentException("A bottle must be filled completely");
    ItemStack stack = new ItemStack(Luminall.BOTTLE.get());
    stack.getOrCreateTag().putInt("Volume", LuminaConfig.BOTTLE_VOLUME.get());
    stack.getOrCreateTag().putInt("Lumina", LuminaConfig.BOTTLE_LUMINA.get());
    setAmount(stack, amount);
    return stack;
  }

  public static int volume(ItemStack stack) {
    return stack.hasTag() && stack.getTag().contains("Volume")
        ? Math.max(1, Math.min(1000, stack.getTag().getInt("Volume")))
        : LuminaConfig.BOTTLE_VOLUME.get();
  }

  public static int amount(ItemStack stack) {
    if (!stack.is(Luminall.BOTTLE.get())) return 0;
    return stack.hasTag() && stack.getTag().contains("Amount")
        ? Math.max(0, Math.min(volume(stack), stack.getTag().getInt("Amount")))
        : volume(stack);
  }

  public static int reward(ItemStack stack) {
    return stack.hasTag() && stack.getTag().contains("Lumina")
        ? Math.max(0, stack.getTag().getInt("Lumina")) : volume(stack);
  }

  private static void setAmount(ItemStack stack, int amount) {
    int volume = volume(stack), reward = reward(stack);
    stack.getOrCreateTag().putInt("Volume", volume);
    stack.getOrCreateTag().putInt("Lumina", reward);
    stack.getOrCreateTag().putInt("Amount", Math.max(0, Math.min(volume, amount)));
  }

  @Override
  public int getUseDuration(ItemStack stack) {
    return 32;
  }

  @Override
  public UseAnim getUseAnimation(ItemStack stack) {
    return UseAnim.DRINK;
  }

  @Override
  public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
    ItemStack stack = player.getItemInHand(hand);
    if (amount(stack) == 0) return InteractionResultHolder.fail(stack);
    if (player instanceof ServerPlayer p && !Lumina.bottle(p, energy(stack), false))
      return InteractionResultHolder.fail(stack);
    return ItemUtils.startUsingInstantly(level, player, hand);
  }

  @Override
  public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
    if (entity instanceof ServerPlayer player && amount(stack) > 0
        && Lumina.bottle(player, energy(stack), true)) {
      player.awardStat(net.minecraft.stats.Stats.ITEM_USED.get(this));
      // Drinking always empties the vessel, including in creative mode.
      return new ItemStack(Items.GLASS_BOTTLE);
    }
    return stack;
  }

  private static double energy(ItemStack stack) {
    return amount(stack) * 3d * reward(stack) / volume(stack);
  }

  @Override
  public void appendHoverText(
      ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
    lines.add(
        Component.translatable(
            amount(stack) > 0
                ? "tooltip.luminancy.bottle_full"
                : "tooltip.luminancy.bottle_empty"));
    if (amount(stack) > 0) {
      double points = energy(stack) / 3d;
      lines.add(Component.translatable("tooltip.luminancy.luminall_bottle",
          points == (int) points ? Integer.toString((int) points) : Double.toString(points)));
    }
  }

  @Override
  public ICapabilityProvider initCapabilities(ItemStack stack, @Nullable CompoundTag nbt) {
    IFluidHandlerItem handler =
        new IFluidHandlerItem() {
          public ItemStack getContainer() {
            return amount(stack) == 0 ? new ItemStack(Items.GLASS_BOTTLE) : stack;
          }

          public int getTanks() {
            return 1;
          }

          public FluidStack getFluidInTank(int tank) {
            return new FluidStack(Luminall.SOURCE.get(), amount(stack));
          }

          public int getTankCapacity(int tank) {
            return stack.hasTag() && stack.getTag().contains("Lumina")
        ? Math.max(0, stack.getTag().getInt("Lumina")) : volume(stack);
          }

          public boolean isFluidValid(int tank, FluidStack fluid) {
            return fluid.getFluid().isSame(Luminall.SOURCE.get());
          }

          public int fill(FluidStack fluid, FluidAction action) {
            if (!isFluidValid(0, fluid) || amount(stack) > 0 || fluid.getAmount() < volume(stack))
              return 0;
            int moved = volume(stack);
            if (action.execute()) setAmount(stack, moved);
            return moved;
          }

          public FluidStack drain(FluidStack fluid, FluidAction action) {
            return isFluidValid(0, fluid) ? drain(fluid.getAmount(), action) : FluidStack.EMPTY;
          }

          public FluidStack drain(int maximum, FluidAction action) {
            int moved = amount(stack);
            if (moved == 0 || maximum < moved) return FluidStack.EMPTY;
            if (action.execute()) setAmount(stack, 0);
            return new FluidStack(Luminall.SOURCE.get(), moved);
          }
        };
    return new ICapabilityProvider() {
      final LazyOptional<IFluidHandlerItem> capability = LazyOptional.of(() -> handler);

      public <T> LazyOptional<T> getCapability(Capability<T> cap, @Nullable Direction side) {
        return cap == ForgeCapabilities.FLUID_HANDLER_ITEM
            ? capability.cast()
            : LazyOptional.empty();
      }
    };
  }
}

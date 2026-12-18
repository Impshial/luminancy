package dev.luminancy;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

public final class OculusItem extends Item {
  OculusItem() { super(new Properties().stacksTo(1)); }

  static BlockHitResult focusedBlock(Player player) {
    var hit = player.pick(player.getBlockReach(), 1, false);
    return hit.getType() == HitResult.Type.BLOCK ? (BlockHitResult) hit : null;
  }

  // Examine interactive blocks before vanilla opens or activates them.
  @Override public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
    var player = context.getPlayer();
    if (player == null || context.getHand() != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
    var hit = focusedBlock(player);
    if (hit == null || !hit.getBlockPos().equals(context.getClickedPos())) return InteractionResult.FAIL;
    return raise(player, hit);
  }

  @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
    var stack = player.getItemInHand(hand);
    if (hand != InteractionHand.MAIN_HAND) return InteractionResultHolder.pass(stack);
    return new InteractionResultHolder<>(raise(player, focusedBlock(player)), stack);
  }

  private InteractionResult raise(Player player, BlockHitResult hit) {
    if (player.isSpectator()) return InteractionResult.FAIL;
    if (player.isUsingItem()) return player.getUseItem().is(this) ? InteractionResult.CONSUME : InteractionResult.FAIL;
    player.startUsingItem(InteractionHand.MAIN_HAND);
    // Raising the lens without a subject is purely visual.
    if (player instanceof ServerPlayer serverPlayer && (hit != null || !player.getOffhandItem().isEmpty()))
      OculusScan.start(serverPlayer, hit);
    return InteractionResult.CONSUME;
  }

  @Override public void initializeClient(java.util.function.Consumer<net.minecraftforge.client.extensions.common.IClientItemExtensions> consumer) {
    consumer.accept(new net.minecraftforge.client.extensions.common.IClientItemExtensions() {
      @Override public net.minecraft.client.model.HumanoidModel.ArmPose getArmPose(LivingEntity entity, InteractionHand hand, ItemStack stack) {
        return hand == InteractionHand.MAIN_HAND && entity.isUsingItem() && entity.getUseItem() == stack
            ? net.minecraft.client.model.HumanoidModel.ArmPose.SPYGLASS : null;
      }
    });
  }

  @Override public int getUseDuration(ItemStack stack) { return 72000; }

  @Override public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int remaining) {
    if (entity instanceof ServerPlayer player) OculusScan.clear(player);
  }
}

package dev.luminancy;

import java.util.List;
import java.util.Objects;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

public final class LuminanceWandItem extends Item {
  /** Additional modes and their controls are supplied by the add-on. */
  public interface Modes {
    boolean isWrench(ItemStack wand);
    InteractionResult useOn(UseOnContext context);
    InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand);
    InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity entity, InteractionHand hand);
    void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag);
  }

  private static Modes modes;

  public static void installModes(Modes extension) {
    modes = Objects.requireNonNull(extension);
  }

  @Override public void verifyTagAfterLoad(net.minecraft.nbt.CompoundTag tag){
    super.verifyTagAfterLoad(tag);
    Lumina.normalize(tag,Rank.fromTag(tag).capacity);
  }

  public LuminanceWandItem() {
    super(new Properties().stacksTo(1));
  }

  @Override
  public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
    return slotChanged || !oldStack.is(this) || !newStack.is(this);
  }

  @Override
  public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
    var player = context.getPlayer();
    if (player == null || !player.getItemInHand(context.getHand()).is(this))
      return InteractionResult.PASS;
    if(context.getHand()==InteractionHand.MAIN_HAND&&!player.isShiftKeyDown()&&Spell.active(stack)!=null)
      return player instanceof ServerPlayer sp?Spell.active(stack).cast(sp):InteractionResult.SUCCESS;
    var level = context.getLevel();
    var pos = context.getClickedPos();
    if (!player.isShiftKeyDown()) {
      if (level.getBlockEntity(pos) instanceof Line line && (modes==null || modes.isWrench(stack)))
        return line.configure(player,context.getClickLocation());
      return InteractionResult.PASS;
    }
    if (context.getClickedFace() == net.minecraft.core.Direction.UP && (level.getBlockState(pos).is(Ritual.PLATFORM.get()) || level.getBlockState(pos).is(Ritual.CORNERSTONE.get())))
      return player instanceof ServerPlayer server ? RitualAreas.get(server.serverLevel()).designate(server,pos)
          : InteractionResult.SUCCESS;
    if (modes != null && !modes.isWrench(stack)) return InteractionResult.PASS;
    if (!EquipmentPickup.supports(level.getBlockState(pos))) return InteractionResult.PASS;
    if (level.isClientSide) return InteractionResult.SUCCESS;
    if (!(player instanceof ServerPlayer server)) return InteractionResult.FAIL;
    var result = EquipmentPickup.pickUp(server, pos, true);
    if (result.consumesAction())
      level.playSound(null, pos, net.minecraft.sounds.SoundEvents.STONE_BUTTON_CLICK_ON,
          net.minecraft.sounds.SoundSource.BLOCKS, 0.7f, 1.1f);
    return result;
  }

  @Override
  public InteractionResult useOn(UseOnContext context) {
    if(context.getHand()==InteractionHand.MAIN_HAND&&context.getPlayer()!=null&&!context.getPlayer().isShiftKeyDown()
        &&Spell.active(context.getItemInHand())!=null)return InteractionResult.PASS;
    return modes == null ? InteractionResult.PASS : modes.useOn(context);
  }

  @Override
  public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity entity, InteractionHand hand) {
    if(hand==InteractionHand.MAIN_HAND&&!player.isShiftKeyDown()&&Spell.active(stack)!=null)
      return player instanceof ServerPlayer sp?Spell.active(stack).cast(sp):InteractionResult.SUCCESS;
    return modes == null ? InteractionResult.PASS : modes.interactLivingEntity(stack, player, entity, hand);
  }

  @Override
  public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
    if(hand==InteractionHand.MAIN_HAND&&!player.isShiftKeyDown()){
      var stack=player.getMainHandItem();var spell=Spell.active(stack);
      if(spell!=null)return new InteractionResultHolder<>(player instanceof ServerPlayer sp?spell.cast(sp):InteractionResult.SUCCESS,stack);
    }
    return modes == null ? super.use(level, player, hand) : modes.use(level, player, hand);
  }

  @Override public Component getName(ItemStack stack){
    return Component.translatable("item.luminancy.luminance_wand."+Rank.of(stack).id());
  }
  @Override
  public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
    lines.add(Component.literal(Lumina.formatThirds(Lumina.charge(stack)+Lumina.fraction(stack))+" / "+Lumina.capacity(stack)+" Lumina"));
    if(Spell.active(stack)!=null)lines.add(Spell.active(stack).title());
    if (modes != null) modes.appendHoverText(stack, level, lines, flag);
    if (modes == null || modes.isWrench(stack)) lines.add(Component.translatable("tooltip.luminancy.wand.pickup"));
  }
}

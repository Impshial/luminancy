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

  public static boolean wrench(ItemStack stack) {
    return stack.getItem() instanceof LuminanceWandItem && (modes==null || modes.isWrench(stack));
  }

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
    var level = context.getLevel();
    var pos = context.getClickedPos();
    if (!player.isShiftKeyDown()) {
      if(context.getHand()==InteractionHand.MAIN_HAND&&level.getBlockState(pos).is(net.minecraft.world.level.block.Blocks.CHEST)
          &&Spell.active(Spell.accessible(player,stack))==Spell.LUGGAGE)
        return player instanceof ServerPlayer p?Spell.LUGGAGE.cast(p):InteractionResult.SUCCESS;
      if (level.getBlockEntity(pos) instanceof Line line && wrench(stack))
        return line.configure(player,context.getClickLocation(),context.getClickedFace());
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
    if (result.consumesAction()) {
      GuideProgress.mark(server,"pack");
      level.playSound(null, pos, net.minecraft.sounds.SoundEvents.STONE_BUTTON_CLICK_ON,
          net.minecraft.sounds.SoundSource.BLOCKS, 0.7f, 1.1f);
    }
    return result;
  }

  @Override
  public InteractionResult useOn(UseOnContext context) {
    // Forge invokes useOn only after the block has declined the click. Consume the
    // client prediction here even for a server-only menu to suppress the air retry.
    var player=context.getPlayer();
    if (modes!=null) {
      var result=modes.useOn(context);
      if (result!=InteractionResult.PASS) return result;
    }
    if (context.getHand()!=InteractionHand.MAIN_HAND || player==null || player.isShiftKeyDown())
      return InteractionResult.PASS;
    var spell=Spell.active(Spell.accessible(player,player.getMainHandItem()));
    if (spell==null) return InteractionResult.PASS;
    invoke(player,spell);
    return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
  }

  @Override
  public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity entity, InteractionHand hand) {
    if (modes!=null) {
      var result=modes.interactLivingEntity(stack,player,entity,hand);
      if (result!=InteractionResult.PASS) return result;
    }
    var active=Spell.active(Spell.accessible(player,stack));
    if(hand==InteractionHand.MAIN_HAND&&!player.isShiftKeyDown()&&active!=null)
      return invoke(player,active);
    return InteractionResult.PASS;
  }

  @Override
  public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
    if(hand==InteractionHand.MAIN_HAND&&!player.isShiftKeyDown()){
      var stack=player.getMainHandItem();var spell=Spell.active(Spell.accessible(player,stack));
      if(spell!=null){
        if(player.containerMenu!=player.inventoryMenu)return InteractionResultHolder.fail(stack);
        return new InteractionResultHolder<>(invoke(player,spell),stack);
      }
    }
    return modes == null ? super.use(level, player, hand) : modes.use(level, player, hand);
  }

  private InteractionResult invoke(Player player,Spell spell){
    if(player.containerMenu!=player.inventoryMenu)return InteractionResult.FAIL;
    var result=player instanceof ServerPlayer sp?spell.cast(sp):InteractionResult.SUCCESS;
    if(spell==Spell.MAGIC_MISSILE&&result.consumesAction())player.startUsingItem(InteractionHand.MAIN_HAND);
    return result;
  }
  @Override public int getUseDuration(ItemStack stack){return 72000;}
  @Override public boolean canContinueUsing(ItemStack oldStack,ItemStack newStack){
    // Permit a charge sync during sustained fire, but never continue onto a different wand.
    return oldStack.is(this)&&newStack.is(this)&&Spell.identity(oldStack).equals(Spell.identity(newStack))
        &&Spell.active(oldStack)==Spell.MAGIC_MISSILE&&Spell.active(newStack)==Spell.MAGIC_MISSILE;
  }
  @Override public void onUseTick(Level level,LivingEntity entity,ItemStack stack,int left){
    if(!(entity instanceof Player p))return;
    if(stack!=p.getMainHandItem()||Spell.active(Spell.accessible(p,stack))!=Spell.MAGIC_MISSILE){p.stopUsingItem();return;}
    if(entity instanceof ServerPlayer sp&&left<72000&&left%10==0&&!Spell.MAGIC_MISSILE.cast(sp).consumesAction())p.stopUsingItem();
  }
  @Override public Component getName(ItemStack stack){
    return Component.translatable("item.luminancy.luminance_wand."+Rank.of(stack).id());
  }
  @Override
  public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
    lines.add(Component.literal(Lumina.formatThirds(Lumina.charge(stack)+Lumina.fraction(stack))+" / "+Lumina.capacity(stack)+" Lumina"));
    var active=Spell.active(Spell.accessible(null,stack));
    if(active!=null)lines.add(active.title());
    var parts=WandParts.of(stack);
    for(int i=0;i<4;i++)lines.add(Component.literal("  ").append(parts.part(i).getHoverName())
        .withStyle(net.minecraft.ChatFormatting.GRAY));
    if (modes != null) modes.appendHoverText(stack, level, lines, flag);
    if (modes == null || modes.isWrench(stack)) lines.add(Component.translatable("tooltip.luminancy.wand.pickup"));
  }
}

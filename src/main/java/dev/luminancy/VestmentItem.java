package dev.luminancy;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

public final class VestmentItem extends ArmorItem {
  private static final String LENS = "OculusLens";

  private enum Cloth implements ArmorMaterial {
    INSTANCE;
    public int getDurabilityForType(Type type) { return 0; }
    public int getDefenseForType(Type type) { return 0; }
    public int getEnchantmentValue() { return 0; }
    public SoundEvent getEquipSound() { return SoundEvents.ARMOR_EQUIP_LEATHER; }
    public Ingredient getRepairIngredient() { return Ingredient.EMPTY; }
    public String getName() { return "luminancy:vestments"; }
    public float getToughness() { return 0; }
    public float getKnockbackResistance() { return 0; }
  }

  VestmentItem(Type type) {
    super(Cloth.INSTANCE, type, new Properties().stacksTo(1));
  }

  @Override public Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot) {
    return ImmutableMultimap.of();
  }

  @Override public boolean isEnchantable(ItemStack stack) { return false; }
  @Override public boolean isBookEnchantable(ItemStack stack, ItemStack book) { return false; }
  @Override public String getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot slot, String type) {
    return "luminancy:textures/models/armor/vestments.png";
  }

  @Override public void initializeClient(Consumer<IClientItemExtensions> consumer) {
    consumer.accept(dev.luminancy.client.VestmentModel.EXTENSION);
  }

  public static boolean hasLens(ItemStack hat) {
    if (!hat.is(Luminancy.HAT.get())) return false;
    var lens = hat.getTagElement(LENS);
    return lens != null && lens.getByte("Count") == 1 && "luminancy:oculus_lens".equals(lens.getString("id"));
  }

  @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
    if (getType() != Type.HELMET || hand != InteractionHand.MAIN_HAND || !player.isShiftKeyDown())
      return super.use(level, player, hand);
    var hat = player.getMainHandItem();
    var lens = player.getOffhandItem();
    boolean remove = hasLens(hat);
    if (!remove && !lens.is(Luminancy.OCULUS_LENS.get())) {
      player.displayClientMessage(Component.translatable("luminancy.hat.install"), true);
      return InteractionResultHolder.fail(hat);
    }
    if (!level.isClientSide) {
      if (remove) {
        var stored = ItemStack.of(hat.getTagElement(LENS));
        hat.removeTagKey(LENS);
        if (lens.isEmpty()) player.setItemInHand(InteractionHand.OFF_HAND, stored);
        else player.getInventory().placeItemBackInInventory(stored);
      } else {
        hat.getOrCreateTag().put(LENS, lens.split(1).save(new CompoundTag()));
      }
      player.displayClientMessage(Component.translatable(remove ? "luminancy.hat.removed" : "luminancy.hat.installed"), true);
      level.playSound(null, player.blockPosition(), SoundEvents.SPYGLASS_USE, SoundSource.PLAYERS, .6f, remove ? .8f : 1.2f);
    }
    return InteractionResultHolder.sidedSuccess(hat, level.isClientSide);
  }

  @Override public Component getName(ItemStack stack){
    return Component.translatable(getDescriptionId()+"."+Rank.of(stack).id());
  }
  @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
    lines.add(Component.translatable("luminancy.vestments").withStyle(ChatFormatting.DARK_GREEN));
    if (getType() != Type.HELMET) return;
    if (hasLens(stack)) {
      lines.add(Component.translatable("luminancy.hat.installed").withStyle(ChatFormatting.LIGHT_PURPLE));
      lines.add(Component.translatable("luminancy.hat.toggle", Component.keybind("key.luminancy.hat_lens")).withStyle(ChatFormatting.GRAY));
      lines.add(Component.translatable("luminancy.hat.remove").withStyle(ChatFormatting.GRAY));
    } else lines.add(Component.translatable("luminancy.hat.install").withStyle(ChatFormatting.GRAY));
  }
}

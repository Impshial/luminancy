package dev.luminancy;

import com.google.gson.JsonObject;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.crafting.*;

public final class MortarItem extends BlockItem {
  MortarItem() {
    super(Luminancy.MORTAR.get(), new Properties().durability(256).setNoRepair());
  }

  static boolean usable(ItemStack stack) {
    return stack != null && stack.getItem() instanceof MortarItem && stack.getCount() == 1
        && stack.getDamageValue() < stack.getMaxDamage();
  }

  @Override public boolean hasCraftingRemainingItem(ItemStack stack) {
    return usable(stack) && stack.getDamageValue() + 1 < stack.getMaxDamage();
  }

  @Override public ItemStack getCraftingRemainingItem(ItemStack stack) {
    if (!hasCraftingRemainingItem(stack)) return ItemStack.EMPTY;
    ItemStack next = stack.copy();
    next.setDamageValue(stack.getDamageValue() + 1);
    return next;
  }

  @Override protected boolean updateCustomBlockEntityTag(BlockPos pos, Level level, Player player,
                                                        ItemStack stack, BlockState state) {
    // The placed tool is the source of truth. Never import a nested block inventory.
    return false;
  }

  /** The recipe book normally ignores damaged and named tools, even when a recipe returns them. */
  public static boolean accountForBook(StackedContents contents, ItemStack stack) {
    if (!(stack.getItem() instanceof MortarItem)) return false;
    if (usable(stack)) contents.accountStack(stack);
    return true;
  }

  public static int findForBook(int vanilla, Inventory inventory, ItemStack example) {
    if (vanilla < 0 && example.getItem() instanceof MortarItem) {
      for (int i=0; i<inventory.items.size(); i++) if (usable(inventory.items.get(i))) return i;
    }
    return vanilla;
  }

  static final class Usable extends AbstractIngredient {
    static final IIngredientSerializer<Usable> SERIALIZER = new IIngredientSerializer<>() {
      public Usable parse(JsonObject json) { return new Usable(); }
      public Usable parse(FriendlyByteBuf buffer) { return new Usable(); }
      public void write(FriendlyByteBuf buffer, Usable ingredient) {}
    };
    Usable() {
      super(Stream.of(new Ingredient.ItemValue(new ItemStack(Luminancy.MORTAR_ITEM.get()))));
    }
    @Override public boolean test(ItemStack stack) { return usable(stack); }
    @Override public boolean isSimple() { return false; }
    @Override public IIngredientSerializer<Usable> getSerializer() { return SERIALIZER; }
    @Override public JsonObject toJson() {
      var json = new JsonObject();
      json.addProperty("type","luminancy:usable_mortar");
      return json;
    }
  }
}

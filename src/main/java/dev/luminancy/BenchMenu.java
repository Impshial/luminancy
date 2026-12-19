package dev.luminancy;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

/** A personal crafting session, like a vanilla crafting table. Neither half stores inventory. */
public final class BenchMenu extends AbstractContainerMenu {
  public static final int OUTPUT = 6, CRAFT = 4;
  public static final int WIDTH = 294, HEIGHT = 238, DIVIDER = 144;
  private final SimpleContainer work = new SimpleContainer(7);
  private final DataSlot selection = DataSlot.standalone();
  private final BlockPos left;

  public BenchMenu(int id, Inventory inv, FriendlyByteBuf buf) { this(id, inv, buf.readBlockPos()); }
  BenchMenu(int id, Inventory inv, BlockPos left) {
    super(VestmentsBench.MENU.get(), id);
    this.left = left.immutable();
    addDataSlot(selection);
    for (int i = 0; i < OUTPUT; i++) {
      final int index = i;
      addSlot(new Slot(work, i, i < 2 ? 178 + i * 28 : 262, i < 2 ? 30 : 48 + 18 * (i - 2)) {
        @Override public boolean isActive() { return index < 2 + garment().rows.size(); }
        @Override public boolean mayPlace(ItemStack stack) {
          return isActive() && (index < 2 ? garment().accepts(stack) : Fabric.infusedColor(stack) != null);
        }
      });
    }
    addSlot(new Slot(work, OUTPUT, 249, 123) {
      @Override public boolean mayPlace(ItemStack stack) { return false; }
    });
    for (int i = 0; i < 27; i++)
      addSlot(new Slot(inv, i + 9, 67 + i % 9 * 18, 157 + i / 9 * 18));
    for (int i = 0; i < 9; i++) addSlot(new Slot(inv, i, 67 + i * 18, 215));
  }

  public Garment garment() { return Garment.values()[selection.get()]; }
  public ItemStack preview() { return garment().preview(work); }
  public boolean ready() { return work.getItem(OUTPUT).isEmpty() && garment().payment(work) != null; }

  @Override public boolean stillValid(Player p) { return VestmentsBench.inReach(p, left); }

  @Override public boolean clickMenuButton(Player p, int button) {
    if (p.level().isClientSide || p.isSpectator() || !stillValid(p)) return false;
    if (button >= 0 && button < Garment.values().length) {
      if (selection.get() == button) return false;
      // Return inputs before remapping any rows. Paid output remains available.
      for (int i = 0; i < OUTPUT; i++) {
        var stack = work.removeItemNoUpdate(i);
        if (!stack.isEmpty()) p.getInventory().placeItemBackInInventory(stack);
      }
      selection.set(button);
    } else if (button == CRAFT && work.getItem(OUTPUT).isEmpty()) {
      int[] costs = garment().payment(work);
      if (costs == null) return false;
      var result = preview();
      for (int i = 0; i < costs.length; i++)
        if (costs[i] > 0) work.removeItem(i, costs[i]);
      work.setItem(OUTPUT, result);
    } else return false;
    broadcastChanges();
    return true;
  }

  @Override public void clicked(int index, int button, ClickType type, Player player) {
    if (!stillValid(player) || (index >= 0 && index < OUTPUT && !slots.get(index).isActive())) return;
    super.clicked(index, button, type, player);
  }

  @Override public ItemStack quickMoveStack(Player player, int index) {
    if (!stillValid(player) || index < 0 || index >= slots.size()) return ItemStack.EMPTY;
    var slot = slots.get(index);
    if (!slot.isActive() || !slot.hasItem()) return ItemStack.EMPTY;
    var source = slot.getItem();
    var original = source.copy();
    if (index <= OUTPUT) {
      if (!moveItemStackTo(source, OUTPUT + 1, slots.size(), true)) return ItemStack.EMPTY;
    } else {
      boolean cloth = Fabric.infusedColor(source) != null;
      if (!cloth && !garment().accepts(source)) return ItemStack.EMPTY;
      if (!moveItemStackTo(source, cloth ? 2 : 0, cloth ? 2 + garment().rows.size() : 2, false))
        return ItemStack.EMPTY;
    }
    if (source.isEmpty()) slot.set(ItemStack.EMPTY);
    else slot.setChanged();
    slot.onTake(player, source);
    return original;
  }

  @Override public void removed(Player player) {
    super.removed(player);
    if (!player.level().isClientSide) clearContainer(player, work);
  }
}

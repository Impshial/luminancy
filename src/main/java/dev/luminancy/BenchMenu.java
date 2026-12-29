package dev.luminancy;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

/** A personal crafting session, like a vanilla crafting table. Neither half stores inventory. */
public final class BenchMenu extends AbstractContainerMenu {
  public static final int OUTPUT = 6, CRAFT = 4, UPGRADE = 5;
  public static final int WIDTH = StationMenu.WIDTH, HEIGHT = StationMenu.HEIGHT, DIVIDER = StationMenu.SPLIT;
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
      addSlot(new Slot(work, i, i < 2 ? 238 + i * 28 : 286, i < 2 ? 26 : 48 + 18 * (i - 2)) {
        @Override public boolean isActive() { return upgrading()?index<3:index < 2 + garment().rows.size(); }
        @Override public boolean mayPlace(ItemStack stack) {
          if(upgrading())return switch(index){
            case 0->stack.getItem() instanceof VestmentItem;
            case 1->Magic.THREAD.values().stream().anyMatch(t->stack.is(t.get()));
            case 2->stack.is(Luminancy.LUMINA_CORE.get());
            default->false;
          };
          return isActive() && (index < 2 ? garment().accepts(stack) : Fabric.infusedColor(stack) != null);
        }
      });
    }
    addSlot(new Slot(work, OUTPUT, 273, 123) {
      @Override public boolean mayPlace(ItemStack stack) { return false; }
    });
    for (int i = 0; i < 27; i++)
      addSlot(new Slot(inv, i + 9, 79 + i % 9 * 18, 158 + i / 9 * 18));
    for (int i = 0; i < 9; i++) addSlot(new Slot(inv, i, 79 + i * 18, 216));
  }

  public boolean upgrading(){return selection.get()==UPGRADE;}
  public Garment garment(){
    if(!upgrading())return Garment.values()[selection.get()];
    for(var g:Garment.values())if(work.getItem(0).is(g.item()))return g;
    return Garment.HAT;
  }
  public int threads(){return switch(garment()){case HAT->3;case ROBES->5;default->2;};}
  public int cores(){return garment()==Garment.ROBES?2:1;}
  public Rank rank(){return Rank.of(work.getItem(0));}
  private int[] payment(){
    if(!upgrading())return garment().payment(work);
    return rank()!=Rank.MASTER&&work.getItem(0).is(garment().item())&&work.getItem(0).getCount()==1
        &&work.getItem(1).is(Magic.THREAD.get(rank().next()).get())&&work.getItem(1).getCount()>=threads()
        &&work.getItem(2).is(Luminancy.LUMINA_CORE.get())&&work.getItem(2).getCount()>=cores()
        ?new int[]{1,threads(),cores()}:null;
  }
  public ItemStack preview() { return upgrading()?rank().next().apply(work.getItem(0)):garment().preview(work); }
  public boolean ready() { return work.getItem(OUTPUT).isEmpty() && payment() != null; }

  @Override public boolean stillValid(Player p) { return VestmentsBench.inReach(p, left); }

  @Override public boolean clickMenuButton(Player p, int button) {
    if (p.level().isClientSide || p.isSpectator() || !stillValid(p)) return false;
    if (button==UPGRADE || button >= 0 && button < Garment.values().length) {
      if (selection.get() == button) return false;
      // Return inputs before remapping any rows. Paid output remains available.
      for (int i = 0; i < OUTPUT; i++) {
        var stack = work.removeItemNoUpdate(i);
        if (!stack.isEmpty()) p.getInventory().placeItemBackInInventory(stack);
      }
      selection.set(button);
    } else if (button == CRAFT && work.getItem(OUTPUT).isEmpty()) {
      int[] costs = payment();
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
    } else if(upgrading()){
      if(!moveItemStackTo(source,0,3,false))return ItemStack.EMPTY;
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

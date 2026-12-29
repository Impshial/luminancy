package dev.luminancy;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.util.FakePlayer;

/** Charge belongs exclusively to a wand. All transfers run on the server thread. */
public final class Lumina {
  public static int capacity(ItemStack s){return Rank.of(s).capacity;}
  static void normalize(net.minecraft.nbt.CompoundTag n,int capacity){
    int thirds=Math.max(0,Math.min(capacity*3,n.getInt(CHARGE)));
    if(thirds==0)n.remove(CHARGE);else n.putInt(CHARGE,thirds);
    double fraction=n.getDouble(FRACTION);
    if(thirds==capacity*3||!(fraction>0&&fraction<1))n.remove(FRACTION);
  }
  private static int maxThirds(ItemStack s){return 3*capacity(s);}
  static void clampStored(ItemStack s){
    if(!wand(s)||!s.hasTag())return;
    normalize(s.getTag(),capacity(s));
  }
  private static final String CHARGE = "LuminaThirds", FRACTION = "LuminaFraction";

  private Lumina() {}

  private static boolean wand(ItemStack stack) {
    return stack.getCount() == 1 && stack.is(Luminancy.LUMINANCE_WAND.get());
  }

  static boolean eligible(Player player) {
    return player.isAlive() && !player.isSpectator() && !(player instanceof FakePlayer);
  }

  public static ItemStack selected(Player player) {
    int slot = player.getInventory().selected;
    if (slot < 0 || slot >= 9 || !eligible(player)) return ItemStack.EMPTY;
    ItemStack held = player.getInventory().items.get(slot);
    return wand(held) ? held : ItemStack.EMPTY;
  }

  public static int charge(ItemStack stack) {
    if (!wand(stack) || !stack.hasTag()) return 0;
    return Math.max(0, Math.min(maxThirds(stack), stack.getTag().getInt(CHARGE)));
  }

  // Older wands can carry fractional thirds.
  public static double fraction(ItemStack stack) {
    if (!wand(stack) || !stack.hasTag() || charge(stack) == maxThirds(stack)) return 0;
    double f = stack.getTag().getDouble(FRACTION);
    return f > 0 && f < 1 ? f : 0;
  }

  static int wholeThirdsFree(int max,int thirds, double fraction) {
    return max - thirds - (fraction > 0 ? 1 : 0);
  }

  private static int room(ItemStack stack) {
    return wholeThirdsFree(maxThirds(stack),charge(stack), fraction(stack));
  }

  static boolean fits(int max,int thirds, double fraction, double required) {
    if (!(required > 0 && required <= max)) return false;
    // Compare the fractional part separately to avoid rounding a nearly full wand up.
    int remaining = max - thirds - (int) required;
    return remaining >= fraction + (required - (int) required);
  }

  public static int balance(Player player) {
    return charge(selected(player)) / 3;
  }

  public static int remainder(Player player) {
    return charge(selected(player)) % 3;
  }

  public static long thirds(Player player) {
    return charge(selected(player));
  }

  public static String format(int points, int remainder) {
    return formatThirds(points * 3.0 + remainder);
  }

  /** Round only the display. Storage and transfers retain every third. */
  public static String formatThirds(double thirds) {
    return Long.toString(Math.round(thirds / 3.0));
  }

  private static void store(ServerPlayer player, ItemStack stack, int thirds, double fraction,
      boolean gain) {
    writeCharge(stack, thirds, fraction);
    sync(player, stack, gain);
  }

  static void setWholeCharge(ItemStack wand,int amount) {
    if (!wand(wand) || amount<0 || amount>capacity(wand)) throw new IllegalArgumentException("Invalid wand charge");
    writeCharge(wand,amount*3,0);
  }

  private static void writeCharge(ItemStack stack, int thirds, double fraction) {
    if (thirds < 0 || thirds > maxThirds(stack) || !(fraction >= 0 && fraction < 1)
        || (thirds == maxThirds(stack) && fraction != 0)) throw new IllegalArgumentException("Wand charge");
    var tag = stack.getOrCreateTag();
    if (thirds == 0) tag.remove(CHARGE);
    else tag.putInt(CHARGE, thirds);
    if (fraction == 0) tag.remove(FRACTION);
    else tag.putDouble(FRACTION, fraction);
    if (tag.isEmpty()) stack.setTag(null);
  }

  private static void sync(ServerPlayer player, ItemStack stack, boolean gain) {
    player.getInventory().setChanged();
    // Vanilla menu sync sends the actual changed slot, even with another tool equipped.
    player.containerMenu.broadcastChanges();
    if (gain && stack == selected(player) && player.containerMenu == player.inventoryMenu)
      LuminaNetwork.pulse(player, player.getInventory().selected);
  }

  /** Compatibility methods intentionally operate on just the selected wand. */
  public static long addThirds(ServerPlayer player, long amount) {
    ItemStack stack = selected(player);
    if (stack.isEmpty()) return 0;
    int old = charge(stack);
    int delta = (int) Math.max(-old, Math.min(amount, room(stack)));
    if (delta != 0) store(player, stack, old + delta, fraction(stack), delta > 0);
    return delta;
  }

  public static int add(ServerPlayer player, int amount) {
    ItemStack stack = selected(player);
    if (stack.isEmpty()) return 0;
    int delta = Math.max(-(charge(stack) / 3), Math.min(amount, room(stack) / 3));
    return (int) (addThirds(player, delta * 3L) / 3);
  }

  public static boolean spend(ServerPlayer player, int amount) {
    if (amount < 0 || balance(player) < amount) return false;
    return add(player, -amount) == -amount;
  }

  public static void clear(ServerPlayer player) {
    ItemStack stack = selected(player);
    if (!stack.isEmpty()) store(player, stack, 0, 0, false);
  }

  /** Selected slot first, then slot order. Never include armor, offhand or backpack. */
  private static ItemStack recipient(ServerPlayer player, double required) {
    if (!eligible(player)) return ItemStack.EMPTY;
    var inventory = player.getInventory();
    for (int i = -1; i < 9; i++) {
      if (i == inventory.selected) continue;
      int slot = i < 0 ? inventory.selected : i;
      if (slot < 0 || slot >= 9) continue;
      ItemStack stack = inventory.items.get(slot);
      if (wand(stack) && fits(maxThirds(stack),charge(stack), fraction(stack), required)) return stack;
    }
    return ItemStack.EMPTY;
  }

  static boolean canCollect(ServerPlayer player) {
    return !recipient(player, 1).isEmpty();
  }

  static int collect(ServerPlayer player, long offered) {
    ItemStack stack = recipient(player, 1);
    if (stack.isEmpty() || offered <= 0) return 0;
    int moved = (int) Math.min(offered, room(stack));
    if (moved > 0) store(player, stack, charge(stack) + moved, fraction(stack), true);
    return moved;
  }

  static int wholeMillibuckets(int capacity,int thirds,double fraction) {
    return Math.max(0,wholeThirdsFree(3*capacity,thirds,fraction)/3);
  }

  /** Credit only complete mB actually withdrawn from this source. Null owner means on the stand. */
  static boolean draw(ItemStack wand, LuminallTankBlockEntity source, ServerPlayer owner) {
    if (!wand(wand) || source.getLevel()==null || source.getLevel().isClientSide || source.isRemoved()
        || owner!=null && (selected(owner)!=wand || source.creative && !owner.isCreative())) return false;
    int wanted = wholeMillibuckets(capacity(wand),charge(wand),fraction(wand));
    if (wanted<=0) return false;
    var taken = source.tank.drain(new net.minecraftforge.fluids.FluidStack(Luminall.SOURCE.get(),wanted),
        net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
    if (taken.isEmpty()) return false;
    writeCharge(wand, charge(wand)+3*taken.getAmount(), fraction(wand));
    if (owner!=null) sync(owner,wand,true);
    return true;
  }
}

package dev.luminancy;

import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;

public class OpticMountItem extends BlockItem {
  private static final String[] PLACEMENT_KEYS = {
      "Operator", "OpticStep16", "OpticSelection", "Heading", "MirrorStep", "NorthAtEnd",
      "Simulate", "Parts", "Tank", "Spectra", "Units", "x", "y", "z"
  };

  OpticMountItem(Block block){super(block,new Properties());}
  public static int packedLens(ItemStack stack){
    var tag=BlockItem.getBlockEntityData(stack);if(tag==null)return 0;
    var slots=tag.getCompound("Parts").getList("Items",net.minecraft.nbt.Tag.TAG_COMPOUND);
    for(int i=0;i<slots.size();i++){
      var slot=slots.getCompound(i);if(slot.getInt("Slot")!=0)continue;
      var color=Optics.lens(ItemStack.of(slot));return color==null?0:color==Optics.Color.WHITE?8:color.ordinal();
    }
    return 0;
  }
  @Override public int getMaxStackSize(ItemStack stack){
    var data = getBlockEntityData(stack);
    return data != null && carriesContents(data) ? 1 : super.getMaxStackSize(stack);
  }

  private boolean carriesContents(CompoundTag data) {
    return switch (((OpticBlock)getBlock()).kind) {
      case RESONATOR -> data.getCompound("Tank").getInt("Amount") > 0 || hasParts(data);
      case SPLITTER -> hasParts(data);
      case SPECTRA_COLLECTOR -> data.getInt("Units") > 0;
      case MIRROR -> false;
    };
  }

  private static boolean hasParts(CompoundTag data) {
    var parts = data.getCompound("Parts").getList("Items", Tag.TAG_COMPOUND);
    // ItemStackHandler serializes only occupied slots.
    return !parts.isEmpty();
  }

  // Called on wand pickup and after loading a saved stack, including stacks in containers.
  public static void normalizePackedStack(ItemStack stack) {
    if (!(stack.getItem() instanceof OpticMountItem item)) return;
    var data = getBlockEntityData(stack);
    if (data == null || item.carriesContents(data)) return;
    var clean = data.copy();
    for (String key : PLACEMENT_KEYS) clean.remove(key);
    for (String key : new String[]{"ForgeData", "ForgeCaps"}) {
      if (clean.contains(key, Tag.TAG_COMPOUND) && clean.getCompound(key).isEmpty()) clean.remove(key);
    }
    boolean plain = clean.isEmpty() || clean.size() == 1 && clean.contains("id");
    if (!plain && clean.size() == data.size()) return;
    // Preserve item names and add-on data. A plain device must have the same null tag as a crafted one.
    var tag = stack.getTag().copy();
    if (plain) tag.remove("BlockEntityTag");
    else tag.put("BlockEntityTag", clean);
    stack.setTag(tag.isEmpty() ? null : tag);
  }

  @Override public void readShareTag(ItemStack stack, @javax.annotation.Nullable CompoundTag tag) {
    super.readShareTag(stack, tag);
    normalizePackedStack(stack);
  }

  @Override public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
    super.inventoryTick(stack, level, entity, slot, selected);
    if (stack.getCount() <= 1 || !(entity instanceof ServerPlayer player) || stack.getMaxStackSize() != 1) return;
    // Older versions allowed identical equipped optics to merge. Keep every copy even in a full inventory.
    var inventory = player.getInventory();
    while (stack.getCount() > 1) {
      int free = inventory.getFreeSlot();
      if (free < 0) break;
      inventory.setItem(free, stack.split(1));
      inventory.setChanged();
    }
  }
  @Override protected net.minecraft.sounds.SoundEvent getPlaceSound(net.minecraft.world.level.block.state.BlockState state, net.minecraft.world.level.Level level, net.minecraft.core.BlockPos pos, net.minecraft.world.entity.player.Player player) {
    return net.minecraft.sounds.SoundEvents.STONE_BUTTON_CLICK_ON;
  }
  @Override public InteractionResult useOn(UseOnContext c){
    var w=c.getLevel();var p=c.getClickedPos();
    if(!w.getBlockState(p).is(Optics.PLATFORM.get()))return super.useOn(c);
    if(!PlatformSample.top(p,new BlockHitResult(c.getClickLocation(),c.getClickedFace(),p,false))
        ||!w.isEmptyBlock(p.above())||w.getBlockEntity(p) instanceof PlatformSample s&&!s.stack().isEmpty()
        ||ExtractionCycles.locked(w,p))return InteractionResult.FAIL;
    if(c.getPlayer() instanceof ServerPlayer sp&&(!sp.canReach(p,0)||!sp.mayBuild()||!w.mayInteract(sp,p.above())
        ||!LuminaHooks.get().canProcess(sp.serverLevel(),p,sp.getUUID())))return InteractionResult.FAIL;
    if(w.isClientSide)return InteractionResult.SUCCESS;
    // No predicted placement. Vanilla sends the mechanical placement sound to observers.
    var result = place(BlockPlaceContext.at(new BlockPlaceContext(c),p.above(),Direction.UP));
    if (result.consumesAction() && c.getPlayer() instanceof ServerPlayer player)
      player.playNotifySound(net.minecraft.sounds.SoundEvents.STONE_BUTTON_CLICK_ON, net.minecraft.sounds.SoundSource.BLOCKS, 1f, .8f);
    return result;
  }
}

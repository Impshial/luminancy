package dev.luminancy;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Resolve both directions against the current recipe manager, including data pack changes. */
@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID)
public final class Compression {
  @SubscribeEvent public static void pickup(PlayerEvent.ItemPickupEvent event){
    if(event.getEntity() instanceof ServerPlayer p && p.isHolding(Imbuement.COMPRESSION::installed))
      pack(p,event.getStack());
  }
  private static ItemStack craft(ServerPlayer p,ItemStack ingredient,int side){
    var grid=new TransientCraftingContainer(p.inventoryMenu,side,side);
    for(int i=0;i<side*side;i++)grid.setItem(i,ingredient.copyWithCount(1));
    var w=p.serverLevel();
    var match=w.getRecipeManager().getRecipeFor(RecipeType.CRAFTING,grid,w).orElse(null);
    if(match==null || match.isSpecial() || match.getIngredients().size()!=side*side
        || match.getRemainingItems(grid).stream().anyMatch(i->!i.isEmpty()))return ItemStack.EMPTY;
    return match.assemble(grid,w.registryAccess());
  }
  static void pack(ServerPlayer p,ItemStack item){
    if(item.isEmpty() || item.hasTag() || item.getMaxStackSize()<4)return;
    Inventory inv=p.getInventory();
    int total=0;
    for(var slot:inv.items)if(ItemStack.isSameItemSameTags(item,slot))total+=slot.getCount();
    for(int side=3;side>=2;side--){
      int group=side*side;
      if(total<group)continue;
      var block=craft(p,item,side);
      if(!(block.getItem() instanceof BlockItem) || block.getCount()!=1 || block.hasTag())continue;
      var unpacked=craft(p,block,1);
      if(unpacked.getCount()!=group || !ItemStack.isSameItemSameTags(item,unpacked))continue;
      while(total>=group && packOne(inv,item,block,group))total-=group;
      return;
    }
  }
  private static boolean packOne(Inventory inv,ItemStack item,ItemStack block,int group){
    int room=-1,smallest=-1;
    for(int i=0;i<inv.items.size();i++){
      var slot=inv.items.get(i);
      if(slot.isEmpty() || ItemStack.isSameItemSameTags(slot,block) && slot.getCount()<slot.getMaxStackSize())room=i;
      if(ItemStack.isSameItemSameTags(slot,item) && slot.getCount()<=group)smallest=i;
    }
    // A group can free its own destination slot even in an otherwise full inventory.
    if(room<0 && smallest<0)return false;
    if(room<0){
      room=smallest;
      group-=inv.getItem(room).getCount();
      inv.setItem(room,ItemStack.EMPTY);
    }
    for(var slot:inv.items)if(group>0 && ItemStack.isSameItemSameTags(slot,item)){
      int n=Math.min(group,slot.getCount());slot.shrink(n);group-=n;
    }
    if(inv.getItem(room).isEmpty())inv.setItem(room,block.copy());
    else inv.getItem(room).grow(1);
    inv.setChanged();
    return true;
  }
}

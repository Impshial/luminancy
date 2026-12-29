package dev.luminancy;

import java.util.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraftforge.common.ForgeHooks;

public final class ArtisanMenu extends AbstractContainerMenu {
  private static final int VIAL=10, INVENTORY=11, END=47;
  private final Player owner;
  private final ArtisanBench machine;
  private final DataSlot fluid;
  private final CraftingContainer grid=new TransientCraftingContainer(this,3,3);
  private final ResultContainer result=new ResultContainer();
  private ArtisanRecipe special;
  private boolean crafting,closed;

  public ArtisanMenu(int id,Inventory inv,FriendlyByteBuf b){
    this(id,inv,inv.player.level().getBlockEntity(b.readBlockPos()) instanceof ArtisanBench a?a:null);
  }
  ArtisanMenu(int id,Inventory inv,ArtisanBench bench){
    super(Industry.ARTISAN_MENU.get(),id);
    owner=inv.player;machine=bench;
    fluid=addDataSlot(DataSlot.standalone());
    addSlot(new ResultSlot(owner,grid,result,0,258,57){
      @Override public boolean mayPickup(Player player){
        return player.level().isClientSide || current(player);
      }
      @Override public void onTake(Player player,ItemStack stack){
        crafting=true;
        try{
          if(special==null){
            super.onTake(player,stack); // Includes Forge crafting events and modded remainders.
          }else{
            if(player instanceof net.minecraft.server.level.ServerPlayer server){
              machine.pay(special);
              GuideProgress.mark(server,"special");
            }
            checkTakeAchievements(stack);
            consumeSpecial(player,special);
          }
        }finally{crafting=false;}
        refresh();
      }
    });
    for(int i=0;i<9;i++)addSlot(new Slot(grid,i,62+18*(i%3),39+18*(i/3)));
    Container socket=bench!=null&&!owner.level().isClientSide?bench.vial:new SimpleContainer(1);
    addSlot(new Slot(socket,0,156,57){
      @Override public boolean mayPlace(ItemStack s){return s.is(SpectraEquipment.VIAL.get());}
      @Override public int getMaxStackSize(){return 1;}
      @Override public void setChanged(){super.setChanged();refresh();}
    });
    for(int i=0;i<27;i++)addSlot(new Slot(inv,9+i,79+i%9*18,158+i/9*18));
    for(int i=0;i<9;i++)addSlot(new Slot(inv,i,79+i*18,216));
  }
  public int fluid(){return fluid.get();}
  public SpectraContents contents(){return SpectraContents.of(slots.get(VIAL).getItem());}
  public ArtisanRecipe recipe(){
    return owner.level().getRecipeManager().getRecipeFor(Industry.ARTISAN_TYPE.get(),grid,owner.level()).orElse(null);
  }
  @Override public boolean stillValid(Player p){
    return !closed && machine!=null && !machine.isRemoved() && p.level()==machine.getLevel()
        && p.level().getBlockEntity(machine.getBlockPos())==machine && p.canReach(machine.getBlockPos(),0);
  }
  private void refresh(){
    if(crafting||closed||!(owner instanceof ServerPlayer player))return;
    var level=player.level();
    special=recipe();
    Recipe<CraftingContainer> match=special!=null?special:
        level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING,grid,level).orElse(null);
    ItemStack out=ItemStack.EMPTY;
    if(machine!=null&&!machine.isRemoved()&&match!=null&&(special==null||machine.ready(special))
        &&result.setRecipeUsed(level,player,match)){
      var built=match.assemble(grid,level.registryAccess());
      if(built.isItemEnabled(level.enabledFeatures()))out=built;
    }
    if(ItemStack.matches(result.getItem(0),out))return;
    result.setItem(0,out);
    setRemoteSlot(0,out);
    player.connection.send(new ClientboundContainerSetSlotPacket(containerId,incrementStateId(),0,out));
  }
  // Another menu may have spent the shared vial since this player's last preview.
  private boolean current(Player p){
    if(!stillValid(p))return false;
    var shown=result.getItem(0).copy();
    refresh();
    return !shown.isEmpty()&&ItemStack.matches(shown,result.getItem(0));
  }
  @Override public void slotsChanged(Container changed){refresh();}
  @Override public void broadcastChanges(){
    if(!owner.level().isClientSide&&machine!=null){
      fluid.set(machine.tank.getFluidAmount());refresh();
    }
    super.broadcastChanges();
  }
  @Override public void clicked(int slot,int button,ClickType type,Player p){
    if(!p.level().isClientSide&&(!stillValid(p)||slot==0&&!current(p)))return;
    super.clicked(slot,button,type,p);
  }
  private void consumeSpecial(Player p,ArtisanRecipe recipe){
    ForgeHooks.setCraftingPlayer(p);
    try{
      var left=recipe.getRemainingItems(grid);
      for(int i=0;i<grid.getContainerSize();i++){
        if(!grid.getItem(i).isEmpty())grid.removeItem(i,1);
        var rem=left.get(i);
        if(rem.isEmpty())continue;
        var remaining=grid.getItem(i);
        if(remaining.isEmpty())grid.setItem(i,rem);
        else if(ItemStack.isSameItemSameTags(remaining,rem)&&remaining.getCount()+rem.getCount()<=rem.getMaxStackSize()){
          rem.grow(remaining.getCount());grid.setItem(i,rem);
        }else if(!p.getInventory().add(rem))p.drop(rem,false);
      }
    }finally{ForgeHooks.setCraftingPlayer(null);}
  }
  private boolean fits(ItemStack output){
    int left=output.getCount();
    for(int i=INVENTORY;i<END;i++){
      var slot=slots.get(i);
      if(!slot.hasItem()||ItemStack.isSameItemSameTags(slot.getItem(),output))
        left-=Math.max(0,slot.getMaxStackSize(output)-slot.getItem().getCount());
      if(left<=0)return true;
    }
    return false;
  }
  @Override public ItemStack quickMoveStack(Player p,int i){
    if(i<0||i>=END||!stillValid(p))return ItemStack.EMPTY;
    var slot=slots.get(i);
    if(!slot.hasItem())return ItemStack.EMPTY;
    var src=slot.getItem();var before=src.copy();
    if(i==0){
      if(!slot.mayPickup(p)||!fits(src)||!moveItemStackTo(src,INVENTORY,END,true))return ItemStack.EMPTY;
      slot.onQuickCraft(src,before);
    }else if(i<INVENTORY){
      if(!moveItemStackTo(src,INVENTORY,END,false))return ItemStack.EMPTY;
    }else if(slots.get(VIAL).mayPlace(src)&&!slots.get(VIAL).hasItem()){
      if(!moveItemStackTo(src,VIAL,INVENTORY,false))return ItemStack.EMPTY;
    }else if(!moveItemStackTo(src,1,VIAL,false))return ItemStack.EMPTY;
    if(src.isEmpty())slot.set(ItemStack.EMPTY);else slot.setChanged();
    slot.onTake(p,src);
    return before;
  }
  @Override public boolean canTakeItemForPickAll(ItemStack stack,Slot slot){return slot.container!=result;}
  @Override public void removed(Player p){
    if(closed)return;
    closed=true;super.removed(p);
    if(!p.level().isClientSide)clearContainer(p,grid);
  }
}

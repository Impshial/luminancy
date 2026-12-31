package dev.luminancy;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.*;

public final class AthanorMenu extends AbstractContainerMenu {
  public static final int DIVIDER=128, INVENTORY_X=12, INVENTORY_Y=DIVIDER+18;
  private final Athanor machine;
  private final ContainerData values;
  public AthanorMenu(int id,Inventory inv,FriendlyByteBuf b){
    this(id,inv,inv.player.level().getBlockEntity(b.readBlockPos()) instanceof Athanor a ? a : null,new ItemStackHandler(7),new SimpleContainerData(5));
  }
  AthanorMenu(int id,Inventory inv,Athanor target,ItemStackHandler contents,ContainerData data){
    super(Industry.MENU.get(),id);machine=target;values=data;addDataSlots(values);
    for(int i=0;i<7;i++){
      boolean result=i==6;
      addSlot(new SlotItemHandler(contents,i,slotX(i),slotY(i)){
        @Override public boolean mayPlace(ItemStack stack){return !result&&Athanor.accepts(inv.player.level(),stack);}
        @Override public void setChanged(){super.setChanged();if(machine!=null&&!inv.player.level().isClientSide)machine.mark();}
      });
    }
    for(int i=0;i<27;i++)addSlot(new Slot(inv,9+i,INVENTORY_X+i%9*18,INVENTORY_Y+i/9*18));
    for(int i=0;i<9;i++)addSlot(new Slot(inv,i,INVENTORY_X+i*18,INVENTORY_Y+58));
  }
  public static int slotX(int i){return i==6 ? 151 : 36+18*(i%2);}
  public static int slotY(int i){return i==6 ? 44 : 26+18*(i/2);}
  public int value(int i){return values.get(i);}
  @Override public boolean stillValid(Player player){
    return machine!=null&&!machine.isRemoved()&&machine.getLevel()==player.level()
        &&player.level().getBlockEntity(machine.getBlockPos())==machine&&player.canReach(machine.getBlockPos(),0);
  }
  @Override public ItemStack quickMoveStack(Player p,int index){
    if(index<0||index>=slots.size())return ItemStack.EMPTY;
    Slot slot=slots.get(index);ItemStack src=slot.getItem(),copy=src.copy();
    if(src.isEmpty())return ItemStack.EMPTY;
    if(index<7){
      if(!moveItemStackTo(src,7,43,true))return ItemStack.EMPTY;
    } else if(!Athanor.accepts(p.level(),src)||!moveItemStackTo(src,0,6,false))return ItemStack.EMPTY;
    if(src.isEmpty())slot.set(ItemStack.EMPTY);else slot.setChanged();
    slot.onTake(p,src);return copy;
  }
}

package dev.luminancy;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.SlotItemHandler;

public final class OpticMenu extends AbstractContainerMenu {
  public final OpticDevice device;
  public final int sockets;
  public OpticMenu(int id, Inventory inv, FriendlyByteBuf buffer) {
    this(id,inv,clientDevice(inv,buffer));
  }
  private static OpticDevice clientDevice(Inventory inv,FriendlyByteBuf buffer) {
    var pos=buffer.readBlockPos();
    var kind=buffer.readEnum(Optics.Kind.class);
    if (inv.player.level().getBlockEntity(pos) instanceof OpticDevice d && d.kind()==kind) return d;
    // A concurrent removal may arrive before the screen packet. Keep its slot layout until the server closes it.
    return new OpticDevice(pos,Optics.DEVICES.get(kind).get().defaultBlockState());
  }
  public OpticMenu(int id, Inventory inv, OpticDevice device) {
    super(Optics.MENU.get(),id); this.device=device;
    sockets=device.kind()==Optics.Kind.SPLITTER?2:1;
    for(int i=0;i<sockets;i++) {
      final int socket=i;
      addSlot(new SlotItemHandler(device.parts,i,18+88*i,39) {
        @Override public boolean mayPlace(ItemStack stack) { return device.parts.isItemValid(socket,stack); }
      });
    }
    for(int row=0;row<3;row++) for(int col=0;col<9;col++) addSlot(new Slot(inv,col+row*9+9,12+col*18,117+row*18));
    for(int col=0;col<9;col++) addSlot(new Slot(inv,col,12+col*18,175));
  }
  @Override public boolean stillValid(Player p) {
    return !device.isRemoved() && p.level()==device.getLevel() && p.level().getBlockEntity(device.getBlockPos())==device
        && (!(p instanceof ServerPlayer server) || device.allowed(server));
  }
  @Override public boolean clickMenuButton(Player p,int id) {
    if(id!=0 || device.kind()!=Optics.Kind.RESONATOR || !stillValid(p) || !(p instanceof ServerPlayer)) return false;
    if(ExtractionCycles.locked(p.level(),device.getBlockPos()))return false;
    device.toggle(); return true;
  }
  @Override public void clicked(int slot,int button,ClickType action,Player p){
    if(stillValid(p)&&!ExtractionCycles.locked(p.level(),device.getBlockPos()))super.clicked(slot,button,action,p);
  }
  @Override public ItemStack quickMoveStack(Player p,int index) {
    if(index<0 || index>=slots.size())return ItemStack.EMPTY;
    if(!stillValid(p)||ExtractionCycles.locked(p.level(),device.getBlockPos()))return ItemStack.EMPTY;
    Slot slot=slots.get(index); ItemStack source=slot.getItem();
    if(source.isEmpty())return ItemStack.EMPTY;
    var before=source.copy();
    if(index<sockets ? !moveItemStackTo(source,sockets,slots.size(),true) : !moveItemStackTo(source,0,sockets,false))return ItemStack.EMPTY;
    if(source.isEmpty())slot.set(ItemStack.EMPTY); else slot.setChanged();
    slot.onTake(p,source);return before;
  }
}

package dev.luminancy;

import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import static dev.luminancy.Magic.Kind.*;

public final class StationMenu extends AbstractContainerMenu {
  public static final int WIDTH=318,SPLIT=146,HEIGHT=240;
  public final Station station;
  public final Magic.Kind kind;
  private final Player player;
  private final int size;
  public CompoundTag state=new CompoundTag();
  public List<String> queue=List.of();

  public StationMenu(int id,Inventory inv,FriendlyByteBuf b){this(id,inv,(Station)inv.player.level().getBlockEntity(b.readBlockPos()));}
  StationMenu(int id,Inventory inv,Station station){
    super(Magic.MENU.get(),id);
    this.station=station;kind=station.kind;player=inv.player;size=station.inventory.getContainerSize();
    if(kind==ORRERY)slot(0,39,65);
    else if(kind==ALCHEMY_TABLE){
      for(int i=0;i<8;i++){
        double a=Math.PI*i/4;
        slot(i,117+(int)Math.round(33*Math.sin(a)),55-(int)Math.round(33*Math.cos(a)));
      }
      slot(8,236,48);
    }else{
      slot(0,39,57);
      for(int i=0;i<6;i++)slot(i+1,74+i%3*18,47+i/3*18);
      slot(7,149,57);
    }
    for(int i=0;i<36;i++)addSlot(new Slot(inv,(i+9)%36,WIDTH/2-80+i%9*18,SPLIT+12+i/9*18+(i>=27?4:0)));
  }
  private void slot(int i,int x,int y){
    addSlot(new Slot(station.inventory,i,x,y){
      @Override public boolean mayPlace(ItemStack stack){
        if(kind==ORRERY)return stack.is(Luminancy.LIBRUM.get());
        if(station.busy()||i==size-1)return false;
        return kind!=WANDCRAFTING_CRADLE||(i==0)==stack.is(Luminancy.LUMINANCE_WAND.get());
      }
      @Override public boolean mayPickup(Player p){return !station.busy();}
      @Override public int getMaxStackSize(){return kind==ORRERY||i==0&&kind==WANDCRAFTING_CRADLE?1:64;}
    });
  }
  @Override public boolean stillValid(Player p){
    var pos=station.getBlockPos();
    return !station.isRemoved()&&p.level().getBlockEntity(pos)==station&&p.distanceToSqr(pos.getCenter())<=64;
  }
  @Override public void clicked(int index,int button,ClickType type,Player p){
    var before=station.inventory.getItem(0);
    super.clicked(index,button,type,p);
    if(kind==ORRERY&&before!=station.inventory.getItem(0)&&p instanceof ServerPlayer sp)station.insert(sp);
  }
  @Override public ItemStack quickMoveStack(Player p,int i){
    var slot=slots.get(i);if(!slot.mayPickup(p)||!slot.hasItem())return ItemStack.EMPTY;
    var stack=slot.getItem();var copy=stack.copy();
    if(i<size){
      if(!moveItemStackTo(stack,size,slots.size(),true))return ItemStack.EMPTY;
    }else{
      if(station.busy()||!moveItemStackTo(stack,0,kind==ORRERY?1:size-1,false))return ItemStack.EMPTY;
      if(kind==ORRERY&&p instanceof ServerPlayer sp)station.insert(sp);
    }
    if(stack.isEmpty())slot.set(ItemStack.EMPTY);else slot.setChanged();
    slot.onTake(p,stack);return copy;
  }
  @Override public void broadcastChanges(){
    super.broadcastChanges();
    if(player instanceof ServerPlayer sp&&sp.containerMenu==this){
      var view=station.view(sp,this);
      if(!view.equals(state)){
        state=view;LuminaNetwork.update(sp,"station",state);
        if(!state.contains("Last"))queue=List.of();
      }
    }
  }
  public void receive(String which,CompoundTag tag){
    if(tag.getInt("Menu")!=containerId)return;
    if(which.equals("queue"))queue=tag.getList("Queue",Tag.TAG_STRING).stream().map(Tag::getAsString).toList();
    else{state=tag;station.tanks.read(tag);if(!state.contains("Last"))queue=List.of();}
  }
  public ItemStack wand(){return station.inventory.getItem(0);}
  public List<MagicRecipe> options(int mode){
    if(!wand().is(Luminancy.LUMINANCE_WAND.get()))return List.of();
    var rank=Rank.of(wand());
    return MagicRecipe.all(player.level(),mode==2?MagicRecipe.Kind.UPGRADE:MagicRecipe.Kind.LEARN).stream()
        .filter(r->mode==2?r.rank()==rank:rank.meets(r.rank())&&r.spell().known(wand())==(mode==1)).toList();
  }
  @Override public boolean clickMenuButton(Player p,int action){
    if(!(p instanceof ServerPlayer sp)||p!=player||p.isSpectator()||!stillValid(p)||kind==ORRERY)return false;
    if(action==8&&station.busy()){station.cancel();return true;}
    if(station.busy())return false;
    if(action>=0&&action<7){
      var held=getCarried();
      if(held.getCount()>1&&p.getInventory().getFreeSlot()<0)return false;
      var result=station.tanks.transfer(action,held);
      if(result.isEmpty())return false;
      if(held.getCount()==1)setCarried(result);
      else{held.shrink(1);if(!p.addItem(result))p.drop(result,false);}
      station.setChanged();return true;
    }
    if(kind==ALCHEMY_TABLE){
      if(action!=7)return false;
      var matches=MagicRecipe.all(p.level(),MagicRecipe.Kind.ALCHEMY).stream().filter(r->r.matchesInputs(station.inventory)).toList();
      for(var r:matches)if(station.start(sp,r))return true;
      if(matches.isEmpty())sp.displayClientMessage(net.minecraft.network.chat.Component.translatable("luminancy.magic.mixture"),true);
      return false;
    }
    if(!wand().is(Luminancy.LUMINANCE_WAND.get()))return false;
    if(action==9)return station.start(sp,options(2).stream().findFirst().orElse(null));
    if(action<10||action>=100)return false;
    int index=(action-10)%10,mode=(action-10)/10;
    if(mode==0)return station.start(sp,options(0).stream().filter(r->r.spell().ordinal()==index).findFirst().orElse(null));
    if(mode>Rank.of(wand()).slots)return false;
    var recipe=options(1).stream().filter(r->r.spell().ordinal()==index).findFirst().orElse(null);
    if(recipe==null&&index!=9)return false;
    Spell.prepare(wand(),mode-1,recipe==null?null:recipe.spell());station.setChanged();return true;
  }
}

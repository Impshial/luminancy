package dev.luminancy;

import java.util.*;
import com.mojang.datafixers.util.Pair;
import net.minecraft.nbt.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import static dev.luminancy.Magic.Kind.*;

public final class StationMenu extends AbstractContainerMenu {
  public static final int WIDTH=318,SPLIT=146,HEIGHT=240;
  public int split(){return kind==ORRERY?SPLIT:kind==ALCHEMY_TABLE?169:196;}
  public enum Tab { CRAFT, LEARN, ATTUNE }
  public static final int TAB_BUTTON=20;
  public static final int TRANSMUTE=7,LOCK=9,UNLOCK=10,STOP=11;
  private Tab tab=Tab.CRAFT;
  public Tab tab(){return tab;}
  public final WandEdit edit;
  private boolean closed;
  public final Station station;
  public boolean drawingChamber; // Suppress vanilla 16px slot artwork during the client draw only.
  public final Magic.Kind kind;
  private final Player player;
  private final int size;
  // Menu indices, end exclusive. Only Alchemy inserts equipment between machine and storage.
  public static final int GEAR_START=3, GEAR_END=GEAR_START+4, ALCHEMY_GRID_X=95;
  private final int storageStart,hotbarStart,storageEnd;
  public Slot firstStorageSlot(){return slots.get(storageStart);}
  public CompoundTag state=new CompoundTag();
  public List<String> queue=List.of();

  // The open packet can arrive before the block update. Build the client slots from the
  // server's layout even if the chunk still contains a different workstation.
  public StationMenu(int id,Inventory inv,FriendlyByteBuf b){
    this(id,inv,new Station(b.readBlockPos(),Magic.BLOCKS.get(b.readEnum(Magic.Kind.class)).get().defaultBlockState()));
  }
  StationMenu(int id,Inventory inv,Station station){
    super(Magic.MENU.get(),id);
    this.station=station;kind=station.kind;player=inv.player;edit=kind==WAND_CRAFTER?new WandEdit(this):null;
    size=station.inventory.getContainerSize()+(edit==null?0:4);
    if(kind==ORRERY)slot(0,39,65);
    else if(kind==ALCHEMY_TABLE){
      slot(0,85,65);
      slot(1,169,65);
      slot(2,263,65);
      for(var garment:Garment.values())armorSlot(inv,garment);
    }else{
      slot(0,57,63);
      for(int i=0;i<6;i++)slot(i+1,186+i*18,91);
      slot(7,321,91);
      for(int i=0;i<4;i++)partSlot(i);
    }
    int x=kind==ALCHEMY_TABLE?ALCHEMY_GRID_X:edit==null?WIDTH/2-80:111;
    int y=edit!=null?161:split()+(kind==ALCHEMY_TABLE?14:12);
    storageStart=slots.size();
    for(int i=0;i<27;i++)addSlot(new Slot(inv,i+9,x+i%9*18,y+i/9*18));
    hotbarStart=slots.size();
    for(int i=0;i<9;i++)addSlot(new Slot(inv,i,x+i*18,y+58));
    storageEnd=hotbarStart+9;
  }
  private void armorSlot(Inventory inv,Garment garment){
    int index=Inventory.INVENTORY_SIZE+garment.slot().getIndex();
    // Use the player's own Forge armor slot for equipment hooks, binding and empty icons.
    // Give this menu a distinct Slot so its index and coordinates remain private.
    var armor=player.inventoryMenu.getSlot(player.inventoryMenu.findSlot(inv,index).orElseThrow());
    addSlot(new Slot(inv,index,ALCHEMY_GRID_X-32,split()+8+21*garment.ordinal()){
      @Override public void setByPlayer(ItemStack stack){armor.setByPlayer(stack);}
      @Override public int getMaxStackSize(){return 1;}
      @Override public boolean mayPlace(ItemStack stack){return armor.mayPlace(stack);}
      @Override public boolean mayPickup(Player p){return p==player && armor.mayPickup(p);}
      @Override public Pair<ResourceLocation,ResourceLocation> getNoItemIcon(){return armor.getNoItemIcon();}
    });
  }
  private boolean working(){return player.level().isClientSide?!state.getString("Work").isEmpty():station.busy();}
  private void partSlot(int i){
    addSlot(new Slot(edit,i,100,29+i*27){
      @Override public boolean isActive(){return tab==Tab.CRAFT;}
      @Override public boolean mayPlace(ItemStack s){return isActive() && !working() && WandParts.position(s)==i;}
      @Override public boolean mayPickup(Player p){return isActive();}
      @Override public int getMaxStackSize(){return 1;}
    });
  }
  private void slot(int i,int x,int y){
    addSlot(new Slot(station.inventory,i,x,y){
      @Override public boolean isActive(){return !drawingChamber && (edit==null || i==0 || tab==Tab.LEARN);}
      @Override public boolean mayPlace(ItemStack stack){
        if(!isActive())return false;
        if(kind==ORRERY)return stack.is(Luminancy.LIBRUM.get());
        if(working()||i==station.inventory.getContainerSize()-1)return false;
        if(kind==ALCHEMY_TABLE)return i==0?AlchemyJob.source(stack):TransmutationCrystal.valid(stack);
        return (i==0)==stack.is(Luminancy.LUMINANCE_WAND.get());
      }
      @Override public boolean mayPickup(Player p){return isActive() && !working();}
      @Override public int getMaxStackSize(){return kind==ORRERY||i==0&&kind==WAND_CRAFTER||i==1&&kind==ALCHEMY_TABLE?1:64;}
    });
  }
  @Override public boolean stillValid(Player p){
    var pos=station.getBlockPos();
    if(closed||p!=player||p.distanceToSqr(pos.getCenter())>64)return false;
    if(p.level().isClientSide)return true;
    return p.level()==station.getLevel()&&!station.isRemoved()&&p.level().getBlockEntity(pos)==station;
  }
  @Override public void clicked(int index,int button,ClickType type,Player p){
    if(kind==ALCHEMY_TABLE && (!stillValid(p)||index>=slots.size()||p.isSpectator()
        ||(index>=0&&index<size&&(working()||type==ClickType.CLONE))))return;
    if(edit!=null){
      if(!stillValid(p)||index>=slots.size()||index>=0&&!slots.get(index).isActive())return;
      if(p instanceof ServerPlayer && edit.stale())refund();
    }
    var before=station.inventory.getItem(0).copy();
    super.clicked(index,button,type,p);
    if(kind==ALCHEMY_TABLE && p instanceof ServerPlayer){
      station.validateOutfit(this);
      broadcastChanges();
    }
    if(p instanceof ServerPlayer sp && !ItemStack.matches(before,wand())){
      if(kind==ORRERY)station.insert(sp);
      if(edit!=null && !before.isEmpty())refund();
    }
  }
  @Override public ItemStack quickMoveStack(Player p,int i){
    if(i<0 || i>=slots.size() || !stillValid(p) || p.isSpectator())return ItemStack.EMPTY;
    var slot=slots.get(i);if(!slot.mayPickup(p)||!slot.hasItem())return ItemStack.EMPTY;
    var stack=slot.getItem();var copy=stack.copy();
    if(i<storageStart){
      if(!moveItemStackTo(stack,storageStart,storageEnd,true))return ItemStack.EMPTY;
    }else if(kind==ALCHEMY_TABLE && stack.getItem() instanceof VestmentItem vestment){
      int target=GEAR_END-1-vestment.getEquipmentSlot().getIndex();
      if(slots.get(target).hasItem() || !moveItemStackTo(stack,target,target+1,false))return ItemStack.EMPTY;
    }else if(edit!=null){
      if(working())return ItemStack.EMPTY;
      if(stack.getItem() instanceof LuminanceWandItem){
        if(!moveItemStackTo(stack,0,1,false))return ItemStack.EMPTY;
      }else if(tab==Tab.CRAFT){
        int pos=WandParts.position(stack);
        if(pos<0 || slots.get(8+pos).hasItem())return ItemStack.EMPTY;
        edit.setItem(pos,stack.split(1));
      }else if(tab!=Tab.LEARN || !moveItemStackTo(stack,1,7,false))return ItemStack.EMPTY;
    }else{
      int to=kind==ALCHEMY_TABLE && stack.getItem() instanceof TransmutationCrystal?1:0;
      if(working()||!slots.get(to).mayPlace(stack)||!moveItemStackTo(stack,to,to+1,false))return ItemStack.EMPTY;
      if(kind==ORRERY&&p instanceof ServerPlayer sp)station.insert(sp);
    }
    if(stack.isEmpty())slot.setByPlayer(ItemStack.EMPTY);else slot.setChanged();
    slot.onTake(p,stack);return copy;
  }
  @Override public void broadcastChanges(){
    if(edit!=null && player instanceof ServerPlayer && (edit.stale()||working()))refund();
    super.broadcastChanges();
    if(player instanceof ServerPlayer sp&&sp.containerMenu==this){
      var view=station.view(sp,this);
      if(!view.equals(state)){
        state=view;LuminaNetwork.update(sp,"station",state);
        if(!state.contains("Last"))queue=List.of();
      }
    }
  }
  private void refund(){
    if(!edit.isEmpty())clearContainer(player,edit);
    edit.reset();
  }
  @Override public void removed(Player p){
    if(closed)return;
    closed=true;
    if(kind==ALCHEMY_TABLE)station.close(this);
    super.removed(p);
    if(edit!=null && p instanceof ServerPlayer)refund();
  }
  @Override public boolean canDragTo(Slot s){return s.isActive() && (kind!=ALCHEMY_TABLE||s.index>=size||!working()&&s.index!=2) && super.canDragTo(s);}
  @Override public boolean canTakeItemForPickAll(ItemStack s,Slot slot){
    return slot.isActive() && (kind!=ALCHEMY_TABLE||slot.index>=size||!working()&&slot.index!=2) && super.canTakeItemForPickAll(s,slot);
  }
  public void receive(String which,CompoundTag tag){
    if(tag.getInt("Menu")!=containerId)return;
    if(which.equals("queue"))queue=tag.getList("Queue",Tag.TAG_STRING).stream().map(Tag::getAsString).toList();
    else{state=tag;if(kind==WAND_CRAFTER)station.tanks.read(tag);
      if(edit!=null && tag.contains("Tab"))tab=Tab.values()[tag.getInt("Tab")];if(!state.contains("Last"))queue=List.of();}
  }
  public ItemStack wand(){return station.inventory.getItem(0);}
  public Spell prepared(int slot){return Spell.slot(Spell.accessible(player,wand()),slot);}
  public List<MagicRecipe> options(){
    if(edit==null||tab==Tab.CRAFT||!wand().is(Luminancy.LUMINANCE_WAND.get()))return List.of();
    var rank=Rank.of(wand());
    var shared=player instanceof ServerPlayer sp?Knowledge.get(sp.server).learned(sp.getUUID()):
        state.getList("Learned",Tag.TAG_STRING).stream().map(Tag::getAsString).collect(java.util.stream.Collectors.toSet());
    return MagicRecipe.all(player.level(),MagicRecipe.Kind.LEARN).stream()
        .filter(r->rank.meets(r.rank())&&shared.contains(r.spell().id)==(tab==Tab.ATTUNE)).toList();
  }
  @Override public boolean clickMenuButton(Player p,int action){
    if(!(p instanceof ServerPlayer sp)||p!=player||p.containerMenu!=this||p.isSpectator()||!stillValid(p)||kind==ORRERY)return false;
    if(edit!=null){
      if(action>=TAB_BUTTON && action<TAB_BUTTON+Tab.values().length){
        var next=Tab.values()[action-TAB_BUTTON];
        if(tab!=next){refund();tab=next;broadcastChanges();}
        return true;
      }
      if(tab!=Tab.LEARN)return false;
    }
    if(kind==ALCHEMY_TABLE)return station.alchemyAction(sp,this,action);
    if(action==8&&station.busy()){station.cancel();return true;}
    if(station.busy())return false;
    if(action>=0&&action<7){
      var held=getCarried();
      if(held.getCount()>1&&p.getInventory().getFreeSlot()<0)return false;
      var result=station.tanks.transfer(action,held);
      if(result.isEmpty())return false;
      if(SpectraContents.rawUnits(held)>SpectraContents.rawUnits(result))GuideProgress.mark(sp,"supplied");
      if(held.getCount()==1)setCarried(result);
      else{held.shrink(1);if(!p.addItem(result))p.drop(result,false);}
      station.setChanged();return true;
    }
    return false;
  }
  public boolean canLearn(MagicRecipe recipe){
    if(kind!=WAND_CRAFTER || player.isSpectator() || recipe==null || wand().getCount()!=1
        || tab!=Tab.LEARN || !options().contains(recipe))return false;
    boolean client=player.level().isClientSide;
    if(client?!state.getString("Work").isEmpty():station.busy())return false;
    int fuel=client?state.getInt("Fuel"):station.amount();
    return station.supplies(recipe,fuel,recipe.fluid(),recipe.spectra()).equals("running");
  }
  public boolean canCraft(){
    return edit!=null && tab==Tab.CRAFT && !working() && !player.isSpectator() && edit.plan(player.getInventory())!=null;
  }
  boolean craft(ServerPlayer p,ItemStack expected,List<ItemStack> staged){
    if(p!=player || p.containerMenu!=this || !stillValid(p) || edit==null || tab!=Tab.CRAFT
        || p.isSpectator() || working() || edit.stale() || staged.size()!=4 || !ItemStack.matches(wand(),expected))return false;
    for(int i=0;i<4;i++)if(!ItemStack.matches(edit.getItem(i),staged.get(i)))return false;
    var plan=edit.plan(p.getInventory());
    if(plan==null)return false;
    if(!wand().isEmpty() && Rank.of(wand())!=Rank.of(plan.result()))Spell.reconcileRank(plan.result(),p.level());
    for(int i:plan.consumed())edit.removeItem(i,1);
    plan.deliveries().forEach(p.getInventory()::setItem);
    station.inventory.setItem(0,plan.result());
    p.getInventory().setChanged();
    GuideProgress.mark(p,"luminance_wand");
    GuideProgress.mark(p,"custom_wand");
    broadcastChanges();return true;
  }
  public enum Action { LEARN, PREPARE, CLEAR_SLOT }
  boolean request(ServerPlayer p,Action action,String spell,int slot,ItemStack expected){
    if(p!=player||p.containerMenu!=this||p.isSpectator()||!stillValid(p)||kind!=WAND_CRAFTER||
        station.busy()||!wand().is(Luminancy.LUMINANCE_WAND.get())||wand().getCount()!=1||
        !ItemStack.matches(wand(),expected))return false;
    if(action==Action.LEARN){
      if(tab!=Tab.LEARN||slot!=-1)return false;
      return station.start(p,options().stream().filter(r->r.spell().id.equals(spell)).findFirst().orElse(null));
    }
    if(tab!=Tab.ATTUNE||slot<0||slot>=Rank.of(wand()).slots)return false;
    if(action==Action.CLEAR_SLOT){
      if(!spell.isEmpty()||prepared(slot)==null)return false;
      Spell.prepare(wand(),slot,null);
    }else{
      var r=options().stream().filter(x->x.spell().id.equals(spell)).findFirst().orElse(null);
      if(r==null)return false;
      Spell.prepare(wand(),slot,r.spell());
    }
    station.setChanged();broadcastChanges();return true;
  }
}

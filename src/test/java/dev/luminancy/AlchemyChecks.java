package dev.luminancy;

import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.Enchantments;
import static net.minecraft.world.inventory.ClickType.*;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.registries.ForgeRegistries;
import static dev.luminancy.Optics.Color;

/** Forge integration checks. Use a fresh disposable world with an empty, placed table. */
public final class AlchemyChecks {
  private static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
  static void equip(ServerPlayer player,Rank rank){
    for(var g:Garment.values())player.setItemSlot(g.slot(),rank.apply(new ItemStack(g.item())));
  }
  static void prepare(Station t,Item item,int count,Color color){
    t.inventory.setItem(0,new ItemStack(item,count));
    t.inventory.setItem(1,TransmutationCrystal.of(color));
    t.inventory.setItem(2,ItemStack.EMPTY);
    t.getCapability(ForgeCapabilities.FLUID_HANDLER).orElseThrow(AssertionError::new).fill(
        new FluidStack(Luminall.SOURCE.get(),2000),IFluidHandler.FluidAction.EXECUTE);
  }
  /** Run in Survival on a fresh table with no previously discovered recipes. */
  public static void equipment(Station t,ServerPlayer p,ServerPlayer other){
    var inv=p.getInventory();
    inv.clearContent();
    var menu=new StationMenu(88,inv,t);p.containerMenu=menu;
    check(t.inventory.getContainerSize()==3&&menu.slots.size()==43,"three machine + four armor + 36 storage");
    for(int i=0;i<36;i++)check(menu.getSlot(i+7).getContainerSlot()==(i+9)%36,"storage order");
    for(var part:Garment.values()){
      int n=part.ordinal(),index=3+n;
      var slot=menu.getSlot(index);
      check(slot.container==inv && slot.getNoItemIcon()!=null&&slot.getMaxStackSize()==1,"armor cue "+part);
      var suit=Rank.MASTER.apply(new ItemStack(part.item()));
      suit.getOrCreateTagElement("Cloth").putString(part.rows.get(0).id,"purple");
      inv.setItem(9+n,suit.copy());
      menu.clicked(7+n,0,QUICK_MOVE,p);
      check(ItemStack.matches(suit,p.getItemBySlot(part.slot()))&&!menu.getSlot(7+n).hasItem(),"equip "+part);
      inv.setItem(9+n,new ItemStack(part.item()));
      menu.clicked(7+n,0,QUICK_MOVE,p);
      check(menu.getSlot(7+n).hasItem()&&ItemStack.matches(suit,slot.getItem())&&t.inventory.isEmpty(),"occupied "+part);
      menu.clicked(index,0,QUICK_MOVE,p);
      check(!slot.hasItem()&&ItemStack.matches(inv.getItem(8),suit),"unequip "+part);
      menu.clicked(42,0,QUICK_MOVE,p);
      check(ItemStack.matches(slot.getItem(),suit),"restore "+part);
    }
    check(Rank.outfit(p)==Rank.MASTER,"complete set");
    inv.setItem(0,new ItemStack(Items.STONE));
    menu.clicked(3,0,SWAP,p);
    check(Rank.outfit(p)==Rank.MASTER&&inv.getItem(0).is(Items.STONE),"invalid hotbar swap");
    inv.setItem(0,new ItemStack(Items.IRON_HELMET));
    menu.clicked(3,0,SWAP,p);
    check(Rank.outfit(p)==null&&menu.getSlot(3).getItem().is(Items.IRON_HELMET),"ordinary armor");
    menu.clicked(3,0,SWAP,p);
    for(int i=0;i<36;i++)inv.setItem(i,new ItemStack(Items.STONE,64));
    menu.clicked(5,0,QUICK_MOVE,p);check(Rank.outfit(p)==Rank.MASTER,"full inventory");
    inv.items.clear();
    var bound=new ItemStack(Items.IRON_BOOTS);bound.enchant(Enchantments.BINDING_CURSE,1);
    inv.setItem(1,bound);menu.clicked(6,1,SWAP,p);
    menu.clicked(6,0,PICKUP,p);menu.clicked(6,0,QUICK_MOVE,p);menu.clicked(6,1,SWAP,p);
    check(menu.getCarried().isEmpty()&&menu.getSlot(6).getItem().is(Items.IRON_BOOTS),"binding");
    p.setItemSlot(Garment.BOOTS.slot(),ItemStack.EMPTY);
    menu.clicked(35,0,PICKUP,p);
    menu.clicked(-999,0,QUICK_CRAFT,p);menu.clicked(3,1,QUICK_CRAFT,p);
    menu.clicked(6,1,QUICK_CRAFT,p);menu.clicked(-999,2,QUICK_CRAFT,p);
    check(menu.getCarried().isEmpty()&&Rank.outfit(p)==Rank.MASTER,"drag into matching armor slot");
    inv.setItem(9,new ItemStack(Items.COAL,12));inv.setItem(10,new ItemStack(Items.COAL,4));
    t.inventory.setItem(2,new ItemStack(Items.COAL,2));
    menu.clicked(7,0,PICKUP,p);menu.clicked(7,0,PICKUP_ALL,p);
    check(menu.getCarried().getCount()==16&&t.inventory.getItem(2).getCount()==2
        &&Rank.outfit(p)==Rank.MASTER,"double-click skips output and leaves equipment intact");
    menu.clicked(7,0,PICKUP,p);t.inventory.setItem(2,ItemStack.EMPTY);
    inv.setItem(9,new ItemStack(Items.COAL,64));inv.setItem(0,TransmutationCrystal.of(Color.RED));
    menu.clicked(7,0,QUICK_MOVE,p);menu.clicked(34,0,QUICK_MOVE,p);
    check(AlchemyJob.recipe(t)!=null,"source and crystal routing");
    prepare(t,Items.COAL,64,Color.RED);
    var row=AlchemyJob.recipe(t);
    var k=Knowledge.get(p.server);
    check(menu.clickMenuButton(p,7)&&!menu.state.contains("Rank"),"undiscovered");
    if(other!=null){
      var second=new StationMenu(89,other.getInventory(),t);other.containerMenu=second;
      equip(other,Rank.NOVICE);
      second.clicked(4,0,PICKUP,other);
      check(Rank.outfit(other)==null&&Rank.outfit(p)==Rank.MASTER&&t.busy(),"private viewer");
      second.clicked(4,0,PICKUP,other);
      second.removed(other);other.containerMenu=other.inventoryMenu;
    }
    menu.clicked(3,0,PICKUP,p);
    check(!t.busy()&&menu.state.getString("Status").equals("incomplete")&&!menu.clickMenuButton(p,7),"removed hat");
    menu.clicked(3,0,PICKUP,p);
    check(menu.state.getString("Status").equals("ready")&&!menu.state.contains("Rank"),"rapid restore");
    for(int i=0;i<32;i++)t.tick();
    check(!k.discovered(p.getUUID(),row.key())&&t.amount()==2000&&t.inventory.getItem(0).getCount()==64
        &&TransmutationCrystal.remaining(t.inventory.getItem(1))==25600&&t.inventory.getItem(2).isEmpty(),"unpaid interruption");
    inv.setItem(1,new ItemStack(Garment.ROBES.item()));
    menu.clicked(4,1,SWAP,p);
    check(Rank.outfit(p)==Rank.NOVICE&&!menu.clickMenuButton(p,7),"lowest rank");
    menu.clicked(4,1,SWAP,p);
    var job=new AlchemyJob(menu,p,row);
    check(job.commit(1)&&!job.commit(1),"single payment");
    menu.broadcastChanges();
    check(!menu.state.contains("Cost"),"empty source hides price");
    menu.clicked(2,0,QUICK_MOVE,p);check(inv.getItem(8).is(Items.DIAMOND),"output to storage");
    menu.clicked(3,0,QUICK_MOVE,p);
    t.inventory.setItem(2,new ItemStack(Garment.HAT.item()));
    menu.clicked(2,0,QUICK_MOVE,p);
    check(!menu.getSlot(3).hasItem()&&!menu.getSlot(2).hasItem(),"output never equips");
    menu.clicked(41,0,QUICK_MOVE,p);
    check(Rank.outfit(p)==Rank.MASTER,"restore dyed hat");
    menu.removed(p);p.containerMenu=p.inventoryMenu;
    check(Rank.outfit(p)==Rank.MASTER,"equipment survived close");
    inv.clearContent();k.reset(p);
  }

  public static void transactions(Station t,ServerPlayer p,ServerPlayer b){
    var menu=new StationMenu(90,p.getInventory(),t);p.containerMenu=menu;
    var k=Knowledge.get(p.server);var id=p.getUUID();
    equip(p,Rank.MASTER);
    prepare(t,Items.COAL,63,Color.RED);
    check(!menu.clickMenuButton(p,7)&&!t.view(p,menu).contains("Input"),"short or unknown");
    prepare(t,Items.COAL,64,Color.RED);
    var row=AlchemyJob.recipe(t);
    check(row.result()==Items.DIAMOND&&row.input()==64&&row.output()==1,"coal");
    check(!menu.clickMenuButton(p,6)&&!menu.clickMenuButton(p,8)&&menu.clickMenuButton(p,7)
        &&!menu.clickMenuButton(p,7)&&!menu.getSlot(0).mayPickup(p)&&!menu.getSlot(2).mayPlace(new ItemStack(Items.COAL)),"lock");
    if(b!=null){
      var second=new StationMenu(91,b.getInventory(),t);b.containerMenu=second;equip(b,Rank.MASTER);
      check(!second.clickMenuButton(p,7)&&!second.clickMenuButton(b,7)&&!second.getSlot(1).mayPickup(b),"other viewer");
      second.removed(b);b.containerMenu=b.inventoryMenu;
      check(t.busy(),"other viewer cancellation");
    }
    t.tick();t.load(t.saveWithoutMetadata());
    check(!t.busy()&&t.amount()==2000&&t.inventory.getItem(0).getCount()==64,"reload");
    check(menu.clickMenuButton(p,7),"restart");
    k.reset(p);t.tick();
    check(!t.busy()&&t.amount()==2000&&t.inventory.getItem(0).getCount()==64,"reset");
    var job=new AlchemyJob(menu,p,row);
    check(job.commit(0)&&!job.commit(1)&&!k.discovered(id,row.key())&&t.inventory.isEmpty()
        &&t.amount()==2000-job.price.fuel(),"fracture");
    prepare(t,Items.COAL,64,Color.RED);
    job=new AlchemyJob(menu,p,row);
    t.inventory.setItem(1,TransmutationCrystal.spend(t.inventory.getItem(1),25600-job.price.wear()));
    check(!job.valid(),"changed crystal");
    check(new AlchemyJob(menu,p,row).commit(1)&&t.inventory.getItem(1).isEmpty()
        &&t.inventory.getItem(2).is(Items.DIAMOND)&&k.discovered(id,row.key()),"last use");
    prepare(t,Items.DIAMOND,1,Color.RED);
    check(!k.discovered(id,AlchemyJob.recipe(t).key()),"separate reverse");
    t.inventory.setItem(2,new ItemStack(Items.COAL));
    check(!menu.clickMenuButton(p,7)&&t.amount()==2000,"64 output blocked");
    prepare(t,Items.IRON_INGOT,17,Color.VIOLET);
    check(!menu.clickMenuButton(p,7),"17 iron");
    t.inventory.setItem(0,new ItemStack(Items.IRON_INGOT,18));
    check(AlchemyJob.recipe(t).result()==Items.GOLD_INGOT&&menu.clickMenuButton(p,7),"18 iron");
    menu.removed(p);p.containerMenu=p.inventoryMenu;
    check(!t.busy()&&t.amount()==2000&&!menu.clickMenuButton(p,7),"close");
    if(b!=null){
      check(!k.discovered(b.getUUID(),row.key()),"private");
      k.guild(p,"create","AlchemyQA");k.guild(p,"invite",b.getScoreboardName());
      String group=k.save(new CompoundTag()).getCompound("Players").getCompound(id.toString()).getString("Guild");
      k.guild(b,"accept",group);
      check(k.discovered(b.getUUID(),row.key()),"join");
      var reverse=Alchemy.get().find(Items.DIAMOND,Color.RED);
      k.learn(id,"ALCHEMY",reverse.key(),reverse.note());
      k.guild(b,"leave","");
      check(k.discovered(b.getUUID(),reverse.key()),"retained");
      k.guild(p,"leave","");k.reset(b);
    }
    k.reset(p);
  }

  public static void repeat(Station t,ServerPlayer p,ServerPlayer other){
    var menu=new StationMenu(94,p.getInventory(),t);p.containerMenu=menu;
    equip(p,Rank.MASTER);
    prepare(t,Items.COAL,64,Color.RED);
    var output=new ItemStack(Items.DIAMOND,64);
    t.inventory.setItem(2,output);
    check(menu.clickMenuButton(p,StationMenu.LOCK) && menu.state.getBoolean("Locked"),"lock while full");
    for(int i=0;i<35;i++)t.tick();
    check(!t.busy() && t.amount()==2000 && output.getCount()==64,"pause at full output");
    if(other!=null){
      var second=new StationMenu(95,other.getInventory(),t);other.containerMenu=second;
      check(!second.clickMenuButton(other,StationMenu.STOP) && !second.clickMenuButton(other,StationMenu.LOCK)
          && !second.clickMenuButton(other,StationMenu.UNLOCK),"only initiating viewer controls repeat");
      second.removed(other);other.containerMenu=other.inventoryMenu;
    }
    t.inventory.removeItem(2,1);t.tick();
    check(t.busy(),"resume when space opens");
    menu.clicked(3,0,PICKUP,p);
    for(int i=0;i<35;i++)t.tick();
    check(!t.busy() && t.amount()==2000 && menu.state.getBoolean("Locked"),"pause on gear loss");
    menu.clicked(3,0,PICKUP,p);t.tick();
    check(t.busy() && menu.clickMenuButton(p,StationMenu.STOP) && !t.busy()
        && !menu.state.getBoolean("Locked"),"stop cancels and unlocks");
    for(int i=0;i<35;i++)t.tick();
    check(t.amount()==2000 && t.inventory.getItem(0).getCount()==64 && !t.busy()
        && !menu.clickMenuButton(p,StationMenu.STOP),"stop never spends or restarts");
    check(menu.clickMenuButton(p,StationMenu.LOCK),"relock");t.tick();
    check(menu.clickMenuButton(p,StationMenu.UNLOCK) && t.busy() && !menu.state.getBoolean("Locked"),
        "unlock keeps current batch");
    check(menu.clickMenuButton(p,StationMenu.LOCK),"repeat from active batch");
    menu.removed(p);p.containerMenu=p.inventoryMenu;
    t.tick();
    check(!t.busy() && t.amount()==2000 && !t.view(p,menu).getBoolean("Locked"),"close clears repeat");
    System.out.println("QA_PASS repeat output pause, gear interruption, resume, Stop, Unlock and close");
  }

  public static void catalog(Station t,ServerPlayer p)throws Exception{
    var menu=new StationMenu(92,p.getInventory(),t);p.containerMenu=menu;
    var knowledge=Knowledge.get(p.server);
    var rows=new HashMap<String,CompoundTag>();
    int inert=0,count=0;
    try(var reader=new InputStreamReader(Alchemy.class.getResourceAsStream("/luminancy-transmutations.json"),
        java.nio.charset.StandardCharsets.UTF_8)){
      var root=JsonParser.parseReader(reader).getAsJsonObject();
      var materials=root.getAsJsonObject("materials");
      for(var id:materials.keySet()){
        var item=ForgeRegistries.ITEMS.getValue(new ResourceLocation(id));
        var material=materials.getAsJsonObject(id);
        var table=material.getAsJsonObject("reactions");
        for(var entry:root.getAsJsonObject("spectra").entrySet()){
          var color=Color.stored(entry.getValue().getAsString());
          var row=Alchemy.get().find(item,color);
          if(!table.has(entry.getKey())){check(row==null,id+" inert");inert++;continue;}
          var json=table.getAsJsonObject(entry.getKey());
          var key=json.get("result").getAsString();
          int input=json.get("input").getAsInt(),output=json.get("output").getAsInt();
          check(row!=null&&input==row.input()&&output==row.output()
              &&row.rank().id().equals(json.get("rank").getAsString())
              &&row.fuel()==json.get("luminall_mb").getAsInt()&&row.wear()==json.get("wear").getAsInt()
              &&key.equals(ForgeRegistries.ITEMS.getKey(row.result()).toString())
              &&material.get("mv").getAsLong()*input==materials.getAsJsonObject(key).get("mv").getAsLong()*output,id);
          rows.put(row.key(),row.note());
        }
      }
      // Exercise a full book sync once, then repeat every reaction without duplicating a note.
      knowledge.learn(p.getUUID(),"ALCHEMY",rows);
      for(var item:ForgeRegistries.ITEMS)for(var color:Color.values()){
        var row=Alchemy.get().find(item,color);if(row==null)continue;
        int n=Math.min(row.input()+1,new ItemStack(item).getMaxStackSize());
        prepare(t,item,n,color);
        check(AlchemyJob.recipe(t)==row,"lookup "+row.key());
        var baseline=AlchemyJob.Price.quote(row,0,0,0,0);
        check(baseline.ticks()==30&&baseline.wear()==row.wear()*100&&baseline.fuel()==row.fuel()
            &&baseline.fracture()==.0025,"base price");
        if(row.rank()!=Rank.NOVICE){
          equip(p,Rank.values()[row.rank().ordinal()-1]);
          check(AlchemyJob.check(t,p,row).equals("rank"),"rank "+row.key());
        }
        equip(p,row.rank());
        var job=new AlchemyJob(menu,p,row);
        check(job.commit(1)&&!job.commit(1)&&t.amount()==2000-job.price.fuel()
            &&t.inventory.getItem(0).getCount()==n-row.input()
            &&ItemStack.matches(t.inventory.getItem(2),row.product())
            &&TransmutationCrystal.remaining(t.inventory.getItem(1))==25600-job.price.wear(),"payment "+row.key());
        count++;
      }
    }
    check(count==4613&&rows.size()==count&&inert==1442,"coverage");
    var row=Alchemy.get().find(Items.COAL,Color.RED);
    for(int mask=0;mask<16;mask++){
      for(var g:Garment.values())p.setItemSlot(g.slot(),((mask&1<<g.ordinal())==0?Rank.NOVICE:Rank.MASTER).apply(new ItemStack(g.item())));
      var q=new AlchemyJob(menu,p,row).price;
      check(q.ticks()==(Rank.of(p.getItemBySlot(Garment.HAT.slot()))==Rank.MASTER?24:30)
         &&q.wear()==row.wear()*(Rank.of(p.getItemBySlot(Garment.LEGGINGS.slot()))==Rank.MASTER?80:100)
         &&q.fuel()==(Rank.of(p.getItemBySlot(Garment.ROBES.slot()))==Rank.MASTER?row.fuel()*4/5:row.fuel())
         &&q.fracture()==(Rank.of(p.getItemBySlot(Garment.BOOTS.slot()))==Rank.MASTER?.002:.0025),"gear "+mask);
    }
    menu.removed(p);p.containerMenu=p.inventoryMenu;
  }
}

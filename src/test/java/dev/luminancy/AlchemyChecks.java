package dev.luminancy;

import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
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

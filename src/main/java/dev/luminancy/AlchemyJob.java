package dev.luminancy;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.item.ItemStack;

/** An unpaid reservation lives only while its initiating menu is open. The three stacks
 * and the tank persist normally, so closing or unloading needs no refund or saved roll. */
final class AlchemyJob {
  record Price(int ticks,int fuel,int wear,double fracture){
    static Price quote(Alchemy.Reaction row,int hat,int robes,int leggings,int boots){
      return new Price(reduce(30,hat),reduce(row.fuel(),robes),row.wear()*(100-leggings),
          Math.max(0,Math.min(1,Alchemy.get().fracture*(100-boots)/100)));
    }
    private static int reduce(int n,int pct){return Math.max(1,(n*(100-pct)+99)/100);}
  }
  private static int bonus(ServerPlayer player,Garment part){
    return Rank.of(player.getItemBySlot(part.slot())).ordinal()*LuminaConfig.GARMENT_PERCENT.get();
  }
  private static Price price(ServerPlayer p,Alchemy.Reaction row){
    return Price.quote(row,bonus(p,Garment.HAT),bonus(p,Garment.ROBES),bonus(p,Garment.LEGGINGS),bonus(p,Garment.BOOTS));
  }
  static boolean source(ItemStack s){
    return !s.isEmpty() && !s.hasTag() && s.getCount()<=s.getMaxStackSize() && !(s.getItem() instanceof TransmutationCrystal);
  }
  static Alchemy.Reaction recipe(Station table){
    var s=table.inventory.getItem(0);var crystal=table.inventory.getItem(1);
    if(!source(s)||!TransmutationCrystal.valid(crystal))return null;
    return Alchemy.get().find(s.getItem(),((TransmutationCrystal)crystal.getItem()).color);
  }
  static String check(Station table,ServerPlayer player,Alchemy.Reaction row){
    var inv=table.inventory;
    if(inv.getItem(0).isEmpty())return "source";
    if(inv.getItem(1).isEmpty())return "crystal_missing";
    if(row==null)return "inert";
    var rank=Rank.outfit(player);
    if(rank==null)return "incomplete";
    if(!rank.meets(row.rank()))return "rank";
    if(inv.getItem(0).getCount()<row.input())return "quantity";
    var price=price(player,row);
    if(table.amount()<price.fuel)return "fuel";
    if(TransmutationCrystal.remaining(inv.getItem(1))<price.wear)return "wear";
    var out=inv.getItem(2);
    if(!out.isEmpty()&&(!ItemStack.isSameItemSameTags(out,row.product())||out.getCount()>out.getMaxStackSize()-row.output()))
      return "output";
    return "ready";
  }
  static void view(Station table,ServerPlayer p,CompoundTag tag){
    tag.putInt("Outcome",table.outcome);
    var row=recipe(table);
    tag.putString("Status",table.busy()?"running":check(table,p,row));
    if(row!=null&&Knowledge.get(p.server).discovered(p.getUUID(),row.key())){
      var price=price(p,row);
      tag.putInt("Input",row.input());tag.putString("Rank",row.rank().name());
      tag.putInt("Cost",price.fuel);tag.putInt("Wear",price.wear);
    }
  }
  final StationMenu menu;
  final ServerPlayer player;
  final Alchemy.Reaction row;
  final Price price;
  private final long revision;
  private final List<ItemStack> gear,items;
  private static List<ItemStack> gear(ServerPlayer p){
    return Arrays.stream(Garment.values()).map(g->p.getItemBySlot(g.slot()).copy()).toList();
  }
  AlchemyJob(StationMenu menu,ServerPlayer p,Alchemy.Reaction row){
    this.menu=menu;player=p;this.row=row;price=price(p,row);
    revision=Knowledge.get(p.server).revision(p.getUUID());
    gear=gear(p);
    items=List.of(menu.station.inventory.getItem(0).copy(),menu.station.inventory.getItem(1).copy(),menu.station.inventory.getItem(2).copy());
  }
  static boolean present(StationMenu menu,ServerPlayer p){
    return p.isAlive() && !p.isSpectator() && !p.hasDisconnected() && p.containerMenu==menu && menu.stillValid(p)
        && p.server.getPlayerList().getPlayer(p.getUUID())==p && !WorkshopBlock.proxy(menu.station.getBlockState());
  }
  boolean valid(){
    if(!present(menu,player)||revision!=Knowledge.get(player.server).revision(player.getUUID()))return false;
    var table=menu.station;
    for(int i=0;i<3;i++)if(!ItemStack.matches(items.get(i),table.inventory.getItem(i)))return false;
    for(var g:Garment.values())if(!ItemStack.matches(gear.get(g.ordinal()),player.getItemBySlot(g.slot())))return false;
    return table.amount()>=price.fuel;
  }
  boolean commit(double roll){
    var t=menu.station;
    if(!valid()||recipe(t)!=row||!check(t,player,row).equals("ready")||!price.equals(price(player,row)))return false;
    boolean broken=roll<price.fracture;
    var crystal=broken?ItemStack.EMPTY:TransmutationCrystal.spend(items.get(1),price.wear);
    var result=row.product();
    result.grow(items.get(2).getCount());
    t.outcome=(Math.abs(t.outcome)+1)*(broken?-1:1);
    t.spend(price.fuel);
    t.inventory.removeItem(0,row.input());
    t.inventory.setItem(1,crystal);
    if(!broken){
      t.inventory.setItem(2,result);
      var k=Knowledge.get(player.server);
      if(!k.discovered(player.getUUID(),row.key()))k.learn(player.getUUID(),"ALCHEMY",row.key(),row.note());
    }else{
      var level=player.serverLevel();var pos=t.getBlockPos();
      level.playSound(null,pos,SoundEvents.GLASS_BREAK,SoundSource.BLOCKS,.85f,1.35f);
      level.sendParticles(new net.minecraft.core.particles.ItemParticleOption(net.minecraft.core.particles.ParticleTypes.ITEM,items.get(1)),
          pos.getX()+.5,pos.getY()+1.4,pos.getZ()+.5,16,.2,.1,.2,.08);
    }
    return true;
  }
}

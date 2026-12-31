package dev.luminancy;

import java.util.*;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;

/** All changes are applied to the authoritative stack in packet order. */
public final class SpellRotation {
  public enum Action { OPEN, CLOSE, TOGGLE, SELECT, ALL, NONE, NEXT, PREVIOUS }
  private static final Map<ServerPlayer,ItemStack> open=new WeakHashMap<>();
  static boolean open(ServerPlayer p){return open.get(p)==p.getMainHandItem();}
  static void close(ServerPlayer p){open.remove(p);}
  static void handle(ServerPlayer p,int slot,UUID wand,Action action,String id,boolean skip){
    if(action==Action.CLOSE){close(p);return;}
    var held=p.getMainHandItem();
    if(p.getInventory().selected!=slot||!p.isAlive()||p.isSpectator()||p.containerMenu!=p.inventoryMenu
        ||!WheelEntry.wand(held)||held.getCount()!=1||!Spell.identity(held).equals(wand))return;
    if(action==Action.OPEN){
      open.put(p,held);
      if(p.getUseItem()==held)p.stopUsingItem();
      return;
    }
    if((action==Action.NEXT||action==Action.PREVIOUS)==open(p))return;
    var timers=p.getPersistentData().getCompound(Spell.COOLDOWNS);
    if(apply(p,held,action,Spell.byId(id),s->skip&&timers.getLong(s.id)>p.level().getGameTime())){
      p.getInventory().setChanged();
      p.inventoryMenu.broadcastChanges();
      if(Spell.active(held)!=null)GuideProgress.mark(p,"select");
    }
  }
  public static boolean apply(Player p,ItemStack wand,Action action,Spell spell,Predicate<Spell> skip){
    var view=Spell.accessible(p,wand);
    var choices=Spell.prepared(view);
    switch(action){
      case TOGGLE,SELECT -> {
        if(!choices.contains(spell))return false;
        if(action==Action.SELECT)return Spell.select(wand,spell);
        Spell.enable(wand,spell,!Spell.enabled(wand,spell));
      }
      case ALL -> choices.forEach(s->Spell.enable(wand,s,true));
      case NONE -> {
        var data=wand.getTagElement(Spell.KEY);
        if(data!=null){data.put("Enabled",new net.minecraft.nbt.ListTag());data.remove("Active");}
      }
      case NEXT,PREVIOUS -> {
        var active=Spell.active(view);
        int step=action==Action.NEXT?1:-1;
        int index=active==null?(step>0?-1:0):choices.indexOf(active);
        for(int i=0;i<choices.size();i++){
          index=Math.floorMod(index+step,choices.size());
          var s=choices.get(index);
          if(Spell.enabled(view,s)&&!skip.test(s))return Spell.select(wand,s);
        }
        return false;
      }
      default -> {return false;}
    }
    return true;
  }
}

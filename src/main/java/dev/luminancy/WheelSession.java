package dev.luminancy;

import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** The server pins a brief wheel session to the actual held object. Never identify tools by their tags alone. */
@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID)
public final class WheelSession {
  private record Target(long session,int slot,ItemStack held,int count,int installed,net.minecraft.core.BlockPos pos,int disabled) {
    boolean current(ServerPlayer p){
      if(WheelEntry.disabled(Spell.accessible(p,held))!=disabled)return false;
      if(pos!=null){
        if(!p.getMainHandItem().isEmpty())return false;
        var t=PlacedPowers.target(p);
        if(t==null || !pos.equals(t.pos()) || held!=t.stack())return false;
      }else if(held!=p.getMainHandItem())return false;
      return p.isAlive() && !p.isSpectator() && p.containerMenu==p.inventoryMenu
          && p.getInventory().selected==slot
          && held.getCount()==count && installed!=0 && WheelEntry.installed(Spell.accessible(p,held))==installed;
    }
  }
  private static final Map<ServerPlayer,Target> active=new WeakHashMap<>();

  static void open(ServerPlayer p,long id,int slot,int item,int installed){
    var held=Spell.accessible(p,p.getMainHandItem());
    open(p,id,slot,item,installed,held.getCount(),WheelEntry.disabled(held));
  }
  static void open(ServerPlayer p,long id,int slot,int item,int installed,int count,int disabled){
    var t=p.getMainHandItem().isEmpty()?PlacedPowers.target(p):null;
    var target=new Target(id,slot,t==null?p.getMainHandItem():t.stack(),count,installed,t==null?null:t.pos(),disabled);
    active.remove(p);
    if(!target.current(p) || Item.getId(target.held.getItem())!=item){
      LuminaNetwork.dismissWheel(p,id);
      return;
    }
    active.put(p,target);
  }
  static void edit(ServerPlayer p,long id,int disabled){
    var target=active.get(p);
    if(target==null || target.session!=id)return;
    if(disabled==-1){active.remove(p);return;}
    if(!target.current(p) || (disabled & ~target.installed)!=0 || !WheelEntry.change(target.held,
        disabled | (WheelEntry.installed(target.held) & ~target.installed))){
      active.remove(p);
      LuminaNetwork.dismissWheel(p,id);
      return;
    }
    if(!WheelEntry.wand(target.held))GuideProgress.mark(p,"wheel");
    active.put(p,new Target(id,target.slot,target.held,target.count,target.installed,target.pos,disabled));
    if(target.pos!=null){
      PlacedPowers.put(p.serverLevel(),target.pos,target.held,p.getUUID());
      return;
    }
    p.getInventory().setChanged();
    // Vanilla's equipment comparison also sends changed stack tags to tracking clients.
    p.inventoryMenu.broadcastChanges();
  }
  @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e){
    if(e.phase!=TickEvent.Phase.END || !(e.player instanceof ServerPlayer p))return;
    if(!SpellRotation.open(p))SpellRotation.close(p);
    var target=active.get(p);
    if(target!=null && !target.current(p)){
      active.remove(p);
      LuminaNetwork.dismissWheel(p,target.session);
    }
  }
  @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){active.remove(e.getEntity());if(e.getEntity() instanceof ServerPlayer p)SpellRotation.close(p);}
}

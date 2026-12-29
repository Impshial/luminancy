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
  private record Target(long session,int slot,ItemStack held,int installed) {
    boolean current(ServerPlayer p){
      return p.isAlive() && !p.isSpectator() && p.containerMenu==p.inventoryMenu
          && p.getInventory().selected==slot && held==p.getMainHandItem()
          && held.getCount()==1 && (installed!=0||WheelEntry.wand(held)) && WheelEntry.installed(Spell.accessible(p,held))==installed;
    }
  }
  private static final Map<ServerPlayer,Target> active=new WeakHashMap<>();

  static void open(ServerPlayer p,long id,int slot,int item,int installed){
    var target=new Target(id,slot,p.getMainHandItem(),installed);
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
    p.getInventory().setChanged();
    // Vanilla's equipment comparison also sends changed stack tags to tracking clients.
    p.inventoryMenu.broadcastChanges();
  }
  @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e){
    if(e.phase!=TickEvent.Phase.END || !(e.player instanceof ServerPlayer p))return;
    var target=active.get(p);
    if(target!=null && !target.current(p)){
      active.remove(p);
      LuminaNetwork.dismissWheel(p,target.session);
    }
  }
  @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){active.remove(e.getEntity());}
}

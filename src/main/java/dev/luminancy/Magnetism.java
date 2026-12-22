package dev.luminancy;

import java.util.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID)
public final class Magnetism {
  private static boolean magnet(ItemStack stack){
    return Imbuement.MAGNETISM.installed(stack) && Imbuement.eligible(stack);
  }
  private static boolean loose(Entity entity){
    return entity.isAlive() && !entity.isPassenger() && (entity instanceof ExperienceOrb
        || entity instanceof ItemEntity item && !item.hasPickUpDelay() && !item.getItem().isEmpty());
  }
  @SubscribeEvent public static void attract(TickEvent.LevelTickEvent e){
    if(e.phase!=TickEvent.Phase.END || !(e.level instanceof ServerLevel level))return;
    Map<Entity,ServerPlayer> closest=null;
    for(var player:level.players()){
      if(!player.isAlive() || player.isSpectator() || !player.isHolding(Magnetism::magnet))continue;
      if(closest==null)closest=new HashMap<>();
      for(var drop:level.getEntities(player,player.getBoundingBox().inflate(8),Magnetism::loose)){
        if(drop instanceof ItemEntity item && item.target!=null && !item.target.equals(player.getUUID()))continue;
        double distance=drop.distanceToSqr(player);
        if(distance>64)continue;
        var other=closest.get(drop);
        if(other==null || distance<drop.distanceToSqr(other)
            || distance==drop.distanceToSqr(other) && player.getId()<other.getId())closest.put(drop,player);
      }
    }
    if(closest!=null)closest.forEach(Magnetism::pull);
  }
  private static void pull(Entity drop,ServerPlayer player){
    var delta=player.position().add(0,.2,0).subtract(drop.position());
    double distance=delta.length();
    if(distance<.28)return;
    var velocity=delta.scale(Math.min(.42,distance*.37)/distance);
    drop.setDeltaMovement(drop.getDeltaMovement().lerp(velocity,.33));
    drop.hasImpulse=true;
    // Pickup (including ownership, inventory room, Mending and XP) stays vanilla.
  }
}

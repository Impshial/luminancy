package dev.luminancy;

import java.util.*;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.server.level.*;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.Tags;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import static dev.luminancy.Imbuement.*;
import static dev.luminancy.ImbuementBalance.*;

@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID)
public final class SwordEffects {
  // Sweep damage looks like a direct attack in 1.20.1. Match the original target once.
  private record Swing(int target,long tick){}
  private static final Map<ServerPlayer,Swing> swings=new WeakHashMap<>();

  @SubscribeEvent(priority=EventPriority.LOWEST)
  public static void swing(AttackEntityEvent event){
    if(event.getEntity() instanceof ServerPlayer p && family(p.getMainHandItem())==Family.SWORD)
      swings.put(p,new Swing(event.getTarget().getId(),p.level().getGameTime()));
  }
  static boolean executes(float hp,float max){return hp>0 && hp<max*EXECUTE;}
  @SubscribeEvent(priority=EventPriority.LOWEST)
  public static void hit(LivingDamageEvent event){
    var source=event.getSource();
    if(event.getAmount()<=0 || !source.is(DamageTypes.PLAYER_ATTACK)
        || !(source.getDirectEntity() instanceof ServerPlayer p) || !(event.getEntity() instanceof Mob target))return;
    var swing=swings.remove(p);
    if(swing==null || swing.target!=target.getId() || swing.tick!=p.level().getGameTime())return;
    var sword=p.getMainHandItem();
    if(EXECUTION.installed(sword) && target instanceof Enemy && !target.getType().is(Tags.EntityTypes.BOSSES)
        && target.getType()!=EntityType.WITHER && target.getType()!=EntityType.ENDER_DRAGON
        && executes(target.getHealth(),target.getMaxHealth()))
      event.setAmount(Math.max(event.getAmount(),target.getHealth()));
    if(FROSTBIND.installed(sword))target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,FROST_TICKS,FROST_AMPLIFIER),p);
    if(AFTERIMAGE.installed(sword))Afterimage.cast(p,target);
    if(CHAIN_LIGHTNING.installed(sword) && p.getRandom().nextFloat()<CHAIN_CHANCE)chain(p,target);
  }
  @SubscribeEvent(priority=EventPriority.LOWEST)
  public static void kill(LivingDeathEvent event){
    if(event.getEntity() instanceof Enemy && event.getSource().getEntity() instanceof ServerPlayer p
        && SIPHON.installed(p.getMainHandItem()) && p.isAlive())p.heal(HEAL);
  }
  static void chain(ServerPlayer p,LivingEntity start){
    var level=p.serverLevel();
    var visited=new HashSet<LivingEntity>();
    visited.add(start);
    var path=new ArrayList<Vec3>(JUMPS+1);
    path.add(start.getBoundingBox().getCenter());
    var current=start;
    for(int jump=0;jump<JUMPS;jump++){
      var from=current;
      var next=level.getEntitiesOfClass(Mob.class,from.getBoundingBox().inflate(RANGE),
          e->e instanceof Enemy && e.isAlive() && !visited.contains(e) && !p.isAlliedTo(e)
            && e.distanceToSqr(from)<=RANGE*RANGE && from.hasLineOfSight(e))
          .stream().min(Comparator.comparingDouble(e->e.distanceToSqr(from))).orElse(null);
      if(next==null)break;
      visited.add(next);
      path.add(next.getBoundingBox().getCenter());
      next.hurt(level.damageSources().indirectMagic(p,p),ARC_DAMAGE);
      current=next;
    }
    if(path.size()<2)return;
    LuminaNetwork.chainStrike(level,path);
    // One sharp crack with a short thunder tail per chain, regardless of the number of jumps.
    var at=path.get(0);
    level.playSound(null,at.x,at.y,at.z,SoundEvents.LIGHTNING_BOLT_IMPACT,SoundSource.PLAYERS,1.65f,1.12f);
    level.playSound(null,at.x,at.y,at.z,SoundEvents.LIGHTNING_BOLT_THUNDER,SoundSource.PLAYERS,.65f,1.65f);
  }
}

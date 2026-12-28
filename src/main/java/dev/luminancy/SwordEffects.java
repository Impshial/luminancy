package dev.luminancy;

import java.util.*;
import net.minecraft.core.particles.*;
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
    var current=start;
    for(int jump=0;jump<JUMPS;jump++){
      var from=current;
      var next=level.getEntitiesOfClass(Mob.class,from.getBoundingBox().inflate(RANGE),
          e->e instanceof Enemy && e.isAlive() && !visited.contains(e) && !p.isAlliedTo(e)
            && e.distanceToSqr(from)<=RANGE*RANGE && from.hasLineOfSight(e))
          .stream().min(Comparator.comparingDouble(e->e.distanceToSqr(from))).orElse(null);
      if(next==null)break;
      visited.add(next);
      arc(level,current.getBoundingBox().getCenter(),next.getBoundingBox().getCenter());
      next.hurt(level.damageSources().indirectMagic(p,p),ARC_DAMAGE);
      current=next;
    }
  }
  private static void arc(ServerLevel w,Vec3 a,Vec3 b){
    var last=a;
    for(int i=1;i<=6;i++){
      var end=i==6?b:a.lerp(b,i/6d).add((w.random.nextDouble()-.5)*.36,
          (w.random.nextDouble()-.5)*.48,(w.random.nextDouble()-.5)*.36);
      int n=Math.max(1,(int)Math.ceil(last.distanceTo(end)*9));
      for(int k=0;k<n;k++){
        var pos=last.lerp(end,k/(double)n);
        w.sendParticles(ParticleTypes.ELECTRIC_SPARK,pos.x,pos.y,pos.z,1,0,0,0,0);
      }
      last=end;
    }
  }
}

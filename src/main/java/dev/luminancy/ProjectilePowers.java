package dev.luminancy;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.tags.*;
import net.minecraft.world.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.*;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.player.*;
import net.minecraftforge.event.entity.player.PlayerInteractEvent.*;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import static dev.luminancy.Imbuement.*;
import static dev.luminancy.Powers.*;
import static dev.luminancy.ImbuementBalance.*;

@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID)
public final class ProjectilePowers {
  private static final String SHOT="luminancy:shot",AMMO="luminancy:ammunition";
  private static final Map<ServerLevel,Set<AbstractArrow>> flying=new WeakHashMap<>();
  private static final Map<ServerLevel,List<Marker>> markers=new WeakHashMap<>();
  private record Marker(UUID player,int entity,Vec3 pos,long end,boolean health,boolean trail,boolean stasis){}
  private static final Map<ServerPlayer,Long> braced=new WeakHashMap<>();
  private static final int FIELD_TIME=60,GUIDE_TIME=200;
  // Forge fires ArrowLoose before the final durability point is spent. Looking up
  // either hand in EntityJoinLevelEvent loses that shot and confuses dual wielding.
  private record Release(long tick,ItemStack bow,Deque<ItemStack> rounds){}
  private static final Map<ServerPlayer,Release> releases=new WeakHashMap<>();
  @SubscribeEvent(priority=EventPriority.LOWEST) public static void release(ArrowLooseEvent event){
    if(!(event.getEntity() instanceof ServerPlayer p))return;
    releases.remove(p);
    var bow=event.getBow();
    var rounds=new ArrayDeque<ItemStack>();
    if(bow.is(Items.BOW)){
      if(BowItem.getPowerForTime(event.getCharge())<.1f)return;
      var ammo=p.getProjectile(bow);
      rounds.add(ammo.isEmpty()?new ItemStack(Items.ARROW):snapshot(ammo));
    }else if(bow.is(Items.CROSSBOW) && bow.hasTag()){
      for(var entry:bow.getTag().getList("ChargedProjectiles",Tag.TAG_COMPOUND)){
        var ammo=ItemStack.of((CompoundTag)entry);
        if(ammo.getItem() instanceof ArrowItem)rounds.add(ammo);
      }
    }
    if(!rounds.isEmpty())releases.put(p,new Release(p.level().getGameTime(),snapshot(bow),rounds));
  }
  private static ItemStack ammo(AbstractArrow a){return ItemStack.of(a.getPersistentData().getCompound(AMMO));}
  private static ItemStack weapon(AbstractArrow a){return ItemStack.of(a.getPersistentData().getCompound(SHOT));}
  public static ItemStack pickup(ItemStack out,AbstractArrow a){
    if(a.getPersistentData().contains(AMMO))PlacedPowers.copy(ammo(a),out);
    return out;
  }
  private static boolean enabled(AbstractArrow a,Imbuement i){
    return i.enabled(weapon(a))||i.enabled(ammo(a));
  }
  private static void remember(AbstractArrow a,ItemStack weapon,ItemStack ammo){
    if(count(weapon)>0)a.getPersistentData().put(SHOT,snapshot(weapon).save(new CompoundTag()));
    if(count(ammo)>0)a.getPersistentData().put(AMMO,snapshot(ammo).save(new CompoundTag()));
  }
  @SubscribeEvent(priority=EventPriority.LOWEST) public static void launch(EntityJoinLevelEvent e){
    if(!(e.getLevel() instanceof ServerLevel w) || !(e.getEntity() instanceof AbstractArrow a))return;
    var data=a.getPersistentData();
    if(!e.loadedFromDisk() && !data.contains(SHOT) && !data.contains(AMMO) && a.getOwner() instanceof ServerPlayer p){
      if(a instanceof ThrownTrident t)remember(a,(ItemStack)read(t,ThrownTrident.class,"f_37555_"),ItemStack.EMPTY);
      else{
        var release=releases.get(p);
        if(release==null || release.tick()!=w.getGameTime() || release.bow().is(Items.CROSSBOW)!=a.shotFromCrossbow())return;
        var bow=release.bow();
        var ammo=release.rounds().removeFirst();
        if(release.rounds().isEmpty())releases.remove(p);
        remember(a,bow,ammo);
        if(MULTISHOT.enabled(bow)){
          for(int sign:new int[]{-1,1}){
            var extra=(ammo.getItem() instanceof ArrowItem it?it:(ArrowItem)Items.ARROW).createArrow(w,ammo,p);
            remember(extra,bow,ammo);
            extra.setBaseDamage(a.getBaseDamage());extra.setCritArrow(a.isCritArrow());extra.setKnockback(a.getKnockback());
            extra.setRemainingFireTicks(a.getRemainingFireTicks());
            extra.pickup=AbstractArrow.Pickup.DISALLOWED;
            Vec3 v=a.getDeltaMovement().yRot(.14f*sign);
            extra.shoot(v.x,v.y,v.z,(float)v.length(),0);w.addFreshEntity(extra);
          }
        }
      }
    }
    if(data.contains(SHOT)||data.contains(AMMO))flying.computeIfAbsent(w,k->new HashSet<>()).add(a);
  }
  @SubscribeEvent public static void leave(EntityLeaveLevelEvent e){
    if(e.getEntity() instanceof AbstractArrow a && flying.get(e.getLevel())!=null)flying.get(e.getLevel()).remove(a);
  }
  private static void marker(ServerPlayer p,int entity,Vec3 v,int time,boolean hp,boolean trail,boolean stasis){
    var w=p.serverLevel();
    markers.computeIfAbsent(w,k->new ArrayList<>()).add(new Marker(p.getUUID(),entity,v,w.getGameTime()+time,hp,trail,stasis));
  }
  @SubscribeEvent public static void tick(TickEvent.LevelTickEvent e){
    if(e.phase!=TickEvent.Phase.END || !(e.level instanceof ServerLevel w))return;
    for(var a:flying.getOrDefault(w,Set.of())){
      if(!(a.getOwner() instanceof ServerPlayer p) || a.isRemoved() || a.isNoPhysics() || a.tickCount>200
          || (boolean)read(a,AbstractArrow.class,"f_36703_"))continue;
      var v=a.getDeltaMovement();
      if(v.lengthSqr()<.01)continue;
      if(enabled(a,BREAKWATER) && a.isInWater() && !a.getPersistentData().getBoolean("Wave")){
        a.getPersistentData().putBoolean("Wave",true);
        var axis=v.multiply(1,0,1).normalize();
        for(var m:nearby(w,a.position(),6)){
          var d=m.position().subtract(a.position());double z=d.dot(axis);
          if(enemy(p,m) && m.hasLineOfSight(a) && z>=0 && z<=5 && d.lengthSqr()-z*z<4)
            push(m,axis.yRot(axis.cross(d).y>0?1.57f:-1.57f).add(0,.25,0));
        }
        for(int i=0;i<10;i++){var at=a.position().add(axis.scale(i*.5));w.sendParticles(ParticleTypes.SPLASH,at.x,at.y,at.z,6,.4,.1,.4,.08);}
      }
      if(enabled(a,HOMING)){
        var target=nearby(w,a.position(),14).stream().filter(m->enemy(p,m) && m.hasLineOfSight(a)
          && !a.getPersistentData().getBoolean("Hit"+m.getId())
          && m.getEyePosition().subtract(a.position()).normalize().dot(v.normalize())>.87)
          .max(Comparator.comparingDouble(m->m.getEyePosition().subtract(a.position()).normalize().dot(v.normalize()))).orElse(null);
        if(target!=null)push(a,v.normalize().lerp(target.getEyePosition().subtract(a.position()).normalize(),.23).normalize().scale(v.length()));
      }
    }
    var list=markers.get(w);
    if(list==null)return;
    list.removeIf(m->m.end<w.getGameTime());
    if(w.getGameTime()%4!=0)return;
    for(var m:list){
      var player=w.getPlayerByUUID(m.player);
      if(!(player instanceof ServerPlayer p))continue;
      if(m.stasis)for(var t:nearby(w,m.pos,3))if(enemy(p,t) &&
          w.clip(new ClipContext(t.getEyePosition(),m.pos,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,t)).getType()==HitResult.Type.MISS)
        t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,10,4));
      if(m.entity<0){spark(w,m.pos);continue;}
      if(w.getEntity(m.entity) instanceof LivingEntity target && target.isAlive()){
        if(m.trail)mark(p,target.position().add(0,.3,0));
        if(m.health && target.hasEffect(MobEffects.GLOWING))hint(p,target.getName().getString()+"  "+(int)Math.ceil(target.getHealth())+" HP");
      }
    }
  }
  private static void fieldAt(AbstractArrow a,ServerPlayer p,Vec3 v){
    if(enabled(a,STASIS))marker(p,-1,v,FIELD_TIME,false,false,true);
    if(enabled(a,GUIDING_LIGHT)){
      var n=new CompoundTag();n.putLong("Position",BlockPos.containing(v).asLong());n.putInt("Ticks",GUIDE_TIME);
      for(var player:p.serverLevel().players())if(player.distanceToSqr(v)<4096)LuminaNetwork.update(player,"guide_light",n);
    }
  }
  @SubscribeEvent(priority=EventPriority.LOWEST) public static void impact(ProjectileImpactEvent e){
    var shot=e.getProjectile();
    if(!(shot.level() instanceof ServerLevel w))return;
    if(e.getRayTraceResult() instanceof EntityHitResult hit && hit.getEntity() instanceof ServerPlayer d
        && (shot instanceof AbstractArrow || shot instanceof Snowball || shot instanceof ThrownEgg)
        && PARRY.enabled(d.getUseItem()) && d.getTicksUsingItem()<4 && d.getLookAngle().dot(shot.getDeltaMovement())<0
        && !shot.getPersistentData().getBoolean("luminancy:returned") && !(shot instanceof ThrownTrident)){
      shot.getPersistentData().putBoolean("luminancy:returned",true);shot.setOwner(d);
      push(shot,shot.getDeltaMovement().reverse());
      if(shot instanceof AbstractArrow)e.setImpactResult(ProjectileImpactEvent.ImpactResult.SKIP_ENTITY);
      else e.setCanceled(true);
      wear(d,d.getUsedItemHand());return;
    }
    if(!(shot instanceof AbstractArrow a) || !(a.getOwner() instanceof ServerPlayer p))return;
    if(!(e.getRayTraceResult() instanceof BlockHitResult hit))return;
    var v=hit.getLocation();var q=hit.getBlockPos().relative(hit.getDirection());
    fieldAt(a,p,v);
    if(enabled(a,WHISTLER) && !a.getPersistentData().getBoolean("luminancy:whistled")){
      a.getPersistentData().putBoolean("luminancy:whistled",true);
      sound(w,q,SoundEvents.ARROW_HIT_PLAYER);marker(p,-1,v,100,false,false,false);
    }
    if(enabled(a,ILLUMINATE) && edit(p,q) && w.isEmptyBlock(q)){
      var torch=hit.getDirection().getAxis().isHorizontal()?Blocks.WALL_TORCH.defaultBlockState()
          .setValue(WallTorchBlock.FACING,hit.getDirection()):Blocks.TORCH.defaultBlockState();
      if(torch.canSurvive(w,q))w.setBlockAndUpdate(q,torch);
    }
    if(enabled(a,SOUNDING) && (a.isInWater() || w.getFluidState(q).is(FluidTags.WATER))){
      int left=32;
      for(var b:BlockPos.withinManhattan(q,8,8,8))if(b.distSqr(q)<=64 && open(w,b) && w.getFluidState(b.below()).is(FluidTags.WATER)){
        var n=new CompoundTag();n.putLong("Position",b.asLong());n.putInt("Ticks",100);
        LuminaNetwork.update(p,"outline",n);if(--left==0)break;
      }
    }
  }
  @SubscribeEvent(priority=EventPriority.LOWEST) public static void damage(LivingDamageEvent e){
    if(e.getAmount()<=0 || !(e.getSource().getEntity() instanceof ServerPlayer p))return;
    var t=e.getEntity();
    if(friend(p,t) || t instanceof Player target && !p.canHarmPlayer(target))return;
    if(e.getSource().getDirectEntity()==p && p.getMainHandItem().is(Items.TRIDENT) && FROSTBIND.enabled(p.getMainHandItem()))chill(t);
    if(!(e.getSource().getDirectEntity() instanceof AbstractArrow a) || !a.getPersistentData().contains(SHOT) && !a.getPersistentData().contains(AMMO))return;
    var w=p.serverLevel();var v=t.position();
    fieldAt(a,p,v);
    if(enabled(a,FROSTBIND))chill(t);
    if(enabled(a,UNDERTOW) && t instanceof Mob && !boss(t)){
      var d=p.position().subtract(v);shift(t,d.normalize().scale(Math.min(4,Math.max(0,d.length()-1))));
    }
    if(enabled(a,SNARE) && t instanceof Mob && !boss(t)){
      var n=new CompoundTag();n.putDouble("X",v.x);n.putDouble("Z",v.z);n.putLong("End",w.getGameTime()+60);
      t.getPersistentData().put(SNARE.id,n);
    }
    if(enabled(a,WITNESS)||enabled(a,BEACON_SHOT))marker(p,t.getId(),v,200,enabled(a,WITNESS),enabled(a,BEACON_SHOT),false);
    int shards=enabled(a,SHATTERPOINT)?3:0,glow=enabled(a,CONTAGION)?4:0;
    int echo=enabled(a,STORM_WAKE) && t.isInWater() && use(p,STORM_WAKE,240)?3:0;
    var data=a.getPersistentData();
    boolean bounce=enabled(a,RICOCHET) && data.getInt("Bounces")<3 && !data.getBoolean("luminancy:ricocheted");
    if(shards+glow+echo==0&&!bounce)return;
    data.putBoolean("Hit"+t.getId(),true);
    for(var u:nearby(w,v,6)){
      if(u==t || !enemy(p,u) || !t.hasLineOfSight(u))continue;
      if(glow>0 && t.distanceToSqr(u)<=25){u.addEffect(new MobEffectInstance(MobEffects.GLOWING,120));glow--;}
      if(shards>0 && t.distanceToSqr(u)<=9){u.hurt(w.damageSources().indirectMagic(p,p),2);shards--;spark(w,u.getEyePosition());}
      if(echo>0 && u.isInWater()){u.hurt(w.damageSources().indirectMagic(p,p),e.getAmount()/2);echo--;spark(w,u.getEyePosition());}
      if(bounce && !data.getBoolean("Hit"+u.getId())){
        bounce=false;
        var arrow=new Arrow(w,p);arrow.setPos(t.getEyePosition());
        arrow.pickup=AbstractArrow.Pickup.DISALLOWED;arrow.setBaseDamage(a.getBaseDamage());
        arrow.getPersistentData().merge(data);
        arrow.getPersistentData().putInt("Bounces",data.getInt("Bounces")+1);
        data.putBoolean("luminancy:ricocheted",true);
        Vec3 d=u.getEyePosition().subtract(t.getEyePosition()).normalize();
        arrow.setPos(arrow.position().add(d));arrow.shoot(d.x,d.y,d.z,2,0);
        w.addFreshEntity(arrow);
      }
    }
  }
  static void chill(LivingEntity t){t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,FROST_TICKS,FROST_AMPLIFIER));}
  @SubscribeEvent public static void hold(LivingEvent.LivingTickEvent e){
    var t=e.getEntity();if(!(t.level() instanceof ServerLevel w) || !t.getPersistentData().contains(SNARE.id))return;
    var n=t.getPersistentData().getCompound(SNARE.id);
    if(w.getGameTime()>=n.getLong("End")){t.getPersistentData().remove(SNARE.id);return;}
    var d=new Vec3(n.getDouble("X")-t.getX(),0,n.getDouble("Z")-t.getZ());
    if(d.length()>2)shift(t,d.normalize().scale(d.length()-2));
  }
  @SubscribeEvent(priority=EventPriority.LOWEST) public static void block(ShieldBlockEvent e){
    if(!(e.getEntity() instanceof ServerPlayer p) || e.getBlockedDamage()<=0)return;
    var s=p.getUseItem();
    if(BRACE.enabled(s) && p.isShiftKeyDown())braced.put(p,p.level().getGameTime());
    if(REPRISAL.enabled(s) && e.getDamageSource().getDirectEntity() instanceof LivingEntity t && !friend(p,t) && use(p,REPRISAL,100))t.setSecondsOnFire(2);
    if(LAST_STAND.enabled(s) && p.getHealth()<6 && use(p,LAST_STAND,1200))
      for(var t:nearby(p.serverLevel(),p.position(),5))if(friend(p,t))t.addEffect(new MobEffectInstance(MobEffects.ABSORPTION,160));
  }
  @SubscribeEvent public static void knockback(LivingKnockBackEvent e){
    if(e.getEntity() instanceof ServerPlayer p && Objects.equals(braced.remove(p),p.level().getGameTime()))e.setCanceled(true);
  }
}

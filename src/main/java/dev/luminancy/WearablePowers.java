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
import net.minecraftforge.event.entity.item.ItemTossEvent;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.player.*;
import net.minecraftforge.event.entity.player.PlayerInteractEvent.*;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import static dev.luminancy.Imbuement.*;
import static dev.luminancy.Powers.*;
import net.minecraft.world.entity.animal.horse.*;
import net.minecraftforge.event.PlayLevelSoundEvent;
import static net.minecraft.world.entity.EquipmentSlot.*;

@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID)
public final class WearablePowers {
  private static final class State {
    ItemStack held=ItemStack.EMPTY,other=ItemStack.EMPTY;
    long attacked;
    int crouch,still,focus,barrier,hits,renew,food=-1;
    float previousHealth=Float.MAX_VALUE;
    final Set<UUID> intercepted=new HashSet<>();
    long safeTime;
    BlockPos ore,safe;
    Vec3 last,barrierAt;
    boolean jumped;
    net.minecraft.resources.ResourceKey<Level> dim;

  }
  private static final Map<ServerPlayer,State> players=new WeakHashMap<>();
  private static State info(ServerPlayer p){return players.computeIfAbsent(p,k->new State());}
  // A disarm produces a new item during the hostile attack. Never reconstruct a
  // stack from the snapshot, which would duplicate it on a canceled drop.
  @SubscribeEvent(priority=EventPriority.HIGHEST)
  public static void attacked(LivingAttackEvent event){
    if(!(event.getEntity() instanceof ServerPlayer p) || !(event.getSource().getEntity() instanceof Enemy)
        || !SAFE_KEEPING.enabled(p.getItemBySlot(CHEST)))return;
    var state=info(p);state.attacked=p.level().getGameTime();
    state.held=p.getMainHandItem().copy();state.other=p.getOffhandItem().copy();
  }
  @SubscribeEvent public static void tossed(ItemTossEvent event){
    if(event.getPlayer() instanceof ServerPlayer p){
      var s=info(p);s.held=s.other=ItemStack.EMPTY;
    }
  }
  @SubscribeEvent(priority=EventPriority.LOWEST)
  public static void disarmed(EntityJoinLevelEvent event){
    if(!(event.getLevel() instanceof ServerLevel w) || !(event.getEntity() instanceof ItemEntity drop)
        || event.loadedFromDisk() || drop.getAge()!=0)return;
    for(var p:w.getEntitiesOfClass(ServerPlayer.class,drop.getBoundingBox().inflate(1.5))){
      var s=players.get(p);
      if(s==null || s.attacked!=w.getGameTime() || !p.isAlive() || !SAFE_KEEPING.enabled(p.getItemBySlot(CHEST))
          || drop.target!=null && !drop.target.equals(p.getUUID()) || drop.getOwner()!=null && drop.getOwner()!=p)continue;
      var item=drop.getItem();
      if(!((p.getMainHandItem().isEmpty() && ItemStack.matches(item,s.held))
          || (p.getOffhandItem().isEmpty() && ItemStack.matches(item,s.other))))continue;
      int slot=p.getInventory().getFreeSlot();if(slot<0)continue;
      event.setCanceled(true);p.getInventory().setItem(slot,item);s.held=s.other=ItemStack.EMPTY;
      p.getInventory().setChanged();return;
    }
  }
  public static void motion(ServerPlayer p,int key){
    if(!p.isAlive()||p.isSpectator()||p.isPassenger()||p.isFallFlying()||p.getAbilities().flying||p.isInWater())return;
    var s=info(p);
    if(key==2 && p.getMainHandItem().isEmpty() && p.isShiftKeyDown())ExplorerPowers.whistle(p);
    if(key==0 && !s.jumped && !p.onGround() && AIR_STEP.enabled(p.getItemBySlot(FEET))){
      push(p,p.getDeltaMovement().multiply(1,0,1).add(0,.42,0));s.jumped=true;
    }
    if(Math.abs(key)==1 && p.onGround() && SIDESTEP.enabled(p.getItemBySlot(LEGS)) && use(p,SIDESTEP,100)){
      var d=Vec3.directionFromRotation(0,p.getYRot()-90*key).scale(.25);
      var at=p.position();
      for(int i=0;i<8;i++){
        var next=at.add(d);
        if(!edit(p,BlockPos.containing(next)) || !p.level().noCollision(p,p.getBoundingBox().move(next.subtract(p.position())))
            || p.level().noCollision(p,p.getBoundingBox().move(next.subtract(p.position())).move(0,-.2,0)))break;
        at=next;
      }
      p.connection.teleport(at.x,at.y,at.z,p.getYRot(),p.getXRot());
    }
  }
  @SubscribeEvent public static void sound(PlayLevelSoundEvent e){
    if(!(e.getLevel() instanceof ServerLevel w) || e.getNewVolume()<=0 || e.getSource()!=SoundSource.HOSTILE)return;
    Vec3 v=e instanceof PlayLevelSoundEvent.AtEntity a?a.getEntity().position():e instanceof PlayLevelSoundEvent.AtPosition a?a.getPosition():null;
    if(v==null)return;
    for(var p:w.players())if(p.distanceToSqr(v)<=100 && ECHO_SENSE.enabled(p.getItemBySlot(HEAD))){
      var d=v.subtract(p.position());var n=new CompoundTag();n.putFloat("Angle",(float)Math.toDegrees(Math.atan2(-d.x,d.z)));
      LuminaNetwork.update(p,"echo_direction",n);
    }
  }
  public static void outline(ServerPlayer p,BlockPos q,int ticks){
    var n=new CompoundTag();n.putLong("Position",q.asLong());n.putInt("Ticks",ticks);LuminaNetwork.update(p,"outline",n);
  }
  private static void helmet(ServerPlayer p,State s,ItemStack head){
    var w=p.serverLevel();
    if(s.crouch>=40 && CLARITY.enabled(head) && (p.hasEffect(MobEffects.BLINDNESS)||p.hasEffect(MobEffects.DARKNESS)) && use(p,CLARITY,600)){
      p.removeEffect(MobEffects.BLINDNESS);p.removeEffect(MobEffects.DARKNESS);s.crouch=0;
    }
    if(SURVEYOR.enabled(head) && p.pick(p.getBlockReach(),1,false) instanceof BlockHitResult h && h.getType()==HitResult.Type.BLOCK
        && w.getBlockState(h.getBlockPos()).is(net.minecraftforge.common.Tags.Blocks.ORES)){
      if(!h.getBlockPos().equals(s.ore)){s.ore=h.getBlockPos();s.focus=0;}
      if(++s.focus==40){
        var ore=w.getBlockState(s.ore).getBlock();
        for(var q:BlockPos.withinManhattan(s.ore,12,12,12))if(q.distSqr(s.ore)<=144 && w.hasChunkAt(q)
            && w.getBlockState(q).is(ore) && exposed(w,q))outline(p,q,100);
      }
    }else{s.focus=0;s.ore=null;}
    if(!DEEP_RENEWAL.enabled(head))s.renew=0;
    else{
      if(w.getBlockState(p.blockPosition()).is(Blocks.BUBBLE_COLUMN) && p.getDeltaMovement().horizontalDistanceSqr()<.001){
        if(++s.renew>=100)state(head,DEEP_RENEWAL).putBoolean("Full",true);
      }else s.renew=0;
      if(p.getAirSupply()<=0 && state(head,DEEP_RENEWAL).getBoolean("Full")){
        p.setAirSupply(300);head.removeTagKey(DEEP_RENEWAL.id);
      }
    }
    if(!p.isUnderWater())return;
    if(AIR_GAUGE.enabled(head) && p.tickCount%30==0){
      BlockPos best=null;double distance=145;
      for(var q:BlockPos.withinManhattan(p.blockPosition(),12,12,12)){
        double d=q.distSqr(p.blockPosition());if(d<distance && open(w,q)){best=q.immutable();distance=d;}
      }
      if(best!=null)hint(p,"Air "+bearing(p.position(),best.getCenter()));
    }
    if(AIR_SHARE.enabled(head) && p.getAirSupply()>100 && use(p,AIR_SHARE,20)){
      for(var t:nearby(w,p.position(),3))if(t!=p && friend(p,t) && t.isUnderWater() && t.getAirSupply()<=0){
        int amount=Math.min(100,p.getAirSupply()-100);
        t.setAirSupply(t.getAirSupply()+amount);p.setAirSupply(p.getAirSupply()-amount);break;
      }
    }
  }
  private static void chest(ServerPlayer p,State s,ItemStack chest){
    var w=p.serverLevel();
    if(HEAT_SINK.enabled(chest) && p.isOnFire()){
      if(ready(p,HEAT_SINK))for(var u:nearby(w,p.position(),3))if(friend(p,u))u.clearFire();
      p.getPersistentData().putLong(HEAT_SINK.id,w.getGameTime()+600);
    }
    if(SECOND_WIND.enabled(chest)){
      if(p.getHealth()<6 && s.previousHealth>=6)use(p,SECOND_WIND,1800);
      long left=p.getPersistentData().getLong(SECOND_WIND.id)-w.getGameTime();
      if(left>=1640 && left<1800 && left%20==0)p.heal(1);
    }
    s.previousHealth=p.getHealth();
    if(!AEGIS.enabled(chest)){s.still=0;s.barrier=0;}
    if(s.barrierAt!=null && p.distanceToSqr(s.barrierAt)>.01)s.barrier=0;
    if(s.still>=40 && AEGIS.enabled(chest) && use(p,AEGIS,500)){
      s.barrier=100;s.hits=6;s.barrierAt=p.position();s.intercepted.clear();
    }
    boolean barrier=s.barrier>0 && s.hits>0;
    if(s.barrier>0)s.barrier--;
    boolean shield=INTERCEPTION.enabled(p.getUseItem()) && p.isBlocking();
    if(barrier || shield){
      var front=p.getLookAngle();
      if(barrier && p.tickCount%3==0)mark(p,p.getEyePosition().add(front));
      for(var a:w.getEntitiesOfClass(AbstractArrow.class,p.getBoundingBox().inflate(2.5))){
        var relative=a.position().subtract(p.getEyePosition());
        double ahead=front.dot(relative);
        if(a instanceof ThrownTrident || a.getOwner()==p || ahead<0 || relative.lengthSqr()-ahead*ahead>4
            || a.getOwner() instanceof Player owner && !owner.canHarmPlayer(p) || a.isNoPhysics()
            || front.dot(a.getDeltaMovement())>=0 || !p.hasLineOfSight(a))continue;
        if(barrier && s.hits>0 && s.intercepted.add(a.getUUID())){
          s.hits--;push(a,new Vec3(0,-.1,0));spark(w,a.position());
        }
        else if(shield)push(a,p.getEyePosition().subtract(a.position()).normalize().scale(a.getDeltaMovement().length()));
      }
    }
    if(!p.isFallFlying())return;
    var d=p.getDeltaMovement();var pos=p.blockPosition();
    if(AIR_BRAKE.enabled(chest) && p.isShiftKeyDown())push(p,d.scale(.85));
    if(THERMAL.enabled(chest) && ready(p,THERMAL)){
      for(int i=1;i<=5;i++){
        var b=w.getBlockState(pos.below(i));
        if(b.is(Blocks.LAVA)||b.getBlock() instanceof CampfireBlock && b.getValue(CampfireBlock.LIT)){
          use(p,THERMAL,160);push(p,d.multiply(1,0,1).add(0,.65,0));break;
        }
        if(b.isSolid())break;
      }
    }
    if(FLARE.enabled(chest) && !w.noCollision(p,p.getBoundingBox().move(d.multiply(2,0,2)))
        && w.noCollision(p,p.getBoundingBox().expandTowards(0,3,0)) && use(p,FLARE,300))push(p,d.multiply(.4,0,.4).add(0,.65,0));
    if(WINDSOCK.enabled(chest) && p.tickCount%5==0){
      Vec3 at=p.position();var step=d.add(0,-.06,0).normalize();
      for(int i=0;i<48;i++){
        at=at.add(step);var q=BlockPos.containing(at);
        if(!w.hasChunkAt(q))break;
        if(!w.getBlockState(q).getCollisionShape(w,q).isEmpty()){outline(p,q,6);break;}
      }
    }
  }
  @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e){
    if(e.phase!=TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || p.isSpectator() || !p.isAlive())return;
    var w=p.serverLevel();var s=info(p);var q=p.blockPosition();
    s.crouch=p.isShiftKeyDown()?s.crouch+1:0;
    s.still=s.crouch>0 && s.last!=null && p.distanceToSqr(s.last)<.001?s.still+1:0;
    s.last=p.position();
    helmet(p,s,p.getItemBySlot(HEAD));chest(p,s,p.getItemBySlot(CHEST));
    var legs=p.getItemBySlot(LEGS);var feet=p.getItemBySlot(FEET);
    var food=p.getFoodData();
    if(RESERVE.enabled(legs) && food.getFoodLevel()<20 && legs.getTag().contains(RESERVE.id)){
      var n=state(legs,RESERVE);int add=Math.min(20-food.getFoodLevel(),n.getInt("Bank"));
      food.setFoodLevel(food.getFoodLevel()+add);n.putInt("Bank",n.getInt("Bank")-add);
    }
    if(!BACKTRACK.enabled(feet))s.safe=null;
    if(p.onGround()){
      s.jumped=false;
      if(BACKTRACK.enabled(feet) && w.getBlockState(q.below()).isFaceSturdy(w,q.below(),Direction.UP)){
        s.safe=q;s.safeTime=w.getGameTime();s.dim=w.dimension();
      }
    }else if(BACKTRACK.enabled(feet) && p.getY()<w.getMinBuildHeight()-12 && s.safe!=null && s.dim==w.dimension()
        && w.getGameTime()-s.safeTime<=600 && open(w,s.safe) && edit(p,s.safe)
        && w.getBlockState(s.safe.below()).isSolid() && use(p,BACKTRACK,6000)){
      p.fallDistance=0;p.connection.teleport(s.safe.getX()+.5,s.safe.getY(),s.safe.getZ()+.5,p.getYRot(),p.getXRot());
    }
  }
  @SubscribeEvent public static void eat(LivingEntityUseItemEvent.Tick e){
    if(e.getEntity() instanceof ServerPlayer p && e.getDuration()==1 && e.getItem().isEdible())info(p).food=p.getFoodData().getFoodLevel();
  }
  @SubscribeEvent public static void ate(LivingEntityUseItemEvent.Finish e){
    if(!(e.getEntity() instanceof ServerPlayer p) || !e.getItem().isEdible())return;
    var legs=p.getItemBySlot(LEGS);int before=info(p).food;info(p).food=-1;
    if(before<0 || !RESERVE.enabled(legs))return;
    int excess=before+e.getItem().getFoodProperties(p).getNutrition()-20;
    if(excess>0){var n=state(legs,RESERVE);n.putInt("Bank",Math.min(3,n.getInt("Bank")+excess));}
  }
  @SubscribeEvent public static void horse(LivingEvent.LivingTickEvent e){
    if(!(e.getEntity() instanceof Horse h))return;
    var s=h.getArmor();var n=h.getPersistentData();var q=h.blockPosition();var w=h.level();
    if(!VAULT.enabled(s) || !h.isVehicle())n.remove("Vault");
    else{
      if((float)read(h,AbstractHorse.class,"f_30522_")>=1 && h.getControllingPassenger() instanceof Player p && p.zza==0){
        n.putLong("Vault",w.getGameTime()+60);set(h,AbstractHorse.class,"f_30522_",0f);
      }else if(n.getLong("Vault")>w.getGameTime() && h.getControllingPassenger() instanceof Player p && p.zza>0){
        n.remove("Vault");set(h,AbstractHorse.class,"f_30522_",1f);
      }
    }
    if(!WATER_STRIDE.enabled(s) || !h.isVehicle())n.remove("River");
    else{
      var bottom=BlockPos.containing(h.position().add(0,-.2,0));
      if(w.getFluidState(bottom).is(FluidTags.WATER)){
        if(!n.contains("River"))n.putLong("River",bottom.asLong());
        if(BlockPos.of(n.getLong("River")).distSqr(bottom)<=144){
          push(h,h.getDeltaMovement().multiply(1,0,1).add(0,Math.max(0,bottom.getY()+1-h.getY()),0));h.setOnGround(true);
        }
      }else if(h.onGround())n.remove("River");
    }
    if(w.isClientSide)return;
    if(!REINS.enabled(s) || h.isVehicle() || h.isLeashed())n.remove("WaitAt");
    if(REINS.enabled(s) && n.contains("WaitAt") && h.tickCount%10==0){
      var at=BlockPos.of(n.getLong("WaitAt"));
      if(q.distSqr(at)>16 && w.hasChunkAt(at))h.getNavigation().moveTo(at.getX()+.5,at.getY(),at.getZ()+.5,1.1);
    }
    if(!RECOVERY.enabled(s))n.remove("Graze");
    else{
      int ticks=h.getHealth()<h.getMaxHealth() && w.getBlockState(q.below()).is(Blocks.GRASS_BLOCK) && h.hurtTime==0
          && h.getLastHurtByMob()==null && h.getDeltaMovement().horizontalDistanceSqr()<.001?n.getInt("Graze")+1:0;
      if(ticks>=200){h.heal(2);ticks=0;}
      n.putInt("Graze",ticks);
    }
  }
  @SubscribeEvent public static void mount(EntityMountEvent e){
    if(e.isDismounting() && e.getEntityBeingMounted() instanceof Horse horse && REINS.enabled(horse.getArmor()))
      horse.getPersistentData().putLong("WaitAt",horse.blockPosition().asLong());
  }
  public static boolean anchor(Entity e){return e instanceof Player p && p.isShiftKeyDown() && ANCHOR.enabled(p.getItemBySlot(FEET));}
  public static boolean drift(boolean old,Player p){return old && !(p.isInWater() && anchor(p));}
  public static boolean soft(Entity e){return e instanceof Player p && SOFT_LANDING.enabled(p.getItemBySlot(FEET));}
  public static boolean cushion(Entity e,float distance){
    if(!soft(e))return false;
    e.causeFallDamage(distance,1,e.damageSources().fall());return true;
  }
  public static boolean berries(Entity e){return e instanceof Player p && TRAILBLAZER.enabled(p.getItemBySlot(LEGS));}
  public static float step(float old,Entity e){
    return e instanceof Player p && !p.isShiftKeyDown() && HIGH_STEP.enabled(p.getItemBySlot(FEET))?Math.max(old,1):old;
  }
  public static float stride(float old,Player p){
    if(old>=1 || !SURE_STRIDE.enabled(p.getItemBySlot(LEGS)) || p.getDeltaMovement().dot(p.getLookAngle().multiply(1,0,1))<=0)return old;
    var ground=p.level().getBlockState(p.getOnPos());
    return ground.is(Blocks.SOUL_SAND)||ground.is(Blocks.HONEY_BLOCK)?1:old;
  }
}

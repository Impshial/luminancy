package dev.luminancy;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.ChunkWatchEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Server-owned casts. No mutable spell state is shared between wands or levels. */
@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID)
public final class SpellEffects {
  public static final double SANCTUARY_RADIUS=8.5;
  private static final int SANCTUARY_TICKS=600;
  private static final Map<ServerPlayer,EnumMap<Spell,Cast>> active=new HashMap<>();
  private record Pause(Vec3 motion,boolean noGravity){}
  private static final Map<Projectile,Pause> paused=new HashMap<>();
  private static class Cast {
    final ServerLevel world;
    final Vec3 at;
    final Direction forward;
    final Map<Mob,Double> lifted=new HashMap<>();
    int age;
    boolean grantedFlight, sanctuary;
    CompoundTag shell(ServerPlayer owner,boolean show){
      var tag=new CompoundTag();
      tag.putUUID("Owner",owner.getUUID());
      if(show){
        tag.putDouble("X",at.x);tag.putDouble("Y",at.y);tag.putDouble("Z",at.z);
        tag.putLong("End",world.getGameTime()+SANCTUARY_TICKS-age);
      }
      return tag;
    }
    float shield=20;
    BlockState held;
    Display.BlockDisplay display;
    Cast(ServerPlayer p,Vec3 at){world=p.serverLevel();this.at=at;forward=p.getDirection();}
    boolean display(BlockState state,double scale){
      display=EntityType.BLOCK_DISPLAY.create(world);
      if(display==null)return false;
      var nbt=display.saveWithoutId(new CompoundTag());
      nbt.put("block_state",NbtUtils.writeBlockState(state));
      var transform=nbt.getCompound("transformation");
      var size=new ListTag();
      for(int i=0;i<3;i++)size.add(FloatTag.valueOf((float)scale));
      transform.put("scale",size);
      nbt.put("transformation",transform);
      display.load(nbt);
      display.setPos(at.add(-scale/2,scale>1?24:-scale/2,-scale/2));
      return world.addFreshEntity(display);
    }
    void release(ServerPlayer p){
      held=null;
      if(p.connection!=null && !p.hasDisconnected())LuminaNetwork.update(p,"float_block",new CompoundTag());
    }
    void end(ServerPlayer p,boolean expired){
      if(sanctuary && world.hasChunkAt(BlockPos.containing(at)))
        LuminaNetwork.tracking(world,BlockPos.containing(at),"sanctuary",shell(p,false));
      if(display!=null)display.discard();
      if(held!=null){
        var q=BlockPos.containing(at);
        if(p.level()!=world||!world.hasChunkAt(q)||!world.isEmptyBlock(q)||!SpellTerrain.put(p,q,held,Direction.UP))
          p.getInventory().placeItemBackInInventory(new ItemStack(held.getBlock()));
        release(p);
      }
      if(grantedFlight&&!p.isCreative()&&!p.isSpectator()){
        p.getAbilities().mayfly=false;p.getAbilities().flying=false;p.onUpdateAbilities();
        if(expired)p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING,300));
      }
    }
    boolean tick(ServerPlayer p,Spell spell){
      age++;
      switch(spell){
        case FLOAT -> {
          if(Spell.active(Spell.accessible(p,p.getMainHandItem()))!=spell||display.isRemoved())return false;
          var destination=floatTarget(p,1,held);
          var target=destination!=null?destination.getBlockPos().getCenter()
              :p.pick(4,1,false).getLocation().subtract(p.getLookAngle().scale(.45));
          display.setPos(target.x-.32,target.y-.32,target.z-.32);
          return true;
        }
        case CONJURE_BRIDGE -> {
          return age<48&&(age%2!=0||SpellTerrain.bridge(p,BlockPos.containing(at).relative(forward,age/2),forward));
        }
        case METEOR -> {
          var v=at.add(0,24-.8*age,0);
          if(!world.hasChunkAt(BlockPos.containing(v))||display.isRemoved())return false;
          display.setPos(v.x-1.25,v.y,v.z-1.25);
          world.sendParticles(ParticleTypes.FLAME,v.x,v.y+2,v.z,24,.8,.6,.8,.05);
          if(age<30&&world.getBlockState(BlockPos.containing(v)).isAir())return true;
          if(SpellTerrain.allowed(p,BlockPos.containing(v)))
            world.explode(p,v.x,v.y,v.z,6,world.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)
                ? Level.ExplosionInteraction.TNT : Level.ExplosionInteraction.NONE);
          return false;
        }
        case GRAVITY_WELL -> {
          world.sendParticles(ParticleTypes.PORTAL,at.x,at.y,at.z,10,.4,.4,.4,.15);
          for(var m:Spell.nearby(p,at,8))m.setDeltaMovement(m.getDeltaMovement().scale(.6).add(at.subtract(m.position()).scale(.055)));
          return age<160;
        }
        case SANCTUARY -> {
          for(var m:Spell.nearby(p,at,SANCTUARY_RADIUS))if(m instanceof Enemy){
            var away=m.position().subtract(at);
            m.getNavigation().stop();
            m.setDeltaMovement(away.lengthSqr()<.001?new Vec3(.6,0,0):away.normalize().scale(.65));
          }
          return age<SANCTUARY_TICKS;
        }
        case MASS_LEVITATION -> {
          lifted.forEach((m,y)->{
            if(m.isAlive()&&m.level()==world){
              m.getNavigation().stop();m.fallDistance=0;
              m.setDeltaMovement(0,Math.min(.24,(y-m.getY())*.25),0);
            }
          });
          return age<200;
        }
        case SHIELD -> {return shield>0&&age<600;}
        case FROSTWALK -> {SpellTerrain.frost(p);return age<600;}
        case FLIGHT -> {return age<1200;}
        case TEMPORAL_STASIS -> {return age<300;}
        default -> {return false;}
      }
    }
  }
  private static Cast get(ServerPlayer p,Spell spell){
    var map=active.get(p);return map==null?null:map.get(spell);
  }
  static boolean begin(ServerPlayer p,Spell spell,Vec3 at){
    var cast=new Cast(p,at);
    switch(spell){
      case SANCTUARY -> {
        cast.sanctuary=true;
        LuminaNetwork.tracking(cast.world,BlockPos.containing(at),"sanctuary",cast.shell(p,true));
      }
      case MASS_LEVITATION -> {
        for(var m:Spell.nearby(p,at,10))if(!Spell.ally(p,m))cast.lifted.put(m,m.getY()+3);
        if(cast.lifted.isEmpty())return false;
      }
      case FLIGHT -> {
        cast.grantedFlight=!p.getAbilities().mayfly||get(p,spell)!=null&&get(p,spell).grantedFlight;
        p.getAbilities().mayfly=true;p.onUpdateAbilities();
      }
      case METEOR -> {
        if(!SpellTerrain.allowed(p,BlockPos.containing(at))||!cast.display(Blocks.MAGMA_BLOCK.defaultBlockState(),2.5))return false;
      }
      default -> {}
    }
    active.computeIfAbsent(p,k->new EnumMap<>(Spell.class)).put(spell,cast);
    return true;
  }
  static boolean holding(ServerPlayer p){return get(p,Spell.FLOAT)!=null;}
  static boolean pickup(ServerPlayer p,BlockPos pos,BlockState state){
    if(holding(p))return false;
    var cast=new Cast(p,pos.getCenter());
    if(!cast.display(state,.64))return false;
    if(!cast.world.removeBlock(pos,false)){cast.display.discard();return false;}
    cast.held=state;
    active.computeIfAbsent(p,k->new EnumMap<>(Spell.class)).put(Spell.FLOAT,cast);
    var data=new CompoundTag();
    data.putInt("State",Block.getId(state));
    LuminaNetwork.update(p,"float_block",data);
    return true;
  }
  // The preview and the server both target the empty cell against the face under the crosshair.
  public static BlockHitResult floatTarget(Player p,float partial,BlockState held){
    var hit=(BlockHitResult)p.pick(5,partial,false);
    if(hit.getType()!=HitResult.Type.BLOCK)return null;
    var pos=hit.getBlockPos().relative(hit.getDirection());
    var level=p.level();
    if(level.isOutsideBuildHeight(pos)||!level.getWorldBorder().isWithinBounds(pos)
        ||!level.hasChunkAt(pos)||!level.isEmptyBlock(pos)||!held.canSurvive(level,pos)
        ||!level.isUnobstructed(held,pos,net.minecraft.world.phys.shapes.CollisionContext.empty()))return null;
    return hit.withPosition(pos);
  }
  static boolean placeHeld(ServerPlayer p){
    var c=get(p,Spell.FLOAT);
    if(c==null||p.level()!=c.world)return false;
    var target=floatTarget(p,1,c.held);
    if(target==null||!SpellTerrain.put(p,target.getBlockPos(),c.held,target.getDirection()))return false;
    c.release(p);c.end(p,false);active.get(p).remove(Spell.FLOAT);return true;
  }
  @SubscribeEvent public static void damage(LivingDamageEvent e){
    if(e.getEntity() instanceof ServerPlayer p){
      var c=get(p,Spell.SHIELD);
      if(c!=null&&c.shield>0){
        float amount=Math.min(c.shield,e.getAmount());c.shield-=amount;e.setAmount(e.getAmount()-amount);
      }
    }
  }
  @SubscribeEvent public static void freeze(LivingEvent.LivingTickEvent e){
    if(e.getEntity().level().isClientSide||active.isEmpty()||!(e.getEntity() instanceof Mob m))return;
    for(var entry:active.entrySet()){
      var p=entry.getKey();
      if(entry.getValue().containsKey(Spell.TEMPORAL_STASIS)&&m.level()==p.level()&&m.distanceToSqr(p)<=256&&!Spell.ally(p,m)){
        m.setDeltaMovement(Vec3.ZERO);e.setCanceled(true);return;
      }
    }
  }
  private static void projectiles(){
    var frozen=new HashSet<Projectile>();
    active.forEach((p,map)->{
      if(map.containsKey(Spell.TEMPORAL_STASIS)){
        for(var shot:p.level().getEntitiesOfClass(Projectile.class,p.getBoundingBox().inflate(16))){
          if(shot.distanceToSqr(p)>256||shot.getOwner()==p||(!shot.canUpdate()&&!paused.containsKey(shot)))continue;
          frozen.add(shot);
          if(!paused.containsKey(shot)){
            paused.put(shot,new Pause(shot.getDeltaMovement(),shot.isNoGravity()));
            shot.canUpdate(false);shot.setNoGravity(true);shot.setDeltaMovement(Vec3.ZERO);shot.hurtMarked=true;
          }
        }
      }
    });
    paused.entrySet().removeIf(e->{
      var shot=e.getKey();
      if(frozen.contains(shot))return false;
      shot.canUpdate(true);shot.setNoGravity(e.getValue().noGravity());shot.setDeltaMovement(e.getValue().motion());shot.hurtMarked=true;return true;
    });
  }
  @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e){
    if(e.phase!=TickEvent.Phase.END)return;
    for(var p:List.copyOf(active.keySet())){
      var map=active.get(p);
      if(map==null)continue;
      for(var spell:List.copyOf(map.keySet())){
        var c=map.get(spell);
        if(c!=null&&!c.tick(p,spell)&&map.remove(spell,c))c.end(p,true);
      }
      if(map.isEmpty())active.remove(p);
    }
    if(!active.isEmpty()||!paused.isEmpty())projectiles();
  }
  private static void cleanup(Entity entity){
    if(entity instanceof ServerPlayer p){
      var map=active.remove(p);
      if(map!=null){map.values().forEach(c->c.end(p,false));projectiles();}
    }
  }
  @SubscribeEvent public static void watch(ChunkWatchEvent.Watch event){
    if(active.isEmpty())return;
    active.forEach((owner,casts)->{
      var cast=casts.get(Spell.SANCTUARY);
      if(cast!=null && cast.world==event.getLevel() && event.getPos().equals(new net.minecraft.world.level.ChunkPos(BlockPos.containing(cast.at))))
        LuminaNetwork.update(event.getPlayer(),"sanctuary",cast.shell(owner,true));
    });
  }
  @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){cleanup(e.getEntity());}
  @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent e){
    if(e.getEntity() instanceof ServerPlayer p)Spell.syncCooldowns(p);
  }
  @SubscribeEvent public static void respawn(PlayerEvent.PlayerRespawnEvent e){
    if(e.getEntity() instanceof ServerPlayer p)Spell.syncCooldowns(p);
  }
  @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent e){
    cleanup(e.getEntity());
    if(e.getEntity() instanceof ServerPlayer p)Spell.syncCooldowns(p);
  }
  @SubscribeEvent public static void death(LivingDeathEvent e){cleanup(e.getEntity());}
  @SubscribeEvent public static void stop(ServerStoppingEvent e){List.copyOf(active.keySet()).forEach(SpellEffects::cleanup);}
}

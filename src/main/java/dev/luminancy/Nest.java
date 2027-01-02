package dev.luminancy;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;

public final class Nest extends Mob implements Enemy {
  static final int RANGE=18, CAP=12;
  private static final EntityDataAccessor<Integer> PHASE=SynchedEntityData.defineId(Nest.class,EntityDataSerializers.INT);
  private long next,openUntil,alert;
  private int waiting;
  private boolean panic,burst,natural;
  private BlockPos anchor;
  Nest(EntityType<? extends Nest> type,Level l){super(type,l);setNoGravity(true);}
  static AttributeSupplier.Builder stats(){return createMobAttributes().add(Attributes.MAX_HEALTH,100).add(Attributes.KNOCKBACK_RESISTANCE,1);}
  @Override protected void defineSynchedData(){super.defineSynchedData();entityData.define(PHASE,0);}
  public int phase(){return entityData.get(PHASE);}
  @Override public boolean isPushable(){return false;}
  @Override public void travel(Vec3 v){setDeltaMovement(Vec3.ZERO);}
  @Override protected boolean shouldDespawnInPeaceful(){return true;}
  @Override public boolean removeWhenFarAway(double d){return false;}
  @Override public int getExperienceReward(){return 20+random.nextInt(11);}
  BlockPos support(){return BlockPos.containing(getX(),getBoundingBox().maxY+.01,getZ());}
  boolean anchored(){
    var p=support();
    return Math.abs(getBoundingBox().maxY-p.getY())<.02&&level().hasChunkAt(p)&&level().getBlockState(p).isFaceSturdy(level(),p,Direction.DOWN);
  }
  void natural(){natural=true;anchor=support();Colony.of((ServerLevel)level()).anchor(getUUID(),anchor,true);}
  @Override public SpawnGroupData finalizeSpawn(ServerLevelAccessor l,DifficultyInstance d,MobSpawnType reason,SpawnGroupData group,CompoundTag tag){
    if(reason==MobSpawnType.SPAWN_EGG){
      var p=blockPosition();
      for(int i=1;i<=3;i++)if(l.getBlockState(p.above(i)).isFaceSturdy(l,p.above(i),Direction.DOWN)){
        setPos(getX(),p.getY()+i-getBbHeight(),getZ());break;
      }
      if(!anchored()||!l.noCollision(this,getBoundingBox()))setSpawnCancelled(true);
    }
    return group;
  }
  @Override public void remove(RemovalReason reason){
    if(reason.shouldDestroy()&&natural&&level() instanceof ServerLevel l){
      Colony.of(l).anchor(getUUID(),anchor,false);natural=false;
    }
    super.remove(reason);
  }
  @Override public void addAdditionalSaveData(CompoundTag n){
    super.addAdditionalSaveData(n);n.putInt("Phase",phase());n.putLong("Next",next);n.putLong("Open",openUntil);
    n.putInt("Wave",waiting);n.putLong("Alert",alert);n.putBoolean("Panic",panic);n.putBoolean("Burst",burst);
    if(natural)n.putLong("Ceiling",anchor.asLong());
  }
  @Override public void readAdditionalSaveData(CompoundTag n){
    super.readAdditionalSaveData(n);entityData.set(PHASE,n.getInt("Phase"));next=n.getLong("Next");
    waiting=n.getInt("Wave");alert=n.getLong("Alert");openUntil=n.getLong("Open");panic=n.getBoolean("Panic");burst=n.getBoolean("Burst");
    natural=n.contains("Ceiling");if(natural)anchor=BlockPos.of(n.getLong("Ceiling"));
  }
  static Player prey(Mob mob,int range){
    return mob.level().getNearestPlayer(mob.getX(),mob.getY(),mob.getZ(),range,
        e->e.isAlive()&&!e.isSpectator()&&e instanceof Player p&&!p.isCreative()&&mob.hasLineOfSight(e));
  }
  @Override public void tick(){
    super.tick();
    if(!isAlive())return;
    if(level().isClientSide){
      if(random.nextInt(68)==0)level().addParticle(ParticleTypes.DRIPPING_OBSIDIAN_TEAR,getX(),getY(),getZ(),0,0,0);
      return;
    }
    if(!anchored()){discard();return;}
    if(isNoAi())return;
    long now=level().getGameTime();
    if(!isSilent()&&tickCount%(phase()==0?72:22)==0){
      playSound(Wildlife.sound("nest_pulse"),.52f,phase()==0?.65f:.95f);
      if(random.nextInt(4)==0)playSound(Wildlife.sound("nest_scratch"),.38f,.7f);
    }
    if(tickCount%5==1){
      if(prey(this,RANGE)!=null)alert=now+60;
      if(alert<=now){entityData.set(PHASE,0);waiting=0;return;}
      if(phase()==0){entityData.set(PHASE,1);next=now+60;waiting=4;}
    }
    if(phase()==0)return;
    if(getHealth()<20&&!panic){
      panic=true;playSound(Wildlife.sound("nest_alarm"),1.5f,.8f);
      for(var other:level().getEntitiesOfClass(Nest.class,getBoundingBox().inflate(80),n->n!=this))
        other.alert=Math.max(other.alert,now+180);
    }
    if(now>=next){
      if(waiting<=0)waiting=getHealth()<20?CAP:2;
      int left=release(waiting);
      waiting=left;openUntil=now+24;
      next=now+(left>0||getHealth()<20?5:getHealth()<50?60:100);
    }
    if(phase()!=1||openUntil>now)entityData.set(PHASE,openUntil>now?3:2);
  }
  private int release(int requested){
    ServerLevel l=(ServerLevel)level();
    var colony=Colony.of(l);
    int slots=Math.min(requested,CAP-colony.count(getUUID()));
    for(int i=0;i<32&&slots>0;i++){
      double angle=(i%8)*Math.PI/4;
      var box=Wildlife.BROOD.get().getDimensions().makeBoundingBox(getX()+Math.cos(angle)*1.74,getY()+.2+(i/8)*.55,getZ()+Math.sin(angle)*1.74);
      if(!Wildlife.loaded(l,box)||l.containsAnyLiquid(box)||!l.noCollision(box)||!l.getEntitiesOfClass(LivingEntity.class,box).isEmpty())continue;
      var child=Wildlife.BROOD.get().create(l);
      child.owner=getUUID();child.setPos(box.getCenter().x,box.minY,box.getCenter().z);
      if(l.addFreshEntity(child)){colony.child(getUUID(),child.getUUID(),true);slots--;}
    }
    return slots;
  }
  @Override public boolean hurt(DamageSource s,float amount){
    if(phase()!=3&&!s.is(DamageTypeTags.IS_EXPLOSION))amount*=.25f;
    if(s.is(DamageTypeTags.IS_FIRE))amount*=2;
    return super.hurt(s,amount);
  }
  @Override public void die(DamageSource source){
    super.die(source);
    if(dead&&!burst&&level() instanceof ServerLevel){burst=true;release(CAP);}
  }
}

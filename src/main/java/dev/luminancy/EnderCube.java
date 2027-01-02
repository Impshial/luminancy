package dev.luminancy;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class EnderCube extends Monster {
  private static final EntityDataAccessor<Integer> SIZE=SynchedEntityData.defineId(EnderCube.class,EntityDataSerializers.INT);
  private static final EntityDataAccessor<Integer> CROUCH=SynchedEntityData.defineId(EnderCube.class,EntityDataSerializers.INT);
  private static final EntityDataAccessor<org.joml.Vector3f> ECHO=SynchedEntityData.defineId(EnderCube.class,EntityDataSerializers.VECTOR3);
  private static final EntityDataAccessor<Long> WHEN=SynchedEntityData.defineId(EnderCube.class,EntityDataSerializers.LONG);
  private static final EntityDataAccessor<Float> ANGLE=SynchedEntityData.defineId(EnderCube.class,EntityDataSerializers.FLOAT);
  private static final int[] HP={4,12,32};
  private int delay=12,blink=40,flight,recovery;
  private boolean split,wasAirborne;
  EnderCube(EntityType<? extends EnderCube> type,Level l){
    super(type,l);if(!l.isClientSide)size(random.nextInt(3),true);
  }
  static AttributeSupplier.Builder stats(){return createMonsterAttributes().add(Attributes.MAX_HEALTH,4).add(Attributes.ATTACK_DAMAGE,2);}
  @Override protected void defineSynchedData(){
    super.defineSynchedData();entityData.define(SIZE,0);entityData.define(CROUCH,0);entityData.define(ECHO,new org.joml.Vector3f());
    entityData.define(WHEN,-100L);entityData.define(ANGLE,0f);
  }
  public int size(){return entityData.get(SIZE);}
  public int crouch(){return entityData.get(CROUCH);}
  public long echoTime(){return entityData.get(WHEN);}
  public Vec3 echo(){var v=entityData.get(ECHO);return new Vec3(v.x,v.y,v.z);}
  public float echoYaw(){return entityData.get(ANGLE);}
  void size(int s,boolean fresh){
    s=Mth.clamp(s,0,2);entityData.set(SIZE,s);
    getAttribute(Attributes.MAX_HEALTH).setBaseValue(HP[s]);getAttribute(Attributes.ARMOR).setBaseValue(s*2);
    getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(2<<s);getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(16+8*s);
    if(fresh)setHealth(getMaxHealth());
    xpReward=s==0?3:0;
  }
  @Override public EntityDimensions getDimensions(Pose pose){float d=.5f*(1<<size());return EntityDimensions.scalable(d,d);}
  @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key){
    super.onSyncedDataUpdated(key);if(key.equals(SIZE))refreshDimensions();
  }
  @Override public AABB getBoundingBoxForCulling(){
    return level().getGameTime()-echoTime()<40?getBoundingBox().minmax(getBoundingBox().move(echo().subtract(position()))):getBoundingBox();
  }
  @Override public void addAdditionalSaveData(CompoundTag n){
    super.addAdditionalSaveData(n);n.putInt("Size",size());n.putInt("Delay",delay);n.putInt("Blink",blink);
    n.putInt("Recovery",recovery);n.putBoolean("Split",split);
  }
  @Override public void readAdditionalSaveData(CompoundTag n){
    if(n.contains("Size"))size(n.getInt("Size"),false);super.readAdditionalSaveData(n);
    delay=n.getInt("Delay");blink=n.getInt("Blink");recovery=n.getInt("Recovery");split=n.getBoolean("Split");
  }
  @Override public boolean causeFallDamage(float d,float m,DamageSource s){return false;}
  @Override protected void registerGoals(){targetSelector.addGoal(1,new NearestAttackableTargetGoal<>(this,Player.class,true));}
  @Override protected SoundEvent getAmbientSound(){return Wildlife.sound("cube");}
  @Override protected SoundEvent getHurtSound(DamageSource s){return SoundEvents.SLIME_HURT;}
  @Override protected SoundEvent getDeathSound(){return SoundEvents.SLIME_DEATH;}
  @Override protected void customServerAiStep(){
    var t=getTarget();
    if(recovery>0)recovery--;
    if(blink>0)blink--;
    if(onGround()){
      if(wasAirborne){playSound(SoundEvents.SLIME_SQUISH,.6f,1.35f-size()*.26f);wasAirborne=false;}
      if(--delay<=0){
        double angle=random.nextDouble()*Math.PI*2;
        Vec3 v=t==null?new Vec3(Math.cos(angle),0,Math.sin(angle)):t.position().subtract(position()).multiply(1,0,1).normalize();
        setYRot((float)Math.toDegrees(Math.atan2(-v.x,v.z)));yBodyRot=getYRot();
        setDeltaMovement(v.scale(t==null?.17:.31).add(0,.48,0));hasImpulse=true;
        flight=blink==0?5:0;delay=t==null?24+random.nextInt(22):10+random.nextInt(8);
        playSound(Wildlife.sound("cube"),.46f,1.32f-size()*.27f);
      }
      int c=delay<=6?(7-delay)*(blink==0?2:1):0;
      if(c!=crouch())entityData.set(CROUCH,c);
    }else{
      wasAirborne=true;
      if(flight>0&&--flight==0){blink();blink=55+random.nextInt(55);}
    }
  }
  boolean blink(){
    var l=(ServerLevel)level();
    Vec3 dest=SafeLanding.near(l,this,4<<size(),getTarget()==null?null:getTarget().position(),true);
    if(dest==null||!SafeLanding.allowed(this,dest))return false;
    var start=position();entityData.set(ECHO,start.toVector3f());entityData.set(WHEN,l.getGameTime());entityData.set(ANGLE,getYRot());
    teleportTo(dest.x,dest.y,dest.z);setDeltaMovement(0,-.06,0);hasImpulse=true;
    SafeLanding.particles(l,start);SafeLanding.particles(l,dest);return true;
  }
  @Override public void playerTouch(Player p){
    if(!(level() instanceof ServerLevel l)||recovery>0||!isAlive()||!canAttack(p)||!hasLineOfSight(p)
        ||!getBoundingBox().inflate(.04).intersects(p.getBoundingBox()))return;
    if(!doHurtTarget(p))return;
    recovery=12;
    if(size()!=2||random.nextInt(5)!=0||p.isPassenger()||p.isVehicle())return;
    var dest=SafeLanding.near(l,p,8,null,false);
    if(dest!=null&&SafeLanding.allowed(p,dest)){
      SafeLanding.particles(l,p.position());p.teleportTo(dest.x,dest.y,dest.z);SafeLanding.particles(l,dest);
    }
  }
  @Override public void die(DamageSource src){
    super.die(src);
    if(!dead||size()==0||split||!(level() instanceof ServerLevel l))return;
    split=true;
    int count=2+random.nextInt(3);
    for(int i=0;i<count;i++){
      var child=Wildlife.CUBE.get().create(l);
      child.size(size()-1,true);
      child.setPos(position().add(((i&1)-.5)*child.getBbWidth(),0,((i>>1)-.5)*child.getBbWidth()));
      if(l.addFreshEntity(child))child.blink();
    }
  }
  @Override public void tick(){
    super.tick();
    if(level().isClientSide&&random.nextInt(7)==0)level().addParticle(ParticleTypes.PORTAL,getRandomX(.5),getRandomY(),getRandomZ(.5),0,.01,0);
  }
}

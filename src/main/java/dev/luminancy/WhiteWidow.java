package dev.luminancy;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;

public final class WhiteWidow extends Spider {
  private int cooldown,airborne,biteDelay;
  WhiteWidow(EntityType<? extends WhiteWidow> t,Level l){super(t,l);xpReward=10;}
  static AttributeSupplier.Builder stats(){return Spider.createAttributes().add(Attributes.ATTACK_DAMAGE,6).add(Attributes.MOVEMENT_SPEED,.34);}
  @Override public SpawnGroupData finalizeSpawn(ServerLevelAccessor l,DifficultyInstance difficulty,MobSpawnType reason,SpawnGroupData group,CompoundTag tag){
    return group; // No spider jockey, potion roll or equipment.
  }
  @Override protected void registerGoals(){
    goalSelector.addGoal(1,new FloatGoal(this));
    goalSelector.addGoal(2,new MeleeAttackGoal(this,1.12,true));
    goalSelector.addGoal(3,new WaterAvoidingRandomStrollGoal(this,.85));
    goalSelector.addGoal(4,new LookAtPlayerGoal(this,Player.class,8));
    goalSelector.addGoal(5,new RandomLookAroundGoal(this));
    targetSelector.addGoal(1,new HurtByTargetGoal(this));
    targetSelector.addGoal(2,new NearestAttackableTargetGoal<>(this,Player.class,true));
  }
  @Override public boolean causeFallDamage(float d,float mult,DamageSource s){return false;}
  @Override public boolean doHurtTarget(Entity e){
    if(airborne>0||biteDelay>0||!super.doHurtTarget(e))return false;
    e.setSecondsOnFire(3);return true;
  }
  @Override public void addAdditionalSaveData(CompoundTag n){super.addAdditionalSaveData(n);n.putInt("Pounce",cooldown);}
  @Override public void readAdditionalSaveData(CompoundTag n){super.readAdditionalSaveData(n);cooldown=n.getInt("Pounce");}
  @Override protected void customServerAiStep(){
    super.customServerAiStep();
    if(cooldown>0)cooldown--;
    if(biteDelay>0)biteDelay--;
    var t=getTarget();
    if(airborne>0){
      if(t!=null&&airborne<=16&&getBoundingBox().inflate(.22).intersects(t.getBoundingBox())&&hasLineOfSight(t)){
        biteDelay=12;
        if(t.hurt(damageSources().mobAttack(this),8))t.knockback(.65,getX()-t.getX(),getZ()-t.getZ());
        airborne=0;
      }else if(--airborne<15&&onGround())airborne=0;
      return;
    }
    if(t==null||!onGround()||cooldown!=0||distanceToSqr(t)>64||distanceToSqr(t)<9||!hasLineOfSight(t))return;
    var v=t.position().subtract(position()).multiply(1,0,1);
    getNavigation().stop();setDeltaMovement(v.scale(.117).add(0,.43,0));hasImpulse=true;
    airborne=17;cooldown=120;
  }
}

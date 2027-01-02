package dev.luminancy;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChorusFlowerBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class EnderJelly extends SizedDrifter {
  private static final float[] WIDTH={1.5f,3,5,10};
  private static final float[] LENGTH={2,4,7,15};
  private static final int[] HP={12,24,40,80},XP={3,5,9,17};
  private static final EntityDataAccessor<Optional<BlockPos>> FLOWER=SynchedEntityData.defineId(EnderJelly.class,EntityDataSerializers.OPTIONAL_BLOCK_POS);
  private static final EntityDataAccessor<Long> RETREAT=SynchedEntityData.defineId(EnderJelly.class,EntityDataSerializers.LONG);
  private final Map<UUID,Long> touching=new HashMap<>();
  private long regroupUntil;
  private Vec3 group;
  EnderJelly(EntityType<? extends EnderJelly> t,Level l){
    super(t,l);
    if(!l.isClientSide){int roll=random.nextInt(100);size(roll<30?0:roll<80?1:roll<98?2:3,true);}
  }
  @Override protected void defineSynchedData(){
    super.defineSynchedData();entityData.define(FLOWER,Optional.empty());entityData.define(RETREAT,0L);
  }
  static AttributeSupplier.Builder stats(){return createMobAttributes().add(Attributes.MAX_HEALTH,12);}
  @Override int hp(int s){return HP[s];}
  @Override public int getExperienceReward(){return XP[size()];}
  @Override public EntityDimensions getDimensions(Pose pose){float d=WIDTH[size()];return EntityDimensions.scalable(d,d*.5f);}
  AABB space(){return getBoundingBox().expandTowards(0,-LENGTH[size()],0);}
  @Override public AABB getBoundingBoxForCulling(){return space().inflate(getBbWidth()*.5);}
  @Override protected SoundEvent getAmbientSound(){return Wildlife.sound("jelly");}
  public boolean feeding(){return entityData.get(FLOWER).isPresent();}
  public boolean retracting(){return level().getGameTime()<entityData.get(RETREAT);}
  @Override public void addAdditionalSaveData(CompoundTag n){super.addAdditionalSaveData(n);n.putLong("Retract",entityData.get(RETREAT));}
  @Override public void readAdditionalSaveData(CompoundTag n){super.readAdditionalSaveData(n);entityData.set(RETREAT,n.getLong("Retract"));}
  /** World-aligned relative points shared by client geometry and server contact tests. */
  public Vec3 strand(int i,double u,double time){
    double a=i*Math.PI/4, d=getBbWidth(),r=d*(.35+.045*Math.sin(time*.135-i*.5-u*4));
    double wave=Math.sin(time*.09-u*5+i*.74)*d*u*.15;
    Vec3 v=new Vec3(Math.cos(a)*r+wave,-u*LENGTH[size()]*(retracting()?.2:1),Math.sin(a)*r+wave*.5);
    if(i==0&&feeding())v=v.lerp(Vec3.atCenterOf(entityData.get(FLOWER).get()).subtract(position()),u*u);
    return v;
  }
  private void reach(ServerLevel l){
    if(feeding()){
      var p=entityData.get(FLOWER).get();
      if(!l.hasChunkAt(p)||!l.getBlockState(p).is(Blocks.CHORUS_FLOWER)||tickCount%120==0||!p.closerToCenterThan(position(),LENGTH[size()]+1))
        entityData.set(FLOWER,Optional.empty());
      return;
    }
    if(tickCount%80!=0||random.nextBoolean())return;
    int d=Math.min(4,1+size());
    for(var p:BlockPos.betweenClosed(blockPosition().offset(-d,-(int)LENGTH[size()],-d),blockPosition().offset(d,-1,d))){
      if(!l.hasChunkAt(p))continue;
      var s=l.getBlockState(p);
      if(s.is(Blocks.CHORUS_FLOWER)&&s.getValue(ChorusFlowerBlock.AGE)==5&&p.closerToCenterThan(position(),LENGTH[size()]+1)){
        entityData.set(FLOWER,Optional.of(p.immutable()));break;
      }
    }
  }
  private void contact(ServerLevel l){
    long now=l.getGameTime();
    touching.values().removeIf(t->now-t>10);
    var nearby=l.getEntitiesOfClass(LivingEntity.class,getBoundingBoxForCulling(),e->!(e instanceof EnderJelly)&&e.isAlive()&&!e.isSpectator());
    if(nearby.isEmpty())return;
    for(int arm=0;arm<8;arm++){
      var a=strand(arm,0,now);
      for(int step=1;step<=10;step++){
        var b=strand(arm,step*.1,now);
        for(var e:nearby){
          AABB box=e.getBoundingBox().move(position().scale(-1)).inflate(.04*getBbWidth());
          if(!box.contains(a)&&box.clip(a,b).isEmpty())continue;
          if(touching.put(e.getUUID(),now)==null&&!e.hasEffect(net.minecraft.world.effect.MobEffects.LEVITATION))
            e.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.LEVITATION,100),this);
        }
        a=b;
      }
    }
  }
  @Override protected void customServerAiStep(){
    var l=(ServerLevel)level();long now=l.getGameTime();
    if(tickCount%4==0){contact(l);if(!retracting())reach(l);}
    if(group!=null&&now<regroupUntil&&distanceToSqr(group)>16)steer(group.subtract(position()),.17,.18);
    else{
      if(tickCount%80==2){
        var neighbors=l.getEntitiesOfClass(EnderJelly.class,getBoundingBox().inflate(24),j->j!=this);
        if(!neighbors.isEmpty()){
          var other=neighbors.get(random.nextInt(neighbors.size()));
          course=other.position().subtract(position()).normalize().scale(distanceToSqr(other)<64?-.5:.5);courseTicks=45;
        }
      }
      double wave=Math.sin(now*.135);
      drift(feeding()?.018:.09+.06*wave,getY()<l.getMinBuildHeight()+20?.85:wave*.16);
    }
  }
  @Override public boolean hurt(DamageSource source,float damage){
    if(!super.hurt(source,damage))return false;
    if(isAlive()&&level() instanceof ServerLevel l&&!retracting()){
      entityData.set(RETREAT,l.getGameTime()+36);entityData.set(FLOWER,Optional.empty());
      SafeLanding.particles(l,position());
      for(int i=0;i<18;i++){
        var v=new Vec3(random.nextDouble()-.5,random.nextDouble()-.5,random.nextDouble()-.5).normalize().scale(16+16*random.nextDouble());
        Vec3 dest=position().add(v);
        if(!SafeLanding.air(l,this,space().move(v)))continue;
        if(!SafeLanding.allowed(this,dest))break;
        group=position();regroupUntil=l.getGameTime()+360;
        teleportTo(dest.x,dest.y,dest.z);SafeLanding.particles(l,dest);break;
      }
    }
    return true;
  }
  @Override public void tick(){
    super.tick();
    if(level().isClientSide&&random.nextInt(4)==0)level().addParticle(ParticleTypes.END_ROD,getRandomX(.6),getY(),getRandomZ(.6),0,-.015,0);
  }
}

package dev.luminancy;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** One short, collision-checked steering step at a time. No remote navigation targets. */
abstract class Drifter extends PathfinderMob {
  Vec3 course=Vec3.ZERO;
  int courseTicks;
  Drifter(EntityType<? extends PathfinderMob> type,Level level){
    super(type,level);setNoGravity(true);
  }
  @Override public boolean causeFallDamage(float distance,float multiplier,DamageSource source){return false;}
  @Override public void travel(Vec3 input){
    if(isEffectiveAi()){
      move(MoverType.SELF,getDeltaMovement());
      setDeltaMovement(getDeltaMovement().scale(.92));
    }
    calculateEntityAnimation(true);
  }
  boolean open(ServerLevel level,AABB box){
    return Wildlife.loaded(level,box)&&level.noCollision(this,box)&&!level.containsAnyLiquid(box);
  }
  void steer(Vec3 heading,double speed,double response){
    var l=(ServerLevel)level();
    Vec3 next=getDeltaMovement().lerp(heading.normalize().scale(speed),response);
    if(!open(l,getBoundingBox().expandTowards(next.scale(3)))){
      courseTicks=0;
      next=next.scale(-.35);
      if(!open(l,getBoundingBox().expandTowards(next)))next=Vec3.ZERO;
    }
    setDeltaMovement(next);
    if(next.horizontalDistanceSqr()>.00001){
      setYRot(Mth.approachDegrees(getYRot(),(float)Math.toDegrees(Math.atan2(-next.x,next.z)),8));
      yBodyRot=getYRot();yHeadRot=yBodyRot;
    }
  }
  void drift(double speed,double heightBias){
    if(--courseTicks<=0){
      courseTicks=35+random.nextInt(50);
      course=new Vec3(random.nextDouble()-.5,(random.nextDouble()-.5)*.55,random.nextDouble()-.5);
    }
    steer(course.add(0,heightBias,0),speed,.12);
  }
  @Override public AABB getBoundingBoxForCulling(){return getBoundingBox().inflate(.7);}
}

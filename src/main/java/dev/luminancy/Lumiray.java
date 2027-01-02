package dev.luminancy;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class Lumiray extends SizedDrifter {
  static final float[] WIDTH={2,4,6,10};
  private static final int[] HP={8,16,30,50};
  private static final EntityDataAccessor<Integer> HUE=SynchedEntityData.defineId(Lumiray.class,EntityDataSerializers.INT);
  private int breach,top,bottom;
  private Vec3 spacing=Vec3.ZERO;
  Lumiray(EntityType<? extends Lumiray> type,Level l){
    super(type,l);
    if(!l.isClientSide){
      int roll=random.nextInt(100);
      size(roll<40?0:roll<70?1:roll<90?2:3,true);
      entityData.set(HUE,1+random.nextInt(7));
    }
  }
  @Override protected net.minecraft.world.entity.ai.navigation.PathNavigation createNavigation(Level l){
    return new net.minecraft.world.entity.ai.navigation.WaterBoundPathNavigation(this,l);
  }
  static AttributeSupplier.Builder stats(){return createMobAttributes().add(Attributes.MAX_HEALTH,8);}
  @Override int hp(int size){return HP[size];}
  @Override protected void defineSynchedData(){super.defineSynchedData();entityData.define(HUE,1);}
  public int rgb(){return Optics.Color.values()[entityData.get(HUE)].rgb;}
  @Override public EntityDimensions getDimensions(Pose pose){float d=WIDTH[size()];return EntityDimensions.scalable(d,.2f+d*.075f);}
  @Override public AABB getBoundingBoxForCulling(){return getBoundingBox().inflate(getBbWidth());}
  @Override public void addAdditionalSaveData(CompoundTag n){
    super.addAdditionalSaveData(n);n.putInt("Color",entityData.get(HUE));n.putInt("Breach",breach);
  }
  @Override public void readAdditionalSaveData(CompoundTag n){
    super.readAdditionalSaveData(n);breach=n.getInt("Breach");
    if(n.contains("Color"))entityData.set(HUE,Mth.clamp(n.getInt("Color"),1,7));
  }
  @Override public int getExperienceReward(){return 1+random.nextInt(3);}
  @Override public boolean canBreatheUnderwater(){return true;}
  @Override public MobType getMobType(){return MobType.WATER;}
  @Override protected SoundEvent getAmbientSound(){return Wildlife.sound("lumiray");}
  @Override boolean open(ServerLevel l,AABB box){
    return Wildlife.water(l,box.deflate(.001))&&l.noCollision(this,box);
  }
  @Override protected void customServerAiStep(){
    ServerLevel l=(ServerLevel)level();
    if(breach>0){
      breach--;
      setDeltaMovement(0,breach>=10?.18:-.18,0);
      if(breach==0)playSound(SoundEvents.PLAYER_SPLASH,.6f,.75f);
      return;
    }
    if(!isInWater()){setDeltaMovement(0,-.12,0);return;}
    if(top==0||tickCount%20==0){
      var p=blockPosition();top=bottom=p.getY();
      for(int i=1;i<=48&&l.getFluidState(p.above(i)).is(FluidTags.WATER);i++)top++;
      for(int i=1;i<=48&&l.getFluidState(p.below(i)).is(FluidTags.WATER);i++)bottom--;
      spacing=Vec3.ZERO;
      for(var ray:l.getEntitiesOfClass(Lumiray.class,getBoundingBox().inflate(14),e->e!=this)){
        var delta=ray.position().subtract(position());
        spacing=spacing.add(delta.normalize().scale(delta.length()<(getBbWidth()+ray.getBbWidth())*.5+3?-1:.17));
      }
      if(top-getY()<1.7&&random.nextInt(35)==0&&l.noCollision(this,getBoundingBox().expandTowards(0,2,0))
          &&Wildlife.water(l,getBoundingBox().move(0,-.3,0).deflate(.001))){
        breach=20;return;
      }
    }
    if(--courseTicks<=0){courseTicks=70+random.nextInt(90);course=new Vec3(random.nextDouble()-.5,0,random.nextDouble()-.5);}
    double target=level().isDay()?bottom+(top-bottom)*.32:top-getBbHeight()-.3;
    steer(course.add(spacing.scale(.5)).add(0,Mth.clamp((target-getY())*.16,-.45,.45),0),.16,.17);
  }
}

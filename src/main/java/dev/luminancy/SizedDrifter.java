package dev.luminancy;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

abstract class SizedDrifter extends Drifter {
  private static final EntityDataAccessor<Integer> SIZE=SynchedEntityData.defineId(SizedDrifter.class,EntityDataSerializers.INT);
  SizedDrifter(EntityType<? extends SizedDrifter> type,Level level){super(type,level);}
  @Override protected void defineSynchedData(){super.defineSynchedData();entityData.define(SIZE,0);}
  public int size(){return entityData.get(SIZE);}
  abstract int hp(int size);
  void size(int value,boolean fresh){
    int stage=Mth.clamp(value,0,3);
    entityData.set(SIZE,stage);
    getAttribute(Attributes.MAX_HEALTH).setBaseValue(hp(stage));
    if(fresh)setHealth(getMaxHealth());
  }
  @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key){
    super.onSyncedDataUpdated(key);if(key.equals(SIZE))refreshDimensions();
  }
  @Override public void addAdditionalSaveData(CompoundTag n){
    super.addAdditionalSaveData(n);n.putInt("Size",size());
  }
  @Override public void readAdditionalSaveData(CompoundTag n){
    if(n.contains("Size"))size(n.getInt("Size"),false);
    super.readAdditionalSaveData(n);
  }
}

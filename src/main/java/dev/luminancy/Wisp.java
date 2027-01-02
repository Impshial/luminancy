package dev.luminancy;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class Wisp extends Drifter implements SoulBinding.Display {
  private static final EntityDataAccessor<Integer> COLOR=SynchedEntityData.defineId(Wisp.class,EntityDataSerializers.INT);
  Wisp(EntityType<? extends Wisp> type,Level level){
    super(type,level);if(!level.isClientSide)entityData.set(COLOR,1+random.nextInt(7));
  }
  static AttributeSupplier.Builder stats(){return createMobAttributes().add(Attributes.MAX_HEALTH,1);}
  @Override protected void defineSynchedData(){super.defineSynchedData();entityData.define(COLOR,1);}
  public Optics.Color color(){return Optics.Color.values()[entityData.get(COLOR)];}
  void color(Optics.Color color){if(color!=null&&color!=Optics.Color.WHITE)entityData.set(COLOR,color.ordinal());}
  @Override public void writeDisplay(CompoundTag n){n.putInt("Color",color().ordinal());}
  @Override public boolean canCapture(){return false;}
  @Override public void addAdditionalSaveData(CompoundTag n){super.addAdditionalSaveData(n);writeDisplay(n);}
  @Override public void readAdditionalSaveData(CompoundTag n){
    super.readAdditionalSaveData(n);if(n.contains("Color"))entityData.set(COLOR,Mth.clamp(n.getInt("Color"),1,7));
  }
  @Override protected void customServerAiStep(){drift(.062,Math.sin(tickCount*.074)*.24);}
  @Override protected SoundEvent getAmbientSound(){return Wildlife.sound("wisp");}
  @Override public boolean isPushable(){return false;}
  @Override public boolean canBeLeashed(Player player){return false;}
  @Override protected boolean shouldDropLoot(){return false;}
  @Override protected void tickDeath(){
    if(level() instanceof ServerLevel l){
      l.sendParticles(new DustParticleOptions(Vec3.fromRGB24(color().rgb).toVector3f(),.65f),getX(),getY(.5),getZ(),22,.15,.15,.15,.09);
      remove(RemovalReason.KILLED);
    }
  }
}

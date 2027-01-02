package dev.luminancy;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class Brood extends Drifter implements Enemy {
  UUID owner;
  private int rest,dive,perch;
  Brood(EntityType<? extends Brood> type,Level l){super(type,l);}
  static AttributeSupplier.Builder stats(){return createMobAttributes().add(Attributes.MAX_HEALTH,6).add(Attributes.ATTACK_DAMAGE,3);}
  @Override public int getExperienceReward(){return random.nextBoolean()?1:0;}
  @Override public boolean removeWhenFarAway(double distance){return owner==null||!(level() instanceof ServerLevel l)||!(l.getEntity(owner) instanceof Nest);}
  @Override protected boolean shouldDespawnInPeaceful(){return true;}
  @Override public void addAdditionalSaveData(CompoundTag n){
    super.addAdditionalSaveData(n);if(owner!=null)n.putUUID("Nest",owner);
    n.putInt("Rest",rest);n.putInt("Dive",dive);n.putInt("Perch",perch);
  }
  @Override public void readAdditionalSaveData(CompoundTag n){
    super.readAdditionalSaveData(n);if(n.hasUUID("Nest"))owner=n.getUUID("Nest");
    rest=n.getInt("Rest");dive=n.getInt("Dive");perch=n.getInt("Perch");
  }
  @Override public void remove(RemovalReason reason){
    if(owner!=null&&reason.shouldDestroy()&&level() instanceof ServerLevel l&&!SoulStore.get(l).suspended.contains(getUUID()))
      Colony.of(l).child(owner,getUUID(),false);
    super.remove(reason);
  }
  @Override protected void customServerAiStep(){
    ServerLevel l=(ServerLevel)level();
    if(rest>0)rest--;
    if(random.nextInt(120)==0)playSound(Wildlife.sound("brood"),.19f,1.4f);
    if(tickCount%6==1)setTarget(Nest.prey(this,22));
    var victim=getTarget();
    if(victim==null||!victim.isAlive()||victim.isSpectator()||victim instanceof Player p&&p.isCreative()){
      dive=0;
      if(owner!=null&&l.getEntity(owner) instanceof Nest nest&&nest.isAlive()){
        Vec3 home=nest.getBoundingBox().getCenter().subtract(position());
        if(home.length()<1.5){discard();return;}
        steer(home.add(0,Math.sin(tickCount*.3)*.5,0),.26,.4);
      }else drift(.13,0);
      return;
    }
    if(perch>0){perch--;setDeltaMovement(Vec3.ZERO);return;}
    if(horizontalCollision&&random.nextInt(16)==0){perch=14;return;}
    Vec3 delta=victim.getEyePosition().subtract(getBoundingBox().getCenter());
    if(rest==0&&dive==0&&random.nextInt(20)==0)dive=24;
    if(dive>0){
      dive--;steer(delta,.42,.59);
      if(delta.length()<.65&&hasLineOfSight(victim)){
        doHurtTarget(victim);dive=0;setDeltaMovement(delta.normalize().scale(-.38));
      }
      if(dive==0)rest=32;
    }else{
      double a=(tickCount+getId()*37)*.115;
      steer(delta.add(Math.cos(a)*2.5,Math.sin(a*2)*.7+random.nextFloat()*.3,Math.sin(a)*2.5),.28,.39);
    }
  }
}

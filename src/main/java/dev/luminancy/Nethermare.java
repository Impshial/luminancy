package dev.luminancy;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

public final class Nethermare extends net.minecraft.world.entity.animal.horse.Horse {
  Nethermare(EntityType<? extends Nethermare> t,Level l){super(t,l);}
  @Override protected net.minecraft.resources.ResourceLocation getDefaultLootTable(){return EntityType.HORSE.getDefaultLootTable();}
  @Override public AgeableMob getBreedOffspring(ServerLevel l,AgeableMob other){
    if(!(other instanceof Nethermare))return super.getBreedOffspring(l,other);
    var foal=Wildlife.MARE.get().create(l);
    setOffspringAttributes(other,foal);foal.setHealth(foal.getMaxHealth());return foal;
  }
  @Override public void tick(){
    super.tick();
    if(level().isClientSide&&random.nextInt(5)==0)
      level().addParticle(ParticleTypes.SMALL_FLAME,getRandomX(.58),getY(.1),getRandomZ(.58),0,.018,0);
  }
}

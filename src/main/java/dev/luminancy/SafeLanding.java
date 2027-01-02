package dev.luminancy;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** All coordinates refer to the entity's feet. Never ask the world for an unloaded block. */
final class SafeLanding {
  static boolean ground(ServerLevel l,Entity e,AABB box){
    if(!Wildlife.loaded(l,box.inflate(.001).expandTowards(0,-1,0))||l.containsAnyLiquid(box))return false;
    var b=box.deflate(.001);
    for(var p:BlockPos.betweenClosed(BlockPos.containing(b.minX,b.minY-1,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ))){
      var s=l.getBlockState(p);
      if(s.is(BlockTags.FIRE)||s.is(Blocks.MAGMA_BLOCK)||s.is(Blocks.CACTUS)||s.is(Blocks.WITHER_ROSE)
          ||s.is(Blocks.CAMPFIRE)||s.is(Blocks.SOUL_CAMPFIRE)||s.is(Blocks.POWDER_SNOW)||s.is(Blocks.SWEET_BERRY_BUSH)
          ||s.is(Blocks.NETHER_PORTAL)||s.is(Blocks.END_PORTAL)||s.is(Blocks.END_GATEWAY)||!s.getFluidState().isEmpty())return false;
      if(p.getY()<Mth.floor(b.minY)&&!s.isFaceSturdy(l,p,Direction.UP))return false;
    }
    return true;
  }
  static boolean allowed(Entity e,Vec3 dest){
    var event=new net.minecraftforge.event.entity.EntityTeleportEvent(e,dest.x,dest.y,dest.z);
    return !net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(event)&&event.getTarget().equals(dest);
  }
  static boolean air(ServerLevel l,Entity e,AABB b){
    return Wildlife.loaded(l,b)&&!l.containsAnyLiquid(b)&&l.noCollision(e,b)
        &&l.getEntitiesOfClass(LivingEntity.class,b,v->v!=e&&!v.isSpectator()).isEmpty();
  }
  static Vec3 near(ServerLevel l,LivingEntity e,int range,Vec3 bias,boolean hop){
    var rng=e.getRandom();
    for(int i=0;i<16;i++){
      double a=i<6&&bias!=null?Math.atan2(bias.z-e.getZ(),bias.x-e.getX())+(rng.nextDouble()-.5):rng.nextDouble()*Math.PI*2;
      double r=1+rng.nextDouble()*(range-1);
      double x=e.getX()+r*Math.cos(a),z=e.getZ()+r*Math.sin(a);
      for(int h=2;h>=-4;h--){
        var target=new Vec3(x,e.getBlockY()+h,z);
        if(target.distanceToSqr(e.position())>range*range)continue;
        AABB b=e.getBoundingBox().move(target.subtract(e.position()));
        double lift=hop?.38:0;
        if(ground(l,e,b)&&air(l,e,b.expandTowards(0,lift,0))){
          Vec3 dest=target.add(0,lift,0);
          if(dest.distanceToSqr(e.position())<=range*range)return dest;
        }
      }
    }
    return null;
  }
  static void particles(ServerLevel l,Vec3 at){
    l.sendParticles(ParticleTypes.REVERSE_PORTAL,at.x,at.y+.3,at.z,24,.28,.34,.28,.05);
    l.playSound(null,BlockPos.containing(at),Wildlife.sound("blink"),SoundSource.NEUTRAL,.6f,1.2f);
  }
}

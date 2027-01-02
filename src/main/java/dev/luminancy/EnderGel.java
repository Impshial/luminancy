package dev.luminancy;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

final class EnderGel extends Block {
  private static final String RETURN="luminancy:gel_return";
  EnderGel(){super(Properties.copy(Blocks.SLIME_BLOCK).noOcclusion().isViewBlocking((s,l,p)->false));}
  @Override public boolean skipRendering(net.minecraft.world.level.block.state.BlockState s,net.minecraft.world.level.block.state.BlockState neighbor,Direction face){
    return neighbor.is(this)||super.skipRendering(s,neighbor,face);
  }
  @Override public void fallOn(Level w,net.minecraft.world.level.block.state.BlockState state,BlockPos p,Entity e,float distance){
    if(!(w instanceof ServerLevel l))return;
    var n=e.getPersistentData();
    if(n.contains(RETURN)){
      long until=n.getLong(RETURN);n.remove(RETURN);
      if(until>=l.getGameTime()){e.fallDistance=0;return;}
    }
    if(distance>=2&&!e.isPassenger()&&!e.isVehicle()&&!e.isSpectator()&&!e.isShiftKeyDown()){
      double height=Math.min(32,Math.floor(distance));
      Vec3 dest=e.position().add(0,height,0);
      var column=e.getBoundingBox().expandTowards(0,height,0).deflate(.0001);
      if(SafeLanding.air(l,e,column)&&SafeLanding.allowed(e,dest)){
        n.putLong(RETURN,l.getGameTime()+80);
        e.teleportTo(dest.x,dest.y,dest.z);
        e.setDeltaMovement(e.getDeltaMovement().multiply(1,0,1));e.hurtMarked=true;e.fallDistance=0;
        l.playSound(null,p,Wildlife.sound("gel"),SoundSource.BLOCKS,.75f,.88f);
        return;
      }
    }
    super.fallOn(w,state,p,e,distance);
  }
}

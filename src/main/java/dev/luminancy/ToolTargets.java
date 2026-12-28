package dev.luminancy;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.Tags;

/** The initial state can be the one just harvested. Never read through unloaded borders. */
public final class ToolTargets {
  static boolean loaded(Level w,BlockPos pos){
    return w.isInWorldBounds(pos) && w.getWorldBorder().isWithinBounds(pos) && w.hasChunkAt(pos);
  }
  static boolean allowed(ServerPlayer p,BlockPos pos){
    var w=p.serverLevel();
    return p.isAlive() && !p.isSpectator() && p.mayBuild() && loaded(w,pos) && w.mayInteract(p,pos)
        && LuminaHooks.get().canProcess(w,pos,p.getUUID());
  }
  public static Set<BlockPos> vein(Level level,BlockPos start,BlockState state){
    if(!state.is(Tags.Blocks.ORES))return Set.of();
    return connected(level,start,state,ImbuementBalance.VEIN);
  }
  static Set<BlockPos> connected(Level level,BlockPos start,BlockState state,int limit){
    var result=new LinkedHashSet<BlockPos>();
    var queue=new ArrayDeque<BlockPos>();
    queue.add(start);result.add(start);
    while(!queue.isEmpty()){
      var pos=queue.remove();
      for(var side:Direction.values()){
        var next=pos.relative(side);
        if(!result.contains(next) && loaded(level,next) && level.getBlockState(next).is(state.getBlock())){
          queue.add(next);result.add(next);
          if(result.size()>=limit)return result;
        }
      }
    }
    return result;
  }
  static List<BlockPos> square(BlockPos center){
    var positions=new ArrayList<BlockPos>(9);
    positions.add(center);
    for(int i=-1;i<=1;i++)for(int k=-1;k<=1;k++)if(i!=0 || k!=0)positions.add(center.offset(i,0,k));
    return positions;
  }
}

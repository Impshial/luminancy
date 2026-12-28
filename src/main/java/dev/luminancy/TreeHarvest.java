package dev.luminancy;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraftforge.registries.ForgeRegistries;
import static dev.luminancy.ToolTargets.*;

record TreeHarvest(List<BlockPos> roots,Set<BlockPos> logs,Item sapling) {
  private static final TreeHarvest NONE=new TreeHarvest(List.of(),Set.of(),Items.AIR);
  private static boolean upright(BlockState state){
    return !state.hasProperty(BlockStateProperties.AXIS) || state.getValue(BlockStateProperties.AXIS)==Direction.Axis.Y;
  }
  private static boolean base(ServerLevel w,BlockPos pos){
    return loaded(w,pos.below()) && w.getBlockState(pos.below()).is(BlockTags.DIRT);
  }
  static TreeHarvest inspect(ServerLevel w,BlockPos start,BlockState state,boolean fell){
    if(!state.is(BlockTags.LOGS) || !upright(state) || !base(w,start))return NONE;
    var id=ForgeRegistries.BLOCKS.getKey(state.getBlock());
    String species=id.getPath().replaceFirst("^stripped_","").replaceFirst("_(log|wood)$","");
    var plant=ForgeRegistries.ITEMS.getValue(id.withPath(species.equals("mangrove")?"mangrove_propagule":species+"_sapling"));
    var leaf=ForgeRegistries.BLOCKS.getValue(id.withPath(species+"_leaves"));
    List<BlockPos> roots=List.of(start);
    if(!species.equals("oak") && !species.equals("birch")){
      outer:for(int dx:new int[]{1,-1})for(int dz:new int[]{1,-1}){
        var group=List.of(start,start.offset(dx,0,0),start.offset(0,0,dz),start.offset(dx,0,dz));
        for(var p:group)if(!loaded(w,p) || !base(w,p) || !p.equals(start) && !w.getBlockState(p).is(state.getBlock())
            || !w.getBlockState(p.above()).is(state.getBlock()))continue outer;
        roots=group;break outer;
      }
    }
    if(!fell)return new TreeHarvest(roots,Set.of(),plant);
    var logs=new LinkedHashSet<BlockPos>(roots);
    var queue=new ArrayDeque<>(roots);
    boolean canopy=false;
    while(!queue.isEmpty()){
      var pos=queue.remove();
      for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)for(int dy=0;dy<=1;dy++){
        var next=pos.offset(dx,dy,dz);
        if(logs.contains(next) || !loaded(w,next))continue;
        var candidate=w.getBlockState(next);
        if((leaf!=null?candidate.is(leaf):candidate.is(BlockTags.LEAVES))
            && !candidate.getOptionalValue(BlockStateProperties.PERSISTENT).orElse(false))canopy=true;
        if(!candidate.is(state.getBlock()) || candidate.hasBlockEntity())continue;
        if(dx!=0 || dz!=0){
          // Branches grow out above the stump. Never walk across the ground or into a
          // different vertical trunk, even if the crowns touch.
          if(pos.getY()<start.getY()+1 || base(w,next) || rootedElsewhere(w,next,state,roots))continue;
        }
        if(logs.size()==ImbuementBalance.LOGS)return NONE;
        logs.add(next);queue.add(next);
      }
    }
    if(!canopy || logs.size()<=roots.size()){
      // A player can clear the upper trunk by hand and cut the stump last.
      return new TreeHarvest(roots,Set.of(),plant);
    }
    return new TreeHarvest(roots,logs,plant);
  }
  private static boolean rootedElsewhere(ServerLevel w,BlockPos next,BlockState state,List<BlockPos> roots){
    var scan=next;
    for(int n=0;n<ImbuementBalance.LOGS && w.getBlockState(scan).is(state.getBlock());n++){
      if(roots.contains(scan))return false;
      if(base(w,scan))return true;
      scan=scan.below();
    }
    return false;
  }
  void replant(ServerPlayer player){
    if(sapling==null || sapling==Items.AIR)return;
    for(var pos:roots)ToolUse.plant(player,pos,sapling);
  }
}

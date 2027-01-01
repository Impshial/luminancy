package dev.luminancy;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;

/** The floor is indexed north to south, west to east. Equipment retains its own lane indices. */
public final class RitualLayout {
  public static final int BASE=81;
  public static final List<BlockPos> CORNERS=List.of(new BlockPos(-4,0,-4),new BlockPos(-4,0,4),
      new BlockPos(4,0,-4),new BlockPos(4,0,4));
  // Preserve the Altar, Foundation and Pylon order used by saved lanes and payments.
  public static final List<BlockPos> EQUIPMENT=layout();
  private static List<BlockPos> layout() {
    List<BlockPos> offsets = new ArrayList<>();
    offsets.add(new BlockPos(0, 1, 0));
    for (int x=-1; x<=1; x++) for (int z=-1; z<=1; z++)
      if (x!=0 || z!=0) offsets.add(new BlockPos(x,1,z));
    for (int sign : new int[]{-1,1}) for (int side : new int[]{-1,1}) {
      offsets.add(new BlockPos(sign*2,1,side*4));
      offsets.add(new BlockPos(sign*4,1,side*2));
    }
    return List.copyOf(offsets);
  }
  public static final List<BlockPos> CELLS=cells();
  private static List<BlockPos> cells(){
    var cells=new ArrayList<BlockPos>();
    for(int z=-4;z<=4;z++)for(int x=-4;x<=4;x++)cells.add(new BlockPos(x,0,z));
    cells.addAll(EQUIPMENT);
    return List.copyOf(cells);
  }
  public record Run(int center,int length){}
  public static final List<Run> RUNS=List.of(new Run(-3,1),new Run(0,3),new Run(3,1));
  public static Direction uphill(BlockPos offset){
    int x=offset.getX(),z=offset.getZ();
    if(offset.getY()!=0 || Math.max(Math.abs(x),Math.abs(z))!=4)return null;
    int along=Math.abs(x)==4?z:x;
    for(var run:RUNS)if(Math.abs(along-run.center())<=run.length()/2){
      if(Math.abs(x)==4)return x>0?Direction.WEST:Direction.EAST;
      return z>0?Direction.NORTH:Direction.SOUTH;
    }
    return null;
  }
  public static BlockState expected(int i){
    if(i>=BASE)return Ritual.required(i-BASE).defaultBlockState();
    var offset=CELLS.get(i);
    var direction=uphill(offset);
    if(direction!=null)return Ritual.STAIRS.get().defaultBlockState().setValue(StairBlock.FACING,direction)
        .setValue(StairBlock.HALF,Half.BOTTOM).setValue(StairBlock.SHAPE,StairsShape.STRAIGHT);
    return (CORNERS.contains(offset)?Ritual.CORNERSTONE:Ritual.PLATFORM).get().defaultBlockState();
  }
  static boolean matches(int i,BlockState state){
    if(i==BASE)return Rank.altar(state)!=null;
    var wanted=expected(i);
    if(!state.is(wanted.getBlock()))return false;
    // Lit glyphs and waterlogged stairs have the same geometry as their dry, dark variants.
    return !state.is(Ritual.STAIRS.get()) || state.getValue(StairBlock.FACING)==wanted.getValue(StairBlock.FACING)
        && state.getValue(StairBlock.HALF)==Half.BOTTOM && state.getValue(StairBlock.SHAPE)==StairsShape.STRAIGHT;
  }
  public static boolean loaded(Level level,BlockPos center){
    return level.hasChunksAt(center.offset(-4,0,-4),center.offset(4,1,4));
  }
  static boolean corners(Level level,BlockPos center){
    for(var offset:CORNERS)if(!level.getBlockState(center.offset(offset)).is(Ritual.CORNERSTONE.get()))return false;
    return true;
  }
  /** Called only for a fully loaded footprint. Only unresolved cells of the current stage go on the wire. */
  static RitualAreas.State inspect(Level level,BlockPos center){
    var missing=new BitSet(CELLS.size());
    var wrong=new BitSet(CELLS.size());
    boolean floor=true;
    int installed=0;
    for(int i=0;i<CELLS.size();i++){
      var state=level.getBlockState(center.offset(CELLS.get(i)));
      if(matches(i,state)){
        if(i>=BASE)installed|=1<<(i-BASE);
      }else{
        if(i<BASE)floor=false;
        if(i<BASE || floor)(state.isAir()?missing:wrong).set(i);
      }
    }
    return new RitualAreas.State(center,floor,installed,-1,List.of(),false,missing,wrong);
  }
}

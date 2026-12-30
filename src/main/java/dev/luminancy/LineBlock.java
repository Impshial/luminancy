package dev.luminancy;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.*;

public final class LineBlock extends BaseEntityBlock {
  final boolean spectra;
  private static final Map<Integer,VoxelShape> SHAPES=new java.util.concurrent.ConcurrentHashMap<>();
  LineBlock(boolean spectra){
    super(Properties.copy(Blocks.GLASS).strength(1.5f).noOcclusion().dynamicShape().pushReaction(PushReaction.BLOCK));
    this.spectra=spectra;
  }
  @Override public RenderShape getRenderShape(BlockState state){return RenderShape.ENTITYBLOCK_ANIMATED;}
  @Override public Line newBlockEntity(BlockPos pos,BlockState state){return new Line(pos,state);}
  @Override public void setPlacedBy(Level w,BlockPos p,BlockState s,LivingEntity who,ItemStack stack){
    if(w.getBlockEntity(p) instanceof Line line && who!=null){line.owner=who.getUUID();line.setChanged();}
  }
  @Override public void neighborChanged(BlockState state,Level w,BlockPos p,Block block,BlockPos from,boolean moving){
    if(!w.isClientSide&&w.getBlockEntity(p) instanceof Line line)line.invalidate();
  }
  @Override public VoxelShape getShape(BlockState state,BlockGetter w,BlockPos p,CollisionContext c){
    int mask=0,pull=0;
    if(w.getBlockEntity(p) instanceof Line line){mask=line.faces();pull=line.caps();}
    final int arms=mask,caps=pull;
    return SHAPES.computeIfAbsent(mask|(pull<<6)|(spectra?4096:0),key->shape(arms,caps));
  }
  private VoxelShape shape(int mask,int caps){
    int radius=spectra?3:4;
    var segments=new ArrayList<VoxelShape>();
    boolean straight=false;
    for(int axis=0;axis<3;axis++)if(mask!=0&&(mask&~(3<<(2*axis)))==0)straight=true;
    if(!straight)segments.add(box(8-radius,8-radius,8-radius,8+radius,8+radius,8+radius));
    for(var d:Direction.values())if((mask&(1<<d.ordinal()))!=0){
      arm(segments,d,radius,0,straight&&Integer.bitCount(mask)==1?8+radius:8);
      if((caps&(1<<d.ordinal()))!=0)arm(segments,d,radius+2,0,3);
    }
    return Shapes.or(Shapes.empty(),segments.toArray(VoxelShape[]::new));
  }
  private void arm(List<VoxelShape> parts,Direction d,int radius,int start,int end){
    int i=d.getAxis().ordinal(),j=(i+1)%3,k=(i+2)%3;
    for(int step=0;step<(spectra?1:5);step++){
      double[] lo={8-radius,8-radius,8-radius},hi={8+radius,8+radius,8+radius};
      boolean pos=d.getAxisDirection()==Direction.AxisDirection.POSITIVE;
      lo[i]=pos?16-end:start;hi[i]=pos?16-start:end;
      if(!spectra){
        double bevel=step*.25;
        lo[j]+=bevel;hi[j]-=bevel;lo[k]+=1-bevel;hi[k]-=1-bevel;
      }
      parts.add(box(lo[0],lo[1],lo[2],hi[0],hi[1],hi[2]));
    }
  }
}

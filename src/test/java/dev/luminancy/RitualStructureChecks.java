package dev.luminancy;

import io.netty.buffer.Unpooled;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Disposable Forge fixture. Supply a fresh player facing north, with support under the south stair. */
public final class RitualStructureChecks {
  private final ServerLevel level;
  private final RitualAreas areas;
  private final ServerPlayer builder;
  private final BlockPos center;
  private boolean cancel;
  public RitualStructureChecks(ServerPlayer builder,BlockPos center){
    this.builder=builder;
    level=builder.serverLevel();
    areas=RitualAreas.get(level);
    this.center=center;
  }
  private static void check(boolean ok,String label){if(!ok)throw new AssertionError(label);}
  private void set(BlockPos pos,BlockState state){level.setBlock(pos,state,18);}
  private BlockPos pos(int i){return center.offset(RitualLayout.CELLS.get(i));}
  private RitualAreas.State current(){
    areas.flush(level);
    var state=areas.at(center);
    if(state!=null){
      packet(state);
      for(var corner:RitualAreas.CORNERS)
        check(level.getBlockState(center.offset(corner)).getValue(RitualBlock.Corner.LIT)==state.formed(),"corner lighting");
    }
    return state;
  }
  private static void packet(RitualAreas.State state){
    var buf=new FriendlyByteBuf(Unpooled.buffer());
    try{
      RitualAreas.State.write(state,buf);
      check(state.equals(RitualAreas.State.read(buf)) && !buf.isReadable(),"ritual state round trip");
    }finally{buf.release();}
  }
  public void corners(){
    packet(new RitualAreas.State(center,true,Ritual.COMPLETE,100,List.of(19,0,0,6,0,0,0,-1),true));
    packet(new RitualAreas.State(center,false,-1,-1));
    var corners=List.of(0,8,72,80);
    for(int last:corners){
      set(pos(last),Blocks.AIR.defaultBlockState());
      for(int i:corners)if(i!=last)set(pos(i),RitualLayout.expected(i));
      check(current()==null,"three corners");
      set(pos(last),RitualLayout.expected(last).setValue(RitualBlock.Corner.LIT,true));
      var state=current();
      check(!state.floor() && state.missing().cardinality()==77 && state.wrong().isEmpty(),"77 foundation previews");
      if(last!=80){
        set(pos(last),Blocks.AIR.defaultBlockState());
        check(current()==null,"dismiss when a corner is removed");
      }
    }
  }
  public void floor(){
    for(int i=0;i<81;i++){
      var s=RitualLayout.expected(i);
      set(pos(i),s);
      if(!s.is(Ritual.STAIRS.get()))continue;
      var direction=s.getValue(StairBlock.FACING);
      var shape=s.getCollisionShape(level,pos(i));
      for(int side:new int[]{-1,1}){
        double x=.5+side*.25*direction.getStepX(),z=.5+side*.25*direction.getStepZ();
        check(shape.max(Direction.Axis.Y,z,x)==(side<0?.5:1),"walkable "+direction+" "+side);
      }
      check(RitualLayout.matches(i,s.setValue(StairBlock.WATERLOGGED,true)),"waterlogged");
    }
    var state=current();
    check(state.floor() && state.missing().cardinality()==17 && state.missing().nextSetBit(0)==81
        && state.missing().get(97) && state.installed()==0,"17 equipment previews");
    var p=pos(76);
    var stair=RitualLayout.expected(76);
    for(var wrong:List.of(Ritual.PLATFORM.get().defaultBlockState(),Blocks.STONE_BRICK_STAIRS.defaultBlockState(),
        stair.setValue(StairBlock.FACING,Direction.SOUTH),stair.setValue(StairBlock.FACING,Direction.WEST),
        stair.setValue(StairBlock.HALF,Half.TOP),stair.setValue(StairBlock.SHAPE,StairsShape.INNER_RIGHT),
        stair.setValue(StairBlock.SHAPE,StairsShape.OUTER_LEFT))){
      set(p,wrong);
      state=current();
      check(!state.floor() && state.wrong().get(76) && state.missing().isEmpty(),"invalid "+wrong);
    }
    set(p,stair);
    // The middle stair has matching neighbors on both sides, preventing corner shapes.
    var single=pos(79);
    level.setBlockAndUpdate(single.south(),stair.setValue(StairBlock.FACING,Direction.WEST));
    check(level.getBlockState(single).getValue(StairBlock.SHAPE)!=StairsShape.STRAIGHT,"fixture bent the stair");
    check(current().wrong().get(79),"neighbor reshaped stair");
    level.removeBlock(single.south(),false);
    check(current().floor(),"shape restored");
    level.setBlockAndUpdate(pos(97),Blocks.STONE.defaultBlockState());
    check(current().wrong().get(97),"obstructed Pylon");
    level.removeBlock(pos(97),false);
    check(current().missing().get(97),"Pylon obstruction cleared");
    set(pos(2),Blocks.AIR.defaultBlockState());
    check(current().missing().cardinality()==1 && current().missing().get(2),"support missing");
    set(pos(2),RitualLayout.expected(2));
    check(current().floor(),"floor repaired");
  }
  @SubscribeEvent public void cancel(BlockEvent.EntityPlaceEvent event){
    if(cancel && event.getEntity()==builder)event.setCanceled(true);
  }
  private boolean credited(ServerPlayer p){return Knowledge.get(p.server).history(p.getUUID()).getBoolean("formed");}
  private void placeLast(){
    builder.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Ritual.STAIRS.get()));
    var support=pos(76).below();
    builder.gameMode.useItemOn(builder,level,builder.getMainHandItem(),InteractionHand.MAIN_HAND,
        new BlockHitResult(Vec3.atCenterOf(support).add(0,.5,0),Direction.UP,support,false));
  }
  public void finalStair(ServerPlayer bystander){
    set(pos(76),Blocks.AIR.defaultBlockState());
    for(int i=81;i<98;i++)set(pos(i),RitualLayout.expected(i));
    var state=current();
    check(!state.floor() && state.missing().cardinality()==1 && state.installed()==Ritual.COMPLETE,"prebuilt equipment");
    MinecraftForge.EVENT_BUS.register(this);
    try{
      cancel=true;placeLast();cancel=false;
      check(current().missing().get(76) && !credited(builder) && level.isEmptyBlock(pos(76)),"canceled stair");
      placeLast();
      check(current().formed(),"final stair "+level.getBlockState(pos(76)));
      check(credited(builder) && (bystander==null || !credited(bystander)),"final stair builder only");
    }finally{MinecraftForge.EVENT_BUS.unregister(this);}
  }
  public void repairs(){
    var target=pos(79);
    new Explosion(level,null,target.getX(),target.getY(),target.getZ(),1,false,
        Explosion.BlockInteraction.DESTROY,List.of(target)).finalizeExplosion(false);
    check(current().missing().get(79) && !current().formed(),"stair destroyed by explosion");
    set(target,RitualLayout.expected(79));
    check(current().formed(),"stair replaced after explosion");
    set(pos(97),Blocks.AIR.defaultBlockState());
    check(current().missing().get(97),"missing Pylon");
    set(pos(97),RitualLayout.expected(97));
    check(current().formed(),"equipment repaired");
    for(var rank:Rank.values()){
      set(pos(81),Ritual.ALTARS.get(rank).get().defaultBlockState());
      check(current().formed(),"rank "+rank);
    }
    set(pos(0),Blocks.AIR.defaultBlockState());
    check(current()==null,"lost corner");
    for(int i:new int[]{8,72,80})check(!level.getBlockState(pos(i)).getValue(RitualBlock.Corner.LIT),"remaining corner dark");
    set(pos(0),RitualLayout.expected(0));
    check(current().formed(),"corner repair");
  }
}

package dev.luminancy;

import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

public final class SpectraReservoirBlock extends BaseEntityBlock {
  private static final VoxelShape SHAPE=Shapes.or(box(2,0,2,14,11,14),box(3,11,3,13,13,13),box(4,13,4,12,14,12),box(3,14,3,13,16,13));
  SpectraReservoirBlock(){super(Properties.copy(Blocks.GLASS).noOcclusion());}
  @Override public RenderShape getRenderShape(BlockState s){return RenderShape.MODEL;}
  @Override public VoxelShape getShape(BlockState s,BlockGetter w,BlockPos p,CollisionContext c){return SHAPE;}
  @Override public SpectraReservoirBlockEntity newBlockEntity(BlockPos p,BlockState s){return new SpectraReservoirBlockEntity(p,s);}
  @Override public InteractionResult use(BlockState s,Level w,BlockPos pos,Player p,InteractionHand hand,BlockHitResult hit){
    if(!(w.getBlockEntity(pos) instanceof SpectraReservoirBlockEntity store))return InteractionResult.PASS;
    var held=p.getItemInHand(hand);
    if(held.is(SpectraEquipment.VIAL.get()))return exchange(w,pos,p,hand,store.contents(),LuminaConfig.RESERVOIR_SU.get(),true,store::set);
    if(!held.isEmpty())return InteractionResult.PASS;
    if(!w.isClientSide)p.displayClientMessage(store.contents().label(LuminaConfig.RESERVOIR_SU.get()),true);
    return InteractionResult.sidedSuccess(w.isClientSide);
  }
  private static boolean allowed(Level world,BlockPos pos,ServerPlayer player){
    return !player.isSpectator()&&player.mayBuild()&&player.canReach(pos,0)&&world.mayInteract(player,pos)
        &&LuminaHooks.get().canProcess(player.serverLevel(),pos,player.getUUID())&&!ExtractionCycles.locked(world,pos);
  }
  static InteractionResult fillFromSource(Level world,BlockPos pos,Player player,InteractionHand hand,Optics.Color color){
    if(world.isClientSide)return InteractionResult.SUCCESS;
    if(!(player instanceof ServerPlayer p)||!allowed(world,pos,p)||!LuminaHooks.get().canDraw(p.serverLevel(),pos,p.getUUID()))
      return InteractionResult.FAIL;
    var held=p.getItemInHand(hand);
    var carried=SpectraContents.of(held);
    int capacity=SpectraContents.capacity(held);
    if(!carried.accepts(color)||carried.units()>=capacity)return InteractionResult.FAIL;
    return replaceOne(p,hand,new SpectraContents(color,capacity));
  }
  static InteractionResult exchange(Level world,BlockPos pos,Player player,InteractionHand hand,SpectraContents placed,
      int capacity,boolean vial,Consumer<SpectraContents> commit){
    if(world.isClientSide)return InteractionResult.SUCCESS;
    if(!(player instanceof ServerPlayer p)||!allowed(world,pos,p))return InteractionResult.FAIL;
    ItemStack held=p.getItemInHand(hand);
    if(!held.is(vial?SpectraEquipment.VIAL.get():SpectraEquipment.CONTAINER.get()))return InteractionResult.FAIL;
    var carried=SpectraContents.of(held);boolean deposit=vial&&carried.units()>0;
    var src=deposit?carried:placed;var dst=deposit?placed:carried;
    int n=Math.min(src.units(),(deposit?capacity:SpectraContents.capacity(held))-dst.units());
    if(n<=0||!dst.accepts(src.color()))return InteractionResult.FAIL;
    var remaining=new SpectraContents(src.color(),src.units()-n);var filled=new SpectraContents(src.color(),dst.units()+n);
    var result=replaceOne(p,hand,deposit?remaining:filled);
    if(result.consumesAction())commit.accept(deposit?filled:remaining);
    return result;
  }
  private static InteractionResult replaceOne(ServerPlayer p,InteractionHand hand,SpectraContents contents){
    var held=p.getItemInHand(hand);
    var next=held.copyWithCount(1);contents.set(next);
    if(held.getCount()==1)p.setItemInHand(hand,next);
    else {
      int slot=p.getInventory().getFreeSlot();if(slot<0)return InteractionResult.FAIL;
      p.getInventory().setItem(slot,next);held.shrink(1);
    }
    p.getInventory().setChanged();p.containerMenu.broadcastChanges();
    return InteractionResult.CONSUME;
  }
}

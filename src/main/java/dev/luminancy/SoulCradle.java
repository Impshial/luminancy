package dev.luminancy;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import static dev.luminancy.SoulVessel.*;

public final class SoulCradle extends BaseEntityBlock {
  // DIAMETER includes the two projecting corners. The swept horizontal
  // bounds cover them at 45 degrees, with a full pixel of air over the tips.
  private static final int TIP_HEIGHT=12;
  public static final double DIAMETER=4.75/16, CENTER=(TIP_HEIGHT+1)/16.0+DIAMETER/2;
  // The 4x4 floor and 6x6 and 8x8 rings are each one pixel high.
  private static final VoxelShape STAND=Shapes.or(box(5.5,0,5.5,10.5,1.25,10.5),
      box(6.35,1.25,6.35,9.65,2,9.65),box(7,2,7,9,7,9),
      box(6,7,6,10,8,10),
      Shapes.join(box(5,8,5,11,9,11),box(7,8,7,9,9,9),BooleanOp.ONLY_FIRST),
      Shapes.join(box(4,9,4,12,10,12),box(6,9,6,10,10,10),BooleanOp.ONLY_FIRST),
      box(4,10,4,5,TIP_HEIGHT,5),box(11,10,4,12,TIP_HEIGHT,5),
      box(4,10,11,5,TIP_HEIGHT,12),box(11,10,11,12,TIP_HEIGHT,12));
  private static final double REACH=DIAMETER*Math.sqrt(2)/2;
  private static final VoxelShape SEATED=Shapes.or(STAND,Shapes.box(.5-REACH,CENTER-DIAMETER/2,.5-REACH,
      .5+REACH,CENTER+DIAMETER/2,.5+REACH));
  // The floating part above the block must not obstruct redstone releases.
  private static final VoxelShape SEATED_COLLISION=Shapes.join(SEATED,Shapes.block(),BooleanOp.AND);
  SoulCradle(){
    super(Properties.of().strength(2.5f).noOcclusion().dynamicShape().sound(SoundType.METAL).pushReaction(PushReaction.BLOCK));
    registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.POWERED,false));
  }
  @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder){
    builder.add(BlockStateProperties.POWERED);
  }
  @Override public BlockState getStateForPlacement(BlockPlaceContext c){
    return defaultBlockState().setValue(BlockStateProperties.POWERED,c.getLevel().hasNeighborSignal(c.getClickedPos()));
  }
  @Override public RenderShape getRenderShape(BlockState s){return RenderShape.MODEL;}
  @Override public VoxelShape getShape(BlockState s,BlockGetter level,BlockPos pos,CollisionContext context){
    return level.getBlockEntity(pos) instanceof Seat seat&&!seat.stack.isEmpty()?SEATED:STAND;
  }
  @Override public VoxelShape getCollisionShape(BlockState s,BlockGetter level,BlockPos pos,CollisionContext context){
    return level.getBlockEntity(pos) instanceof Seat seat&&!seat.stack.isEmpty()?SEATED_COLLISION:STAND;
  }
  @Override public void appendHoverText(ItemStack stack,BlockGetter level,List<Component> lines,TooltipFlag flag){
    lines.add(Component.translatable("soul.luminancy.cradle"));
    lines.add(Component.translatable("soul.luminancy.pulse"));
  }
  @Override public Seat newBlockEntity(BlockPos pos,BlockState state){return new Seat(pos,state);}
  @Override public InteractionResult use(BlockState s,Level l,BlockPos pos,Player p,InteractionHand hand,BlockHitResult hit){
    return interact(l,pos,p,hand);
  }
  static InteractionResult interact(Level l,BlockPos pos,Player player,InteractionHand hand){
    if(!(l.getBlockEntity(pos) instanceof Seat seat))return InteractionResult.FAIL;
    // Vanilla tries an empty main hand before the offhand. Consume that click
    // here so the offhand cannot insert and then retrieve, or swap a Binder.
    if(hand==InteractionHand.MAIN_HAND&&player.getMainHandItem().isEmpty()&&isVessel(player.getOffhandItem()))
      hand=InteractionHand.OFF_HAND;
    var held=player.getItemInHand(hand);
    if(!held.isEmpty()&&!isVessel(held)){
      if(hand==InteractionHand.MAIN_HAND&&isVessel(player.getOffhandItem()))return InteractionResult.PASS;
      return InteractionResult.FAIL;
    }
    if(l.isClientSide)return InteractionResult.SUCCESS;
    if(!(player instanceof ServerPlayer p)||!allowed(p,pos)||!p.canReach(pos,0)||seat.busy||SoulBinding.locked(l,pos))return error(player,"denied");
    if(!held.isEmpty()){
      if(!seat.stack.isEmpty())return error(p,"seated");
      if(isOccupied(held)&&held.getCount()!=1)return error(p,"unsafe");
      seat.stack=held.copyWithCount(1);
      p.setItemInHand(hand,held.getCount()==1?ItemStack.EMPTY:held.copyWithCount(held.getCount()-1));
      seat.owner=p.getUUID();
    }else{
      if(seat.stack.isEmpty())return InteractionResult.CONSUME;
      p.setItemInHand(hand,seat.stack);
      seat.stack=ItemStack.EMPTY;seat.owner=null;
    }
    seat.changed();
    p.getInventory().setChanged();p.containerMenu.broadcastChanges();
    l.playSound(null,pos,net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_PLACE,net.minecraft.sounds.SoundSource.BLOCKS,.55f,1.35f);
    return InteractionResult.CONSUME;
  }
  @Override public void neighborChanged(BlockState s,Level l,BlockPos pos,Block source,BlockPos from,boolean moving){
    if(!(l instanceof ServerLevel level))return;
    boolean power=level.hasNeighborSignal(pos);
    if(power==s.getValue(BlockStateProperties.POWERED))return;
    // Latch the edge before trying a release. A failed attempt spends the pulse too.
    if(!level.setBlock(pos,s.setValue(BlockStateProperties.POWERED,power),Block.UPDATE_CLIENTS))return;
    if(power&&!SoulBinding.locked(level,pos)&&level.getBlockEntity(pos) instanceof Seat seat&&!seat.busy&&isOccupied(seat.stack)&&seat.permitted(level,pos)){
      if(net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(new RedstoneRelease(level,pos,s)))return;
      seat.busy=true;
      try{
        if(!SoulStore.release(level,pos.above(),seat.stack,null,null,seat).consumesAction())
          level.levelEvent(1001,pos,0);
      }
      finally{seat.busy=false;}
    }
  }
  @Override public boolean hasAnalogOutputSignal(BlockState s){return true;}
  @Override public int getAnalogOutputSignal(BlockState s,Level l,BlockPos pos){
    if(!(l.getBlockEntity(pos) instanceof Seat seat)||seat.stack.isEmpty())return 0;
    return isOccupied(seat.stack)?15:1;
  }
  @Override public void onRemove(BlockState state,Level l,BlockPos pos,BlockState next,boolean moving){
    if(!state.is(next.getBlock())&&!l.isClientSide&&l.getBlockEntity(pos) instanceof Seat seat){
      var drop=seat.stack;seat.stack=ItemStack.EMPTY;
      if(!drop.isEmpty())Block.popResource(l,pos,drop);
      l.updateNeighbourForOutputSignal(pos,this);
    }
    super.onRemove(state,l,pos,next,moving);
  }
  /** Cancelling spends the edge and keeps the Binder seated. */
  @net.minecraftforge.eventbus.api.Cancelable
  public static final class RedstoneRelease extends net.minecraftforge.event.level.BlockEvent {
    private RedstoneRelease(ServerLevel level,BlockPos pos,BlockState state){super(level,pos,state);}
  }

  public static final class Seat extends BlockEntity {
    private ItemStack stack=ItemStack.EMPTY;
    private UUID owner;
    private boolean busy;
    Seat(BlockPos pos,BlockState state){super(Luminancy.SOUL_SEAT.get(),pos,state);}
    public ItemStack vessel(){return stack;}
    @Override public AABB getRenderBoundingBox(){return SEATED.bounds().move(worldPosition);}
    /** A menu may transfer one physical stack after validating its own reach and slot rules. */
    public boolean accessibleBy(ServerPlayer player){
      return !busy && !isRemoved() && level==player.serverLevel() && level.hasChunkAt(worldPosition)
          && level.getBlockEntity(worldPosition)==this && allowed(player,worldPosition);
    }
    public void setVessel(ServerPlayer player,ItemStack next){
      if(SoulBinding.locked(level,worldPosition)||!accessibleBy(player) || !next.isEmpty() && (!isVessel(next) || next.getCount()!=1))
        throw new IllegalStateException("Invalid Soul Cradle transfer");
      stack=next;
      owner=stack.isEmpty()?null:player.getUUID();
      changed();
    }
    boolean permitted(ServerLevel world,BlockPos pos){
      return owner!=null&&LuminaHooks.get().canProcess(world,pos,owner);
    }
    void changed(){
      setChanged();
      if(level!=null){
        level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),Block.UPDATE_CLIENTS);
        level.updateNeighbourForOutputSignal(worldPosition,getBlockState().getBlock());
      }
    }
    @Override public boolean onlyOpCanSetNbt(){return true;}
    @Override protected void saveAdditional(CompoundTag tag){
      super.saveAdditional(tag);
      if(!stack.isEmpty())tag.put("Vessel",stack.save(new CompoundTag()));
      if(owner!=null)tag.putUUID("Owner",owner);
    }
    @Override public void load(CompoundTag tag){
      super.load(tag);
      var item=ItemStack.of(tag.getCompound("Vessel"));
      stack=isVessel(item)?item.copyWithCount(1):ItemStack.EMPTY;
      owner=tag.hasUUID("Owner")?tag.getUUID("Owner"):null;
    }
    @Override public CompoundTag getUpdateTag(){
      var tag=new CompoundTag();
      // An empty packet tag is encoded as null and does not clear an old display.
      if(stack.isEmpty())tag.put("Vessel",new CompoundTag());
      else{
        ItemStack display=new ItemStack(Luminancy.SOUL_VESSEL.get());
        if(isOccupied(stack)){
          var view=appearance(stack).copy();
          if(level instanceof ServerLevel server)SoulStore.copyDisplayName(server,stack,view);
          display.getOrCreateTagElement(SoulVessel.KEY).put("View",view);
        }
        tag.put("Vessel",display.save(new CompoundTag()));
      }
      return tag;
    }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket(){return ClientboundBlockEntityDataPacket.create(this);}
  }
}

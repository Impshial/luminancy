package dev.luminancy;

import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public final class PlatformSample extends BlockEntity {
  private ItemStack stack=ItemStack.EMPTY;
  public PlatformSample(BlockPos p,BlockState s){super(SpectraEquipment.SAMPLE.get(),p,s);}
  public ItemStack stack(){return stack;}
  public ItemStack take(){var old=stack;stack=ItemStack.EMPTY;sync();return old;}
  private void sync(){setChanged();if(level!=null&&!level.isClientSide)level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),2);}
  static InteractionResult use(Level w,BlockPos p,Player player,InteractionHand hand,BlockHitResult hit){
    var held=player.getItemInHand(hand);
    if(hand==InteractionHand.MAIN_HAND && held.isEmpty() && player.getOffhandItem().getItem() instanceof OpticMountItem)return InteractionResult.PASS;
    if(held.getItem() instanceof OpticMountItem||player.isShiftKeyDown()||LuminaHooks.get().packingTool(held))return InteractionResult.PASS;
    if(!(w.getBlockEntity(p) instanceof PlatformSample s)||!w.isEmptyBlock(p.above())||!top(p,hit))return InteractionResult.PASS;
    if(w.isClientSide)return InteractionResult.SUCCESS;
    if(!(player instanceof ServerPlayer sp)||!sp.canReach(p,0)||sp.isSpectator()||!sp.mayBuild()||!w.mayInteract(sp,p)
        ||!LuminaHooks.get().canProcess(sp.serverLevel(),p,sp.getUUID())||ExtractionCycles.locked(w,p))return InteractionResult.FAIL;
    if(held.isEmpty()&&!s.stack.isEmpty()){player.setItemInHand(hand,s.take());return InteractionResult.CONSUME;}
    if(!held.isEmpty()&&s.stack.isEmpty()){
      s.stack=held.copyWithCount(1);if(!player.getAbilities().instabuild)held.shrink(1);s.sync();return InteractionResult.CONSUME;
    }
    return InteractionResult.FAIL;
  }
  static boolean top(BlockPos p,BlockHitResult hit){
    var v=hit.getLocation();return hit.getDirection()==Direction.UP || v.y>=p.getY()+.875 || v.y>=p.getY()+.75&&
      Math.abs(v.x-p.getX()-.5)<=.064&&Math.abs(v.z-p.getZ()-.5)<=.064;
  }
  @Override protected void saveAdditional(CompoundTag n){super.saveAdditional(n);if(!stack.isEmpty())n.put("Sample",stack.save(new CompoundTag()));}
  @Override public void load(CompoundTag n){super.load(n);stack=ItemStack.of(n.getCompound("Sample"));if(!stack.isEmpty())stack.setCount(1);}
  @Override public CompoundTag getUpdateTag(){
    var tag=saveWithoutMetadata();
    // An empty update tag is omitted from the block entity packet. Send the cleared slot explicitly.
    if(stack.isEmpty())tag.put("Sample",new CompoundTag());
    return tag;
  }
  @Override public ClientboundBlockEntityDataPacket getUpdatePacket(){return ClientboundBlockEntityDataPacket.create(this);}
}

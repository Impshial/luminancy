package dev.luminancy;

import java.util.List;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.*;
import net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import static dev.luminancy.Imbuement.*;
import static dev.luminancy.ToolTargets.*;
import static net.minecraft.world.InteractionHand.*;

@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID)
public final class ToolUse {
  private static UseOnContext context(ServerPlayer p,BlockPos pos,Direction face,ItemStack held,InteractionHand hand){
    return new UseOnContext(p.level(),p,hand,held,new BlockHitResult(Vec3.atCenterOf(pos),face,pos,false));
  }
  private static boolean modify(ServerPlayer p,BlockPos pos,Direction face,ItemStack stack,ToolAction action){
    if(stack.isEmpty() || !allowed(p,pos))return false;
    var world=p.serverLevel();
    var state=world.getBlockState(pos);
    var use=context(p,pos,face,stack,MAIN_HAND);
    if(state.hasBlockEntity() || state.getToolModifiedState(use,action,true)==null)return false;
    // The regular item entry point fires Forge placement events and restores canceled edits.
    return stack.useOn(use).consumesAction() && world.getBlockState(pos)!=state;
  }
  @SubscribeEvent(priority=EventPriority.LOWEST)
  public static void use(RightClickBlock event){
    if(event.getHand()!=MAIN_HAND || event.getUseItem()==Event.Result.DENY || event.getUseBlock()==Event.Result.DENY)return;
    var p=event.getEntity();
    var stack=p.getMainHandItem();
    if(!stack.hasTag() || p.isSpectator() || !p.mayBuild())return;
    var other=p.getOffhandItem();
    var pos=event.getPos();
    var world=p.level();
    var state=world.getBlockState(pos);
    var face=event.getFace();
    boolean plant=RESOWING.enabled(stack) && state.is(Blocks.FARMLAND) && other.getItem() instanceof BlockItem seed
        && seed.getBlock() instanceof CropBlock;
    boolean grow=POLLINATION.enabled(stack) && state.getBlock() instanceof CropBlock && other.is(Items.BONE_MEAL);
    boolean strip=BARKCRAFT.enabled(stack) && state.is(BlockTags.LOGS);
    boolean path=PATHFINDING.enabled(stack) && face!=Direction.DOWN && world.isEmptyBlock(pos.above());
    boolean till=CULTIVATION.enabled(stack) && !plant && !grow && face!=Direction.DOWN;
    if(!plant && !grow){
      if(!strip && !path && !till)return;
      var action=strip?ToolActions.AXE_STRIP:path?ToolActions.SHOVEL_FLATTEN:ToolActions.HOE_TILL;
      if(state.getToolModifiedState(new UseOnContext(p,MAIN_HAND,event.getHitVec()),action,true)==null)return;
    }
    event.setCanceled(true);
    event.setCancellationResult(InteractionResult.sidedSuccess(world.isClientSide));
    if(!(p instanceof ServerPlayer server) || !server.canReach(pos,0) || !allowed(server,pos))return;
    boolean single=p.isShiftKeyDown();
    if(plant){
      for(var at:single?List.of(pos):square(pos)){
        if(other.isEmpty())break;
        if(allowed(server,at) && world.getBlockState(at).is(Blocks.FARMLAND))plant(server,at.above(),other);
      }
    }else if(grow){
      boolean applied=false;
      for(var at:single?List.of(pos):square(pos)){
        if(!allowed(server,at))continue;
        var crop=world.getBlockState(at);
        if(crop.getBlock() instanceof CropBlock c && !c.isMaxAge(crop)
            && BoneMealItem.applyBonemeal(other.copyWithCount(1),world,at,p)){
          world.levelEvent(1505,at,0);
          applied=true;
        }
      }
      if(applied && !p.isCreative())other.shrink(1);
    }else if(path){
      var direction=p.getDirection();
      var copy=stack.copy();
      copy.getOrCreateTag().putBoolean("Unbreakable",true);
      for(int i=0;i<(single?1:ImbuementBalance.PATH);i++){
        var at=pos.relative(direction,i);
        if(!loaded(world,at) || !world.isEmptyBlock(at.above()) ||
            !modify(server,at,face,copy,ToolActions.SHOVEL_FLATTEN)){
          if(i==0)return;
          break;
        }
      }
      stack.hurtAndBreak(1,p,user->user.broadcastBreakEvent(MAIN_HAND));
    }else{
      var action=strip?ToolActions.AXE_STRIP:ToolActions.HOE_TILL;
      var positions=single?List.of(pos):strip?connected(world,pos,state,ImbuementBalance.LOGS):square(pos);
      for(var at:positions){
        if(stack.isEmpty() || p.getMainHandItem()!=stack)break;
        if(!modify(server,at,face,stack,action) && at.equals(pos))break;
      }
    }
  }

  static void plant(ServerPlayer p,BlockPos pos,Item item){
    if(item==null || item==Items.AIR)return;
    var inventory=p.getInventory();
    for(int i=0;i<inventory.getContainerSize();i++){
      var stack=inventory.getItem(i);
      if(stack.is(item)){plant(p,pos,stack);return;}
    }
  }
  static void plant(ServerPlayer p,BlockPos pos,ItemStack stack){
    var w=p.serverLevel();
    if(!allowed(p,pos) || !allowed(p,pos.below()) || !w.isEmptyBlock(pos)
        || !(stack.getItem() instanceof BlockItem plant) || !plant.getBlock().defaultBlockState().canSurvive(w,pos))return;
    var copy=stack.copyWithCount(1);
    if(copy.useOn(context(p,pos.below(),Direction.UP,copy,OFF_HAND)).consumesAction()
        && w.getBlockState(pos).is(plant.getBlock()) && !p.isCreative())stack.shrink(1);
  }
  static boolean mature(BlockState state){
    return state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state);
  }
}

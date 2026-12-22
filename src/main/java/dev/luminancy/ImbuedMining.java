package dev.luminancy;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.entity.player.PlayerInteractEvent.LeftClickBlock;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import static dev.luminancy.Imbuement.*;

/** The two call sites in luminancy_harvest.js are after successful removal and after
 * loot evaluation, respectively. Neighbor breaks still use the player's game mode. */
@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID)
public final class ImbuedMining {
  private record Strike(ServerLevel level,BlockPos pos,BlockState state,Direction face,ItemStack held,long tick){}
  private static final Map<ServerPlayer,Strike> strikes=new WeakHashMap<>();
  private static final ThreadLocal<Set<ServerPlayer>> expanding=new ThreadLocal<>();
  private record Harvest(ServerLevel level,Player player,BlockPos pos,BlockState state,ItemStack tool){}
  private static final ThreadLocal<Harvest> smelting=new ThreadLocal<>();

  @SubscribeEvent(priority=EventPriority.LOWEST,receiveCanceled=true)
  public static void struck(LeftClickBlock e){
    if(!(e.getEntity() instanceof ServerPlayer p))return;
    if(e.isCanceled() || e.getAction()==LeftClickBlock.Action.ABORT){strikes.remove(p);return;}
    if(e.getAction()!=LeftClickBlock.Action.START)return;
    strikes.remove(p);
    var held=p.getMainHandItem();var w=p.serverLevel();var pos=e.getPos();
    if(!EXCAVATION.installed(held) || !eligible(held) || !w.hasChunkAt(pos) || !p.canReach(pos,0))return;
    var hit=p.pick(p.getBlockReach(),1,false);
    if(hit instanceof BlockHitResult b && b.getType()==HitResult.Type.BLOCK && pos.equals(b.getBlockPos())
        && b.getDirection()==e.getFace())
      strikes.put(p,new Strike(w,pos.immutable(),w.getBlockState(pos),e.getFace(),held,w.getGameTime()));
  }
  @SubscribeEvent(priority=EventPriority.LOWEST,receiveCanceled=true)
  public static void canceled(net.minecraftforge.event.level.BlockEvent.BreakEvent e){
    if(e.isCanceled() && e.getPlayer() instanceof ServerPlayer p){
      var strike=strikes.get(p);
      if(strike!=null && strike.pos.equals(e.getPos()))strikes.remove(p);
    }
  }
  @SubscribeEvent public static void leave(net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent e){
    strikes.remove(e.getEntity());
  }

  public static void harvest(Block block,Level level,Player player,BlockPos pos,BlockState state,BlockEntity be,ItemStack tool){
    if(!(player instanceof ServerPlayer p) || !(level instanceof ServerLevel w) || !tool.hasTag() || !eligible(tool)){
      block.playerDestroy(level,player,pos,state,be,tool);
      return;
    }
    var active=expanding.get();
    boolean secondary=active!=null && active.contains(p);
    var strike=secondary?null:strikes.remove(p);
    var outer=smelting.get();
    try{
      if(AUTO_SMELT.installed(tool) && tool.getEnchantmentLevel(Enchantments.SILK_TOUCH)==0)
        smelting.set(new Harvest(w,p,pos,state,tool));
      else smelting.remove();
      block.playerDestroy(level,p,pos,state,be,tool);
    }finally{
      if(outer==null)smelting.remove();else smelting.set(outer);
    }
    if(strike==null || strike.level!=w || !strike.pos.equals(pos) || strike.state!=state
        || w.getGameTime()-strike.tick>1200 || !EXCAVATION.installed(tool) || p.isShiftKeyDown()
        || !p.canReach(pos,0) || !state.is(BlockTags.MINEABLE_WITH_PICKAXE))return;
    if(active==null){active=new HashSet<>();expanding.set(active);}
    active.add(p);
    try{
      for(int u=-1;u<=1;u++)for(int v=-1;v<=1;v++){
        if(u==0 && v==0)continue;
        var next=neighbor(pos,strike.face,u,v);
        var held=p.getMainHandItem();
        if(held!=strike.held || !eligible(held) || !EXCAVATION.installed(held) || !p.isAlive() || p.level()!=w
            || !p.gameMode.isSurvival() || !p.mayBuild() || p.isShiftKeyDown())return;
        if(!w.isInWorldBounds(next) || !w.getWorldBorder().isWithinBounds(next) || !w.hasChunkAt(next))continue;
        var adjacent=w.getBlockState(next);
        if(adjacent.isAir() || !adjacent.getFluidState().isEmpty() || adjacent.hasBlockEntity()
            || !adjacent.is(BlockTags.MINEABLE_WITH_PICKAXE) || adjacent.getDestroySpeed(w,next)<0
            || !held.isCorrectToolForDrops(adjacent) || !adjacent.canHarvestBlock(w,next,p)
            || !w.mayInteract(p,next) || !LuminaHooks.get().canProcess(w,next,p.getUUID()))continue;
        p.gameMode.destroyBlock(next);
      }
    }finally{
      active.remove(p);if(active.isEmpty())expanding.remove();
    }
  }
  static BlockPos neighbor(BlockPos center,Direction face,int u,int v){
    return switch(face.getAxis()){
      case X->center.offset(0,u,v);
      case Y->center.offset(u,0,v);
      case Z->center.offset(u,v,0);
    };
  }
  public static List<ItemStack> convert(List<ItemStack> drops,BlockState state,ServerLevel level,BlockPos pos,
      BlockEntity blockEntity,Entity entity,ItemStack tool){
    var h=smelting.get();
    if(h==null || h.player!=entity || h.state!=state || h.level!=level || !h.pos.equals(pos) || h.tool!=tool
        || blockEntity instanceof net.minecraft.world.Container
        || blockEntity!=null && blockEntity.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ITEM_HANDLER).isPresent())
      return drops;
    smelting.remove();
    var result=new ArrayList<ItemStack>(drops.size());
    for(var drop:drops){
      if(drop.isEmpty())continue;
      var input=new SimpleContainer(drop.copyWithCount(1));
      var output=level.getRecipeManager().getRecipeFor(RecipeType.SMELTING,input,level)
          .map(recipe->recipe.assemble(input,level.registryAccess())).orElse(ItemStack.EMPTY);
      if(output.isEmpty()){result.add(drop);continue;}
      long amount=(long)drop.getCount()*output.getCount();
      int limit=Math.max(1,output.getMaxStackSize());
      while(amount>0){
        int count=(int)Math.min(amount,limit);
        result.add(output.copyWithCount(count));amount-=count;
      }
    }
    return result;
  }
}

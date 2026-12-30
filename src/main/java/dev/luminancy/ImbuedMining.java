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
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.entity.player.PlayerInteractEvent.LeftClickBlock;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import static dev.luminancy.Imbuement.*;
import static dev.luminancy.ToolTargets.*;

/** The two call sites in luminancy_harvest.js are after successful removal and after
 * loot evaluation, respectively. Neighbor breaks still use the player's game mode. */
@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID)
public final class ImbuedMining {
  private record Strike(ServerLevel level,BlockPos pos,BlockState state,Direction face,ItemStack held,long tick){}
  private static final Map<ServerPlayer,Strike> strikes=new WeakHashMap<>();
  private static final ThreadLocal<Set<ServerPlayer>> expanding=new ThreadLocal<>();
  private record Harvest(ServerLevel level,ServerPlayer player,BlockPos pos,BlockState state,ItemStack tool){}
  private static final ThreadLocal<Harvest> loot=new ThreadLocal<>();

  @SubscribeEvent(priority=EventPriority.LOWEST,receiveCanceled=true)
  public static void struck(LeftClickBlock e){
    if(!(e.getEntity() instanceof ServerPlayer p))return;
    if(e.isCanceled() || e.getAction()==LeftClickBlock.Action.ABORT){strikes.remove(p);return;}
    if(e.getAction()!=LeftClickBlock.Action.START)return;
    strikes.remove(p);
    var held=p.getMainHandItem();var w=p.serverLevel();var pos=e.getPos();
    if(!held.hasTag() || !eligible(held) || !w.hasChunkAt(pos) || !p.canReach(pos,0))return;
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
    var outer=loot.get();
    boolean crop=ToolUse.mature(state) && RESOWING.enabled(tool);
    boolean silk=tool.getEnchantmentLevel(Enchantments.SILK_TOUCH)>0;
    try{
      if(crop || !silk && (AUTO_SMELT.enabled(tool) || SIFTING.enabled(tool)))
        loot.set(new Harvest(w,p,pos,state,tool));
      else loot.remove();
      block.playerDestroy(level,p,pos,state,be,tool);
    }finally{
      if(outer==null)loot.remove();else loot.set(outer);
    }
    if(crop && w.isEmptyBlock(pos))ToolUse.plant(p,pos,block.asItem());
    if(secondary || !p.gameMode.isSurvival() || !p.mayBuild() || !p.canReach(pos,0))return;
    if(!HEDGE_TRIMMING.enabled(tool) && !EXCAVATION.enabled(tool) && !VEIN_MINING.enabled(tool) && !TREE_FELLING.enabled(tool)
        && !REPLANTING.enabled(tool) && !HARVEST.enabled(tool))return;
    var held=p.getMainHandItem();
    if(held.isEmpty() || !held.is(tool.getItem()) || !ItemStack.isSameItemSameTags(undamaged(held),undamaged(tool)))return;
    var targets=new LinkedHashSet<BlockPos>();
    var family=family(tool);
    var mineable=family==Family.SHOVEL?BlockTags.MINEABLE_WITH_SHOVEL:BlockTags.MINEABLE_WITH_PICKAXE;
    boolean single=p.isShiftKeyDown();
    if(!single && state.is(mineable) && held.isCorrectToolForDrops(state)){
      if(VEIN_MINING.enabled(tool))targets.addAll(vein(w,pos,state));
      if(EXCAVATION.enabled(tool) && strike!=null && strike.level==w && strike.pos.equals(pos) && strike.state==state
          && strike.held==held && w.getGameTime()-strike.tick<=1200)
        for(int u=-1;u<=1;u++)for(int v=-1;v<=1;v++)targets.add(neighbor(pos,strike.face,u,v));
    }
    if(!single && HEDGE_TRIMMING.enabled(tool) && strike!=null && strike.held==held && strike.pos.equals(pos)
        && (state.is(BlockTags.LEAVES)||state.is(BlockTags.WOOL)))
      for(int u=-1;u<=1;u++)for(int v=-1;v<=1;v++)targets.add(neighbor(pos,strike.face,u,v));
    if(!single && HARVEST.enabled(tool) && ToolUse.mature(state))targets.addAll(square(pos));
    boolean fell=!single && TREE_FELLING.enabled(tool);
    var tree=family==Family.AXE && (fell || REPLANTING.enabled(tool))
        ?TreeHarvest.inspect(w,pos,state,fell):null;
    if(tree!=null && fell)targets.addAll(tree.logs());
    targets.remove(pos);
    if(active==null){active=new HashSet<>();expanding.set(active);}
    active.add(p);
    try{
      for(var next:targets){
        if(held!=p.getMainHandItem() || held.isEmpty() || p.level()!=w || !p.gameMode.isSurvival())break;
        if(!allowed(p,next))continue;
        var adjacent=w.getBlockState(next);
        if(adjacent.isAir() || !adjacent.getFluidState().isEmpty() || adjacent.hasBlockEntity()
            || adjacent.getDestroySpeed(w,next)<0 || !adjacent.canHarvestBlock(w,next,p))continue;
        if(family==Family.SHEARS){
          if(!adjacent.is(state.getBlock()))continue;
        }else if(family==Family.HOE){
          if(!ToolUse.mature(adjacent))continue;
        }else if(family==Family.AXE){
          if(!adjacent.is(state.getBlock()) || !held.isCorrectToolForDrops(adjacent))continue;
        }else if(!adjacent.is(mineable) || !held.isCorrectToolForDrops(adjacent))continue;
        p.gameMode.destroyBlock(next);
      }
      if(tree!=null && REPLANTING.enabled(tool) && !held.isEmpty())tree.replant(p);
    }finally{
      active.remove(p);if(active.isEmpty())expanding.remove();
    }
  }
  private static ItemStack undamaged(ItemStack stack){
    var copy=stack.copy();
    if(copy.isDamageableItem())copy.setDamageValue(0);
    return copy;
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
    PlacedPowers.drops(drops,level,pos,state);
    if(state.is(BlockTags.WOOL) && UNRAVELING.enabled(tool))
      return FieldTools.unravel(drops);
    var h=loot.get();
    if(h==null || h.player!=entity || h.state!=state || h.level!=level || !h.pos.equals(pos) || h.tool!=tool
        || blockEntity instanceof net.minecraft.world.Container
        || blockEntity!=null && blockEntity.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ITEM_HANDLER).isPresent())
      return drops;
    loot.remove();
    if(drops.isEmpty() || !level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DOBLOCKDROPS))return drops;
    if(ToolUse.mature(state) && RESOWING.enabled(tool)){
      for(var stack:drops)if(stack.is(state.getBlock().asItem())){
        ToolUse.plant(h.player,pos,stack);
        break;
      }
      return drops;
    }
    if(SIFTING.enabled(tool)){
      var find=Sifting.find(level,state);
      if(!find.isEmpty())return List.of(find);
    }
    if(!AUTO_SMELT.enabled(tool) || family(tool)==Family.AXE && !state.is(BlockTags.LOGS))return drops;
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

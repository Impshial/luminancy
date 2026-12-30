package dev.luminancy;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.tags.*;
import net.minecraft.world.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.*;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.player.*;
import net.minecraftforge.event.entity.player.PlayerInteractEvent.*;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import static dev.luminancy.Imbuement.*;
import static dev.luminancy.Powers.*;
import net.minecraft.world.item.crafting.*;
import net.minecraftforge.common.brewing.BrewingRecipeRegistry;

@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID)
public final class TimedPowers {
  private static final Class<?> FURNACE=AbstractFurnaceBlockEntity.class;
  private static final String LIT="f_58316_",PROGRESS="f_58318_",TOTAL="f_58319_",BREW="f_58976_";
  static int duration(int base,boolean quick,boolean streak){
    return (int)(((long)base*(10-(quick?2:0)-(streak?3:0))+9)/10);
  }
  private static int time(int base,ItemStack s,int streak){
    return duration(base,QUICKFIRE.enabled(s),MOMENTUM.enabled(s) && streak>=3);
  }
  // Progress is always in vanilla units. Carry the fractional part between ticks, so removal
  // and mid-cycle speed changes never require rewriting recipe lengths or paid ingredients.
  private static int extra(CompoundTag n,String key,int base,int now,int duration){
    if(base<=0 || duration<=0)return 0;
    double value=(now==0?0:n.getDouble(key))+(double)base/duration-1;
    int bonus=(int)Math.floor(value+1e-7);
    n.putDouble(key,value-bonus);return Math.max(0,Math.min(bonus,base-1-now));
  }
  private static int furnace(AbstractFurnaceBlockEntity f,String key){return (Integer)read(f,FURNACE,key);}
  private static final class Frame {
    ItemStack input;
    final ItemStack[] hidden=new ItemStack[3];
    int progress,lit;
    int slots;
  }
  private static final Map<BlockEntity,Frame> frames=new WeakHashMap<>();
  private static CompoundTag data(ItemStack s){return s.getOrCreateTagElement("luminancy:process");}
  public static void before(BlockEntity be){
    if(!(be.getLevel() instanceof ServerLevel w))return;
    var q=be.getBlockPos();var s=PlacedPowers.at(w,q);
    if(s.isEmpty() || !PlacedPowers.allowed(w,q,s))return;
    var n=data(s);var frame=new Frame();frames.put(be,frame);
    int streak=MOMENTUM.enabled(s)?n.getInt("Runs"):0;
    if(be instanceof AbstractFurnaceBlockEntity f){
      frame.input=f.getItem(0).copy();frame.lit=furnace(f,LIT);
      frame.progress=furnace(f,PROGRESS);int base=furnace(f,TOTAL);
      if(frame.lit>1 || !f.getItem(1).isEmpty()){
        int bonus=extra(n,"Fraction",base,frame.progress,time(base,s,streak));
        if(bonus>0)set(f,FURNACE,PROGRESS,frame.progress+bonus);
      }
    }else if(be instanceof BrewingStandBlockEntity b){
      frame.input=b.getItem(3).copy();frame.progress=number(b,BREW);
      if(DOSING.enabled(s)){
        // Changing the selector during a brew only affects the next paid batch.
        int dose=selection(s,n,frame.progress);
        n.putInt("Bottles",dose);
        if(dose>0)for(int i=0;i<3;i++)if((dose & (1<<i))==0){
          frame.hidden[i]=b.getItem(i);b.setItem(i,ItemStack.EMPTY);
        }
      }else n.remove("Bottles");
      if(frame.progress>0)set(b,BREW,frame.progress-extra(n,"Fraction",400,400-frame.progress,time(400,s,streak)));
    }else if(be instanceof CampfireBlockEntity fire){
      int[] progress=(int[])read(be,CampfireBlockEntity.class,"f_59043_"),base=(int[])read(be,CampfireBlockEntity.class,"f_59044_");
      for(int i=0;i<4;i++){
        if(fire.getItems().get(i).isEmpty()){
          if(w.getGameTime()-n.getLong("Last"+i)>=100)n.remove("Runs"+i);
        }else{
          frame.slots|=1<<i;
          n.putLong("Last"+i,w.getGameTime());
          progress[i]+=extra(n,"Fraction"+i,base[i],progress[i],time(base[i],s,n.getInt("Runs"+i)));
        }
      }
    }
  }
  public static void after(BlockEntity be){
    var frame=frames.remove(be);if(frame==null)return;
    var w=(ServerLevel)be.getLevel();var q=be.getBlockPos();var s=PlacedPowers.at(w,q);
    if(be instanceof BrewingStandBlockEntity b){
      var visible=w.getBlockState(q);
      for(int i=0;i<3;i++)if(frame.hidden[i]!=null){
        b.setItem(i,frame.hidden[i]);
        if(visible.getBlock() instanceof BrewingStandBlock)
          visible=visible.setValue(BrewingStandBlock.HAS_BOTTLE[i],!frame.hidden[i].isEmpty());
      }
      if(visible!=w.getBlockState(q) && w.getBlockEntity(q)==b)w.setBlock(q,visible,2);
    }
    if(s.isEmpty())return;
    var n=data(s);boolean finished=false,busy=false;
    if(be instanceof AbstractFurnaceBlockEntity f){
      finished=f.getItem(0).getCount()<frame.input.getCount();
      busy=finished || furnace(f,PROGRESS)>frame.progress;
      if(!busy && frame.lit>0 && BANKED_HEAT.enabled(s)){
        set(f,FURNACE,LIT,frame.lit);
        if(!w.getBlockState(q).getValue(AbstractFurnaceBlock.LIT))w.setBlockAndUpdate(q,w.getBlockState(q).setValue(AbstractFurnaceBlock.LIT,true));
      }
      var out=f.getItem(2);
      if(finished && HEARTY_MEAL.enabled(s) && out.isEdible())out.getOrCreateTag().putBoolean(HEARTY_MEAL.id,true);
      if(RECLAMATION.enabled(s)){
        boolean blast=f instanceof BlastFurnaceBlockEntity;
        var bank=state(s,RECLAMATION);
        for(boolean gold:new boolean[]{false,true}){
          var input=gold?Items.RAW_GOLD:Items.RAW_IRON;var ingot=gold?Items.GOLD_INGOT:Items.IRON_INGOT;
          var nugget=gold?Items.GOLD_NUGGET:Items.IRON_NUGGET;
          String key=gold?"Gold":"Iron";int each=blast?4:6,amount=bank.getInt(key);
          if(finished && frame.input.is(input) && out.is(ingot) && (!blast || nugget!=Items.AIR))amount++;
          // Re-read the destination after each metal. A pending payout must not
          // replace the other metal if both counters mature while blocked.
          var dest=f.getItem(2);
          if(amount>=each && (dest.isEmpty() || dest.is(ingot) && !dest.hasTag() && dest.getCount()<dest.getMaxStackSize())){
            if(dest.isEmpty())f.setItem(2,new ItemStack(ingot));else dest.grow(1);
            amount-=each;f.setChanged();
          }
          bank.putInt(key,amount);
        }
      }
    }else if(be instanceof BrewingStandBlockEntity b){
      busy=number(b,BREW)>0;
      finished=frame.progress>0 && !busy && !ItemStack.matches(frame.input,b.getItem(3));
    }else if(be instanceof CampfireBlockEntity fire){
      for(int i=0;i<4;i++)if((frame.slots & 1<<i)!=0 && fire.getItems().get(i).isEmpty())
        n.putInt("Runs"+i,MOMENTUM.enabled(s)?Math.min(3,n.getInt("Runs"+i)+1):0);
    }
    if(!MOMENTUM.enabled(s) || !busy&&!finished)n.remove("Runs");else if(finished)n.putInt("Runs",Math.min(3,n.getInt("Runs")+1));
    if(!busy)n.remove("Fraction");
    dirty(w);
  }
  private static int selection(ItemStack s,CompoundTag n,int progress){
    return progress>0 && n.contains("Bottles")?n.getInt("Bottles"):state(s,DOSING).getInt("Mask")&7;
  }
  @SubscribeEvent public static void meal(EntityJoinLevelEvent e){
    if(e.loadedFromDisk() || !(e.getEntity() instanceof ItemEntity i) || !i.getItem().isEdible()
        || !(e.getLevel() instanceof ServerLevel w))return;
    var q=i.blockPosition();
    if(w.getBlockEntity(q) instanceof CampfireBlockEntity fire && frames.containsKey(fire) && powered(w,q,HEARTY_MEAL))
      i.getItem().getOrCreateTag().putBoolean(HEARTY_MEAL.id,true);
  }
  @SubscribeEvent public static void eat(LivingEntityUseItemEvent.Finish e){
    if(e.getEntity() instanceof ServerPlayer p && e.getItem().hasTag() && e.getItem().getTag().getBoolean(HEARTY_MEAL.id)){
      var food=p.getFoodData();food.setSaturation(Math.min(food.getFoodLevel(),food.getSaturationLevel()+1));
    }
  }
  public static BlockState compost(BlockState result,BlockState before,LevelReader level,BlockPos q){
    if(!(level instanceof ServerLevel w))return result;
    var s=PlacedPowers.at(w,q);if(s.isEmpty() || !PlacedPowers.allowed(w,q,s))return result;
    var n=data(s);dirty(w);
    if(n.getLong("Deadline")<w.getGameTime() && before.getValue(ComposterBlock.LEVEL)==0)n.remove("Runs");
    if(result==before && MULCH.enabled(s)){
      int missed=n.getInt("Missed")+1;
      if(missed<3){n.putInt("Missed",missed);return result;}
      result=before.cycle(ComposterBlock.LEVEL);w.setBlockAndUpdate(q,result);
    }
    n.remove("Missed");
    if(result.getValue(ComposterBlock.LEVEL)==7){
      n.putLong("Start",w.getGameTime());n.putDouble("Mature",0);
      // A Mulch success does not pass through vanilla's scheduling branch.
      if(!w.getBlockTicks().hasScheduledTick(q,before.getBlock()))w.scheduleTick(q,before.getBlock(),20);
    }
    return result;
  }
  public static void tick(ServerLevel w,BlockPos q,BlockState b,ItemStack s){
    if(b.getBlock() instanceof ComposterBlock){
      var n=data(s);int fill=b.getValue(ComposterBlock.LEVEL);
      if(!MOMENTUM.enabled(s))n.remove("Runs");
      if(fill==7 && n.contains("Start") && w.getGameTime()>n.getLong("Start")){
        double progress=n.getDouble("Mature")+1d/time(20,s,n.getInt("Runs"));
        n.putDouble("Mature",progress);dirty(w);
        if(progress>=1-1e-7){
          // Remove the outstanding 20-tick wakeup before a new batch can start.
          w.getBlockTicks().clearArea(net.minecraft.world.level.levelgen.structure.BoundingBox.fromCorners(q,q));
          w.setBlockAndUpdate(q,b.setValue(ComposterBlock.LEVEL,8));fill=8;
          sound(w,q,SoundEvents.COMPOSTER_READY);
        }
      }
      if(fill==8 && n.contains("Start")){
        n.remove("Start");n.putInt("Runs",MOMENTUM.enabled(s)?Math.min(3,n.getInt("Runs")+1):0);
        n.putLong("Deadline",w.getGameTime()+200);dirty(w);
      }
      if(fill==8 && TOP_DRESSING.enabled(s) && w.getGameTime()%10==0)
        for(var a:BlockPos.withinManhattan(q,4,4,4))if(a.distSqr(q)<=16 && PlacedPowers.allowed(w,a,s)
            && w.getBlockState(a).getBlock() instanceof CropBlock crop && !crop.isMaxAge(w.getBlockState(a))){
          crop.performBonemeal(w,w.random,a.immutable(),w.getBlockState(a));w.levelEvent(1505,a,0);
          w.setBlockAndUpdate(q,b.setValue(ComposterBlock.LEVEL,0));break;
        }
    }else if(b.getBlock() instanceof CampfireBlock){
      if(!b.getValue(CampfireBlock.LIT)){s.removeTagKey("luminancy:process");return;}
      if(SMOKE_SIGNAL.enabled(s)&&s.getTag().contains(SMOKE_SIGNAL.id)&&w.getGameTime()%4==0){
        int rgb=s.getTag().getInt(SMOKE_SIGNAL.id);
        var smoke=new net.minecraft.core.particles.DustParticleOptions(org.joml.Vector3f.class.cast(new org.joml.Vector3f(
            (rgb>>16&255)/255f,(rgb>>8&255)/255f,(rgb&255)/255f)),2.3f);
        for(int i=0;i<(b.getValue(CampfireBlock.SIGNAL_FIRE)?24:12);i++)w.sendParticles(smoke,q.getX()+.5,q.getY()+1+i,q.getZ()+.5,2,.15,.25,.15,.02);
      }
    }else if(b.getBlock() instanceof AbstractCauldronBlock){
      if(CONDENSE.enabled(s) && b.is(Blocks.POWDER_SNOW_CAULDRON) && b.getValue(LayeredCauldronBlock.LEVEL)==3 && !w.dimensionType().ultraWarm()){
        var heat=w.getBlockState(q.below());
        if(heat.getBlock() instanceof CampfireBlock && heat.getValue(CampfireBlock.LIT)){
          var n=state(s,CONDENSE);int t=n.getInt("Heat")+1;n.putInt("Heat",t);dirty(w);
          if(t>=400){w.setBlockAndUpdate(q,Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL,3));s.removeTagKey(CONDENSE.id);}
        }
      }else s.removeTagKey(CONDENSE.id);
      // One additional vanilla precipitation roll. ServerLevel samples one
      // column per chunk every sixteen ticks, then the cauldron rolls for rain.
      if(CATCHMENT.enabled(s) && (b.is(Blocks.CAULDRON)||b.is(Blocks.WATER_CAULDRON)&&b.getValue(LayeredCauldronBlock.LEVEL)<3)
          && w.isRaining() && w.random.nextInt(16*16*16)==0 && w.isRainingAt(q.above())){
        var sky=q.above().offset(w.random.nextInt(3)-1,0,w.random.nextInt(3)-1);
        if(w.hasChunkAt(sky) && w.isRainingAt(sky))
          b.getBlock().handlePrecipitation(b,w,q,net.minecraft.world.level.biome.Biome.Precipitation.RAIN);
      }
    }
  }
  @SubscribeEvent public static void setup(RightClickBlock e){
    if(!(e.getEntity() instanceof ServerPlayer p) || !p.isShiftKeyDown() || !edit(p,e.getPos()))return;
    var w=p.serverLevel();var s=PlacedPowers.at(w,e.getPos());var held=e.getItemStack();
    if(SMOKE_SIGNAL.enabled(s) && held.getItem() instanceof DyeItem dye){
      s.getOrCreateTag().putInt(SMOKE_SIGNAL.id,dye.getDyeColor().getTextColor());if(!p.isCreative())held.shrink(1);
    }else if(DOSING.enabled(s) && held.isEmpty()){
      var n=state(s,DOSING);int mask=n.getInt("Mask")%7+1;n.putInt("Mask",mask);
      hint(p,"Bottle slots "+((mask&1)!=0?"1 ":"")+((mask&2)!=0?"2 ":"")+((mask&4)!=0?"3":""));
    }else return;
    dirty(w);done(e);
  }
  @SubscribeEvent public static void gauge(TickEvent.PlayerTickEvent e){
    if(e.phase!=TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || p.tickCount%10!=0 || p.containerMenu!=p.inventoryMenu)return;
    var t=PlacedPowers.target(p);if(t==null)return;
    var s=t.stack();var w=p.serverLevel();
    if(MEASURE.enabled(s)){
      var b=w.getBlockState(t.pos());
      hint(p,b.is(Blocks.CAULDRON)?"Empty":b.is(Blocks.LAVA_CAULDRON)?"Lava 1 bucket":
        b.is(Blocks.WATER_CAULDRON)?"Water "+b.getValue(LayeredCauldronBlock.LEVEL)+" bottles":"Powder snow "+b.getValue(LayeredCauldronBlock.LEVEL)+"/3 bucket");
    }
    if(!BATCH_GAUGE.enabled(s))return;
    var be=w.getBlockEntity(t.pos());
    if(be instanceof AbstractFurnaceBlockEntity f){
      int base=furnace(f,TOTAL),fuel=furnace(f,LIT)+net.minecraftforge.common.ForgeHooks.getBurnTime(f.getItem(1),RecipeType.SMELTING)*f.getItem(1).getCount();
      int count=0,progress=furnace(f,PROGRESS);
      for(;count<f.getItem(0).getCount();count++){
        int ticks=time(base,s,data(s).getInt("Runs")+count);
        fuel-=ticks-(count==0?progress*ticks/Math.max(1,base):0);if(fuel<0)break;
      }
      hint(p,"Fuel for "+count+" of "+f.getItem(0).getCount());
    }else if(be instanceof BrewingStandBlockEntity b){
      var names=new ArrayList<String>();int mask=DOSING.enabled(s)?selection(s,data(s),number(b,BREW)):0;
      for(int i=0;i<3;i++)if(mask==0 || (mask&1<<i)!=0){
        var out=BrewingRecipeRegistry.getOutput(b.getItem(i),b.getItem(3));
        if(!out.isEmpty())names.add((i+1)+" "+out.getHoverName().getString());
      }
      hint(p,String.join(", ",names)+"  "+(int)Math.ceil(number(b,BREW)*time(400,s,data(s).getInt("Runs"))/400d)+" ticks");
    }
  }
}

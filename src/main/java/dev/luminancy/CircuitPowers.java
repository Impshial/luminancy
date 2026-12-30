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
import net.minecraft.world.level.block.piston.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.npc.Villager;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraft.world.level.block.state.properties.AttachFace;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.*;

@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID)
public final class CircuitPowers {
  private static final Map<BlockGetter,Map<BlockPos,Integer>> brightness=new java.util.concurrent.ConcurrentHashMap<>();
  private static final Map<ServerLevel,Map<BlockPos,Long>> mirrors=new WeakHashMap<>();
  private static final Map<ServerPlayer,GlobalPos> first=new WeakHashMap<>();
  static CompoundTag data(ItemStack s){return s.getOrCreateTagElement("luminancy:circuit");}
  public static int light(int base,BlockGetter w,BlockPos q){
    if(w==null || q==null)return base;
    var map=brightness.get(w);return map==null?base:map.getOrDefault(q,base);
  }
  @SubscribeEvent public static void unload(LevelEvent.Unload e){
    brightness.remove(e.getLevel());if(e.getLevel() instanceof ServerLevel w)mirrors.remove(w);
  }
  // Unmodified receivers do not tick. Drop a mirrored level if the source stops ticking,
  // even when the source's chunk has unloaded but the destination is still in view.
  @SubscribeEvent public static void expire(TickEvent.LevelTickEvent e){
    if(e.phase!=TickEvent.Phase.START || !(e.level instanceof ServerLevel w))return;
    var links=mirrors.get(w);
    if(links!=null)links.entrySet().removeIf(entry->{
      var q=entry.getKey();
      if(entry.getValue()>=w.getGameTime()-1 && w.hasChunkAt(q) && w.getBlockState(q).is(Blocks.REDSTONE_LAMP))return false;
      emit(w,q,-1);return true;
    });
  }
  static void emit(ServerLevel w,BlockPos q,int strength){
    var map=brightness.computeIfAbsent(w,k->new java.util.concurrent.ConcurrentHashMap<>());
    var old=strength<0?map.remove(q):map.put(q.immutable(),strength);
    if((strength<0?old!=null:!Objects.equals(old,strength)) && w.hasChunkAt(q))w.getChunkSource().getLightEngine().checkBlock(q);
  }
  static void clear(ServerLevel w,BlockPos q,ItemStack s){
    emit(w,q,-1);
    if(!s.hasTag())return;
    var n=s.getTag().getCompound("luminancy:circuit");
    if(w.hasChunkAt(q)){
      var b=w.getBlockState(q);
      // Give vanilla a release tick when an active control loses its final ability.
      if(b.getBlock() instanceof DispenserBlock && n.contains("BurstDue"))finishBurst(w,q,n);
      if((b.getBlock() instanceof ObserverBlock || b.getBlock() instanceof ButtonBlock) && b.getValue(POWERED)
          || b.getBlock() instanceof BasePressurePlateBlock)w.scheduleTick(q,b.getBlock(),1);
    }
    for(long pos:n.getLongArray("Links"))if(q.distSqr(BlockPos.of(pos))<=144)emit(w,BlockPos.of(pos),-1);
  }
  // Vanilla signal-source status is global per block state. Only connect dust
  // to an actual imbued instance and let vanilla sync the wire shape to clients.
  public static boolean source(boolean old,BlockState b,BlockGetter level,BlockPos pos,Direction side){
    if(old || side==null || !(level instanceof ServerLevel w) || !w.getServer().isSameThread())return old;
    if(b.getBlock() instanceof LanternBlock)return WATCHLIGHT.enabled(PlacedPowers.saved(w,pos));
    if(b.getBlock() instanceof CandleBlock)return WAX_TIMER.enabled(PlacedPowers.saved(w,pos));
    return false;
  }
  public static int signal(int old,BlockState b,BlockGetter world,BlockPos q){
    if(!(world instanceof ServerLevel w) || !w.getServer().isSameThread() ||
        !(b.getBlock() instanceof LeverBlock || b.getBlock() instanceof LanternBlock || b.getBlock() instanceof CandleBlock))return old;
    var s=PlacedPowers.saved(w,q);
    if(s.isEmpty())return old;
    if(REGULATOR.enabled(s) && old>0)return strength(data(s),"Level",15);
    return (WATCHLIGHT.enabled(s) || WAX_TIMER.enabled(s)) && data(s).getBoolean("Signal")?15:old;
  }
  static void send(ServerLevel w,BlockPos q,BlockState b,CompoundTag n,boolean on){
    if(on!=n.getBoolean("Signal")){n.putBoolean("Signal",on);w.updateNeighborsAt(q,b.getBlock());dirty(w);}
  }
  static int strength(CompoundTag n,String key,int fallback){return n.contains(key)?n.getInt(key):fallback;}
  static void setPower(ServerLevel w,BlockPos q,BlockState b,boolean on){
    if(b.getValue(POWERED)==on)return;
    w.setBlockAndUpdate(q,b.setValue(POWERED,on));
    if(b.hasProperty(FACING))w.updateNeighborsAt(q.relative(b.getValue(FACING).getOpposite()),b.getBlock());
    if(b.hasProperty(ATTACH_FACE)){
      var dir=switch(b.getValue(ATTACH_FACE)){case FLOOR->Direction.DOWN;case CEILING->Direction.UP;case WALL->b.getValue(HORIZONTAL_FACING).getOpposite();};
      w.updateNeighborsAt(q.relative(dir),b.getBlock());
    }
  }
  private static void lamp(ServerLevel w,BlockPos q,BlockState b,ItemStack s,CompoundTag n){
    long now=w.getGameTime();int v=w.getBestNeighborSignal(q);
    boolean mirrored=n.contains("Until") && n.getLong("Until")>=now;
    if(!mirrored && !DIMMER.enabled(s) && !AFTERGLOW.enabled(s) && !LIGHT_LINK.enabled(s)){
      emit(w,q,-1);return;
    }
    if(!DIMMER.enabled(s)&&v>0)v=15;
    if(v>0){n.putLong("Lit",now);n.putInt("Max",v);}
    else if(AFTERGLOW.enabled(s))v=(int)Math.max(0,Math.ceil(n.getInt("Max")*(60-(now-n.getLong("Lit")))/60d));
    if(LIGHT_LINK.enabled(s))for(long pos:n.getLongArray("Links")){
      var t=BlockPos.of(pos);
      if(t.distSqr(q)>144 || !PlacedPowers.allowed(w,t,s) || !w.getBlockState(t).is(Blocks.REDSTONE_LAMP))continue;
      var dest=PlacedPowers.at(w,t);
      if(!dest.isEmpty()){
        var n2=data(dest);n2.putLong("Until",now+1);n2.putInt("Mirror",v);
      }else{
        mirrors.computeIfAbsent(w,k->new HashMap<>()).put(t,now);
        emit(w,t,v);
      }
    }
    if(mirrored)v=n.getInt("Mirror");
    emit(w,q,v);
  }
  private static void lantern(ServerLevel w,BlockPos q,BlockState b,ItemStack s,CompoundTag n){
    boolean lit=!DUSK_LIGHT.enabled(s) || !w.dimensionType().hasSkyLight() || w.getBrightness(LightLayer.SKY,q)-w.getSkyDarken()<9;
    emit(w,q,lit?-1:0);
    if(WATCHLIGHT.enabled(s)){
      boolean seen=false;
      for(var a:nearby(w,q.getCenter(),8))if(a instanceof Enemy && w.clip(new ClipContext(q.getCenter().add(
          a.getEyePosition().subtract(q.getCenter()).normalize().scale(.5)),a.getEyePosition(),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,a)).getType()==HitResult.Type.MISS){seen=true;break;}
      send(w,q,b,n,seen);
    }
    if(lit && FAR_GLOW.enabled(s))for(var d:Direction.Plane.HORIZONTAL){
      boolean pass=true;
      for(int i=1;i<=4;i++){
        var t=q.relative(d,i);
        if(!w.hasChunkAt(t)||!w.getBlockState(t).getCollisionShape(w,t).isEmpty()){pass=false;break;}
      }
      if(pass)ExplorerPowers.flare(w,q.relative(d,4),10);
    }
  }
  public static boolean observing(LevelReader world,BlockPos q){
    if(!(world instanceof ServerLevel w))return false;
    var s=PlacedPowers.saved(w,q);return PULSE_LENGTH.enabled(s)||STATE_FILTER.enabled(s)||RATE_LIMIT.enabled(s)||DISTANT_EYE.enabled(s);
  }
  static String watch(ServerLevel w,BlockPos q,BlockState b,ItemStack s){
    Direction d=b.getValue(FACING);int reach=DISTANT_EYE.enabled(s)?4:1;
    for(int i=1;i<=reach;i++){
      var at=q.relative(d,i);if(!w.hasChunkAt(at))break;
      var state=w.getBlockState(at);if(!state.isAir())return i+":"+state;
    }
    return "air";
  }
  private static void observer(ServerLevel w,BlockPos q,BlockState b,ItemStack s,CompoundTag n){
    if(!observing(w,q)){
      n.remove("Watched");n.remove("Ready");n.remove("Begin");n.remove("End");return;
    }
    String value=watch(w,q,b,s);long now=w.getGameTime();
    if(STATE_FILTER.enabled(s) && !n.contains("Filter"))n.putString("Filter",value);
    if(!n.getString("Watched").equals(value)){
      if(n.contains("Watched") && (!STATE_FILTER.enabled(s)||!n.contains("Filter")||n.getString("Filter").equals(value))
          && (!RATE_LIMIT.enabled(s)||now>=n.getLong("Ready"))){
        long begin=now+2;
        if(n.getLong("End")<begin)n.putLong("Begin",begin);
        n.putLong("End",begin+(PULSE_LENGTH.enabled(s)?strength(n,"Pulse",2):2));
        n.putLong("Ready",now+strength(n,"Rate",10));
      }
      n.putString("Watched",value);dirty(w);
    }
    setPower(w,q,b,now>=n.getLong("Begin")&&now<n.getLong("End"));
  }
  public static boolean holding(ServerLevel w,BlockPos q){return powered(w,q,PULSE_LENGTH);}
  public static boolean plate(Level world,BlockPos q){
    if(!(world instanceof ServerLevel w))return false;
    var s=PlacedPowers.saved(w,q);return SELECTIVE_STEP.enabled(s)||HOLD_TIME.enabled(s)||WIDE_STEP.enabled(s);
  }
  private static void plate(ServerLevel w,BlockPos q,BlockState b,ItemStack s,CompoundTag n){
    if(!plate(w,q)){n.remove("Seen");n.remove("Last");return;}
    boolean living=b.getBlock() instanceof PressurePlateBlock p && read(p,PressurePlateBlock.class,"f_55250_")==PressurePlateBlock.Sensitivity.MOBS;
    double width=WIDE_STEP.enabled(s)?1.49:.44;var at=Vec3.atBottomCenterOf(q);
    var area=new AABB(at,at.add(0,.25,0)).inflate(width,0,width);
    int count=w.getEntities((Entity)null,area,a->!a.isSpectator()&&!a.isIgnoringBlockTriggers()&&(!living||a instanceof LivingEntity)
        && (!SELECTIVE_STEP.enabled(s)||switch(n.getInt("Type")){
          case 1->a instanceof Enemy;case 2->a instanceof Animal||a instanceof Villager;case 3->a instanceof ItemEntity;default->a instanceof Player;
        })).size();
    int strength=count>0?15:0;
    if(count>0 && b.getBlock() instanceof WeightedPressurePlateBlock weighted)
      strength=Math.min(15,(int)Math.ceil(count*15d/(int)read(weighted,WeightedPressurePlateBlock.class,"f_58199_")));
    if(strength>0){n.putLong("Seen",w.getGameTime());n.putInt("Last",strength);}
    else if(HOLD_TIME.enabled(s)&&w.getGameTime()-n.getLong("Seen")<strength(n,"Hold",10))strength=n.getInt("Last");
    var next=b.hasProperty(POWER)?b.setValue(POWER,strength):b.setValue(POWERED,strength>0);
    if(next!=b){
      boolean wasOn=b.hasProperty(POWER)?b.getValue(POWER)>0:b.getValue(POWERED);
      w.setBlockAndUpdate(q,next);w.updateNeighborsAt(q.below(),b.getBlock());
      if(wasOn!=(strength>0))sound(w,q,wasOn?SoundEvents.STONE_PRESSURE_PLATE_CLICK_OFF:SoundEvents.STONE_PRESSURE_PLATE_CLICK_ON);
    }
  }
  public static boolean daylight(Level world,BlockPos q){
    if(!(world instanceof ServerLevel w))return false;
    var s=PlacedPowers.saved(w,q);return SET_POINT.enabled(s)||DEBOUNCE.enabled(s)||SUN_CLOCK.enabled(s);
  }
  private static int reading(ServerLevel w,BlockPos q,BlockState b){
    int i=w.getBrightness(LightLayer.SKY,q)-w.getSkyDarken();float angle=w.getSunAngle(1);
    if(b.getValue(DaylightDetectorBlock.INVERTED))i=15-i;
    else if(i>0)i=(int)Math.round(i*Math.cos(angle+((angle<Math.PI?0:2*Math.PI)-angle)*.2));
    return Math.max(0,Math.min(15,i));
  }
  private static void sun(ServerLevel w,BlockPos q,BlockState b,ItemStack s,CompoundTag n){
    if(!daylight(w,q)){n.remove("Alarm");n.remove("Candidate");n.remove("Start");return;}
    if(!SUN_CLOCK.enabled(s))n.remove("Alarm");
    int value=reading(w,q,b);long now=w.getGameTime();
    if(SET_POINT.enabled(s))value=value>=strength(n,"Threshold",8)?15:0;
    if(SUN_CLOCK.enabled(s)){
      if(w.getDayTime()%24000==n.getInt("Time")*6000 && (!SET_POINT.enabled(s)||value>0) && n.getLong("Day")!=w.getDayTime()+1){
        n.putLong("Alarm",now+(DEBOUNCE.enabled(s)?100:0));n.putLong("Day",w.getDayTime()+1);
      }
      long age=now-n.getLong("Alarm");value=n.contains("Alarm")&&age>=0&&age<10?15:0;
    }else if(DEBOUNCE.enabled(s)){
      if(!n.contains("Candidate") || value!=n.getInt("Candidate")){n.putInt("Candidate",value);n.putLong("Start",now);}
      if(now-n.getLong("Start")<100)return;
    }
    if(value!=b.getValue(POWER))w.setBlockAndUpdate(q,b.setValue(POWER,value));
  }
  public static int limit(PistonStructureResolver resolver){
    var level=read(resolver,PistonStructureResolver.class,"f_60409_");
    return level instanceof ServerLevel w && powered(w,(BlockPos)read(resolver,PistonStructureResolver.class,"f_60410_"),HEAVY_LIFT)?16:12;
  }
  static Direction releaseSide(Direction facing){return facing.getAxis().isVertical()?Direction.EAST:facing.getClockWise();}
  public static int release(int event,Level world,BlockPos q){
    if(event!=1 || !(world instanceof ServerLevel w) || !RELEASE.enabled(PlacedPowers.saved(w,q)))return event;
    var side=releaseSide(w.getBlockState(q).getValue(FACING));
    return w.hasSignal(q.relative(side),side)?2:event;
  }
  public static boolean delay(boolean on,SignalGetter world,BlockPos q,Direction facing){
    if(!(world instanceof ServerLevel w))return on;
    var s=PlacedPowers.saved(w,q);if(s.isEmpty())return on;
    if(on && RELEASE.enabled(s)){
      var side=releaseSide(facing);on=false;
      for(var d:Direction.values())if(d!=side && d!=facing && w.hasSignal(q.relative(d),d)
          || d!=Direction.DOWN && w.hasSignal(q.above().relative(d),d)){on=true;break;}
    }
    if(!STROKE_DELAY.enabled(s))return on;
    var n=data(s);
    if(!on || !w.getBlockState(q).hasProperty(EXTENDED) || w.getBlockState(q).getValue(EXTENDED)){n.remove("Due");return on;}
    if(!n.contains("Due"))n.putLong("Due",w.getGameTime()+strength(n,"Delay",2));
    return w.getGameTime()>=n.getLong("Due");
  }
  private record Shot(ServerLevel w,BlockPos q,int slot,ItemStack item,ItemStack source){}
  private static final ThreadLocal<Shot> firing=new ThreadLocal<>();
  public static void before(ServerLevel w,BlockPos q){firing.remove();}
  public static int slot(int index,BlockEntity be){
    if(index<0 || !(be.getLevel() instanceof ServerLevel w) || !(be instanceof DispenserBlockEntity dispenser))return index;
    var q=be.getBlockPos();var s=PlacedPowers.at(w,q);if(s.isEmpty() || !PlacedPowers.allowed(w,q,s))return index;
    if(SEQUENCE.enabled(s))for(int i=0;i<9;i++){
      int at=(data(s).getInt("Next")+i)%9;if(!dispenser.getItem(at).isEmpty()){index=at;break;}
    }
    firing.set(new Shot(w,q,index,dispenser.getItem(index).copy(),s));return index;
  }
  @SubscribeEvent public static void aim(EntityJoinLevelEvent e){
    var a=e.getEntity();var shot=firing.get();
    if(shot==null || e.getLevel()!=shot.w || a.distanceToSqr(shot.q.getCenter())>4)return;
    var axis=Vec3.atLowerCornerOf(shot.w.getBlockState(shot.q).getValue(FACING).getNormal());
    if(LONG_TOSS.enabled(shot.source) && a instanceof ItemEntity)push(a,axis.scale(.68).add(0,.16,0));
    if(!AIM.enabled(shot.source) || !(a instanceof AbstractArrow || a instanceof Snowball))return;
    var at=a.position();
    nearby(shot.w,at,12).stream().filter(m->m instanceof Enemy && m.hasLineOfSight(a)
        && m.getEyePosition().subtract(at).normalize().dot(axis)>=.866025)
        .min(Comparator.comparingDouble(m->m.distanceToSqr(at))).ifPresent(m->
          push(a,m.getEyePosition().subtract(at).normalize().scale(a.getDeltaMovement().length())));
  }
  public static boolean bursting(Level world,BlockPos q){
    return world instanceof ServerLevel w && BURST.enabled(PlacedPowers.saved(w,q)) && data(PlacedPowers.saved(w,q)).getInt("Left")>0;
  }
  public static void after(ServerLevel w,BlockPos q){
    var shot=firing.get();firing.remove();
    if(!(w.getBlockEntity(q) instanceof DispenserBlockEntity d))return;
    var s=PlacedPowers.at(w,q);if(s.isEmpty())return;
    var n=data(s);
    if(shot==null || ItemStack.matches(shot.item,d.getItem(shot.slot))){finishBurst(w,q,n);return;}
    if(SEQUENCE.enabled(s))n.putInt("Next",(shot.slot+1)%9);
    if(REARM.enabled(s)){
      var facing=w.getBlockState(q).getValue(FACING);var rear=q.relative(facing.getOpposite());var left=d.getItem(shot.slot);
      if(PlacedPowers.allowed(w,rear,s) && (left.isEmpty()||ItemStack.isSameItemSameTags(left,shot.item)&&left.getCount()<shot.item.getCount())){
        var storage=StoragePowers.handler(w,rear,facing);
        if(storage!=null)for(int i=0;i<storage.getSlots();i++)if(ItemStack.isSameItemSameTags(storage.extractItem(i,1,true),shot.item)){
          var in=storage.extractItem(i,1,false);if(in.isEmpty())continue;
          if(left.isEmpty())d.setItem(shot.slot,in);else left.grow(1);d.setChanged();break;
        }
      }
    }
    if(BURST.enabled(s)){
      int left=n.getInt("Left");left=left==0?2:left-1;n.putInt("Left",left);
      if(left>0)n.putLong("BurstDue",w.getGameTime()+4);
      else finishBurst(w,q,n);
    }
    dirty(w);
  }
  private static void finishBurst(ServerLevel w,BlockPos q,CompoundTag n){
    n.remove("Left");n.remove("BurstDue");
    var b=w.getBlockState(q);
    if(b.hasProperty(TRIGGERED))w.setBlock(q,b.setValue(TRIGGERED,w.hasNeighborSignal(q)||w.hasNeighborSignal(q.above())),4);
  }
  static void tick(ServerLevel w,BlockPos q,BlockState b,ItemStack s){
    var block=b.getBlock();
    if(block instanceof DispenserBlock){
      var n=data(s);
      if(n.contains("BurstDue")){
        if(!BURST.enabled(s))finishBurst(w,q,n);
        else if(w.getGameTime()>=n.getLong("BurstDue"))b.tick(w,q,w.random);
      }
      return;
    }
    if(!(block instanceof PistonBaseBlock || block instanceof LanternBlock || block instanceof CandleBlock
        || block instanceof RedstoneLampBlock || block instanceof BasePressurePlateBlock || block instanceof ObserverBlock
        || block instanceof DaylightDetectorBlock || block instanceof LeverBlock || block instanceof ButtonBlock))return;
    var n=data(s);long now=w.getGameTime();
    if(block instanceof ButtonBlock && !PULSE_LENGTH.enabled(s))n.remove("Until");
    if(block instanceof PistonBaseBlock && !STROKE_DELAY.enabled(s))n.remove("Due");
    if(block instanceof LanternBlock && !WATCHLIGHT.enabled(s) || block instanceof CandleBlock && !WAX_TIMER.enabled(s)){
      n.remove("Wax");send(w,q,b,n,false);
    }
    if(block instanceof LanternBlock){if(now%8==0)lantern(w,q,b,s,n);}
    else if(block instanceof RedstoneLampBlock)lamp(w,q,b,s,n);
    else if(block instanceof BasePressurePlateBlock)plate(w,q,b,s,n);
    else if(block instanceof ObserverBlock)observer(w,q,b,s,n);
    else if(block instanceof DaylightDetectorBlock)sun(w,q,b,s,n);
    else if(block instanceof ButtonBlock && PULSE_LENGTH.enabled(s)){
      if(!b.getValue(POWERED)){n.remove("Until");return;}
      if(!n.contains("Until"))n.putLong("Until",now+strength(n,"Pulse",2));
      if(now>=n.getLong("Until") && (!b.is(BlockTags.WOODEN_BUTTONS) || w.getEntitiesOfClass(AbstractArrow.class,
          b.getShape(w,q).bounds().move(q)).isEmpty())){setPower(w,q,b,false);n.remove("Until");}
    }else if(block instanceof LeverBlock){
      boolean on=b.getValue(POWERED);
      if(on && PILOT_LIGHT.enabled(s) && now%4==0)spark(w,q.getCenter().add(0,.18,0));
      if(n.getBoolean("On")!=on){
        n.putBoolean("On",on);dirty(w);
        if(REMOTE_PAIR.enabled(s) && n.contains("Mate")){
          var dest=BlockPos.of(n.getLong("Mate"));
          if(q.distSqr(dest)>256 || !PlacedPowers.allowed(w,dest,s))return;
          var partner=PlacedPowers.at(w,dest);
          if(REMOTE_PAIR.enabled(partner) && data(partner).getLong("Mate")==q.asLong()){
            data(partner).putBoolean("On",on);setPower(w,dest,w.getBlockState(dest),on);
          }
        }
      }
    }else if(block instanceof CandleBlock && WAX_TIMER.enabled(s)){
      if(!b.getValue(LIT)){n.remove("Wax");send(w,q,b,n,false);return;}
      int t=n.getInt("Wax")+1,limit=b.getValue(CANDLES)*300;n.putInt("Wax",t);dirty(w);
      send(w,q,b,n,t>=limit && t<limit+4);
      if(t>=limit+4){w.setBlockAndUpdate(q,b.setValue(LIT,false));n.remove("Wax");}
    }else if(block instanceof PistonBaseBlock && STROKE_DELAY.enabled(s) && n.contains("Due") && n.getLong("Due")<=now && !b.getValue(EXTENDED))
      block.neighborChanged(b,w,q,block,q,false);
  }
  private static int cycle(CompoundTag n,String key,int... values){
    int index=0;for(int i=0;i<values.length;i++)if(n.getInt(key)==values[i])index=(i+1)%values.length;
    n.putInt(key,values[index]);return values[index];
  }
  @SubscribeEvent(priority=EventPriority.LOWEST) public static void setup(RightClickBlock e){
    if(!(e.getEntity() instanceof ServerPlayer p) || !edit(p,e.getPos()))return;
    var w=p.serverLevel();var q=e.getPos();var b=w.getBlockState(q);var s=PlacedPowers.at(w,q);
    var held=e.getItemStack();boolean edge=e.getFace()==Direction.UP;
    if(p.isShiftKeyDown() && held.is(Items.REDSTONE) && (b.is(Blocks.REDSTONE_LAMP)||b.is(Blocks.LEVER))){
      var other=first.remove(p);
      if(other==null || other.dimension()!=w.dimension()){
        if(REMOTE_PAIR.enabled(s)||LIGHT_LINK.enabled(s)){first.put(p,GlobalPos.of(w.dimension(),q));hint(p,"Select second block");done(e);}
        return;
      }
      var pos=other.pos();if(!edit(p,pos))return;
      var original=PlacedPowers.at(w,pos);
      if(REMOTE_PAIR.enabled(original)&&REMOTE_PAIR.enabled(s)&&!pos.equals(q)&&q.distSqr(pos)<=256){
        data(original).putLong("Mate",q.asLong());data(s).putLong("Mate",pos.asLong());hint(p,"Levers linked");
      }else if(LIGHT_LINK.enabled(original)&&b.is(Blocks.REDSTONE_LAMP)&&q.distSqr(pos)<=144){
        var n=data(original);var links=new LinkedHashSet<Long>();
        for(long v:n.getLongArray("Links"))links.add(v);
        if(links.remove(q.asLong()))emit(w,q,-1);
        else if(links.size()<4 && !q.equals(pos))links.add(q.asLong());
        n.putLongArray("Links",links.stream().mapToLong(Long::longValue).toArray());hint(p,"Linked lamps "+links.size()+"/4");
      }
      done(e);dirty(w);return;
    }
    if(s.isEmpty())return;
    var n=data(s);
    if(p.isShiftKeyDown() && held.isEmpty()){
      String message;
      if(STATE_FILTER.enabled(s)&&e.getFace()==b.getValue(FACING)){
        n.putString("Filter",watch(w,q,b,s));message="Sampled "+n.getString("Filter");
      }else if(RATE_LIMIT.enabled(s) && (e.getFace()==b.getValue(FACING).getOpposite()||!PULSE_LENGTH.enabled(s)))
        message="Rate "+cycle(n,"Rate",10,20,40)+" ticks";
      else if(PULSE_LENGTH.enabled(s))message="Pulse "+cycle(n,"Pulse",2,4,8,16)+" ticks";
      else if(STROKE_DELAY.enabled(s))message="Delay "+cycle(n,"Delay",2,4,8)+" ticks";
      else if(REGULATOR.enabled(s)){
        int value=n.getInt("Level")%15+1;n.putInt("Level",value);message="Strength "+value;
        w.updateNeighborsAt(q,b.getBlock());for(var d:Direction.values())w.updateNeighborsAt(q.relative(d),b.getBlock());
      }else if(SET_POINT.enabled(s) && (edge||!SUN_CLOCK.enabled(s))){
        int value=reading(w,q,b);n.putInt("Threshold",value);message="Threshold "+value;
      }else if(SUN_CLOCK.enabled(s))message=List.of("Dawn","Noon","Dusk","Midnight").get(cycle(n,"Time",0,1,2,3));
      else if(SELECTIVE_STEP.enabled(s)&&(edge||!HOLD_TIME.enabled(s))){
        int max=b.is(Blocks.STONE_PRESSURE_PLATE)||b.is(Blocks.POLISHED_BLACKSTONE_PRESSURE_PLATE)?3:4;
        int index=(n.getInt("Type")+1)%max;n.putInt("Type",index);
        message=List.of("Players","Hostile","Passive","Items").get(index);
      }else if(HOLD_TIME.enabled(s))message="Hold "+cycle(n,"Hold",10,20,40)+" ticks";
      else return;
      hint(p,message);dirty(w);done(e);
    }else if(DOUBLE_TAP.enabled(s) && !b.getValue(POWERED)){
      if(n.contains("Tap") && w.getGameTime()-n.getLong("Tap")<=10)n.remove("Tap");
      else{n.putLong("Tap",w.getGameTime());done(e);}
    }
  }
  @SubscribeEvent public static void inspect(TickEvent.PlayerTickEvent e){
    if(e.phase!=TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || !p.isShiftKeyDown() || p.tickCount%10!=0)return;
    var t=PlacedPowers.target(p);if(t==null || !LOAD_GAUGE.enabled(t.stack()))return;
    var w=p.serverLevel();var b=w.getBlockState(t.pos());var f=b.getValue(FACING);
    var resolver=new PistonStructureResolver(w,t.pos(),f,!b.getValue(EXTENDED));
    boolean clear=resolver.resolve();
    var obstruction=t.pos().relative(f,resolver.getToPush().size()+1);
    hint(p,"Load "+resolver.getToPush().size()+"/"+limit(resolver)+(clear?"":" blocked at "+obstruction.toShortString()));
  }
}

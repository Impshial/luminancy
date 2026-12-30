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
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.inventory.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.event.level.SleepFinishedTimeEvent;

@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID)
public final class EnvironmentPowers {
  private static final Set<BlockEntity> paid=Collections.newSetFromMap(new WeakHashMap<>());
  private static final Map<ServerPlayer,Long> lastDamage=new WeakHashMap<>();
  @SubscribeEvent(priority=EventPriority.LOWEST) public static void damaged(LivingDamageEvent e){
    if(e.getEntity() instanceof ServerPlayer p && e.getAmount()>0)lastDamage.put(p,p.level().getGameTime());
  }
  public static void configure(AbstractContainerMenu menu){
    if(menu instanceof BeaconMenu m && m.hasPayment()){
      var access=(ContainerLevelAccess)read(m,BeaconMenu.class,"f_39033_");
      access.execute((w,q)->{if(w instanceof ServerLevel level && powered(level,q,HARMONICS))paid.add(w.getBlockEntity(q));});
    }
  }
  private static void circle(ServerPlayer p,BlockPos q,int range,int ticks){
    for(int i=0;i<32;i++){
      var point=q.offset((int)Math.round(range*Math.cos(i*Math.PI/16)),0,(int)Math.round(range*Math.sin(i*Math.PI/16)));
      WearablePowers.outline(p,point,ticks);
    }
  }
  private static void beacon(ServerLevel w,BlockPos q,ItemStack s,BeaconBlockEntity b){
    int tiers=number(b,"f_58650_");
    MobEffect main=(MobEffect)read(b,BeaconBlockEntity.class,"f_58652_"),extra=(MobEffect)read(b,BeaconBlockEntity.class,"f_58653_");
    if(HARMONICS.enabled(s)){
      var n=state(s,HARMONICS);boolean signal=w.hasNeighborSignal(q);String key=signal?"On":"Off";
      if(paid.remove(b) && main!=null){
        n.putInt(key,MobEffect.getId(main));n.putInt(key+"2",extra==null?-1:MobEffect.getId(extra));dirty(w);
      }else if(signal!=n.getBoolean("Power") && n.contains(key)){
        var selected=MobEffect.byId(n.getInt(key));
        for(int i=0;i<Math.min(3,tiers);i++)if(Arrays.asList(BeaconBlockEntity.BEACON_EFFECTS[i]).contains(selected)){
          main=selected;extra=tiers>=4?MobEffect.byId(n.getInt(key+"2")):null;
          set(b,"f_58652_",main);set(b,"f_58653_",extra);b.setChanged();w.sendBlockUpdated(q,b.getBlockState(),b.getBlockState(),2);
        }
      }
      n.putBoolean("Power",signal);
    }
    if(tiers<1 || b.getBeamSections().isEmpty() || w.getGameTime()%20!=0)return;
    int r=10+10*tiers;boolean extend=LONG_REACH.enabled(s);if(extend)r=r*5/4;
    boolean valid=false;
    for(int i=0;i<Math.min(3,tiers);i++)valid|=Arrays.asList(BeaconBlockEntity.BEACON_EFFECTS[i]).contains(main);
    for(var p:w.getEntitiesOfClass(ServerPlayer.class,new AABB(q).inflate(r,10+10*tiers,r).expandTowards(0,w.getHeight(),0))){
      if(extend && valid && w.getGameTime()%80==0){
        p.addEffect(new MobEffectInstance(main,(9+2*tiers)*20,tiers==4 && main==extra?1:0,true,true));
        if(tiers==4 && extra!=null && main!=extra)p.addEffect(new MobEffectInstance(extra,340,0,true,true));
      }
      if(BOUNDARY.enabled(s) && p.isShiftKeyDown() && p.distanceToSqr(q.getCenter())<=36 && use(p,BOUNDARY,160)){
        hint(p,"Beacon range "+r+" m");circle(p,q,r,160);
      }
      if(tiers==4 && RESURGENCE.enabled(s)){
        var n=p.getPersistentData();String key="luminancy:in_beacon";
        if(!n.contains(key) || n.getLong(key)+20<w.getGameTime())n.putLong(key+"_start",w.getGameTime());
        n.putLong(key,w.getGameTime());
        if(w.getGameTime()-Math.max(n.getLong(key+"_start"),lastDamage.getOrDefault(p,0L))>=200)for(var status:List.copyOf(p.getActiveEffects())){
          var effect=status.getEffect();
          if(effect!=MobEffects.BAD_OMEN && effect.getCategory()==MobEffectCategory.HARMFUL && use(p,RESURGENCE,1200)){
            p.removeEffect(effect);break;
          }
        }
      }
    }
  }
  private static void conduit(ServerLevel w,BlockPos q,ItemStack s,ConduitBlockEntity b){
    if(w.getGameTime()%20!=0)return;
    var blocks=(List<?>)read(b,ConduitBlockEntity.class,"f_59188_");int size=blocks.size();
    boolean full=b.isActive() && size==42;int r=b.isActive()?16*(size/7)+(full&&TIDAL_REACH.enabled(s)?16:0):0;
    for(var p:w.players()){
      if(!p.isInWaterOrRain())continue;
      double dist=p.distanceToSqr(q.getCenter());
      if(DEPTH_FINDER.enabled(s) && dist<=36 && p.isShiftKeyDown() && use(p,DEPTH_FINDER,100)){
        hint(p,"Conduit "+size+"/42, range "+r+" m");if(r>0)circle(p,q,r,100);
        for(var t:BlockPos.betweenClosed(-2,-2,-2,2,2,2)){
          int x=Math.abs(t.getX()),y=Math.abs(t.getY()),z=Math.abs(t.getZ());
          var point=q.offset(t);
          if(x*y*z==0 && Math.max(x,Math.max(y,z))==2 && !blocks.contains(point))WearablePowers.outline(p,point,100);
        }
      }
      if(!full)continue;
      if(TIDAL_REACH.enabled(s) && dist<=r*r)p.addEffect(new MobEffectInstance(MobEffects.CONDUIT_POWER,260,0,true,true));
      if(w.getGameTime()%100!=0)continue;
      var owner=w.getPlayerByUUID(PlacedPowers.owner(s));
      if(MENDING_CURRENT.enabled(s) && dist<=256 && p.isUnderWater() && (p.getUUID().equals(PlacedPowers.owner(s)) || owner!=null && friend(owner,p))
          && p.tickCount-Math.max(p.getLastHurtByMobTimestamp(),p.getLastHurtMobTimestamp())>=200 && use(p,MENDING_CURRENT,100))p.heal(2);
      if(SHOAL_WARD.enabled(s) && dist<=64)for(var t:nearby(w,p.position(),8))
        if(enemy(p,t) && t.isInWater() && t.distanceToSqr(q.getCenter())<=64 && use(t,SHOAL_WARD,100))push(t,t.position().subtract(p.position()).normalize().scale(.8));
    }
  }
  static boolean trusted(ServerLevel w,ItemStack s,ServerPlayer p){
    var id=PlacedPowers.owner(s);if(p.getUUID().equals(id))return true;
    var owner=id==null?null:w.getPlayerByUUID(id);return owner!=null && friend(p,owner);
  }
  private static boolean heldOpen(ServerLevel w,BlockPos q,BlockState b){
    if(b.getValue(BlockStateProperties.POWERED) || w.hasNeighborSignal(q)
        || b.getBlock() instanceof DoorBlock && w.hasNeighborSignal(q.above()))return true;
    var box=new AABB(q).expandTowards(0,1,0).inflate(.15);
    return !w.getEntities((Entity)null,box,t->!t.isSpectator() && (t instanceof LivingEntity || t.isVehicle()
        || t instanceof net.minecraft.world.entity.decoration.LeashFenceKnotEntity)).isEmpty();
  }
  private static void doorway(ServerLevel w,BlockPos q,ItemStack s,BlockState b){
    var open=BlockStateProperties.OPEN;var facing=BlockStateProperties.HORIZONTAL_FACING;boolean opened=b.getValue(open);
    var n=s.getOrCreateTagElement("luminancy:passage");
    boolean change=opened!=n.getBoolean("Open");
    var box=new AABB(q).expandTowards(0,1,0).inflate(.15);
    if(opened && change && SOFT_DROP.enabled(s))
      for(var p:w.getEntitiesOfClass(ServerPlayer.class,box))if(p.getY()>=q.getY() && !p.getAbilities().flying
          && p.getDeltaMovement().y<=0 && use(p,SOFT_DROP,200))p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING,60));
    if(opened && STOCK_GUARD.enabled(s))for(var animal:w.getEntitiesOfClass(Animal.class,box))
      if(!animal.isLeashed()&&!animal.isVehicle() && !animal.isPassenger()){
        var axis=Vec3.atLowerCornerOf(b.getValue(facing).getNormal());
        push(animal,axis.scale(animal.position().subtract(q.getCenter()).dot(axis)<0?-.22:.22));
      }
    if(opened && SELF_CLOSING.enabled(s)){
      if(heldOpen(w,q,b))
        n.remove("Clear");
      else if(n.getInt("Clear")>=59){
        opened=false;change=true;w.setBlockAndUpdate(q,b.setValue(open,false));sound(w,q,SoundEvents.WOODEN_DOOR_CLOSE);
      }else n.putInt("Clear",n.getInt("Clear")+1);
    }
    if(!opened || !SELF_CLOSING.enabled(s))n.remove("Clear");
    if(!change)return;
    n.putBoolean("Open",opened);dirty(w);
    if(!PAIRED_OPENING.enabled(s)||b.is(Blocks.IRON_DOOR)||b.is(Blocks.IRON_TRAPDOOR))return;
    for(var d:List.of(b.getValue(facing).getClockWise(),b.getValue(facing).getCounterClockWise())){
      var next=q.relative(d);if(!PlacedPowers.allowed(w,next,s))continue;
      var other=w.getBlockState(next);
      if(!other.is(b.getBlock()) || other.getValue(facing)!=b.getValue(facing)
          || b.getBlock() instanceof DoorBlock && other.getValue(DoorBlock.HINGE)==b.getValue(DoorBlock.HINGE))continue;
      var second=PlacedPowers.at(w,next);
      if(THRESHOLD.enabled(second) && !Objects.equals(PlacedPowers.owner(s),PlacedPowers.owner(second)))continue;
      if(!opened && heldOpen(w,next,other))break;
      if(!second.isEmpty())second.getOrCreateTagElement("luminancy:passage").putBoolean("Open",opened);
      w.setBlockAndUpdate(next,other.setValue(open,opened));
      break;
    }
  }
  @SubscribeEvent(priority=EventPriority.HIGH) public static void door(RightClickBlock e){
    if(!(e.getEntity() instanceof ServerPlayer p))return;
    var w=p.serverLevel();var q=e.getPos();var s=PlacedPowers.at(w,q);
    if(THRESHOLD.enabled(s)&&!trusted(w,s,p) && !w.getBlockState(q).is(Blocks.IRON_DOOR)){done(e);return;}
    if(BEDSIDE_CACHE.enabled(s) && p.isShiftKeyDown() && e.getItemStack().isEmpty() && edit(p,q)){
      for(var d:Direction.Plane.HORIZONTAL){
        var at=q.relative(d);
        if(StoragePowers.inventory(p,at)!=null && w.getBlockState(at).getBlock() instanceof ChestBlock){
          s.getOrCreateTag().putLong(BEDSIDE_CACHE.id,at.asLong());dirty(w);hint(p,"Bedside chest "+at.toShortString());done(e);break;
        }
      }
    }
    if(RECALL.enabled(s) && p.isShiftKeyDown() && e.getItemStack().isEmpty() && p.getUUID().equals(PlacedPowers.owner(s))){
      int left=8;
      for(var point:BlockPos.withinManhattan(q,6,6,6)){
        if(point.distSqr(q)>36||!edit(p,point))continue;
        var torch=PlacedPowers.at(w,point);
        if(!p.getUUID().equals(PlacedPowers.owner(torch)) || !torch.is(s.getItem()) || !RECALL.enabled(torch))continue;
        var out=new ItemStack(torch.getItem());PlacedPowers.copy(torch,out);
        if(p.getInventory().getFreeSlot()<0 && p.getInventory().getSlotWithRemainingSpace(out)<0)break;
        if(net.minecraftforge.common.ForgeHooks.onBlockBreakEvent(w,p.gameMode.getGameModeForPlayer(),p,point.immutable())==-1)continue;
        if(w.removeBlock(point.immutable(),false)){p.getInventory().placeItemBackInInventory(out);if(--left==0)break;}
      }
      done(e);
    }
  }
  @SubscribeEvent public static void watch(PlayerSleepInBedEvent e){
    if(!(e.getEntity() instanceof ServerPlayer p) || e.getOptionalPos().isEmpty())return;
    var w=p.serverLevel();var q=e.getOptionalPos().get();if(!powered(w,q,NIGHT_WATCH) || !w.isNight() || p.isCreative())return;
    var center=Vec3.atBottomCenterOf(q);
    w.getEntitiesOfClass(Monster.class,new AABB(center,center).inflate(8,5,8),m->m.isPreventingPlayerRest(p)).stream()
        .min(Comparator.comparingDouble(p::distanceToSqr)).ifPresent(m->{
          hint(p,bearing(p.position(),m.position()));WearablePowers.outline(p,m.blockPosition(),100);
        });
  }
  @SubscribeEvent public static void sleep(SleepFinishedTimeEvent e){
    if(e.getLevel() instanceof ServerLevel w && e.getNewTime()>w.getDayTime())for(var p:w.players())
      p.getSleepingPos().ifPresent(q->{if(powered(w,q,RESTFUL_SLEEP) && use(p,RESTFUL_SLEEP,200)){
        p.heal(4);p.removeEffect(MobEffects.WEAKNESS);
      }});
  }
  @SubscribeEvent public static void spawn(PlayerEvent.PlayerRespawnEvent e){
    if(e.isEndConquered() || !(e.getEntity() instanceof ServerPlayer p))return;
    var w=p.serverLevel();var q=p.getRespawnPosition();
    if(q==null || w.dimension()!=p.getRespawnDimension() || p.distanceToSqr(q.getCenter())>36)return;
    var s=PlacedPowers.at(w,q);
    if(BEDSIDE_CACHE.enabled(s) && s.getTag().contains(BEDSIDE_CACHE.id)){
      var chest=BlockPos.of(s.getTag().getLong(BEDSIDE_CACHE.id));
      if(chest.distSqr(q)>4 || !w.hasChunkAt(chest) || !(w.getBlockState(chest).getBlock() instanceof ChestBlock))return;
      var c=StoragePowers.inventory(p,chest);
      if(c!=null)for(int i=0;i<c.getContainerSize();i++){
        var stack=c.getItem(i);
        if(stack.getItem() instanceof ArmorItem armor && p.getItemBySlot(armor.getEquipmentSlot()).isEmpty())
          p.setItemSlot(armor.getEquipmentSlot(),c.removeItem(i,1));
      }
    }
    if(REFUEL.enabled(s) && w.dimension()==Level.NETHER && !p.isRespawnForced()){
      var b=w.getBlockState(q);if(b.getValue(RespawnAnchorBlock.CHARGE)>=4)return;
      for(var d:Direction.values()){
        var a=q.relative(d);if(!PlacedPowers.allowed(w,a,s))continue;
        var h=StoragePowers.handler(w,a,d.getOpposite());if(h==null)continue;
        for(int i=0;i<h.getSlots();i++)if(h.extractItem(i,1,true).is(Items.GLOWSTONE) && h.extractItem(i,1,false).is(Items.GLOWSTONE)){
          w.setBlockAndUpdate(q,b.cycle(RespawnAnchorBlock.CHARGE));return;
        }
      }
    }
  }
  @SubscribeEvent public static void nether(PlayerEvent.PlayerChangedDimensionEvent e){
    if(e.getEntity() instanceof ServerPlayer p && e.getTo()==Level.NETHER && p.getRespawnDimension()==Level.NETHER){
      var q=p.getRespawnPosition();
      if(q!=null && powered(p.serverLevel(),q,CHARGE_SIGHT))hint(p,"Anchor charges "+p.level().getBlockState(q).getValue(RespawnAnchorBlock.CHARGE));
    }
  }
  public static Optional<Vec3> arrival(Optional<Vec3> vanilla,ServerLevel w,BlockPos q,boolean forced,boolean check){
    if(vanilla.isPresent() || w.dimension()!=Level.NETHER || !powered(w,q,SAFE_ARRIVAL))return vanilla;
    var state=w.getBlockState(q);int charges=state.getValue(RespawnAnchorBlock.CHARGE);
    if(charges<=0)return vanilla;
    var at=ExplorerPowers.landing(w,q,4);if(at==null)return vanilla;
    if(!forced&&!check)w.setBlockAndUpdate(q,state.setValue(RespawnAnchorBlock.CHARGE,charges-1));
    return Optional.of(Vec3.atBottomCenterOf(at));
  }
  public static void bell(BlockEntity be){
    if(!(be.getLevel() instanceof ServerLevel w))return;
    var q=be.getBlockPos();var s=PlacedPowers.at(w,q);if(s.isEmpty())return;
    var n=s.getOrCreateTagElement("luminancy:bell");long now=w.getGameTime();
    int outside=0;boolean rally=RALLY_POINT.enabled(s) && n.contains("Last") && now-n.getLong("Last")<=40;
    boolean repel=REPULSE.enabled(s) && now>=n.getLong("Next");
    for(var a:nearby(w,q.getCenter(),32)){
      if(a instanceof Villager v){
        if(w.canSeeSky(v.blockPosition()))outside++;
        if(rally && !w.isRaided(q) && !v.isSleeping() && w.isDay() && v.getNavigation().isDone() && v.distanceToSqr(q.getCenter())<=576)
          v.getNavigation().moveTo(q.getX()+.5,q.getY(),q.getZ()+.5,1);
      }
      if(repel && a instanceof Raider r && r.distanceToSqr(q.getCenter())<=64){
        r.setTarget(null);r.stopUsingItem();push(r,r.position().subtract(q.getCenter()).normalize().add(0,.25,0));
      }
    }
    if(ROLL_CALL.enabled(s))for(var p:w.players())if(p.distanceToSqr(q.getCenter())<=1024)hint(p,"Villagers outside "+outside);
    if(repel)n.putLong("Next",now+400);n.putLong("Last",now);dirty(w);
  }
  static void tick(ServerLevel w,BlockPos q,BlockState b,ItemStack s){
    if(b.is(Blocks.BEACON) && w.getBlockEntity(q) instanceof BeaconBlockEntity beacon)beacon(w,q,s,beacon);
    else if(b.is(Blocks.CONDUIT) && w.getBlockEntity(q) instanceof ConduitBlockEntity conduit)conduit(w,q,s,conduit);
    else if(b.hasProperty(BlockStateProperties.OPEN) && b.hasProperty(BlockStateProperties.HORIZONTAL_FACING))doorway(w,q,s,b);
    else if(TRAIL_SIGN.enabled(s) && w.getGameTime()%10==0){
      var axis=Vec3.atLowerCornerOf(Direction.from3DDataValue(s.getTag().getInt("luminancy:facing")).getNormal());
      var v=q.getCenter().add(0,.5,0);
      for(int i=-2;i<=2;i++)spark(w,v.add(axis.scale(i*.13)));
      for(int sign:new int[]{-1,1})spark(w,v.add(axis.scale(.15)).add(axis.yRot(1.57f).scale(.12*sign)));
    }else if(b.getBlock() instanceof CandleBlock && b.getValue(CandleBlock.LIT)){
      if(HEARTH.enabled(s) && b.getValue(CandleBlock.CANDLES)==4 && w.getGameTime()%40==0)
        for(var a:nearby(w,q.getCenter(),4))if(a instanceof Player p && p.getEffect(MobEffects.POISON)!=null && use(p,HEARTH,40)){
          var old=p.getEffect(MobEffects.POISON);
          if(!old.isInfiniteDuration()){p.removeEffect(MobEffects.POISON);if(old.getDuration()>20)
            p.addEffect(new MobEffectInstance(MobEffects.POISON,old.getDuration()-20,old.getAmplifier()));}
        }
      if(VIGIL.enabled(s) && w.getGameTime()%4==0 && nearby(w,q.getCenter(),6).stream().anyMatch(a->a.isInvisible() && a.position().distanceToSqr(a.xo,a.yo,a.zo)>.001))
        spark(w,q.getCenter());
    }
  }
}

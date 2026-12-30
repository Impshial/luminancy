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
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.level.material.*;
import net.minecraft.world.level.saveddata.maps.*;
import net.minecraftforge.fluids.*;
import net.minecraftforge.fluids.capability.IFluidHandler;

@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID)
public final class ExplorerPowers {
  static final String SADDLE="luminancy:mount",LEAD="luminancy:lead",NAME="luminancy:name",DEATHS="luminancy:deaths";
  private static final Map<ServerPlayer,BlockPos> landings=new WeakHashMap<>();
  private static final Map<ServerPlayer,Integer> focus=new WeakHashMap<>();
  private static final Map<ServerPlayer,Integer> looking=new WeakHashMap<>();
  private static final Map<ServerPlayer,Long> echo=new WeakHashMap<>();
  static BlockPos landing(ServerLevel w,BlockPos q,int radius){
    for(var a:BlockPos.withinManhattan(q,radius,radius,radius))if(a.distSqr(q)<=radius*radius && open(w,a)
        && w.getWorldBorder().isWithinBounds(a) && w.getBlockState(a.below()).isFaceSturdy(w,a.below(),Direction.UP)
        && !w.getBlockState(a.below()).is(Blocks.MAGMA_BLOCK) && !w.getBlockState(a.below()).is(Blocks.CAMPFIRE))
      return a.immutable();
    return null;
  }
  private static void swap(Player p,InteractionHand hand,ItemStack result){
    var s=p.getItemInHand(hand);PlacedPowers.copy(s,result);
    if(s.getCount()==1)p.setItemInHand(hand,result);
    else{s.shrink(1);p.getInventory().placeItemBackInInventory(result);}
  }
  static int doses(ItemStack s){return s.is(Items.BUCKET)?0:Math.max(1,Math.min(4,s.getTag()==null?1:s.getTag().getInt("luminancy:doses")));}
  static void pour(Player p,InteractionHand hand){
    var s=p.getItemInHand(hand);
    if(doses(s)>1)s.getOrCreateTag().putInt("luminancy:doses",doses(s)-1);
    else{s.removeTagKey("luminancy:doses");swap(p,hand,new ItemStack(Items.BUCKET));}
  }
  static boolean fillBucket(Player p,InteractionHand hand,IFluidHandler tank){
    var sample=tank.drain(1000,IFluidHandler.FluidAction.SIMULATE);
    if(sample.getAmount()!=1000)return false;
    var filled=FluidUtil.getFilledBucket(sample);
    if(filled.isEmpty() || tank.drain(sample,IFluidHandler.FluidAction.EXECUTE).getAmount()!=1000)return false;
    swap(p,hand,filled);
    return true;
  }
  private static boolean bucket(ServerPlayer p,InteractionHand hand,BlockHitResult h){
    var w=p.serverLevel();var s=p.getItemInHand(hand);var q=h.getBlockPos();
    if(!(s.getItem() instanceof BucketItem bucket) || s.getItem() instanceof MobBucketItem || count(s)==0 && doses(s)<=1 || !edit(p,q))return false;
    var b=w.getBlockState(q);
    if(TEMPERING.enabled(s) && s.is(Items.WATER_BUCKET) && (b.getBlock() instanceof CampfireBlock || b.getBlock() instanceof CandleBlock)
        && b.getValue(CampfireBlock.LIT)){
      w.setBlockAndUpdate(q,b.setValue(CampfireBlock.LIT,false));sound(w,q,SoundEvents.FIRE_EXTINGUISH);pour(p,hand);return true;
    }
    var tank=FluidUtil.getFluidHandler(w,q,h.getDirection()).orElse(null);
    if(DECANT.enabled(s) && p.isShiftKeyDown() && tank!=null){
      if(s.is(Items.BUCKET)){
        fillBucket(p,hand,tank);
      }else{
        var dose=new FluidStack(bucket.getFluid(),1000);
        if(tank.fill(dose,IFluidHandler.FluidAction.SIMULATE)==1000 && tank.fill(dose,IFluidHandler.FluidAction.EXECUTE)==1000)pour(p,hand);
      }
      return true;
    }
    return false;
  }
  @SubscribeEvent(priority=EventPriority.LOWEST) public static void useBlock(RightClickBlock e){
    // Consume the same tank or extinguishing click on the client. A PASS here
    // also sends useItem, which can pour the newly filled bucket into the world.
    if(e.getLevel().isClientSide){
      var held=e.getItemStack();
      if(!(held.getItem() instanceof BucketItem) || held.getItem() instanceof MobBucketItem)return;
      var b=e.getLevel().getBlockState(e.getPos());
      if(TEMPERING.enabled(held) && held.is(Items.WATER_BUCKET)
          && (b.getBlock() instanceof CampfireBlock || b.getBlock() instanceof CandleBlock)
          && b.getValue(CampfireBlock.LIT))done(e);
      else if(DECANT.enabled(held) && e.getEntity().isShiftKeyDown()
          && FluidUtil.getFluidHandler(e.getLevel(),e.getPos(),e.getFace()).isPresent())done(e);
      return;
    }
    if(!(e.getEntity() instanceof ServerPlayer p) || !edit(p,e.getPos()))return;
    var s=e.getItemStack();var w=p.serverLevel();var q=e.getPos();
    if(bucket(p,e.getHand(),e.getHitVec())){done(e);return;}
    if(WAYMARK.enabled(s) && p.isShiftKeyDown()){
      var n=state(s,WAYMARK);boolean toggle=n.contains("Pos") && n.getLong("Pos")==q.asLong() && n.getBoolean("On");
      n.putLong("Pos",q.asLong());n.putString("Dim",w.dimension().location().toString());n.putBoolean("On",!toggle);
      hint(p,toggle?"Compass target":"Waypoint "+q.toShortString());done(e);
    }else if(LANDMARKS.enabled(s) && s.is(Items.FILLED_MAP) && w.getBlockEntity(q) instanceof Nameable b && b.hasCustomName()){
      var n=state(s,LANDMARKS);String key=Long.toString(q.asLong());
      if(n.contains(key))n.remove(key);else if(n.size()<8)n.putString(key,b.getName().getString());
      else hint(p,"Map has eight landmarks");
      done(e);
    }
  }
  private static boolean collect(ServerPlayer p,InteractionHand hand){
    var w=p.serverLevel();var s=p.getItemInHand(hand);int amount=doses(s);
    if(amount>0 && (!CISTERN.enabled(s) || amount>=4 || p.isShiftKeyDown()))return false;
    var eye=p.getEyePosition();Fluid flow=null;BlockPos prev=null;
    // Vanilla can also pick up sources behind flowing water. Preserve that reach
    // and outline test when Skimmer is off, but keep the bucket's saved powers.
    if(amount==0 && !SKIMMER.enabled(s)){
      var hit=w.clip(new ClipContext(eye,eye.add(p.getLookAngle().scale(p.getBlockReach()+.5)),
          ClipContext.Block.OUTLINE,ClipContext.Fluid.SOURCE_ONLY,p));
      var q=hit.getBlockPos();
      return hit.getType()==HitResult.Type.BLOCK && edit(p,q)
          && p.mayUseItemAt(q.relative(hit.getDirection()),hit.getDirection(),s)
          && pickup(p,hand,q,w.getBlockState(q),0);
    }
    for(int i=1;i<=80;i++){
      var q=BlockPos.containing(eye.add(p.getLookAngle().scale(i/16d)));if(q.equals(prev))continue;prev=q;
      if(!edit(p,q))break;
      var b=w.getBlockState(q);var fluid=b.getFluidState();
      if(!fluid.isEmpty()){
        if(flow!=null&&!flow.isSame(fluid.getType()))break;
        if(!fluid.isSource()){if(!SKIMMER.enabled(s))break;flow=fluid.getType();continue;}
        if(amount>0 && fluid.getType().getBucket()!=s.getItem())return false;
        return pickup(p,hand,q,b,amount);
      }
      if(!b.getCollisionShape(w,q).isEmpty())break;
    }
    return false;
  }
  private static boolean pickup(ServerPlayer p,InteractionHand hand,BlockPos q,BlockState b,int amount){
    if(!(b.getBlock() instanceof BucketPickup a) || b.getBlock() instanceof AbstractCauldronBlock)return false;
    var filled=a.pickupBlock(p.serverLevel(),q,b);
    if(filled.isEmpty())return false;
    if(amount==0)swap(p,hand,filled);
    else p.getItemInHand(hand).getOrCreateTag().putInt("luminancy:doses",amount+1);
    sound(p.serverLevel(),q,SoundEvents.BUCKET_FILL);
    return true;
  }
  @SubscribeEvent(priority=EventPriority.LOWEST) public static void item(RightClickItem e){
    if(!(e.getEntity() instanceof ServerPlayer p))return;
    var w=p.serverLevel();var s=e.getItemStack();boolean sneak=p.isShiftKeyDown();
    if(s.is(Items.MAP) && count(s)>0){
      swap(p,e.getHand(),MapItem.create(w,p.getBlockX(),p.getBlockZ(),(byte)0,true,false));done(e);
    }else if(s.getItem() instanceof BucketItem b && !(b instanceof MobBucketItem) && (count(s)>0 || doses(s)>1)){
      if(collect(p,e.getHand())){done(e);return;}
      if(s.is(Items.BUCKET)){e.setCanceled(true);return;}
      if(!s.is(Items.BUCKET) && p.pick(5,1,false) instanceof BlockHitResult hit && hit.getType()==HitResult.Type.BLOCK){
        var dest=hit.getBlockPos().relative(hit.getDirection());
        if(edit(p,dest) && b.emptyContents(p,w,dest,hit,s)){pour(p,e.getHand());done(e);}
      }
    }else if(s.is(Items.CLOCK)){
      if(sneak && CHIME.enabled(s) && (!STOPWATCH.enabled(s)||!state(s,STOPWATCH).contains("Elapsed"))){
        var n=state(s,CHIME);int next=(n.getInt("Time")+1)%4;n.putInt("Time",next);
        hint(p,List.of("Dawn","Noon","Dusk","Midnight").get(next));done(e);
      }else if(STOPWATCH.enabled(s)){
        var n=state(s,STOPWATCH);
        if(n.contains("Start")){n.putLong("Elapsed",w.getGameTime()-n.getLong("Start"));n.remove("Start");}
        else if(sneak)n.remove("Elapsed");
        else{n.remove("Elapsed");n.putLong("Start",w.getGameTime());}
        done(e);
      }
    }else if(sneak && REMEMBRANCE.enabled(s)){
      var n=state(s,REMEMBRANCE);int size=history(p).size();
      if(size>0)n.putInt("Index",(n.getInt("Index")+1)%size);done(e);
    }else if(sneak && TRAIL_MEMORY.enabled(s)){
      var n=state(s,TRAIL_MEMORY);n.putBoolean("Return",!n.getBoolean("Return"));done(e);
    }
  }
  private static ListTag history(ServerPlayer p){return p.getPersistentData().getList(DEATHS,10);}
  @SubscribeEvent public static void clone(PlayerEvent.Clone e){
    if(!(e.getEntity() instanceof ServerPlayer p) || !(e.getOriginal() instanceof ServerPlayer old))return;
    var list=history(old).copy();
    if(e.isWasDeath()){
      var death=new CompoundTag();death.putLong("Pos",old.blockPosition().asLong());death.putString("Dim",old.level().dimension().location().toString());
      list.add(0,death);if(list.size()>3)list.remove(3);
    }
    p.getPersistentData().put(DEATHS,list);
  }
  @SubscribeEvent public static void death(LivingDropsEvent e){
    if(e.getEntity() instanceof ServerPlayer p)for(var drop:e.getDrops())drop.getPersistentData().putUUID("luminancy:death",p.getUUID());
  }
  private static void compass(ServerPlayer p,ItemStack s){
    var w=p.serverLevel();String dim=w.dimension().location().toString();var lines=new ArrayList<String>();
    if(s.is(Items.RECOVERY_COMPASS)){
      var last=p.getLastDeathLocation().orElse(null);
      BlockPos q=last!=null && last.dimension()==w.dimension()?last.pos():null;
      var list=history(p);
      if(REMEMBRANCE.enabled(s)&&!list.isEmpty()){
        var entry=list.getCompound(state(s,REMEMBRANCE).getInt("Index")%list.size());
        q=dim.equals(entry.getString("Dim"))?BlockPos.of(entry.getLong("Pos")):null;
        if(q!=null)lines.add("Death "+q.toShortString());
      }
      if(q!=null && q.closerToCenterThan(p.position(),32)){
        if(LAST_LIGHT.enabled(s))for(int y=0;y<16;y++)mark(p,q.getCenter().add(0,y,0));
        if(SALVAGE.enabled(s) && p.distanceToSqr(q.getCenter())<=9)
          for(var drop:w.getEntitiesOfClass(ItemEntity.class,new AABB(q).inflate(12))){
            var n=drop.getPersistentData();
            if(n.hasUUID("luminancy:death") && p.getUUID().equals(n.getUUID("luminancy:death")) && !drop.hasPickUpDelay()
                && drop.distanceToSqr(q.getCenter())<=144 && edit(p,drop.blockPosition()))drop.playerTouch(p);
          }
      }
    }else{
      var goal=CompassItem.isLodestoneCompass(s)?CompassItem.getLodestonePosition(s.getTag()):CompassItem.getSpawnPosition(w);
      var q=goal!=null && goal.dimension()==w.dimension()?goal.pos():null;
      if(WAYMARK.enabled(s)){
        var n=state(s,WAYMARK);
        if(n.getBoolean("On") && dim.equals(n.getString("Dim"))){q=BlockPos.of(n.getLong("Pos"));lines.add(bearing(p.position(),q.getCenter()));}
      }
      if(TRAIL_MEMORY.enabled(s)){
        var n=state(s,TRAIL_MEMORY);
        if(!dim.equals(n.getString("Dim"))){n.putString("Dim",dim);n.remove("Turns");n.remove("Return");}
        var turns=n.getList("Turns",4);var here=p.blockPosition();
        if(n.getBoolean("Return") && !turns.isEmpty()){
          var next=BlockPos.of(((LongTag)turns.get(turns.size()-1)).getAsLong());
          if(next.distSqr(here)<9)turns.remove(turns.size()-1);else lines.add("Return "+bearing(p.position(),next.getCenter()));
        }else if(!n.getBoolean("Return") && (turns.isEmpty() || n.getInt("Heading")!=p.getDirection().ordinal()
            && BlockPos.of(((LongTag)turns.get(turns.size()-1)).getAsLong()).distSqr(here)>=64)){
          turns.add(LongTag.valueOf(here.asLong()));if(turns.size()>16)turns.remove(0);n.put("Turns",turns);n.putInt("Heading",p.getDirection().ordinal());
        }
      }
      if(BEARING.enabled(s)&&q!=null)lines.add(Math.round(p.distanceToSqr(q.getCenter())==0?0:p.position().distanceTo(q.getCenter()))+" m  ΔY "+(q.getY()-p.getBlockY()));
    }
    if(!lines.isEmpty())hint(p,String.join(" | ",lines));
  }
  private static void clock(ServerPlayer p,ItemStack s){
    var w=p.serverLevel();var lines=new ArrayList<String>();
    if(CHIME.enabled(s) && w.dimension()==Level.OVERWORLD){
      long at=w.getDayTime();var n=state(s,CHIME);
      if(at%24000==6000L*n.getInt("Time") && n.getLong("Last")!=at){n.putLong("Last",at);sound(w,p.blockPosition(),SoundEvents.BELL_BLOCK);}
    }
    if(FORECAST.enabled(s)&&w.dimension()==Level.OVERWORLD && w.getGameRules().getBoolean(GameRules.RULE_WEATHER_CYCLE)
        && w.getLevelData() instanceof ServerLevelData d){
      int left=d.getClearWeatherTime()>0?d.getClearWeatherTime():Math.min(d.getRainTime(),d.getThunderTime());
      lines.add("Weather change "+left/20+" s");
    }
    if(STOPWATCH.enabled(s)){
      var n=state(s,STOPWATCH);
      if(n.contains("Start")||n.contains("Elapsed"))lines.add((n.contains("Start")?w.getGameTime()-n.getLong("Start"):n.getLong("Elapsed"))+" ticks");
    }
    if(!lines.isEmpty() && p.tickCount%5==0)hint(p,String.join(" | ",lines));
  }
  private static void scope(ServerPlayer p,ItemStack s){
    var w=p.serverLevel();var eye=p.getEyePosition();var to=eye.add(p.getLookAngle().scale(128));
    for(int i=1;i<=128;i++)if(!w.hasChunkAt(BlockPos.containing(eye.add(p.getLookAngle().scale(i))))){to=eye.add(p.getLookAngle().scale(i-1));break;}
    var b=w.clip(new ClipContext(eye,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
    var hit=ProjectileUtil.getEntityHitResult(p,eye,b.getLocation(),new AABB(eye,b.getLocation()).inflate(1),
        a->a instanceof LivingEntity && a.isPickable(),eye.distanceToSqr(b.getLocation()));
    if(hit==null && b.getType()==HitResult.Type.MISS){looking.remove(p);return;}
    var point=hit==null?b.getLocation():hit.getLocation();
    var lines=new ArrayList<String>();
    if(RANGEFINDER.enabled(s))lines.add(Math.round(point.distanceTo(eye))+" m");
    if(hit==null || !APPRAISAL.enabled(s))looking.remove(p);
    if(hit!=null && hit.getEntity() instanceof LivingEntity t && APPRAISAL.enabled(s)){
      if(!Objects.equals(looking.put(p,t.getId()),t.getId()))focus.put(p,p.tickCount);
      if(p.tickCount-focus.get(p)>=20)lines.add((int)Math.ceil(t.getHealth())+" HP, "+t.getArmorValue()+" armor "+
          String.join(", ",t.getActiveEffects().stream().map(a->a.getEffect().getDisplayName().getString()).toList()));
    }else looking.remove(p);
    if(SIGNAL.enabled(s) && p.isShiftKeyDown() && use(p,SIGNAL,300))
      for(var a:w.players())if(friend(p,a) && p.distanceToSqr(a)<=48*48)WearablePowers.outline(a,BlockPos.containing(point),300);
    if(!lines.isEmpty())hint(p,String.join(" | ",lines));
  }
  private static void map(ServerPlayer p,ItemStack s){
    var w=p.serverLevel();var map=MapItem.getSavedData(s,w);
    if(map==null || map.dimension!=w.dimension())return;
    if(LANDMARKS.enabled(s) && p.tickCount%20==0){
      var pins=state(s,LANDMARKS);var names=new ArrayList<String>();
      for(var key:pins.getAllKeys())try{
        var q=BlockPos.of(Long.parseLong(key));names.add(pins.getString(key)+" "+bearing(p.position(),q.getCenter()));
        if(q.closerToCenterThan(p.position(),100))WearablePowers.outline(p,q,22);
      }catch(NumberFormatException ignored){}
      if(!names.isEmpty())hint(p,names.get((p.tickCount/40)%names.size()));
    }
    if(map.locked || !SURVEY_SWEEP.enabled(s))return;
    int scale=1<<map.scale,radius=(w.dimensionType().hasCeiling()?128:256)/scale;
    for(int x=p.tickCount%16;x<128;x+=16)for(int z=0;z<128;z++){
      int dx=map.centerX+(x-64)*scale,dz=map.centerZ+(z-64)*scale;
      double d=Math.hypot(dx-p.getX(),dz-p.getZ())/scale;
      if(d>radius || d<radius/2 || !w.hasChunk(dx>>4,dz>>4))continue;
      var q=w.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE,new BlockPos(dx,0,dz)).below();
      map.updateColor(x,z,w.getBlockState(q).getMapColor(w,q).getPackedId(net.minecraft.world.level.material.MapColor.Brightness.NORMAL));
    }
  }
  @SubscribeEvent(priority=EventPriority.LOWEST) public static void interact(EntityInteract e){
    if(!(e.getEntity() instanceof ServerPlayer p)||!(e.getTarget() instanceof Mob m)||!edit(p,m.blockPosition()))return;
    var s=e.getItemStack();if(count(s)==0)return;
    String type=s.is(Items.SADDLE) && m instanceof Saddleable a && !a.isSaddled() && a.isSaddleable()?SADDLE:
        s.is(Items.LEAD) && m.canBeLeashed(p)?LEAD:s.is(Items.NAME_TAG)&&s.hasCustomHoverName()?NAME:null;
    if(type==null)return;
    var data=snapshot(s).save(new CompoundTag());data.putUUID("Player",p.getUUID());data.putLong("Home",m.blockPosition().asLong());
    if(SADDLE.equals(type))data.putLong("Equipping",p.level().getGameTime());
    m.getPersistentData().put(type,data);
    if(type.equals(NAME)){
      var mark=visual(m,s);
      LuminaNetwork.tracking(p.serverLevel(),m.blockPosition(),"inlay",mark);
    }
  }
  // Only transmit the appearance. Vehicle inventories and owner state stay on the server.
  private static CompoundTag visual(Entity entity,ItemStack s){
    var art=new ItemStack(s.getItem());
    for(var i:installedOn(s))if(i.enabled(s))i.append(art);
    var n=art.save(new CompoundTag());n.putUUID("Entity",entity.getUUID());
    if(s.is(Items.NAME_TAG))n.putString("Label",s.getHoverName().getString());
    return n;
  }
  @SubscribeEvent public static void tracking(PlayerEvent.StartTracking e){
    if(!(e.getEntity() instanceof ServerPlayer p))return;
    var a=e.getTarget();var n=a.getPersistentData();
    for(var key:List.of(NAME,StoragePowers.VEHICLE,"luminancy:ammunition")){
      if(n.contains(key)){
        LuminaNetwork.update(p,"inlay",visual(a,ItemStack.of(n.getCompound(key))));break;
      }
    }
  }
  @SuppressWarnings("unchecked")
  public static void pins(MapItemSavedData map,ItemStack s){
    if(!LANDMARKS.enabled(s))return;
    var n=s.getTag().getCompound(LANDMARKS.id);
    var decorations=(Map<String,MapDecoration>)read(map,MapItemSavedData.class,"f_77894_");
    int count=0;
    for(var key:n.getAllKeys())try{
      if(count++>=8)break;
      var q=BlockPos.of(Long.parseLong(key));
      int x=(q.getX()-map.centerX)*2/(1<<map.scale),z=(q.getZ()-map.centerZ)*2/(1<<map.scale);
      if(x>=-128 && x<=127 && z>=-128 && z<=127)
        decorations.put("luminancy:"+key,new MapDecoration(MapDecoration.Type.RED_MARKER,(byte)x,(byte)z,(byte)0,Component.literal(n.getString(key))));
    }catch(NumberFormatException ignored){}
  }
  public static float slack(PathfinderMob m){
    var n=m.getPersistentData();return n.contains(LEAD) && SLACK.enabled(ItemStack.of(n.getCompound(LEAD)))?16f:10f;
  }
  static void dismount(ServerPlayer p){
    var q=landing(p.serverLevel(),p.blockPosition(),4);if(q!=null)landings.put(p,q);
  }
  @SubscribeEvent public static void mount(EntityMountEvent e){
    if(!(e.getEntityMounting() instanceof ServerPlayer p) || !(e.getEntityBeingMounted() instanceof Mob m))return;
    var s=m instanceof net.minecraft.world.entity.animal.horse.AbstractHorse ?m.getSlot(400).get():ItemStack.of(m.getPersistentData().getCompound(SADDLE));
    if(WHISTLE.enabled(s))p.getPersistentData().putUUID(WHISTLE.id,m.getUUID());
    if(e.isDismounting() && SAFE_DISMOUNT.enabled(s))dismount(p);
  }
  static void whistle(ServerPlayer p){
    var n=p.getPersistentData();
    if(n.hasUUID(WHISTLE.id) && p.serverLevel().getEntity(n.getUUID(WHISTLE.id)) instanceof Mob m
        && m instanceof Saddleable a && a.isSaddled() && !m.isVehicle() && p.distanceToSqr(m)<=576
        && WHISTLE.enabled(ItemStack.of(m.getPersistentData().getCompound(SADDLE))) && use(p,CANTER,20)){
      m.getNavigation().moveTo(p,1.2);sound(p.serverLevel(),p.blockPosition(),SoundEvents.ARROW_HIT_PLAYER);
    }
  }
  @SubscribeEvent public static void animal(LivingEvent.LivingTickEvent e){
    if(!(e.getEntity() instanceof Mob m) || !(m.level() instanceof ServerLevel w))return;
    var n=m.getPersistentData();
    if(n.contains(LEAD)){
      if(!m.isLeashed())n.remove(LEAD);
      else{
        var s=ItemStack.of(n.getCompound(LEAD));
        if(GENTLE_TUG.enabled(s)&&m.getLeashHolder()!=null && m.getY()<m.getLeashHolder().getY() && m.getDeltaMovement().y<-.1){
          push(m,m.getDeltaMovement().multiply(1,0,1).add(0,-.1,0));m.fallDistance=0;
        }
        if(HERDING.enabled(s) && m.tickCount%10==0){
          int left=3;
          for(var a:nearby(w,m.position(),10))if(a!=m && a.getType()==m.getType() && a instanceof Animal follower && !follower.isLeashed()
              && !follower.isVehicle() && follower.distanceToSqr(m)>4){
            follower.getNavigation().moveTo(m,1.1);if(--left==0)break;
          }
        }
      }
    }
    if(n.contains(NAME) && m.tickCount%20==0){
      var tag=n.getCompound(NAME);var s=ItemStack.of(tag);
      if(!Objects.equals(s.getHoverName().getString(),m.getName().getString())){n.remove(NAME);return;}
      var q=BlockPos.of(tag.getLong("Home"));
      if(HOMEBOUND.enabled(s) && !(m instanceof Enemy) && !m.isVehicle() && !m.isPassenger() && !m.isLeashed()
          && m.getTarget()==null && m.getNavigation().isDone() && w.getDayTime()%24000>=12000 && w.getDayTime()%24000<13000
          && w.hasChunkAt(q) && q.closerToCenterThan(m.position(),32))m.getNavigation().moveTo(q.getX()+.5,q.getY(),q.getZ()+.5,1);
      if(PULSE.enabled(s) && tag.hasUUID("Player") && w.getPlayerByUUID(tag.getUUID("Player")) instanceof ServerPlayer owner){
        if(m.getHealth()>m.getMaxHealth()*.5)tag.remove("Warned");
        if(m.getHealth()<m.getMaxHealth()*.25 && !tag.getBoolean("Warned")){
          owner.sendSystemMessage(Component.literal(m.getName().getString()+" below 25% health"));tag.putBoolean("Warned",true);
        }
      }
    }
    // Horse menus put the real stack in slot 400. Direct saddling creates a
    // bare saddle, so transfer the pending stack only on that specific equip.
    if(m instanceof net.minecraft.world.entity.animal.horse.AbstractHorse){
      var slot=m.getSlot(400);var item=slot.get();var saved=n.getCompound(SADDLE);
      if(saved.contains("Equipping") && w.getGameTime()-saved.getLong("Equipping")<=1
          && item.is(Items.SADDLE) && !item.hasTag()){
        slot.set(ItemStack.of(saved));item=slot.get();
      }
      if(count(item)>0){
        if(saved.contains("Equipping") || !ItemStack.matches(ItemStack.of(saved),item))n.put(SADDLE,item.save(new CompoundTag()));
      }else if(n.contains(SADDLE))n.remove(SADDLE);
    }
    if(n.contains(SADDLE) || n.contains("Canter")){
      if(m instanceof Saddleable a && !a.isSaddled())n.remove(SADDLE);
      var s=ItemStack.of(n.getCompound(SADDLE));
      var attr=m.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
      if(attr==null)return;
      int age=CANTER.enabled(s) && m.isVehicle() && m.hurtTime==0 && m.onGround()
          && Math.abs(m.getY()-m.yo)<.01 && m.getDeltaMovement().horizontalDistanceSqr()>.001
          ?Math.min(80,n.getInt("Canter")+1):0;
      if(age==0)n.remove("Canter");else n.putInt("Canter",age);
      if(age>=80 && !attr.hasModifier(SPEED))attr.addTransientModifier(SPEED);
      else if(age<80 && attr.hasModifier(SPEED))attr.removeModifier(SPEED);
    }
  }
  private static final net.minecraft.world.entity.ai.attributes.AttributeModifier SPEED=new net.minecraft.world.entity.ai.attributes.AttributeModifier(
      UUID.fromString("b01286df-ed7a-47a2-92fb-11314d707844"),"Luminancy canter",.15,net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.MULTIPLY_TOTAL);
  @SubscribeEvent(priority=EventPriority.LOWEST) public static void save(LivingUseTotemEvent e){
    if(!(e.getEntity() instanceof ServerPlayer p))return;
    var s=e.getTotem();
    if(SANCTUARY.enabled(s)){var q=landing(p.serverLevel(),p.blockPosition(),8);if(q!=null)landings.put(p,q);}
    for(var u:nearby(p.serverLevel(),p.position(),6)){
      if(u!=p && friend(p,u) && p.distanceToSqr(u)<=25 && RALLY.enabled(s))u.heal(4);
      if(RECKONING.enabled(s)&&enemy(p,u)&&u instanceof Mob m && !boss(m)){
        m.setTarget(null);m.getNavigation().stop();m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,80,10));
        m.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,80,10));
      }
    }
  }
  @SubscribeEvent public static void horn(LivingEntityUseItemEvent.Start e){
    if(!(e.getEntity() instanceof ServerPlayer p) || !e.getItem().is(Items.GOAT_HORN))return;
    var s=e.getItem();int left=8;
    if(ECHO.enabled(s))echo.put(p,p.level().getGameTime()+100);
    for(var t:nearby(p.serverLevel(),p.position(),24)){
      if(MUSTER.enabled(s) && left>0 && t instanceof TamableAnimal a && a.isOwnedBy(p) && !a.isInSittingPose()){
        a.getNavigation().moveTo(p,1.25);left--;
      }
      var d=t.position().subtract(p.position());
      if(SCATTER.enabled(s)&&d.length()<=6&&d.normalize().dot(p.getLookAngle())>.6&&enemy(p,t)&&!boss(t))push(t,d.normalize().scale(1.2).add(0,.3,0));
    }
  }
  @SubscribeEvent public static void launch(EntityJoinLevelEvent e){
    if(e.loadedFromDisk() || !(e.getEntity() instanceof FireworkRocketEntity r) || !(r.getOwner() instanceof ServerPlayer p))return;
    var s=r.getItem();
    if(p.isFallFlying()){if(LIFT.enabled(s))push(p,p.getDeltaMovement().add(0,.42,0));}
    else if(!r.isShotAtAngle() && count(s)>0)r.getPersistentData().putDouble("SkyY",r.getY());
  }
  public static void burst(FireworkRocketEntity r){
    if(!(r.level() instanceof ServerLevel w) || !r.getPersistentData().contains("SkyY") || r.getY()<=r.getPersistentData().getDouble("SkyY")+1)return;
    var s=r.getItem();var q=r.blockPosition();
    if(SIGNAL_FLARE.enabled(s))for(int i=0;i<6;i++)flare(w,q.above(i),300);
    if(STARFALL.enabled(s))for(int i=0;i<5;i++)flare(w,q.offset((int)(6*Math.cos(i*1.257)),0,(int)(6*Math.sin(i*1.257))),400);
  }
  static void flare(ServerLevel w,BlockPos q,int time){
    var n=new CompoundTag();n.putLong("Position",q.asLong());n.putInt("Ticks",time);
    for(var a:w.players())if(a.distanceToSqr(q.getCenter())<=128*128)LuminaNetwork.update(a,"guide_light",n);
  }
  @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e){
    if(e.phase!=TickEvent.Phase.END || !(e.player instanceof ServerPlayer p))return;
    var q=landings.remove(p);
    if(q!=null && open(p.serverLevel(),q))p.connection.teleport(q.getX()+.5,q.getY(),q.getZ()+.5,p.getYRot(),p.getXRot());
    if(echo.getOrDefault(p,0L)>p.level().getGameTime() && p.tickCount%5==0)
      for(int i=0;i<20;i++)spark(p.serverLevel(),p.getEyePosition().add(Math.cos(i*.314),.7,Math.sin(i*.314)));
    if(p.isScoping() && p.tickCount%2==0)scope(p,p.getUseItem());else if(!p.isScoping())looking.remove(p);
    for(var s:p.getHandSlots())if(count(s)>0){
      if(s.is(Items.CLOCK))clock(p,s);
      if((s.is(Items.COMPASS)||s.is(Items.RECOVERY_COMPASS)) && p.tickCount%10==0)compass(p,s);
      if(s.is(Items.FILLED_MAP))map(p,s);
    }
  }
}

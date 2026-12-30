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
import net.minecraft.world.entity.vehicle.*;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.items.*;
import net.minecraftforge.common.capabilities.ForgeCapabilities;

@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID)
public final class StoragePowers {
  static final String VEHICLE="luminancy:vehicle";
  static ItemStack vehicleStack(Entity e){return ItemStack.of(e.getPersistentData().getCompound(VEHICLE));}
  static ItemStack source(Container c){
    if(c instanceof BlockEntity be && be.getLevel() instanceof ServerLevel w)return PlacedPowers.at(w,be.getBlockPos());
    if(c instanceof Entity a)return vehicleStack(a);
    return ItemStack.EMPTY;
  }
  public static boolean filter(boolean vanilla,Container c,ItemStack stack){
    return vanilla && accepts(source(c),stack);
  }
  private static boolean accepts(ItemStack s,ItemStack stack){
    if(!SIEVE.enabled(s))return true;
    var list=s.getTag().getList(SIEVE.id,10);
    for(var t:list)if(ItemStack.isSameItemSameTags(ItemStack.of((CompoundTag)t),stack))return true;
    return list.isEmpty();
  }
  // Forge automation bypasses the vanilla HopperBlockEntity transfer helpers.
  public static int extract(net.minecraftforge.items.wrapper.InvWrapper wrapper,int slot,int amount){
    var c=wrapper.getInv();
    if(amount<=0 || !(c instanceof BarrelBlockEntity) || !RESERVE_STOCK.enabled(source(c)))return amount;
    var stack=c.getItem(slot);
    return stack.isEmpty()?0:Math.max(0,Math.min(amount,matches(c,stack)-1));
  }
  public static boolean reject(net.minecraftforge.items.wrapper.InvWrapper wrapper,ItemStack stack){
    var c=wrapper.getInv();
    return (c instanceof HopperBlockEntity || c instanceof MinecartHopper) && !accepts(source(c),stack);
  }
  public static boolean reserve(boolean vanilla,Container c,ItemStack stack){
    return vanilla && (!RESERVE_STOCK.enabled(source(c)) || matches(c,stack)>1);
  }
  private static int matches(Container c,ItemStack s){
    int count=0;
    for(int i=0;i<c.getContainerSize();i++)if(ItemStack.isSameItemSameTags(c.getItem(i),s))count+=c.getItem(i).getCount();
    return count;
  }
  static IItemHandler handler(ServerLevel w,BlockPos q,Direction d){
    var be=w.hasChunkAt(q)?w.getBlockEntity(q):null;
    return be==null?null:be.getCapability(ForgeCapabilities.ITEM_HANDLER,d).orElse(null);
  }
  private static final ThreadLocal<Boolean> forwarding=new ThreadLocal<>();
  public static ItemStack overflow(ItemStack left,Container from,Container into){
    if(left.isEmpty() || forwarding.get()!=null || !(into instanceof ChestBlockEntity chest) || !(chest.getLevel() instanceof ServerLevel w))return left;
    var s=source(into);if(!OVERFLOW.enabled(s))return left;
    forwarding.set(true);
    try{
      for(var d:Direction.values()){
        var q=chest.getBlockPos().relative(d);
        if(!PlacedPowers.allowed(w,q,s) || w.getBlockEntity(q)==from)continue;
        var out=handler(w,q,d.getOpposite());if(out==null)continue;
        left=ItemHandlerHelper.insertItemStacked(out,left,false);if(left.isEmpty())break;
      }
      return left;
    }finally{forwarding.remove();}
  }
  static boolean collect(ServerLevel w,Container c,ItemStack s,Vec3 center,boolean wide,boolean match,boolean water){
    boolean changed=false;
    var box=wide?new AABB(center,center).inflate(1.5,.5,1.5):new AABB(center,center).inflate(3);
    for(var drop:w.getEntitiesOfClass(ItemEntity.class,box)){
      var stack=drop.getItem();
      if(drop.hasPickUpDelay() || drop.target!=null || !accepts(s,stack) || (water && !drop.isInWater())
          || !wide && center.distanceToSqr(drop.position())>9 || match && matches(c,stack)==0)continue;
      if(w.clip(new ClipContext(center,drop.position(),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,drop)).getType()!=HitResult.Type.MISS && wide)continue;
      if((c instanceof BlockEntity || PlacedPowers.owner(s)!=null) && !PlacedPowers.allowed(w,drop.blockPosition(),s))continue;
      var left=HopperBlockEntity.addItem(null,c,stack.copy(),Direction.UP);
      if(left.getCount()==stack.getCount())continue;
      if(left.isEmpty())drop.discard();else drop.setItem(left);
      changed=true;if(wide)break;
    }
    if(changed)c.setChanged();return changed;
  }
  public static boolean transfer(boolean moved,BlockEntity be){
    if(!(be.getLevel() instanceof ServerLevel w) || !(be instanceof HopperBlockEntity h))return moved;
    var q=h.getBlockPos();var s=source(h);
    if(s.isEmpty() || !PlacedPowers.allowed(w,q,s))return moved;
    var n=state(s,STEADY_FLOW);
    boolean on=be.getBlockState().getValue(HopperBlock.ENABLED);
    if(!on || !moved && number(h,"f_59302_")>0){
      if(!on)n.remove("Runs");return moved;
    }
    if(!moved && WIDE_MOUTH.enabled(s) && w.getBlockState(q.above()).getCollisionShape(w,q.above()).isEmpty())
      moved=collect(w,h,s,q.above().getCenter(),true,false,false);
    int streak=moved && STEADY_FLOW.enabled(s)?Math.min(4,n.getInt("Runs")+1):0;
    n.putInt("Runs",streak);dirty(w);
    if(moved)set(h,"f_59302_",8-(QUICK_FEED.enabled(s)?2:0)-(streak==4?2:0));
    return moved;
  }
  static void tick(ServerLevel w,BlockPos q,BlockState b,ItemStack s){
    if(b.getBlock() instanceof HopperBlock && !b.getValue(HopperBlock.ENABLED) && STEADY_FLOW.enabled(s)){
      var runs=s.getTag().getCompound(STEADY_FLOW.id);
      if(runs.contains("Runs")){runs.remove("Runs");dirty(w);}
    }
    if(INTAKE.enabled(s) && (q.asLong()+w.getGameTime())%8==0 && w.getBlockEntity(q) instanceof Container c)
      collect(w,c,s,q.getCenter(),false,true,false);
  }
  static Container loadBox(ItemStack s){
    var list=NonNullList.withSize(27,ItemStack.EMPTY);var n=BlockItem.getBlockEntityData(s);
    if(n!=null)ContainerHelper.loadAllItems(n,list);
    return new SimpleContainer(list.toArray(ItemStack[]::new));
  }
  static void saveBox(ItemStack s,Container c){
    var n=BlockItem.getBlockEntityData(s);if(n==null)n=new CompoundTag();
    var list=NonNullList.withSize(27,ItemStack.EMPTY);
    for(int i=0;i<27;i++)list.set(i,c.getItem(i));
    ContainerHelper.saveAllItems(n,list);BlockItem.setBlockEntityData(s,BlockEntityType.SHULKER_BOX,n);
  }
  @SubscribeEvent(priority=EventPriority.LOWEST) public static void pack(EntityItemPickupEvent e){
    if(!(e.getEntity() instanceof ServerPlayer p))return;
    var s=p.getOffhandItem();var entity=e.getItem();var stack=entity.getItem();
    if(!PACKING.enabled(s) || entity.hasPickUpDelay() || entity.target!=null && !entity.target.equals(p.getUUID())
        || Block.byItem(stack.getItem()) instanceof ShulkerBoxBlock || !stack.getItem().canFitInsideContainerItems())return;
    var box=loadBox(s);if(matches(box,stack)==0)return;
    var left=HopperBlockEntity.addItem(null,box,stack.copy(),null);
    if(left.getCount()<stack.getCount()){saveBox(s,box);stack.setCount(left.getCount());if(stack.isEmpty())entity.discard();}
  }
  static String summary(Container c){
    var totals=new ArrayList<ItemStack>();
    for(int i=0;i<c.getContainerSize();i++){
      var a=c.getItem(i);if(a.isEmpty())continue;
      var old=totals.stream().filter(b->ItemStack.isSameItemSameTags(a,b)).findFirst().orElse(null);
      if(old==null)totals.add(a.copy());else old.grow(a.getCount());
    }
    totals.sort(Comparator.comparingInt(ItemStack::getCount).reversed());
    return totals.isEmpty()?"Empty":String.join(", ",totals.stream().limit(3).map(a->a.getHoverName().getString()+" ×"+a.getCount()).toList());
  }
  static void sort(Container c){
    var stacks=new ArrayList<ItemStack>();
    for(int i=0;i<c.getContainerSize();i++){
      var a=c.getItem(i).copy();if(a.isEmpty())continue;
      for(var b:stacks)if(ItemStack.isSameItemSameTags(a,b)){
        int move=Math.min(a.getCount(),Math.min(c.getMaxStackSize(),b.getMaxStackSize())-b.getCount());
        if(move>0){b.grow(move);a.shrink(move);}
      }
      if(!a.isEmpty())stacks.add(a);
    }
    stacks.sort(Comparator.comparing(a->a.getItem().getDescriptionId()));
    for(int i=0;i<c.getContainerSize();i++)c.setItem(i,i<stacks.size()?stacks.get(i):ItemStack.EMPTY);
    c.setChanged();
  }
  static Container inventory(ServerPlayer p,BlockPos q){
    var w=p.serverLevel();
    if(!edit(p,q))return null;
    var b=w.getBlockState(q);
    if(b.is(Blocks.ENDER_CHEST))return w.getBlockState(q.above()).isRedstoneConductor(w,q.above())?null:p.getEnderChestInventory();
    var be=w.getBlockEntity(q);
    if(be instanceof BaseContainerBlockEntity base && !base.canOpen(p))return null;
    if(b.getBlock() instanceof ChestBlock chest){
      if(b.getValue(ChestBlock.TYPE)!=net.minecraft.world.level.block.state.properties.ChestType.SINGLE){
        var other=q.relative(ChestBlock.getConnectedDirection(b));
        if(!edit(p,other) || !(w.getBlockEntity(other) instanceof ChestBlockEntity part) || !part.canOpen(p))return null;
      }
      return ChestBlock.getContainer(chest,b,w,q,false);
    }
    return be instanceof Container c && c.stillValid(p)?c:null;
  }
  private static boolean configure(ServerPlayer p,ItemStack s,Container c,ItemStack held){
    if(!p.isShiftKeyDown() || c==null)return false;
    if(STACK_SORT.enabled(s) && held.isEmpty()){sort(c);hint(p,"Sorted");return true;}
    if(EMERGENCY_CACHE.enabled(s)){
      p.getPersistentData().putLong(EMERGENCY_CACHE.id,s.getTag().getLong("luminancy:location"));
      p.getPersistentData().putString("luminancy:cache_dim",p.level().dimension().location().toString());
      hint(p,"Emergency Cache bound");return true;
    }
    if(!SIEVE.enabled(s))return false;
    var list=s.getTag().getList(SIEVE.id,10);
    if(held.isEmpty())list.clear();
    else if(!list.removeIf(t->ItemStack.isSameItemSameTags(ItemStack.of((CompoundTag)t),held)) && list.size()<5)
      list.add(snapshot(held).save(new CompoundTag()));
    s.getTag().put(SIEVE.id,list);hint(p,"Sieve "+list.size()+"/5");return true;
  }
  @SubscribeEvent public static void cache(LivingDropsEvent e){
    if(!(e.getEntity() instanceof ServerPlayer p) || p.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY))return;
    var n=p.getPersistentData();var selected=n.getCompound("luminancy:cache_item");
    if(!n.hasUUID("luminancy:cache_death") || !n.getUUID("luminancy:cache_death").equals(p.getUUID()))return;
    n.remove("luminancy:cache_death");var wanted=ItemStack.of(selected);n.remove("luminancy:cache_item");
    if(wanted.isEmpty() || EnchantmentHelper.hasVanishingCurse(wanted))return;
    for(var it=e.getDrops().iterator();it.hasNext();){
      var item=it.next().getItem();
      if(!ItemStack.matches(wanted,item))continue;
      var out=new net.minecraftforge.items.wrapper.InvWrapper(p.getEnderChestInventory());
      if(ItemHandlerHelper.insertItemStacked(out,item.copy(),true).isEmpty()){
        ItemHandlerHelper.insertItemStacked(out,item.copy(),false);it.remove();
      }
      break;
    }
  }
  @SubscribeEvent(priority=EventPriority.LOWEST) public static void dying(LivingDeathEvent e){
    if(!(e.getEntity() instanceof ServerPlayer p))return;
    var n=p.getPersistentData();
    if(!n.contains(EMERGENCY_CACHE.id))return;
    var dim=p.server.getLevel(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,
        net.minecraft.resources.ResourceLocation.tryParse(n.getString("luminancy:cache_dim"))));
    if(dim==null || !EMERGENCY_CACHE.enabled(PlacedPowers.saved(dim,BlockPos.of(n.getLong(EMERGENCY_CACHE.id)))))return;
    n.putUUID("luminancy:cache_death",p.getUUID());n.put("luminancy:cache_item",p.getMainHandItem().save(new CompoundTag()));
  }
  @SubscribeEvent(priority=EventPriority.LOWEST) public static void control(RightClickBlock e){
    if(!(e.getEntity() instanceof ServerPlayer p) || !p.isShiftKeyDown())return;
    var q=e.getPos();var w=p.serverLevel();var s=PlacedPowers.at(w,q);var held=e.getItemStack();
    if(s.isEmpty() && !UNPACK.enabled(held))return;
    var c=inventory(p,q);if(c==null)return;
    if(UNPACK.enabled(held)){
      var h=handler(w,q,e.getFace());if(h==null)return;
      var box=loadBox(held);
      for(int i=0;i<27;i++){
        var in=box.getItem(i);if(!in.isEmpty() && matches(c,in)>0)box.setItem(i,ItemHandlerHelper.insertItemStacked(h,in.copy(),false));
      }
      saveBox(held,box);done(e);return;
    }
    if(EMERGENCY_CACHE.enabled(s))s.getOrCreateTag().putLong("luminancy:location",q.asLong());
    if(configure(p,s,c,held)){dirty(w);done(e);}
  }
  @SubscribeEvent public static void glance(TickEvent.PlayerTickEvent e){
    if(e.phase!=TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || !p.isShiftKeyDown() || p.tickCount%12!=0)return;
    var s=p.getMainHandItem();
    if(INVENTORY_GLANCE.enabled(s) && family(s)==Family.SHULKER_BOX){hint(p,summary(loadBox(s)));return;}
    var target=PlacedPowers.target(p);
    if(target!=null && INVENTORY_GLANCE.enabled(target.stack())){
      var c=inventory(p,target.pos());if(c!=null)hint(p,summary(c));
    }
    var from=p.getEyePosition();var end=from.add(p.getLookAngle().scale(p.getEntityReach()));
    var hit=ProjectileUtil.getEntityHitResult(p,from,end,new AABB(from,end).inflate(.5),a->a instanceof Container,36);
    if(hit!=null && hit.getEntity() instanceof Container c && p.hasLineOfSight(hit.getEntity())
        && c.stillValid(p) && INVENTORY_GLANCE.enabled(source(c)))hint(p,summary(c));
  }
  @SubscribeEvent(priority=EventPriority.LOWEST) public static void configureVehicle(EntityInteract e){
    if(e.getEntity() instanceof ServerPlayer p && e.getTarget() instanceof Container c && c.stillValid(p) && edit(p,e.getTarget().blockPosition())){
      var s=source(c);
      if(configure(p,s,c,e.getItemStack())){e.getTarget().getPersistentData().put(VEHICLE,s.save(new CompoundTag()));done(e);}
    }
  }
  private record Launch(ServerPlayer p,ItemStack stack,long time){}
  private static final Map<ServerLevel,Launch> launch=new WeakHashMap<>();
  private static void prepare(PlayerInteractEvent e){
    if(e.getEntity() instanceof ServerPlayer p && count(e.getItemStack())>0 &&
        (e.getItemStack().getItem() instanceof BoatItem || e.getItemStack().getItem() instanceof MinecartItem))
      launch.put(p.serverLevel(),new Launch(p,snapshot(e.getItemStack()),p.level().getGameTime()));
  }
  @SubscribeEvent(priority=EventPriority.LOWEST) public static void launch(RightClickItem e){prepare(e);}
  @SubscribeEvent(priority=EventPriority.LOWEST) public static void launch(RightClickBlock e){prepare(e);}
  @SubscribeEvent(priority=EventPriority.LOWEST) public static void spawn(EntityJoinLevelEvent e){
    var entity=e.getEntity();
    if(e.loadedFromDisk() || !(e.getLevel() instanceof ServerLevel w) || !(entity instanceof Boat || entity instanceof AbstractMinecart))return;
    var record=launch.remove(w);
    if(record!=null && record.time==w.getGameTime() && record.p.distanceToSqr(entity)<49
        && (entity instanceof Boat)==(record.stack.getItem() instanceof BoatItem)){
      var stack=record.stack;
      stack.getOrCreateTag().putUUID("luminancy:placer",record.p.getUUID());
      entity.getPersistentData().put(VEHICLE,stack.save(new CompoundTag()));
    }
  }
  public static void drop(Entity e,ItemStack out){
    if(e instanceof Boat || e instanceof AbstractMinecart){
      var s=vehicleStack(e);if(out.is(s.getItem()))PlacedPowers.copy(s,out);
    }else if(e instanceof Mob && out.is(Items.SADDLE) && e.getPersistentData().contains(ExplorerPowers.SADDLE)){
      PlacedPowers.copy(ItemStack.of(e.getPersistentData().getCompound(ExplorerPowers.SADDLE)),out);
    }else if(e instanceof Mob && out.is(Items.LEAD) && e.getPersistentData().contains(ExplorerPowers.LEAD))
      PlacedPowers.copy(ItemStack.of(e.getPersistentData().getCompound(ExplorerPowers.LEAD)),out);
  }
  @SubscribeEvent public static void dismount(EntityMountEvent e){
    if(e.isDismounting() && e.getEntityMounting() instanceof ServerPlayer p && e.getEntityBeingMounted() instanceof AbstractMinecart a
        && SAFE_DISMOUNT.enabled(vehicleStack(a)))ExplorerPowers.dismount(p);
  }
  private static int fullness(Container c){
    int count=0;for(int i=0;i<c.getContainerSize();i++)count+=c.getItem(i).getCount();return count;
  }
  public static void vehicle(Entity a){
    if(!(a.level() instanceof ServerLevel w) || !a.getPersistentData().contains(VEHICLE))return;
    var n=a.getPersistentData();var s=vehicleStack(a);var q=a.blockPosition();var v=a.getDeltaMovement();
    if(a instanceof Boat b){
      if(!a.isVehicle() && MOORING.enabled(s))push(a,v.multiply(0,1,0));
      boolean row=b.getPaddleState(0) && b.getPaddleState(1);
      if(WAKE_RIDER.enabled(s)){
        int t=row && b.isInWater() && Math.abs(b.getYRot()-b.yRotO)<3 && !b.horizontalCollision?n.getInt("Straight")+1:0;
        n.putInt("Straight",t);
        if(t>=60){var delta=b.position().subtract(b.xo,b.yo,b.zo).multiply(.2,0,.2);shift(b,delta);}
      }
      if(row && b.horizontalCollision && PORTAGE.enabled(s) && w.noCollision(b,b.getBoundingBox().move(0,1,0))
          && b.getPassengers().stream().allMatch(r->w.noCollision(r,r.getBoundingBox().move(0,1,0))))shift(b,new Vec3(0,1,0));
      if(b instanceof Container c && TRAWL.enabled(s) && b.tickCount%4==0 && b.position().distanceToSqr(b.xo,b.yo,b.zo)>.001)
        collect(w,c,s,b.position(),false,false,true);
      return;
    }
    if(BRAKE.enabled(s) && a.getFirstPassenger() instanceof Player p && p.zza<0)
      push(a,v.horizontalDistance()<.03?Vec3.ZERO:v.multiply(.65,1,.65));
    else if(FLYWHEEL.enabled(s) && w.getBlockState(q).is(Blocks.RAIL) && Math.abs(v.y)<.001
        && Math.min(Math.abs(v.x),Math.abs(v.z))<.001 && v.horizontalDistance()<.39){
      double gain=1/Math.sqrt(a.isVehicle()?.997:.96);
      push(a,v.multiply(gain,1,gain));
    }
    if(!(a instanceof Container c))return;
    if(WIDE_MOUTH.enabled(s) && a instanceof MinecartHopper h && h.isEnabled() && w.getBlockState(q.above()).isAir())
      collect(w,c,s,q.above().getCenter(),true,false,false);
    if(FREIGHT_STOP.enabled(s)){
      var below=q.below();int cargo=fullness(c);
      if(!(w.getBlockEntity(below) instanceof HopperBlockEntity) || n.getLong("Station")!=below.asLong()){
        n.remove("Released");n.remove("Waiting");n.putLong("Station",below.asLong());
      }else if(!n.getBoolean("Released")){
        if(cargo!=n.getInt("Cargo")){
          n.putInt("Quiet",0);
          if(!n.getBoolean("Waiting")){
            n.putDouble("DX",v.x);n.putDouble("DZ",v.z);n.putBoolean("Waiting",true);
          }
        }
        if(n.getBoolean("Waiting")){
          push(a,Vec3.ZERO);int ticks=n.getInt("Quiet")+1;n.putInt("Quiet",ticks);
          if(ticks>20){n.putBoolean("Released",true);push(a,new Vec3(n.getDouble("DX"),0,n.getDouble("DZ")));}
        }
      }
      n.putInt("Cargo",cargo);
    }
  }
}

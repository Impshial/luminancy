package dev.luminancy;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import static net.minecraft.world.InteractionHand.*;
import static dev.luminancy.SoulVessel.*;

/** Destructive gameplay fixture. Use only with a disposable player on a flat
 * test pad. Call run on the server thread and afterRestart in the same world. */
public final class SoulChecks {
  private final ServerPlayer p;
  private final ServerLevel world;
  private final BlockPos bench,stand,target;
  public SoulChecks(ServerPlayer p,BlockPos origin){
    this.p=p;world=p.serverLevel();bench=origin.west(2);stand=origin.south(2);target=origin.east(2);
  }
  private static void check(boolean ok,String label){
    if(!ok)throw new AssertionError(label);
    System.out.println("QA_PASS "+label);
  }
  private ItemStack empty(int count){return new ItemStack(Luminancy.SOUL_VESSEL.get(),count);}
  private void hold(ItemStack item){p.setItemInHand(MAIN_HAND,item);}
  private ItemStack hand(){return p.getMainHandItem();}
  private <T extends Mob> T spawn(EntityType<T> type){
    var mob=Objects.requireNonNull(type.create(world));
    mob.moveTo(target,0,0);
    if(!world.addFreshEntity(mob))throw new AssertionError("spawn "+type);
    return mob;
  }
  private ItemStack capture(Mob mob){
    hold(empty(1));
    check(SoulStore.capture(p,MAIN_HAND,mob).consumesAction()&&isOccupied(hand())&&mob.isRemoved(),"capture "+mob.getType());
    return hand();
  }
  private boolean use(BlockPos pos){
    return use(pos,MAIN_HAND);
  }
  private boolean use(BlockPos pos,InteractionHand hand){
    var hit=new BlockHitResult(Vec3.atCenterOf(pos),Direction.UP,pos,false);
    return p.gameMode.useItemOn(p,world,p.getItemInHand(hand),hand,hit).consumesAction();
  }
  private Mob release(Mob mob){
    check(use(target.below())&&!isOccupied(hand())&&hand().getCount()==1
        &&world.getEntity(mob.getUUID()) instanceof Mob,"release once at face "+mob.getType());
    return (Mob)world.getEntity(mob.getUUID());
  }
  private void craft(boolean artisan,boolean cradle){
    world.setBlockAndUpdate(bench,artisan?Industry.ARTISAN.get().defaultBlockState():Blocks.CRAFTING_TABLE.defaultBlockState());
    AbstractContainerMenu menu=artisan?new ArtisanMenu(1,p.getInventory(),(ArtisanBench)world.getBlockEntity(bench)):
        new CraftingMenu(1,p.getInventory(),ContainerLevelAccess.create(world,bench));
    var gold=Items.GOLD_NUGGET;var base=Luminancy.POLISHED_CRYING_OBSIDIAN.get().asItem();
    var q=Items.QUARTZ;var pearl=Items.ENDER_PEARL;var obs=Items.OBSIDIAN;
    var items=cradle?new Item[]{gold,Items.AIR,gold,gold,Industry.INFUSED_STEEL.get(),gold,base,Items.REDSTONE,base}:
        new Item[]{q,pearl,q,obs,Luminancy.LUMINA_CORE.get(),obs,q,pearl,q};
    for(int i=0;i<9;i++)menu.getSlot(i+1).set(new ItemStack(items[i],2));
    var output=menu.getSlot(0);
    if(cradle){
      menu.getSlot(2).set(new ItemStack(gold));
      check(output.getItem().isEmpty(),"top middle must be empty");
      menu.getSlot(2).set(ItemStack.EMPTY);
    }
    check(output.mayPickup(p)&&output.getItem().getCount()==1&&!isOccupied(output.getItem())&&
        output.getItem().is(cradle?Luminancy.SOUL_CRADLE_ITEM.get():Luminancy.SOUL_VESSEL.get()),
        "recipe artisan="+artisan+" cradle="+cradle);
    var taken=output.remove(1);output.onTake(p,taken);
    for(int i=0;i<9;i++)if(menu.getSlot(i+1).getItem().getCount()!=(cradle&&i==1?0:1))throw new AssertionError("cost "+i);
  }

  public static final class CancelSpawn {
    @SubscribeEvent public void cancel(EntityJoinLevelEvent event){if(event.getEntity() instanceof Mob)event.setCanceled(true);}
  }
  private void transactions(){
    var mob=spawn(EntityType.ZOMBIE);
    hold(empty(1));
    var hooks=LuminaHooks.get();
    LuminaHooks.install(new LuminaHooks(){
      @Override public boolean canProcess(ServerLevel level,BlockPos pos,UUID id){return false;}
    });
    try{check(!SoulStore.capture(p,MAIN_HAND,mob).consumesAction()&&mob.isAlive()&&!isOccupied(hand()),"protected capture");}
    finally{LuminaHooks.install(hooks);}
    mob.getPersistentData().putByteArray("oversize",new byte[524288]);
    check(!SoulStore.capture(p,MAIN_HAND,mob).consumesAction()&&mob.isAlive()&&!isOccupied(hand()),"oversize payload");
    mob.getPersistentData().remove("oversize");
    mob.setCustomName(Component.literal("Test subject"));mob.setHealth(4);
    mob.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.GOLDEN_HELMET));
    mob.addEffect(new MobEffectInstance(MobEffects.GLOWING,321));
    mob.getPersistentData().putString("secret","test");
    var inv=p.getInventory();
    for(int i=0;i<36;i++)inv.setItem(i,new ItemStack(Items.STONE,64));
    p.setItemInHand(OFF_HAND,empty(16));
    check(!SoulStore.capture(p,OFF_HAND,mob).consumesAction()&&mob.isAlive()&&p.getOffhandItem().getCount()==16,"no room");
    inv.setItem(5,ItemStack.EMPTY);
    var event=new PlayerInteractEvent.EntityInteractSpecific(p,MAIN_HAND,mob,Vec3.ZERO);
    MinecraftForge.EVENT_BUS.post(event);
    var item=inv.getItem(5);
    check(event.isCanceled()&&p.getOffhandItem().getCount()==15&&item.getMaxStackSize()==1
        &&p.getOffhandItem().getMaxStackSize()==16&&isOccupied(item)&&!item.toString().contains("secret")&&
        !item.getTag().toString().contains("secret")&&!SoulStore.capture(p,OFF_HAND,mob).consumesAction(),"offhand precedence, stack split, private payload, double capture");
    var lines=new ArrayList<Component>();
    item.getItem().appendHoverText(item,world,lines,TooltipFlag.NORMAL);
    check(lines.size()==3&&lines.get(2).getString().equals("Health: 4/20"),"occupied tooltip");
    inv.clearContent();hold(item);
    var copy=item.copy();
    world.setBlockAndUpdate(target.above(),Blocks.STONE.defaultBlockState());
    check(!use(target.below())&&isOccupied(hand()),"headroom blocked");
    world.removeBlock(target.above(),false);
    var cancel=new CancelSpawn();
    MinecraftForge.EVENT_BUS.register(cancel);
    try{check(!use(target.below())&&isOccupied(hand())&&world.getEntity(mob.getUUID())==null,"canceled join");}
    finally{MinecraftForge.EVENT_BUS.unregister(cancel);}
    LuminaHooks.install(new LuminaHooks(){
      @Override public boolean canProcess(ServerLevel level,BlockPos pos,UUID id){return !pos.equals(target.above());}
    });
    try{check(!use(target.below())&&isOccupied(hand()),"protection over entire release box");}
    finally{LuminaHooks.install(hooks);}
    var other=EntityType.PIG.create(world);
    other.setUUID(mob.getUUID());other.moveTo(bench.above(),0,0);
    check(world.addFreshEntity(other)&&!use(target.below())&&isOccupied(hand()),"UUID conflict");
    other.discard();
    var restored=release(mob);
    check(restored.getHealth()==4&&restored.getName().getString().equals("Test subject")&&restored.getMaxHealth()==20
        &&restored.getItemBySlot(EquipmentSlot.HEAD).is(Items.GOLDEN_HELMET)&&restored.getEffect(MobEffects.GLOWING).getDuration()==321
        &&restored.getPersistentData().getString("secret").equals("test")&&restored.getDeltaMovement().equals(Vec3.ZERO),"health, name, equipment, effects, persistent data");
    restored.discard();
    hold(copy);check(!use(target.below())&&isOccupied(hand()),"spent ticket cannot clone after original leaves");
  }

  private void creatures(){
    var v=spawn(EntityType.VILLAGER);
    v.setVillagerData(v.getVillagerData().setProfession(VillagerProfession.FARMER).setLevel(2));
    v.setVillagerXp(12);v.getOffers().clear();
    var trade=new MerchantOffer(new ItemStack(Items.EMERALD),new ItemStack(Items.BREAD,4),10,3,.1f);
    trade.increaseUses();v.getOffers().add(trade);v.getInventory().setItem(1,new ItemStack(Items.WHEAT,6));
    capture(v);var merchant=(Villager)release(v);
    check(merchant.getVillagerXp()==12&&merchant.getVillagerData().getProfession()==VillagerProfession.FARMER
        &&merchant.getOffers().get(0).getUses()==1&&merchant.getInventory().getItem(1).getCount()==6,"villager offers, profession, xp, inventory");
    merchant.discard();
    var wolf=spawn(EntityType.WOLF);
    wolf.setTame(true);wolf.setOwnerUUID(UUID.randomUUID());
    check(!SoulStore.eligible(p,wolf),"other owner's pet");
    wolf.setOwnerUUID(p.getUUID());wolf.setAge(1100);wolf.setHealth(5);
    capture(wolf);var pet=(Wolf)release(wolf);
    check(pet.isTame()&&pet.isOwnedBy(p)&&pet.getAge()==1100&&pet.getHealth()==5,"tame owner and breeding cooldown");
    pet.discard();
    var cow=spawn(EntityType.COW);var rider=spawn(EntityType.PIG);
    rider.startRiding(cow,true);
    check(!SoulStore.eligible(p,cow)&&!SoulStore.eligible(p,rider),"rider and passenger");
    rider.stopRiding();rider.discard();cow.setHealth(0);
    check(!SoulStore.eligible(p,rider)&&!SoulStore.eligible(p,cow),"removed and dead");
    cow.discard();
    var giant=spawn(EntityType.GIANT);
    capture(giant);
    check(use(target.east().below())&&world.getEntity(giant.getUUID())!=null,"no-egg giant");
    world.getEntity(giant.getUUID()).discard();
    var boss=spawn(EntityType.WITHER);
    check(!SoulStore.eligible(p,boss),"boss");boss.discard();
    for(var spell:List.of(Spell.LUGGAGE,Spell.MIMIC,Spell.LEGION)){
      var c=spawn(SpellCompanion.TYPE.get());
      var n=c.serializeNBT();n.putString("Kind",spell.id);c.load(n);
      check(!SoulStore.eligible(p,c),"companion "+spell);c.discard();
    }
    var decoy=spawn(Afterimage.TYPE.get());
    check(!SoulStore.eligible(p,decoy),"temporary afterimage");decoy.discard();
    hold(empty(1));
    for(Entity e:List.of(p,StoneFigure.TYPE.get().create(world))){
      MinecraftForge.EVENT_BUS.post(new PlayerInteractEvent.EntityInteract(p,MAIN_HAND,e));
      check(!isOccupied(hand())&&!e.isRemoved(),"ineligible "+e.getType());
    }
    EntityType.byString("luminancy_automatons:lumberton").ifPresent(type->{
      for(String id:List.of("lumberton","guardington","utility_scooter")){
        var m=(Mob)EntityType.byString("luminancy_automatons:"+id).orElseThrow().create(world);
        m.moveTo(target,0,0);world.addFreshEntity(m);
        check(!SoulStore.eligible(p,m),id+" excluded");m.discard();
      }
    });
  }
  private int signal(){return world.getBlockState(stand).getAnalogOutputSignal(world,stand);}
  private ItemStack seat(){return ((SoulCradle.Seat)world.getBlockEntity(stand)).vessel();}
  private void power(boolean high){world.setBlockAndUpdate(stand.below(),(high?Blocks.REDSTONE_BLOCK:Blocks.STONE).defaultBlockState());}
  private static final class Sounds {
    int count;
    @SubscribeEvent public void played(net.minecraftforge.event.PlayLevelSoundEvent.AtPosition event){
      if(event.getSound().value()==SpectraEquipment.BINDER_WHOOSH.get())count++;
    }
  }

  private void binderTransfers(){
    p.getInventory().clearContent();
    world.setBlockAndUpdate(stand,Luminancy.SOUL_CRADLE.get().defaultBlockState());
    var shape=world.getBlockState(stand).getShape(world,stand);
    for(int x=4;x<12;x++)for(int z=4;z<12;z++){
      int dx=Math.min(x-4,11-x),dz=Math.min(z-4,11-z);
      int inset=Math.min(dx,dz);
      double y=dx==0&&dz==0?12:inset<2?10:inset==2?9:8;
      var start=Vec3.atLowerCornerOf(stand).add((x+.5)/16,1,(z+.5)/16);
      var below=start.subtract(0,.75,0);
      var hit=shape.clip(start,below,stand);
      if(hit==null||Math.abs((hit.getLocation().y-stand.getY())*16-y)>1e-5)
        throw new AssertionError("Cradle surface at "+x+","+z);
      if(inset==3)continue; // The shaft meets the center of the setting.
      double underside=inset==0?9:inset==1?8:7;
      var lowerHit=shape.clip(below,start,stand);
      if(lowerHit==null||Math.abs((lowerHit.getLocation().y-stand.getY())*16-underside)>1e-5)
        throw new AssertionError("Cradle underside at "+x+","+z);
    }
    check(Math.abs(SoulCradle.CENTER-SoulCradle.DIAMETER/2-13.0/16)<1e-6,
        "stepped Cradle surface and one pixel of air above the tips");
    var sounds=new Sounds();
    MinecraftForge.EVENT_BUS.register(sounds);
    try{
      check(use(stand)&&signal()==0&&seat().isEmpty(),"empty hand on empty Cradle");
      var stack=empty(16);
      stack.setHoverName(Component.literal("Tagged Binder"));
      var single=stack.copyWithCount(1);
      p.setItemInHand(OFF_HAND,stack);
      p.setShiftKeyDown(true);
      check(use(stand)&&hand().isEmpty()&&p.getOffhandItem().getCount()==15&&ItemStack.matches(seat(),single),
          "sneaking with empty main hand routes to offhand exactly once");
      var state=world.getBlockState(stand);
      check(state.getShape(world,stand).max(Direction.Axis.Y)==17.75/16
          &&world.getBlockEntity(stand).getRenderBoundingBox().maxY==stand.getY()+17.75/16
          &&state.getCollisionShape(world,stand).max(Direction.Axis.Y)==1,
          "raised Binder bounds extend above the Cradle without blocking release");
      check(!use(stand,OFF_HAND)&&p.getOffhandItem().getCount()==15&&signal()==1,"reject repeated offhand insert");
      p.setItemInHand(OFF_HAND,ItemStack.EMPTY);
      check(use(stand,OFF_HAND)&&ItemStack.matches(p.getOffhandItem(),single)&&signal()==0,"exact offhand retrieval");
      var update=world.getBlockEntity(stand).getUpdateTag();
      check(!update.isEmpty()&&update.getCompound("Vessel").isEmpty(),"clear render packet");
      p.setItemInHand(OFF_HAND,ItemStack.EMPTY);
      var mob=spawn(EntityType.PIG);mob.setCustomName(Component.literal("Copper"));
      var filled=capture(mob);
      check(sounds.count==1&&use(stand)&&hand().isEmpty()&&ItemStack.matches(seat(),filled)&&signal()==15,
          "one capture sound and sneaking filled insert");
      var tag=world.getBlockEntity(stand).getUpdateTag();
      check(appearance(ItemStack.of(tag.getCompound("Vessel"))).getString("DisplayName").equals("Copper")
          &&!tag.toString().contains("Ticket"),"Cradle display name without ticket");
      var rabbit=spawn(EntityType.RABBIT);
      var second=capture(rabbit);
      check(!use(stand)&&ItemStack.matches(hand(),second)&&ItemStack.matches(seat(),filled)&&sounds.count==2,
          "reject second occupied Binder without release");
      hold(ItemStack.EMPTY);
      check(use(stand)&&ItemStack.matches(hand(),filled)&&signal()==0,"exact sneaking retrieval");
      p.setItemInHand(OFF_HAND,hand());hold(ItemStack.EMPTY);
      check(use(stand,OFF_HAND)&&p.getOffhandItem().isEmpty()&&signal()==15,"filled offhand insertion");
      world.setBlockAndUpdate(stand.above(),Blocks.STONE.defaultBlockState());
      power(true);world.removeBlock(stand.above(),false);
      check(sounds.count==2&&signal()==15&&world.getEntity(mob.getUUID())==null,"silent blocked pulse");
      power(false);power(true);
      check(sounds.count==3&&signal()==1&&!isOccupied(seat())&&world.getEntity(mob.getUUID())!=null,"one redstone whoosh");
      world.getEntity(mob.getUUID()).discard();
      check(use(stand)&&signal()==0,"retrieve after pulse");
      hold(second);check(use(stand)&&signal()==15&&sounds.count==3,"sustained power leaves next Binder occupied");
      power(false);
      check(use(stand)&&use(target.below())&&sounds.count==4,"one manual release whoosh");
      world.getEntity(rabbit.getUUID()).discard();
      check(world.destroyBlock(stand,true),"break empty Cradle");
      var drops=world.getEntitiesOfClass(ItemEntity.class,new AABB(stand).inflate(.5));
      check(drops.size()==1&&drops.get(0).getItem().is(Luminancy.SOUL_CRADLE_ITEM.get()),"only Cradle drops");
      drops.forEach(Entity::discard);
    }finally{
      p.setShiftKeyDown(false);
      MinecraftForge.EVENT_BUS.unregister(sounds);
    }
  }
  public void run(){
    p.getInventory().clearContent();p.setGameMode(GameType.SURVIVAL);
    for(boolean a:new boolean[]{false,true})for(boolean c:new boolean[]{false,true})craft(a,c);
    transactions();creatures();binderTransfers();
    p.setGameMode(GameType.CREATIVE);
    world.setBlockAndUpdate(stand,Luminancy.SOUL_CRADLE.get().defaultBlockState());
    hold(empty(16));check(signal()==0&&use(stand)&&signal()==1&&hand().getCount()==15,"seat empty in creative");
    check(!use(stand)&&hand().getCount()==15,"no swap");
    hold(ItemStack.EMPTY);check(use(stand)&&signal()==0&&isVessel(hand()),"retrieve");
    var sheep=spawn(EntityType.SHEEP);sheep.setAge(-5123);sheep.setColor(DyeColor.LIME);
    sheep.getAttribute(Attributes.MAX_HEALTH).setBaseValue(28);sheep.setHealth(12.5f);
    sheep.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,543));
    p.getPersistentData().putUUID("qaSheep",sheep.getUUID());
    power(true);capture(sheep);
    check(use(stand)&&hand().isEmpty()&&signal()==15&&isOccupied(seat()),"powered insertion");
    power(false);world.setBlockAndUpdate(stand.above(),Blocks.STONE.defaultBlockState());power(true);
    world.removeBlock(stand.above(),false);
    check(signal()==15&&world.getEntity(sheep.getUUID())==null,"blocked pulse stays latched");
  }
  public void afterRestart(){
    var id=p.getPersistentData().getUUID("qaSheep");
    check(signal()==15&&world.hasNeighborSignal(stand)&&world.getEntity(id)==null,"no power retry after restart");
    power(false);power(true);
    var sheep=(Sheep)world.getEntity(id);
    check(signal()==1&&isVessel(seat())&&!isOccupied(seat())&&sheep!=null,"fresh edge releases");
    check(sheep.getColor()==DyeColor.LIME&&sheep.getAge()==-5123&&sheep.getMaxHealth()==28&&sheep.getHealth()==12.5f
        &&sheep.getEffect(MobEffects.MOVEMENT_SPEED).getDuration()==543,"age, variant, effect, fractional HP and attributes suspended");
    sheep.discard();power(false);hold(ItemStack.EMPTY);use(stand);
    var pig=spawn(EntityType.PIG);
    var filled=capture(pig);use(stand);
    world.destroyBlock(stand,true);
    var drops=world.getEntitiesOfClass(ItemEntity.class,new AABB(stand).inflate(.7));
    check(drops.stream().filter(d->ItemStack.matches(d.getItem(),filled)).count()==1&&
        drops.stream().filter(d->d.getItem().is(Luminancy.SOUL_CRADLE_ITEM.get())).count()==1,"break returns both exactly once");
    drops.forEach(Entity::discard);
    check(world.getEntity(pig.getUUID())==null,"lost vessel does not release mob");
  }
}

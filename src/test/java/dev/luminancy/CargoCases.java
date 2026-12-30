package dev.luminancy;
import java.util.*;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.*;
import net.minecraft.network.protocol.game.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.vehicle.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.TickEvent;
import static dev.luminancy.Imbuement.*;

public class CargoCases extends EffectCase {
  static final InteractionHand HAND=InteractionHand.MAIN_HAND;
  Entity v;
  Container c;
  public void test() {
    // Removing an inventory in the previous fixture can spawn drops after entity cleanup.
    for(var e:w.getEntitiesOfClass(ItemEntity.class,new AABB(q).inflate(16)))e.discard();
    if(i==PACKING||i==UNPACK){box();return;}
    if(s.getItem() instanceof BoatItem)boat();
    else if(s.getItem() instanceof MinecartItem)cart();
    else place();
    c=v instanceof Container con?con:StoragePowers.inventory(p,q);
    switch(i){
      case INVENTORY_GLANCE->glance();
      case STACK_SORT->sort();
      case EMERGENCY_CACHE->cache();
      case INTAKE->intake();
      case OVERFLOW->overflow();
      case RESERVE_STOCK->reserve();
      case SIEVE->sieve();
      case QUICK_FEED,STEADY_FLOW->flow();
      case WIDE_MOUTH->wide();
      case MOORING,WAKE_RIDER,PORTAGE,TRAWL->sail();
      case BRAKE,FLYWHEEL,SAFE_DISMOUNT,FREIGHT_STOP->rail();
      default->throw new AssertionError(i);
    }
  }
  void aim(Vec3 at){p.lookAt(EntityAnchorArgument.Anchor.EYES,at);}
  BlockHitResult hit(){return new BlockHitResult(q.getCenter(),Direction.UP,q,false);}
  void control(ItemStack held){
    p.setShiftKeyDown(true);p.setItemInHand(HAND,held);
    if(v==null)p.gameMode.useItemOn(p,w,held,HAND,hit());
    else p.interactOn(v,HAND);
    p.setShiftKeyDown(false);
    if(p.containerMenu!=p.inventoryMenu)p.closeContainer();
  }
  TickEvent.PlayerTickEvent end(){
    p.tickCount=120;
    return new TickEvent.PlayerTickEvent(TickEvent.Phase.END,p);
  }
  ItemEntity drop(Vec3 r,Item type,int amt){
    var e=new ItemEntity(w,r.x,r.y,r.z,new ItemStack(type,amt));
    e.setNoPickUpDelay();e.setDeltaMovement(Vec3.ZERO);w.addFreshEntity(e);
    return e;
  }
  void boat(){
    for(int x=-3;x<=3;x++)for(int z=-6;z<=1;z++)w.setBlock(q.offset(x,0,z),Blocks.WATER.defaultBlockState(),18);
    aim(q.getCenter());
    p.gameMode.useItem(p,w,s,HAND);
    v=w.getEntitiesOfClass(Boat.class,new AABB(q).inflate(3)).get(0);
    v.moveTo(q.getX()+.5,q.getY()+.61,q.getZ()+.5,180,0);
    v.baseTick();
  }
  void cart(){
    if(i==FREIGHT_STOP)w.setBlock(q.below(),Blocks.HOPPER.defaultBlockState(),18);
    for(int z=-7;z<=2;z++)w.setBlock(q.offset(0,0,z),Blocks.RAIL.defaultBlockState(),18);
    p.gameMode.useItemOn(p,w,s,HAND,hit());
    v=w.getEntitiesOfClass(AbstractMinecart.class,new AABB(q).inflate(1)).get(0);
  }
  String summary(){
    p.setShiftKeyDown(true);packets.clear();
    StoragePowers.glance(end());p.setShiftKeyDown(false);
    return packets.stream().filter(a->a instanceof ClientboundSystemChatPacket)
      .map(a->((ClientboundSystemChatPacket)a).content().getString()).findFirst().orElse("");
  }
  void glance(){
    c.setItem(0,new ItemStack(Items.APPLE,6));c.setItem(1,new ItemStack(Items.IRON_INGOT,3));
    c.setItem(2,new ItemStack(Items.COAL,4));c.setItem(3,new ItemStack(Items.IRON_INGOT,4));
    c.setItem(4,new ItemStack(Items.DIAMOND,2));
    p.moveTo(q.getX()+.5,q.getY(),q.getZ()+2.5,180,0);
    aim(v==null?q.getCenter():v.getBoundingBox().getCenter());
    String expected=on?"Iron Ingot ×7, Apple ×6, Coal ×4":"";
    var text=summary();
    check(text.equals(expected),"crouch summary="+text);
    if(f==Family.SHULKER_BOX){
      StoragePowers.saveBox(s,c);
      p.setItemInHand(HAND,s);aim(p.getEyePosition().add(0,1,0));
      var carried=summary();
      check(carried.equals(expected),"held summary="+carried);
    }
  }
  void sort(){
    var custom=new ItemStack(Items.APPLE,2);
    custom.setHoverName(net.minecraft.network.chat.Component.literal("Custom"));
    c.setItem(6,new ItemStack(Items.IRON_INGOT,5));c.setItem(8,new ItemStack(Items.APPLE,4));
    c.setItem(12,new ItemStack(Items.APPLE,3));c.setItem(14,custom);
    control(ItemStack.EMPTY);
    boolean merged=c.getItem(0).is(Items.APPLE)&&c.getItem(0).getCount()==7&&
      c.getItem(1).hasCustomHoverName()&&c.getItem(1).getCount()==2&&c.getItem(2).is(Items.IRON_INGOT);
    check(merged==on&&c.countItem(Items.APPLE)==9&&c.countItem(Items.IRON_INGOT)==5,
      "sorted="+merged+", first stack="+c.getItem(0)+", total apples="+c.countItem(Items.APPLE));
  }
  void intake(){
    c.setItem(0,new ItemStack(Items.APPLE,4));
    var r=q.east(2).getCenter();
    var match=drop(r,Items.APPLE,5);var other=drop(r,Items.COAL,2);
    var delayed=drop(r,Items.APPLE,3);delayed.setPickUpDelay(25);
    var data=w.getServer().getWorldData().overworldData();long now=w.getGameTime();
    try{
      data.setGameTime(now+Math.floorMod(-now-q.asLong(),8));
      StoragePowers.tick(w,q,w.getBlockState(q),s);
    }finally{data.setGameTime(now);}
    check(c.countItem(Items.APPLE)==(on?9:4)&&match.isRemoved()==on&&other.isAlive()&&delayed.isAlive(),
      "apples="+c.countItem(Items.APPLE)+", unrelated retained="+other.isAlive()+", delayed retained="+delayed.isAlive());
  }
  void overflow(){
    for(int j=0;j<c.getContainerSize();j++)c.setItem(j,new ItemStack(Items.STONE,64));
    w.setBlock(q.west(),Blocks.BARREL.defaultBlockState(),18);
    var dst=(Container)w.getBlockEntity(q.west());
    var source=q.above();
    w.setBlock(source,Blocks.HOPPER.defaultBlockState(),18);
    var h=(HopperBlockEntity)w.getBlockEntity(source);
    h.setItem(0,new ItemStack(Items.APPLE,2));
    HopperBlockEntity.pushItemsTick(w,source,w.getBlockState(source),h);
    int moved=dst.countItem(Items.APPLE);
    var rem=HopperBlockEntity.addItem(h,c,new ItemStack(Items.COAL,2),Direction.UP);
    check(moved==(on?1:0)&&moved+h.countItem(Items.APPLE)==2&&dst.countItem(Items.COAL)==(on?2:0)&&dst.countItem(Items.COAL)+rem.getCount()==2,
      "hopper into full chest forwarded="+moved+", hopper remaining="+h.countItem(Items.APPLE)+", addItem forwarded="+dst.countItem(Items.COAL));
    var input=StoragePowers.handler(w,q,Direction.NORTH);
    var simulated=net.minecraftforge.items.ItemHandlerHelper.insertItemStacked(input,new ItemStack(Items.DIAMOND,5),true);
    check(simulated.getCount()==(on?0:5)&&dst.countItem(Items.DIAMOND)==0&&h.countItem(Items.DIAMOND)==0,
      "Forge simulated remainder="+simulated.getCount()+", stored="+dst.countItem(Items.DIAMOND));
    var actual=net.minecraftforge.items.ItemHandlerHelper.insertItemStacked(input,new ItemStack(Items.DIAMOND,5),false);
    check(actual.getCount()==simulated.getCount()&&dst.countItem(Items.DIAMOND)+actual.getCount()==5&&h.countItem(Items.DIAMOND)==0,
      "Forge stored="+dst.countItem(Items.DIAMOND)+", sent back="+h.countItem(Items.DIAMOND));
    var feeder=q.east();
    w.setBlock(feeder,Blocks.DROPPER.defaultBlockState().setValue(DropperBlock.FACING,Direction.WEST),18);
    var dropper=(Container)w.getBlockEntity(feeder);
    dropper.setItem(0,new ItemStack(Items.BREAD,3));
    w.getBlockState(feeder).tick(w,feeder,w.random);
    check(dst.countItem(Items.BREAD)==(on?1:0)&&dst.countItem(Items.BREAD)+dropper.countItem(Items.BREAD)==3,
      "dropper forwarded="+dst.countItem(Items.BREAD)+", dropper remaining="+dropper.countItem(Items.BREAD));
    c.setItem(0,new ItemStack(Items.IRON_INGOT,62));
    var partial=net.minecraftforge.items.ItemHandlerHelper.insertItemStacked(input,new ItemStack(Items.IRON_INGOT,5),false);
    check(c.countItem(Items.IRON_INGOT)==64&&dst.countItem(Items.IRON_INGOT)==(on?3:0)&&partial.getCount()+dst.countItem(Items.IRON_INGOT)==3,
      "filled slot="+c.countItem(Items.IRON_INGOT)+", excess="+dst.countItem(Items.IRON_INGOT)+", returned="+partial.getCount());
    var sword=net.minecraftforge.items.ItemHandlerHelper.insertItemStacked(input,new ItemStack(Items.IRON_SWORD),false);
    check(dst.countItem(Items.IRON_SWORD)==(on?1:0)&&dst.countItem(Items.IRON_SWORD)+sword.getCount()==1,
      "non-stackable forwarded="+dst.countItem(Items.IRON_SWORD));
    // The first overflow destination is itself full and imbued. A second hop must not occur.
    var next=q.west();
    w.setBlock(next,Blocks.CHEST.defaultBlockState(),18);
    PlacedPowers.put(w,next,s.copy(),p.getUUID());
    var second=(Container)w.getBlockEntity(next);
    for(int j=0;j<second.getContainerSize();j++)second.setItem(j,new ItemStack(Items.STONE,64));
    w.setBlock(next.west(),Blocks.BARREL.defaultBlockState(),18);
    var last=(Container)w.getBlockEntity(next.west());
    var blocked=net.minecraftforge.items.ItemHandlerHelper.insertItem(input,new ItemStack(Items.DIAMOND,4),false);
    check(blocked.getCount()==4&&last.isEmpty(),"one-hop remainder="+blocked.getCount()+", two-hop stored="+last.countItem(Items.DIAMOND));
  }
  void reserve(){
    c.setItem(0,new ItemStack(Items.APPLE,4));
    var h=StoragePowers.handler(w,q,Direction.DOWN);
    var sim=h.extractItem(0,64,true);int before=c.countItem(Items.APPLE);
    int pulled=h.extractItem(0,64,false).getCount()+h.extractItem(0,64,false).getCount();
    int manual=c.removeItem(0,1).getCount();
    check(sim.getCount()==pulled&&before==4&&pulled==(on?3:4)&&manual==(on?1:0),
      "simulated="+sim.getCount()+", automated="+pulled+", manual="+manual);
  }
  void box(){
    var contents=new SimpleContainer(27);
    contents.setItem(0,new ItemStack(Items.APPLE,4));contents.setItem(1,new ItemStack(Items.COAL,2));
    StoragePowers.saveBox(s,contents);
    if(i==PACKING){
      p.setItemInHand(HAND,ItemStack.EMPTY);p.setItemInHand(InteractionHand.OFF_HAND,s);
      drop(p.position(),Items.APPLE,7).playerTouch(p);drop(p.position(),Items.DIAMOND,2).playerTouch(p);
      int packed=StoragePowers.loadBox(s).countItem(Items.APPLE),inv=p.getInventory().countItem(Items.APPLE);
      check(packed==(on?11:4)&&packed+inv==11&&p.getInventory().countItem(Items.DIAMOND)==2,
        "boxed apples="+packed+", inventory apples="+inv+", diamonds="+p.getInventory().countItem(Items.DIAMOND));return;
    }
    w.setBlock(q,Blocks.BARREL.defaultBlockState(),18);
    var dst=(Container)w.getBlockEntity(q);
    dst.setItem(0,new ItemStack(Items.APPLE,1));
    p.setShiftKeyDown(true);net.minecraftforge.common.ForgeHooks.onRightClickBlock(p,HAND,q,hit());p.setShiftKeyDown(false);
    var left=StoragePowers.loadBox(s);
    check(dst.countItem(Items.APPLE)==(on?5:1)&&dst.countItem(Items.APPLE)+left.countItem(Items.APPLE)==5&&left.countItem(Items.COAL)==2,
      "destination apples="+dst.countItem(Items.APPLE)+", box apples="+left.countItem(Items.APPLE)+", remaining coal="+left.countItem(Items.COAL));
  }
  void cache(){
    control(new ItemStack(Items.DIAMOND,3));
    p.getInventory().setItem(8,new ItemStack(Items.COAL,5));
    p.hurt(p.damageSources().genericKill(),1000);
    var drops=w.getEntitiesOfClass(ItemEntity.class,new AABB(q).inflate(6));
    int diamonds=drops.stream().map(e->e.getItem()).filter(a->a.is(Items.DIAMOND)).mapToInt(ItemStack::getCount).sum();
    int coal=drops.stream().map(e->e.getItem()).filter(a->a.is(Items.COAL)).mapToInt(ItemStack::getCount).sum();
    int protectedCount=c.countItem(Items.DIAMOND);
    check(!p.isAlive()&&protectedCount==(on?3:0)&&diamonds+protectedCount==3&&coal==5,
      "ender diamonds="+protectedCount+", dropped diamonds="+diamonds+", other drops="+coal);
  }
  void hopper(){
    if(v!=null)w.tickNonPassenger(v);
    else HopperBlockEntity.pushItemsTick(w,q,w.getBlockState(q),(HopperBlockEntity)c);
  }
  void sieve(){
    var sample=new ItemStack(Items.APPLE);
    control(sample);
    var bad=HopperBlockEntity.addItem(null,c,new ItemStack(Items.COAL,3),Direction.UP);
    var ok=HopperBlockEntity.addItem(null,c,new ItemStack(Items.APPLE,2),Direction.UP);
    check(sample.getCount()==1&&bad.getCount()==(on?3:0)&&ok.isEmpty()&&c.countItem(Items.COAL)==(on?0:3)&&c.countItem(Items.APPLE)==2,
      "coal rejected="+bad.getCount()+", accepted apples="+c.countItem(Items.APPLE)+", sample retained="+sample.getCount());
    w.setBlock(q.above(),Blocks.BARREL.defaultBlockState(),18);
    var supply=(Container)w.getBlockEntity(q.above());
    supply.setItem(0,new ItemStack(Items.IRON_INGOT,3));
    supply.setItem(1,new ItemStack(Items.APPLE,3));
    HopperBlockEntity.suckInItems(w,(Hopper)c);
    check(c.countItem(Items.IRON_INGOT)==(on?0:1)&&c.countItem(Items.APPLE)==(on?3:2)
      &&supply.countItem(Items.IRON_INGOT)+c.countItem(Items.IRON_INGOT)==3&&supply.countItem(Items.APPLE)+c.countItem(Items.APPLE)==5,
      "pulled iron="+c.countItem(Items.IRON_INGOT)+", pulled apples="+(c.countItem(Items.APPLE)-2));
    control(ItemStack.EMPTY);
    check(HopperBlockEntity.addItem(null,c,new ItemStack(Items.COAL),Direction.UP).isEmpty(),"coal after filter clear="+c.countItem(Items.COAL));
  }
  void wide(){
    if(v!=null)v.setDeltaMovement(0,0,-.10);
    var item=drop(q.above().east().getCenter(),Items.APPLE,2);
    hopper();
    check(c.countItem(Items.APPLE)==(on?2:0)&&item.isRemoved()==on,"lateral pickup="+c.countItem(Items.APPLE)+", removed="+item.isRemoved());
  }
  void flow(){
    w.setBlock(q.below(),Blocks.BARREL.defaultBlockState(),18);
    var dst=(Container)w.getBlockEntity(q.below());
    c.setItem(0,new ItemStack(Items.APPLE,7));
    int interval=on&&(i==QUICK_FEED||all)?6:8;
    int steady=interval-(on&&(i==STEADY_FLOW||all)?2:0);
    int last=0;List<Integer> gaps=new ArrayList<>();
    for(int t=0;t<60&&gaps.size()<5;t++){
      int before=dst.countItem(Items.APPLE);hopper();
      if(dst.countItem(Items.APPLE)>before){if(before>0)gaps.add(t-last);last=t;}
    }
    check(gaps.equals(List.of(interval,interval,interval,steady,steady))&&dst.countItem(Items.APPLE)==6&&c.countItem(Items.APPLE)==1,
      "intervals="+gaps+", transferred="+dst.countItem(Items.APPLE));
    w.setBlock(q,w.getBlockState(q).setValue(HopperBlock.ENABLED,false),18);
    for(int t=0;t<10;t++)hopper();
    check(c.countItem(Items.APPLE)==1,"remaining after lock="+c.countItem(Items.APPLE));
  }
  void board(){
    if(!p.startRiding(v,true))throw new AssertionError("could not board "+v);
    v.positionRider(p);
  }
  void sail(){
    var b=(Boat)v;
    if(i==MOORING){
      b.setDeltaMovement(.12,0,0);w.tickNonPassenger(b);
      double drift=b.getDeltaMovement().horizontalDistance();
      check(on?drift<1e-7:drift>.01,"empty drift="+drift);return;
    }
    packets.clear();board();b.setPaddleState(true,true);w.tickNonPassenger(b);
    net.minecraft.nbt.CompoundTag powers=null;
    for(var a:packets)if(a instanceof ClientboundCustomPayloadPacket data&&data.getIdentifier().getNamespace().equals("luminancy")){
      var buf=data.getData();
      try{
        if(buf.readVarInt()==19 && buf.readUtf().equals("boat_powers"))powers=buf.readNbt();
      }finally{buf.release();}
    }
    check(powers!=null&&powers.getInt("Entity")==b.getId(),"driver update="+powers);
    boolean wake=powers.getBoolean("Wake"),portage=powers.getBoolean("Portage");
    if(i==PORTAGE){
      w.setBlock(q.east(2),Blocks.STONE.defaultBlockState(),18);
      b.move(MoverType.PLAYER,new Vec3(1,0,0));b.positionRider(p);
      check(b.horizontalCollision,"bank collision="+b.horizontalCollision);
      double start=b.getY();w.tickNonPassenger(b);StoragePowers.row(b,wake,portage);
      double height=b.getY()-start;
      check(Math.abs(height-(on?1:0))<.00001,"climbed="+height);return;
    }
    if(i==TRAWL){
      var r=q.east(2).getCenter();
      var match=drop(r,Items.APPLE,4);match.baseTick();
      var delayed=drop(r,Items.COAL,3);delayed.baseTick();delayed.setPickUpDelay(20);
      check(match.isInWater(),"drop in water="+match.isInWater());
      for(int step=0;step<5;step++){
        b.move(MoverType.PLAYER,new Vec3(0,0,-.06));w.tickNonPassenger(b);
      }
      check(c.countItem(Items.APPLE)==(on?4:0)&&match.isRemoved()==on&&delayed.isAlive(),
        "aboard="+c.countItem(Items.APPLE)+", delayed still afloat="+delayed.isAlive());return;
    }
    double stride=0;
    for(int t=0;t<64;t++){
      double start=b.getZ();
      b.move(MoverType.PLAYER,new Vec3(0,0,-.06));
      w.tickNonPassenger(b);
      StoragePowers.row(b,wake,portage);
      stride=start-b.getZ();
      if(t==58)check(Math.abs(stride-.06)<.00001,"stride at 59="+stride);
    }
    check(b.isInWater()&&b.getPaddleState(0)&&b.getPaddleState(1)&&Math.abs(stride-(on?.072:.06))<.00001,
      "stride at 64="+stride+", wet="+b.isInWater()+", rowing="+b.getPaddleState(0));
  }
  void rail(){
    var a=(AbstractMinecart)v;
    if(i==BRAKE){
      board();p.zza=-1;a.setDeltaMovement(0,0,-.22);
      for(int t=0;t<8;t++){p.zza=-1;w.tickNonPassenger(a);}
      double speed=a.getDeltaMovement().horizontalDistance();
      check(on?speed<.001:speed>.1,"speed after braking="+speed);return;
    }
    if(i==SAFE_DISMOUNT){
      for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)w.setBlock(q.offset(x,-1,z),Blocks.MAGMA_BLOCK.defaultBlockState(),18);
      board();p.stopRiding();ExplorerPowers.tick(end());
      var ground=w.getBlockState(p.blockPosition().below());
      check(ground.is(on?Blocks.STONE:Blocks.MAGMA_BLOCK),"landing="+ground+", offset="+p.blockPosition().subtract(q));return;
    }
    if(i==FLYWHEEL){
      for(int z=-7;z<=2;z++)w.setBlock(q.offset(3,0,z),Blocks.RAIL.defaultBlockState(),18);
      var ref=AbstractMinecart.createMinecart(w,a.getX()+3,a.getY(),a.getZ(),a.getMinecartType());w.addFreshEntity(ref);
      ref.setDeltaMovement(0,0,-.2);a.setDeltaMovement(0,0,-.2);
      for(int t=0;t<10;t++){w.tickNonPassenger(ref);w.tickNonPassenger(a);}
      double baseline=ref.getDeltaMovement().horizontalDistance(),speed=a.getDeltaMovement().horizontalDistance();
      double target=on?Math.sqrt(.2*baseline):baseline;
      check(baseline>0&&baseline<.2&&Math.abs(target-speed)<.0001,
          "after 10 ticks vanilla="+baseline+", measured="+speed+", expected="+target);return;
    }
    c.setItem(0,new ItemStack(Items.APPLE,6));a.setDeltaMovement(0,0,-.11);
    w.tickNonPassenger(a);
    var below=q.below();
    var h=(HopperBlockEntity)w.getBlockEntity(below);
    HopperBlockEntity.pushItemsTick(w,below,w.getBlockState(below),h);
    check(h.countItem(Items.APPLE)==1&&c.countItem(Items.APPLE)==5,"transferred="+h.countItem(Items.APPLE));
    w.tickNonPassenger(a);
    double paused=a.getDeltaMovement().horizontalDistance();
    for(int t=0;t<19;t++)w.tickNonPassenger(a);
    double last=a.getDeltaMovement().horizontalDistance();
    w.tickNonPassenger(a);
    double after=a.getDeltaMovement().z;
    check(on?paused==0&&last==0&&after<-.05:paused>.05&&last>.05&&after<-.05,
      "after transfer="+paused+", after 19 idle="+last+", after 20 idle Z="+after);
  }
}

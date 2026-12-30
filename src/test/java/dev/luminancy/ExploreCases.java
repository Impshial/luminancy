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

import net.minecraft.world.entity.animal.*;
import net.minecraft.world.entity.vehicle.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.network.protocol.game.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.PlayLevelSoundEvent;
import net.minecraft.world.item.enchantment.Enchantments;
import static net.minecraft.world.InteractionHand.MAIN_HAND;
public class ExploreCases extends EffectCase {
 ItemStack held(){return p.getMainHandItem();}
 void hold(ItemStack stack){p.setItemInHand(MAIN_HAND,stack);}
 void look(float pitch){p.setYRot(180);p.yRotO=180;p.setXRot(pitch);p.xRotO=pitch;}
 void click(){MinecraftForge.EVENT_BUS.post(new RightClickBlock(p,MAIN_HAND,q,new BlockHitResult(q.getCenter(),Direction.UP,q,false)));}
 void useHeld(){MinecraftForge.EVENT_BUS.post(new RightClickItem(p,MAIN_HAND));}
 void tick(int n){p.tickCount=n;ExplorerPowers.tick(new TickEvent.PlayerTickEvent(TickEvent.Phase.END,p));}
 void advance(int n){var d=w.getServer().getWorldData().overworldData();d.setGameTime(d.getGameTime()+n);}
 String messages(){var out=new StringBuilder();for(var t:packets)if(t instanceof ClientboundSystemChatPacket m)out.append(m.content().getString()).append(" ");return out.toString();}
 void msg(String s){String a=messages();check(a.contains(s)==on,"expected "+s+", chat=["+a+"]");}
 int particles(){return (int)packets.stream().filter(a->a instanceof ClientboundLevelParticlesPacket).count();}
 List<CompoundTag> updates(String kind){
  var list=new ArrayList<CompoundTag>();
  for(var t:packets)if(t instanceof ClientboundCustomPayloadPacket pkt && pkt.getIdentifier().getNamespace().equals("luminancy")){
   var buf=pkt.getData();
   try{if(buf.readVarInt()==19 && kind.equals(buf.readUtf()))list.add(buf.readNbt());}finally{buf.release();}
  }return list;
 }
 <T extends Entity>T spawn(EntityType<T> type, BlockPos pos){
  var e=type.create(w);e.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,0,0);w.addFreshEntity(e);e.setOnGround(true);return e;
 }
 ItemEntity drop(Vec3 v,int count){
   var a=new ItemEntity(w,v.x,v.y,v.z,new ItemStack(Items.APPLE,count));a.setNoPickUpDelay();w.addFreshEntity(a);return a;
 }
 @Override public void test()throws Exception {
  switch(f){
   case COMPASS,CLOCK,SPYGLASS,RECOVERY_COMPASS,MAP -> readouts();
   case BUCKET -> bucket();
   case SADDLE,NAME_TAG,LEAD -> creature();
   case TOTEM_OF_UNDYING,GOAT_HORN,FIREWORK_ROCKET -> adventure();

   default -> throw new AssertionError(i);
  }
 }
 static int bells;
 @Mod.EventBusSubscriber(modid="luminancy")
 public static class Ring{
  @SubscribeEvent public static void ring(PlayLevelSoundEvent.AtPosition e){if(e.getSound()!=null && e.getSound().value()==SoundEvents.BELL_BLOCK)bells++;}
 }
 void readouts(){
  switch(i){
   case BEARING -> {tick(10);var goal=w.getSharedSpawnPos();msg(Math.round(p.position().distanceTo(goal.getCenter()))+" m  ΔY "+(goal.getY()-p.getBlockY()));}
   case WAYMARK -> {
    w.setBlock(q,Blocks.STONE.defaultBlockState(),18);p.setShiftKeyDown(true);click();packets.clear();
    tick(10);msg("north 3 m");click();packets.clear();tick(20);check(!messages().contains("north 3 m"),"cleared");
   }
   case TRAIL_MEMORY -> {
    tick(10);p.moveTo(p.getX()+9,p.getY(),p.getZ(),90,0);tick(20);
    p.setShiftKeyDown(true);useHeld();tick(30);packets.clear();tick(40);msg("Return west 9 m");
   }
   case FORECAST -> {tick(10);msg("Weather change 600 s");}
   case CHIME -> {bells=0;p.setShiftKeyDown(true);useHeld();w.setDayTime(6000);tick(1);tick(2);check(bells==(on?1:0),"noon bells="+bells);}
   case STOPWATCH -> {useHeld();advance(24);useHeld();advance(8);tick(10);msg("24 ticks");}
   case RANGEFINDER,APPRAISAL,SIGNAL -> {
    if(i==APPRAISAL)spawn(EntityType.ZOMBIE,q).setHealth(13);else w.setBlock(q.above(),Blocks.STONE.defaultBlockState(),18);
    p.setShiftKeyDown(i==SIGNAL);p.startUsingItem(MAIN_HAND);tick(2);
    check(p.isScoping()&&!messages().contains(" HP"),"initial scope");
    tick(22);
    if(i==SIGNAL){var sent=updates("outline");check(sent.size()==(on?1:0)&&(!on||sent.get(0).getInt("Ticks")==300),"outlines="+sent);}
    else msg(i==APPRAISAL?"13 HP":"3 m");
   }
   case REMEMBRANCE,SALVAGE,LAST_LIGHT -> {
    var here=p.blockPosition();p.setLastDeathLocation(Optional.of(GlobalPos.of(w.dimension(),here)));
    if(i==REMEMBRANCE){
     var list=new ListTag();for(var a:List.of(here,q)){var n=new CompoundTag();n.putLong("Pos",a.asLong());n.putString("Dim",w.dimension().location().toString());list.add(n);}
     p.getPersistentData().put(ExplorerPowers.DEATHS,list);p.setShiftKeyDown(true);useHeld();tick(10);msg("Death "+q.toShortString());
    }else if(i==LAST_LIGHT){tick(10);check(particles()==(on?16:0),"column particles="+particles());}
    else {
     var a=drop(q.north(5).getCenter(),4);a.getPersistentData().putUUID("luminancy:death",p.getUUID());
     var b=drop(q.east(1).getCenter(),2);b.getPersistentData().putUUID("luminancy:death",UUID.randomUUID());
     tick(10);check(!b.isRemoved() && a.isRemoved()==on && p.getInventory().countItem(Items.APPLE)==(on?4:0),"salvaged="+p.getInventory().countItem(Items.APPLE)+", foreign="+b.getItem().getCount());
    }
   }
   case LANDMARKS -> {
    useHeld();w.setBlock(q,Blocks.CHEST.defaultBlockState(),18);((ChestBlockEntity)w.getBlockEntity(q)).setCustomName(Component.literal("Port"));click();
    var map=MapItem.getSavedData(held(),w);ExplorerPowers.pins(map,held());int n=0;for(var a:map.getDecorations())if(a.getType()==MapDecoration.Type.RED_MARKER)n++;
    check(n==(on?1:0),"map pins="+n);click();check(!state(held(),i).contains(Long.toString(q.asLong())),"removal");
   }
   case SURVEY_SWEEP -> {
    useHeld();var map=MapItem.getSavedData(held(),w);
    var at=new BlockPos(map.centerX+(map.centerX<p.getX()?-60:60),q.getY(),map.centerZ+(map.centerZ<p.getZ()?-60:60));
    p.moveTo(at.getX()+.5,at.getY(),at.getZ()+.5,0,0);
    var goal=new BlockPos(map.centerX*2-at.getX(),q.getY(),map.centerZ*2-at.getZ());w.getChunkAt(goal);w.setBlock(goal,Blocks.GOLD_BLOCK.defaultBlockState(),18);
    int x=goal.getX()-map.centerX+64,z=goal.getZ()-map.centerZ+64;tick(x%16);
    int color=map.colors[x+128*z]&255;check((color!=0)==on,"distant sample="+color+" at "+Math.round(p.position().distanceTo(goal.getCenter())));
    w.removeBlock(goal,false);
   }
   case CONTOUR,NIGHTGLASS -> throw new UnsupportedOperationException("client");
   default -> throw new AssertionError(i);
  }
 }
 InteractionResult tankClick(){return p.gameMode.useItemOn(p,w,held(),MAIN_HAND,new BlockHitResult(q.getCenter(),Direction.UP,q,false));}
 boolean sameSet(){return installedMask(s)==installedMask(held())&&disabledMask(s)==disabledMask(held());}
 void bucket(){
  if(i==DECANT){
   w.setBlock(q,Luminall.TANK.get().defaultBlockState(),18);
   var t=(LuminallTankBlockEntity)w.getBlockEntity(q);
   for(var liquid:List.of(Fluids.WATER,Luminall.SOURCE.get())){
    t.tank.drain(Integer.MAX_VALUE,IFluidHandler.FluidAction.EXECUTE);
    check(t.tank.fill(new FluidStack(liquid,2000),IFluidHandler.FluidAction.EXECUTE)==2000,"setup 2000 mB");
    hold(s.copy());
    p.setShiftKeyDown(true);var result=tankClick();check(t.amount()==(on?1000:2000)&&held().is(on?liquid.getBucket():Items.BUCKET)&&sameSet(),"drain="+t.amount()+" mB "+held()+" "+result);
    var ret=tankClick();check(t.amount()==2000&&held().is(Items.BUCKET)&&sameSet(),"return="+t.amount()+" held="+held()+" enabled="+i.enabled(held())+" "+ret);
    // A normal tank click must also retain the same disabled set.
    p.setShiftKeyDown(false);tankClick();
    check(t.amount()==1000&&held().is(liquid.getBucket())&&sameSet(),"normal fill preserved");
    if(liquid==Fluids.WATER && all)held().getOrCreateTag().putInt("luminancy:doses",2);
    tankClick();
    if(liquid==Fluids.WATER && all){
      check(ExplorerPowers.doses(held())==1&&t.amount()==2000,"one dose spent");
      tankClick();
    }
    check(held().is(Items.BUCKET)&&sameSet()&&t.amount()==(liquid==Fluids.WATER&&all?3000:2000),"normal return="+t.amount());
    p.setShiftKeyDown(true);t.tank.drain(t.amount()-999,IFluidHandler.FluidAction.EXECUTE);tankClick();
    check(t.amount()==999&&held().is(Items.BUCKET)&&sameSet(),"refused 999 mB");
    var other=new ItemStack(Items.LAVA_BUCKET);PlacedPowers.copy(s,other);hold(other.copy());tankClick();
    check(t.amount()==999&&ItemStack.matches(other,held()),"incompatible preserved");
    t.tank.fill(new FluidStack(liquid,t.capacity()),IFluidHandler.FluidAction.EXECUTE);
    var full=new ItemStack(liquid.getBucket());PlacedPowers.copy(s,full);hold(full.copy());tankClick();
    check(t.amount()==t.capacity()&&ItemStack.matches(full,held()),"full preserved");
   }
   return;
  }
  if(i==TEMPERING){
   var b=new ItemStack(Items.WATER_BUCKET);PlacedPowers.copy(s,b);hold(b);w.setBlock(q,Blocks.CAMPFIRE.defaultBlockState(),18);
   click();boolean lit=w.getBlockState(q).getValue(CampfireBlock.LIT);
   check(lit!=on && held().is(Items.BUCKET)==on && i.installed(held()),"lit="+lit+" held="+held());return;
  }
  BlockPos source=q.above();
  if(i==SKIMMER){
    p.getAttribute(net.minecraftforge.common.ForgeMod.BLOCK_REACH.get()).setBaseValue(3.5);
    source=q.north(2).east().above();
    p.setYRot((float)(180+Math.toDegrees(Math.atan2(1,5))));p.yRotO=p.getYRot();
    w.setBlock(q.south().above(),Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL,2),18);
  }
  int attempts=i==CISTERN?5:1;
  for(int k=0;k<attempts;k++){w.setBlock(source,Blocks.WATER.defaultBlockState(),18);p.gameMode.useItem(p,w,held(),MAIN_HAND);}
  int n=ExplorerPowers.doses(held());
  check(sameSet()&&held().is(n>0?Items.WATER_BUCKET:Items.BUCKET)&&n==(i==SKIMMER?(on?1:0):(on?4:1)),"stored="+n+", remaining source="+w.getFluidState(source).isSource());
  if(i==SKIMMER&&!on){
    p.getAttribute(net.minecraftforge.common.ForgeMod.BLOCK_REACH.get()).setBaseValue(4.5);
    p.gameMode.useItem(p,w,held(),MAIN_HAND);
    check(held().is(Items.WATER_BUCKET)&&sameSet(),"normal vanilla pickup retained disabled abilities");
  }
 }
 void creature() throws Exception {
  var pig=spawn(EntityType.PIG,q);
  if(f==Imbuement.Family.NAME_TAG)s.setHoverName(Component.literal("Maple"));
  MinecraftForge.EVENT_BUS.post(new EntityInteract(p,MAIN_HAND,pig));
  if(f==Imbuement.Family.NAME_TAG){
    pig.setCustomName(s.getHoverName());pig.tickCount=20;
    if(i==CALLSIGN)throw new UnsupportedOperationException("client");
    if(i==HOMEBOUND){w.setDayTime(12050);pig.moveTo(q.getX()+5.5,q.getY(),q.getZ()+.5,0,0);}
    else pig.setHealth(1);
    ExplorerPowers.animal(new LivingEvent.LivingTickEvent(pig));
    if(i==HOMEBOUND)check(pig.getNavigation().isDone()!=on,"return target="+pig.getNavigation().getTargetPos());
    else msg("Maple below 25%");
  }else if(f==Imbuement.Family.LEAD){
    pig.setLeashedTo(p,false);pig.tickCount=10;
    if(i==SLACK){var method=PathfinderMob.class.getDeclaredMethod("tickLeash");method.setAccessible(true);
     p.setPos(pig.getX()+12,pig.getY(),pig.getZ());method.invoke(pig);
     check(pig.isLeashed()==on,"leashed at 12="+pig.isLeashed());
     p.setPos(pig.getX()+17,pig.getY(),pig.getZ());method.invoke(pig);
     check(!pig.isLeashed(),"released at 17");}
    else if(i==HERDING){
     var second=spawn(EntityType.PIG,q.west(5));ExplorerPowers.animal(new LivingEvent.LivingTickEvent(pig));
     check(second.getNavigation().isDone()!=on,"herd target="+second.getNavigation().getTargetPos());
    }else{
     p.setPos(p.getX(),p.getY()+3,p.getZ());pig.setDeltaMovement(0,-.65,0);pig.fallDistance=5;
     ExplorerPowers.animal(new LivingEvent.LivingTickEvent(pig));check(pig.getDeltaMovement().y==(on?-.1:-.65)&&pig.fallDistance==(on?0:5),"fall="+pig.getDeltaMovement().y+" dist="+pig.fallDistance);
    }
  }else{
   pig.equipSaddle(null);p.startRiding(pig,true);hold(ItemStack.EMPTY);
   if(i==CANTER){
    var a=pig.getAttribute(Attributes.MOVEMENT_SPEED);double before=a.getValue();pig.setDeltaMovement(.2,0,0);pig.setOnGround(true);pig.yo=pig.getY();
    for(int k=0;k<80;k++)ExplorerPowers.animal(new LivingEvent.LivingTickEvent(pig));
    double ratio=a.getValue()/before;check(Math.abs(ratio-(on?1.15:1))<.0001,"speed ratio="+ratio);
    pig.setDeltaMovement(Vec3.ZERO);ExplorerPowers.animal(new LivingEvent.LivingTickEvent(pig));check(a.getValue()==before,"stopped");
   }else if(i==WHISTLE){
    p.stopRiding();p.setPos(q.getX()+.5,q.getY(),q.getZ()+6.5);ExplorerPowers.whistle(p);check(!pig.getNavigation().isDone()==on,"whistle destination="+pig.getNavigation().getTargetPos());
   }else dismount(pig);
  }
 }
 void dismount(Entity a){
   var before=p.blockPosition();w.setBlock(before,Blocks.FIRE.defaultBlockState(),18);
   p.stopRiding();p.setPos(q.getX()+.5,q.getY()+6,q.getZ()+.5);tick(1);
   check((p.getY()<q.getY()+5)==on && !w.getBlockState(p.blockPosition()).is(Blocks.FIRE),"landing="+p.blockPosition().toShortString());
 }
 void adventure(){
  if(f==Imbuement.Family.FIREWORK_ROCKET){
   if(i==LIFT)p.startFallFlying();
   var rocket=i==LIFT?new FireworkRocketEntity(w,s,p):new FireworkRocketEntity(w,p,p.getX(),p.getY(),p.getZ(),s);w.addFreshEntity(rocket);
   if(i==LIFT)check(Math.abs(p.getDeltaMovement().y-(on?.42:0))<.001,"vertical impulse="+p.getDeltaMovement().y);
   else{
    rocket.setPos(p.getX(),p.getY()+7,p.getZ());for(int zt=0;zt<42&&!rocket.isRemoved();zt++)rocket.tick();
    int ticks=i==STARFALL?400:300;long lights=updates("guide_light").stream().filter(t->t.getInt("Ticks")==ticks).count();
    check(lights==(on?(i==STARFALL?5:6):0),"lights "+ticks+" ticks="+lights);
   }
   return;
  }
  var wolf=spawn(EntityType.WOLF,q.east(3));wolf.tame(p);wolf.setInSittingPose(false);wolf.setHealth(5);
  var z=spawn(EntityType.ZOMBIE,q);
  if(f==Imbuement.Family.TOTEM_OF_UNDYING){
   if(i==SANCTUARY)w.setBlock(p.blockPosition(),Blocks.FIRE.defaultBlockState(),18);
   Powers.set(p,ServerPlayer.class,"f_8921_",0);p.hurt(w.damageSources().generic(),100);
   check(p.isAlive()&&held().isEmpty(),"totem consumed");
   tick(1);
   if(i==SANCTUARY)check((!p.blockPosition().equals(q.south(3)))==on,"safe place="+p.blockPosition().toShortString());
   if(i==RALLY)check(wolf.getHealth()==(on?9:5),"ally health="+wolf.getHealth());
   if(i==RECKONING){var slow=z.getEffect(MobEffects.MOVEMENT_SLOWDOWN);check(on?slow!=null&&slow.getDuration()==80:slow==null,"slow="+slow);}
  }else{
   p.startUsingItem(MAIN_HAND);tick(5);
   if(i==MUSTER)check(wolf.getNavigation().isDone()!=on,"wolf target="+wolf.getNavigation().getTargetPos());
   if(i==SCATTER)check(Math.abs(z.getDeltaMovement().z-(on?-1.2:0))<.01,"push="+z.getDeltaMovement());
   if(i==ECHO)check(particles()==(on?20:0),"ring packets="+particles());
  }
 }

}

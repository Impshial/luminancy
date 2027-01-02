package dev.luminancy;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.FluidStack;

/** Dedicated Forge fixture. Run on the server thread in an empty test world.
 * Players stand on a platform at origin, with 32 blocks clear to the east. */
public final class WildlifeChecks {
  static void check(boolean ok,String what){
    if(!ok)throw new AssertionError(what);
  }
  static void pass(String what){System.out.println("QA_PASS "+what);}
  static final InteractionHand HAND=InteractionHand.MAIN_HAND;
  record Line(OpticDevice emitter,PlatformSample sample,OpticDevice collector,Optics.Color color){}
  static OpticDevice device(ServerLevel l,BlockPos p,Optics.Kind k){
    l.setBlockAndUpdate(p.below(),Optics.PLATFORM.get().defaultBlockState());
    l.setBlockAndUpdate(p,Optics.DEVICES.get(k).get().defaultBlockState());
    return (OpticDevice)l.getBlockEntity(p);
  }
  static void wildWisps(ServerPlayer p) {
    var l=p.serverLevel();
    var area=p.getBoundingBox().inflate(100);
    check(WildSpawns.tryGroup(l,p,Wildlife.BROOD.get())==0,"free Brood spawn");
    int count=0;
    for(int i=0;i<60&&count<4;i++)count+=WildSpawns.tryGroup(l,p,Wildlife.WISP.get());
    check(count==4&&WildSpawns.tryGroup(l,p,Wildlife.WISP.get())==0,"Wisp cap "+count);
    for(var w:l.getEntitiesOfClass(Wisp.class,area)){
      check(w.color()!=Optics.Color.WHITE&&w.distanceTo(p)>24&&l.noCollision(w),"Wisp placement");
      w.discard();
    }
    pass("Natural Wisp placement, cap, colors and no independent Brood spawns");
  }
  static void recipes(ServerLevel l){
    for(var id:List.of("nether_web","sample_jar","ender_gel_block","cooked_venison_from_smelting","cooked_venison_from_smoking","cooked_venison_from_campfire_cooking")){
      var recipe=l.getRecipeManager().byKey(Luminancy.id(id)).orElseThrow();
      var output=recipe.getResultItem(l.registryAccess());
      check(output.getCount()==1&&net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(output.getItem()).getPath().equals(id.split("_from_")[0]),id);
    }
    for(var input:List.of(Items.APPLE,Wildlife.ANTLER.get())){
      var s=new ItemStack(input);var recipe=PedestalInfusion.forInput(s);
      for(int i=0;i<149;i++)s=recipe.payThird(s);
      check(recipe.paid(s)==149&&recipe.paid(PedestalInfusion.departing(s))==0,"partial");
      check(PedestalInfusion.isOutput(recipe.payThird(s)),"infusion");
    }
    check(SpectraProfiles.lookup(new ItemStack(Wildlife.GEL.get())).equals(Map.of(Optics.Color.BLUE,432)),"gel profile");
    pass("Recipes, Gel analysis and Infuser interruption");
  }
  static List<Line> start(ServerPlayer p,BlockPos origin){
    var l=p.serverLevel();
    recipes(l);
    var lines=new ArrayList<Line>();
    var invalid=new ItemStack(Wildlife.JAR.get());
    invalid.getOrCreateTagElement("CaptiveWisp").putString("Color","white");
    check(SpectraProfiles.lookup(invalid).isEmpty()&&!SampleJar.valid(l,invalid),"bad jar");
    for(var color:Optics.Color.values()){
      if(color==Optics.Color.WHITE)continue;
      var w=Wildlife.WISP.get().create(l);
      w.color(color);w.setPos(p.position().add(0,1,-2));w.setCustomName(net.minecraft.network.chat.Component.literal("Star"));
      check(l.addFreshEntity(w)&&w.getHealth()==1&&!SoulStore.eligible(p,w)&&!w.canCapture(),"wisp");
      var jar=new ItemStack(Wildlife.JAR.get());p.setItemInHand(HAND,jar);
      check(SampleJar.fill(p,HAND,w)&&w.isRemoved(),"fill");
      var copy=ItemStack.of(p.getItemInHand(HAND).save(new CompoundTag()));
      p.setItemInHand(HAND,copy);
      var at=origin.north(2).above();
      var click=new BlockHitResult(Vec3.atCenterOf(at),Direction.UP,at,false);
      check(copy.getItem().onItemUseFirst(copy,new UseOnContext(p,HAND,click)).consumesAction(),"release");
      var freed=(Wisp)l.getEntity(w.getUUID());
      check(freed!=null&&freed.color()==color&&freed.getName().getString().equals("Star"),"identity");
      check(SampleJar.fill(p,HAND,freed),"recapture");
      var occupied=p.getItemInHand(HAND);
      var extra=Wildlife.WISP.get().create(l);
      extra.setPos(Vec3.atCenterOf(at));l.addFreshEntity(extra);
      check(!SampleJar.fill(p,HAND,extra)&&extra.isAlive()&&SampleJar.valid(l,occupied),"occupied jar");
      l.setBlockAndUpdate(at.above(),Blocks.STONE.defaultBlockState());
      check(occupied.getItem().onItemUseFirst(occupied,new UseOnContext(p,HAND,click))==net.minecraft.world.InteractionResult.FAIL
          &&SampleJar.valid(l,occupied),"blocked release");
      l.removeBlock(at.above(),false);extra.discard();
      var stack=p.getItemInHand(HAND);
      check(SpectraProfiles.lookup(stack).equals(Map.of(color,250)),"profile");
      var base=origin.offset(5+3*color.ordinal(),1,-1);
      var emitter=device(l,base,Optics.Kind.RESONATOR);
      var collector=device(l,base.north(6),Optics.Kind.SPECTRA_COLLECTOR);
      var pos=base.north(3).below();
      l.setBlockAndUpdate(pos,Optics.PLATFORM.get().defaultBlockState());
      var sample=(PlatformSample)l.getBlockEntity(pos);
      var io=sample.getCapability(ForgeCapabilities.ITEM_HANDLER).orElseThrow(AssertionError::new);
      check(io.insertItem(0,stack,false).isEmpty(),"automation");
      p.setItemInHand(HAND,ItemStack.EMPTY);
      var nbt=emitter.saveWithoutMetadata();nbt.putUUID("Operator",p.getUUID());emitter.load(nbt);
      emitter.tank.setFluid(new FluidStack(Luminall.SOURCE.get(),300));
      check(!ExtractionCycles.start(emitter,l,p.getUUID())&&SampleJar.valid(l,stack),"no lens");
      emitter.parts.setStackInSlot(0,new ItemStack(Optics.LENSES.get(Optics.Color.WHITE).get()));
      check(BeamTrace.solve(emitter,true).gains.size()==1&&SampleJar.valid(l,stack),"preview");
      emitter.checkPower();l.setBlockAndUpdate(base.south(),Blocks.REDSTONE_BLOCK.defaultBlockState());emitter.checkPower();
      check(ExtractionCycles.locked(l,pos)&&sample.stack().is(Wildlife.JAR.get())&&!SampleJar.occupied(sample.stack()),"commit");
      check(!io.insertItem(0,new ItemStack(Items.APPLE),false).isEmpty()&&io.extractItem(0,1,false).isEmpty(),"locked automation");
      check(!SampleJar.valid(l,stack)&&emitter.tank.getFluidAmount()==200&&!ExtractionCycles.start(emitter,l,p.getUUID()),"duplicate");
      lines.add(new Line(emitter,sample,collector,color));
    }
    pass("All seven Wisp identities, capture, save, release, recapture, projection, automation and concurrent powered starts");
    return lines;
  }
  static void finish(ServerPlayer p,List<Line> lines){
    var l=p.serverLevel();
    for(var line:lines){
      var content=line.collector.contents();
      check(content.color()==line.color&&content.units()==250,"collection "+content);
      check(!ExtractionCycles.locked(l,line.sample.getBlockPos())&&!ExtractionCycles.start(line.emitter,l,p.getUUID()),"empty pulse");
      check(line.emitter.tank.getFluidAmount()==200&&line.sample.take().is(Wildlife.JAR.get()),"reuse");
    }
    pass("7 x 250 SU, 100 mB per lane, seven recovered jars and zero repeat payouts");
  }
  static void binder(ServerPlayer p,BlockPos origin){
    var l=p.serverLevel();
    for(var type:List.of(Wildlife.DEER.get(),Wildlife.MARE.get(),Wildlife.WIDOW.get(),Wildlife.CUBE.get(),Wildlife.JELLY.get(),
        Wildlife.BROOD.get(),Wildlife.RAY.get(),Wildlife.NEST.get())){
      var m=(Mob)type.create(l);
      m.setPos(p.position().add(0,0,-2));
      if(m instanceof Lumiray ray)ray.size(0,true);
      if(m instanceof EnderCube c)c.size(0,true);
      if(m instanceof Nethermare h)h.equipSaddle(null);
      if(m instanceof Lumideer d)d.buck(true);
      m.setHealth(m.getMaxHealth()*.5f);float hp=m.getHealth();
      var id=m.getUUID();
      check(l.addFreshEntity(m),"add "+type);
      p.setItemInHand(HAND,new ItemStack(Luminancy.SOUL_VESSEL.get()));
      check(SoulStore.capture(p,HAND,m).consumesAction(),"capture "+type);
      var s=p.getItemInHand(HAND);
      check(SoulVessel.liveCapture(l,s),"stored "+type);
      BlockPos dest=origin.east(5).above(m instanceof EnderJelly?20:m instanceof Nest?4:0);
      if(m instanceof Nest||m instanceof Lumiray)
        check(!SoulStore.release(l,dest,s,p,HAND,null).consumesAction()&&SoulVessel.liveCapture(l,s),"invalid space "+type);
      if(m instanceof Nest)l.setBlockAndUpdate(dest.above(),Blocks.STONE.defaultBlockState());
      if(m instanceof Lumiray)for(var q:BlockPos.betweenClosed(dest.offset(-2,0,-2),dest.offset(2,1,2)))l.setBlock(q,Blocks.WATER.defaultBlockState(),2);
      check(SoulStore.release(l,dest,s,p,HAND,null).consumesAction(),"release "+type);
      var back=(Mob)l.getEntity(id);
      check(back!=null&&back.getHealth()==hp&&back.getType()==type&&(! (back instanceof Nethermare horse)||horse.isSaddled()),"restore "+type);
      back.discard();
      if(m instanceof Lumiray)for(var q:BlockPos.betweenClosed(dest.offset(-2,0,-2),dest.offset(2,1,2)))l.setBlock(q,Blocks.AIR.defaultBlockState(),2);
      if(m instanceof Nest)l.removeBlock(dest.above(),false);
    }
    pass("Binder round trips for all eight eligible types with identity, health, saddle and special placement checks");
  }
  static void mechanics(ServerPlayer p,BlockPos origin){
    var l=p.serverLevel();
    var rng=l.random;
    var deer=Wildlife.DEER.get().create(l);deer.buck(true);deer.setPos(p.position().add(0,0,-2));l.addFreshEntity(deer);
    p.setItemInHand(HAND,new ItemStack(Items.SHEARS));
    check(deer.mobInteract(p,HAND).consumesAction()&&deer.rack()==0&&!deer.mobInteract(p,HAND).consumesAction(),"one harvest");
    var data=deer.saveWithoutId(new CompoundTag());
    for(int i=0;i<4;i++){
      data.putLong("Clipped",l.getGameTime()-i*24000L);
      if(data.getLong("Clipped")<0){
        // A new world's timestamp cannot represent a negative harvest day.
        long now=l.getGameTime();l.getServer().getWorldData().overworldData().setGameTime(now+72000);data.putLong("Clipped",l.getGameTime()-i*24000L);
      }
      deer.readAdditionalSaveData(data);check(deer.rack()==i,"day "+i);
    }
    var doe=Wildlife.DEER.get().create(l);doe.buck(false);
    deer.setInLove(p);doe.setInLove(p);check(deer.canMate(doe),"pair");doe.buck(true);check(!deer.canMate(doe),"same sex");
    deer.setAge(-100);check(deer.rack()==-1&&!deer.isFood(new ItemStack(Wildlife.APPLE.get())),"fawn");
    deer.discard();
    var mare=Wildlife.MARE.get().create(l);
    check(mare.fireImmune()&&mare.getBreedOffspring(l,Wildlife.MARE.get().create(l)) instanceof Nethermare,"foal");
    var spider=Wildlife.WIDOW.get().create(l);check(spider.fireImmune()&&spider.getMaxHealth()==16,"widow");
    var target=EntityType.COW.create(l);target.setPos(p.position().add(0,0,-2));l.addFreshEntity(target);
    check(spider.doHurtTarget(target)&&target.getHealth()==4&&target.isOnFire(),"bite");
    target.discard();
    pass("Buck shearing, three regrowth stages, mating, fawn restrictions, foal, Widow bite and fire");
    var at=origin.west(9);
    var gel=Wildlife.GEL.get();
    var animal=EntityType.COW.create(l);
    animal.setPos(Vec3.atBottomCenterOf(at));l.addFreshEntity(animal);
    gel.fallOn(l,gel.defaultBlockState(),at.below(),animal,5);
    check(animal.getY()==at.getY()+5,"gel lift");
    animal.setPos(Vec3.atBottomCenterOf(at));gel.fallOn(l,gel.defaultBlockState(),at.below(),animal,5);
    check(animal.getY()==at.getY(),"gel loop");
    l.setBlockAndUpdate(at.above(3),Blocks.STONE.defaultBlockState());
    gel.fallOn(l,gel.defaultBlockState(),at.below(),animal,5);
    check(animal.getY()==at.getY(),"gel roof");
    l.removeBlock(at.above(3),false);
    var bus=net.minecraftforge.common.MinecraftForge.EVENT_BUS;
    java.util.function.Consumer<net.minecraftforge.event.entity.EntityTeleportEvent> veto=e->{
      if(e.getEntity()==animal)e.setCanceled(true);
    };
    bus.addListener(net.minecraftforge.eventbus.api.EventPriority.HIGH,false,
        net.minecraftforge.event.entity.EntityTeleportEvent.class,veto);
    try {
      gel.fallOn(l,gel.defaultBlockState(),at.below(),animal,5);
      check(animal.getY()==at.getY(),"gel teleport veto");
    } finally {
      bus.unregister(veto);
      animal.discard();
    }
    var c=Wildlife.CUBE.get().create(l);c.size(2,true);c.setPos(Vec3.atBottomCenterOf(at));l.addFreshEntity(c);
    check(c.blink()&&c.echoTime()==l.getGameTime()&&c.position().distanceTo(c.echo())<=16,"blink");
    c.hurt(l.damageSources().genericKill(),100);
    var medium=l.getEntitiesOfClass(EnderCube.class,new AABB(at).inflate(32),e->e.size()==1);
    check(medium.size()>=2&&medium.size()<=4,"medium split "+medium.size());
    for(var child:medium)child.hurt(l.damageSources().genericKill(),100);
    var small=l.getEntitiesOfClass(EnderCube.class,new AABB(at).inflate(42),e->e.size()==0);
    check(small.size()>=medium.size()*2&&small.size()<=medium.size()*4,"small split");
    small.forEach(Entity::discard);
    var jelly=Wildlife.JELLY.get().create(l);jelly.size(1,true);
    jelly.setPos(Vec3.atCenterOf(at.above(14)));l.addFreshEntity(jelly);
    var near=EntityType.CHICKEN.create(l);near.setPos(jelly.position().add(jelly.strand(2,.55,l.getGameTime())));l.addFreshEntity(near);
    var center=EntityType.CHICKEN.create(l);center.setPos(jelly.position().add(0,-2,0));l.addFreshEntity(center);
    jelly.tickCount=4;jelly.customServerAiStep();
    var lev=net.minecraft.world.effect.MobEffects.LEVITATION;
    check(near.hasEffect(lev)&&near.getEffect(lev).getDuration()==100&&!center.hasEffect(lev),"tentacle");
    var old=jelly.position();jelly.hurt(l.damageSources().generic(),1);
    var distance=old.distanceTo(jelly.position());check(distance>15.999&&distance<=32.001,"retreat "+distance);
    jelly.discard();near.discard();center.discard();
    pass("Gel lift, return and roof, Cube Echo and both splits, Jelly gaps, five-second contact and retreat");
    p.setGameMode(GameType.SURVIVAL);
    var n=Wildlife.NEST.get().create(l);var anchor=origin.north(6).above(5);
    l.setBlockAndUpdate(anchor,Blocks.STONE.defaultBlockState());
    n.setPos(anchor.getX()+.5,anchor.getY()-2.5,anchor.getZ()+.5);l.addFreshEntity(n);n.natural();
    var colonies=Colony.of(l);
    check(!colonies.spaced(anchor.east(63))&&colonies.spaced(anchor.east(64)),"spacing");
    n.tickCount=1;n.tick();
    check(n.phase()==1&&n.saveWithoutId(new CompoundTag()).getLong("Next")==l.getGameTime()+60,"warning");
    n.hurt(l.damageSources().generic(),8);check(n.getHealth()==98,"shell");
    l.getServer().getWorldData().overworldData().setGameTime(l.getGameTime()+60);n.tickCount=6;n.tick();
    check(n.phase()==3&&colonies.count(n.getUUID())==4,"opening");
    n.invulnerableTime=0;n.hurt(l.damageSources().generic(),8);check(n.getHealth()==90,"membrane");
    l.getServer().getWorldData().overworldData().setGameTime(l.getGameTime()+100);n.tickCount=11;n.tick();check(colonies.count(n.getUUID())==6,"wave");
    n.invulnerableTime=0;n.hurt(l.damageSources().genericKill(),1000);
    check(colonies.count(n.getUUID())==12,"death burst");
    for(var child:l.getEntitiesOfClass(Brood.class,new AABB(anchor).inflate(6)))child.discard();
    check(colonies.count(n.getUUID())==0,"cleanup");
    n.discard();l.removeBlock(anchor,false);
    p.setGameMode(GameType.CREATIVE);
    pass("Cross-border Nest spacing, warning, opening, closed and open damage, second wave, death cap and Brood cleanup");
  }
}

package dev.luminancy;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.*;
import net.minecraft.network.protocol.game.*;
import net.minecraft.world.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.piston.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.*;
import net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock;
import net.minecraftforge.event.level.SleepFinishedTimeEvent;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.*;

public final class EnvironmentCases extends EffectCase {
 private void time(int tick){ ((ServerLevelData)w.getLevelData()).setGameTime(12000+tick); }
 private void day(long t){w.setDayTime(t);w.updateSkyBrightness();}
 private BlockState state(){return w.getBlockState(q);}
 private void env(int tick){ time(tick); EnvironmentPowers.tick(w,q,state(),s); }
 private void circuit(int tick){ time(tick); CircuitPowers.tick(w,q,state(),s); }
 private void put(BlockPos at,Block b){ w.setBlock(at,b.defaultBlockState(),18); }
 private void move(BlockPos at){p.moveTo(at.getX()+.5,at.getY(),at.getZ()+.5,180,0);}
 private <T extends Entity>T mob(EntityType<T> type,BlockPos pos){
   T a=type.create(w);a.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,0,0);
   if(!w.addFreshEntity(a))throw new AssertionError("entity setup "+type);return a;
 }
 private RightClickBlock click(BlockPos pos,Direction dir){
   return new RightClickBlock(p,InteractionHand.MAIN_HAND,pos,new BlockHitResult(pos.getCenter(),dir,pos,false));
 }
 private void setup(BlockPos pos,Direction dir){
   p.setShiftKeyDown(true);CircuitPowers.setup(click(pos,dir));p.setShiftKeyDown(false);
 }
 private String messages(){
   var list=new ArrayList<String>();
   for(var a:packets)if(a instanceof ClientboundSystemChatPacket msg)list.add(msg.content().getString());
   return String.join(", ",list);
 }
 private long sparks(){
   return packets.stream().filter(a->a instanceof ClientboundLevelParticlesPacket msg&&msg.getParticle().getType()==ParticleTypes.ELECTRIC_SPARK).count();
 }
 private List<BlockPos> updates(String kind,int duration){
   List<BlockPos> positions=new ArrayList<>();
   for(var a:packets)if(a instanceof ClientboundCustomPayloadPacket msg){
     var buf=msg.getData();
     try{if(buf.readableBytes()>0 && buf.readVarInt()==19 && buf.readUtf().equals(kind)){
       var n=buf.readNbt();if(n.getInt("Ticks")==duration)positions.add(BlockPos.of(n.getLong("Position")));
     }} finally{buf.release();}
   }
   return positions;
 }
 @Override public void test() throws Exception{
   var original=w.getGameTime();var sun=w.getDayTime();
   try{
     time(0);day(6000);
     switch(f){
       case BEACON -> beacon();
       case LANTERN -> lantern();
       case DOOR,TRAPDOOR,FENCE_GATE -> passage();
       case BED -> bed();
       case BELL -> bell();
       case CONDUIT -> conduit();
       case RESPAWN_ANCHOR -> anchor();
       case TORCH,CANDLE -> flames();
       case DISPENSER,DROPPER -> dispenser();
       case PISTON,STICKY_PISTON -> piston();
       case OBSERVER -> observer();
       case REDSTONE_LAMP -> lamp();
       case DAYLIGHT_DETECTOR -> daylight();
       case PRESSURE_PLATE -> plate();
       case BUTTON,LEVER -> controls();
       default -> throw new AssertionError(f);
     }
   }finally{((ServerLevelData)w.getLevelData()).setGameTime(original);day(sun);}
 }
 private void beacon(){
   place();
   var b=(BeaconBlockEntity)w.getBlockEntity(q);
   for(int y=1;y<=4;y++)for(int x=-y;x<=y;x++)for(int z=-y;z<=y;z++)put(q.offset(x,-y,z),Blocks.IRON_BLOCK);
   for(int k=0;k<3;k++)BeaconBlockEntity.tick(w,q,state(),b);
   var menu=(BeaconMenu)b.createMenu(2,p.getInventory(),p);
   if(menu.getLevels()!=4||b.getBeamSections().isEmpty())throw new AssertionError("pyramid "+menu.getLevels()+" beam "+b.getBeamSections().size());
   menu.getSlot(0).set(new ItemStack(Items.EMERALD));
   menu.updateEffects(Optional.of(MobEffects.MOVEMENT_SPEED),Optional.empty());env(0);
   switch(i){
     case HARMONICS -> {
       put(q.east(),Blocks.REDSTONE_BLOCK);
       menu.getSlot(0).set(new ItemStack(Items.EMERALD));
       menu.updateEffects(Optional.of(MobEffects.DIG_SPEED),Optional.empty());env(1);
       var primary=menu.getPrimaryEffect();put(q.east(),Blocks.AIR);env(2);var back=menu.getPrimaryEffect();
       check(!menu.hasPayment()&&primary==MobEffects.DIG_SPEED&&back==(on?MobEffects.MOVEMENT_SPEED:MobEffects.DIG_SPEED),
           "paid beacon "+primary.getDescriptionId()+" -> "+back.getDescriptionId());
     }
     case BOUNDARY -> {
       p.setShiftKeyDown(true);packets.clear();env(20);
       var points=updates("outline",160);int r=all?62:50;
       check(points.size()==(on?32:0)&&points.contains(q.east(r))==on,"range "+messages()+" outline="+points.size());
     }
     case LONG_REACH -> {
       p.removeEffect(MobEffects.MOVEMENT_SPEED);
       try{move(q.east(56));env(80);var speed=p.getEffect(MobEffects.MOVEMENT_SPEED);
         check(on?speed!=null&&speed.getDuration()==340:speed==null,"speed at 56 blocks="+speed);
       }finally{move(q.south(3));}
     }
     case RESURGENCE -> {
       p.addEffect(new MobEffectInstance(MobEffects.POISON,300));
       for(int t=20;t<=180;t+=20)env(t);
       boolean early=p.hasEffect(MobEffects.POISON);env(200);
       check(early&&p.hasEffect(MobEffects.POISON)!=on,"poison at 180/200="+early+"/"+p.hasEffect(MobEffects.POISON));
     }
     default -> throw new AssertionError(i);
   }
 }
 private void lantern(){
   place();
   switch(i){
     case DUSK_LIGHT -> {
       circuit(0);int noon=state().getLightEmission(w,q);day(18000);circuit(8);int night=state().getLightEmission(w,q);
       check(noon==(on?0:15)&&night==15,"light noon/night="+noon+"/"+night+" sky="+w.getBrightness(LightLayer.SKY,q));
     }
     case WATCHLIGHT -> {
       var z=mob(EntityType.ZOMBIE,q.east(4));circuit(0);int a=w.getSignal(q,Direction.DOWN);
       put(q.east(2),Blocks.STONE);put(q.east(2).above(),Blocks.STONE);circuit(8);int b=w.getSignal(q,Direction.DOWN);
       check(a==(on?15:0)&&b==0,"signal exposed/hidden="+a+"/"+b);
     }
     case FAR_GLOW -> {
       day(18000);put(q.east(),Blocks.STONE);packets.clear();circuit(0);
       var lights=updates("guide_light",10);
       check(lights.size()==(on?3:0)&&!lights.contains(q.east(4))&&lights.contains(q.north(4))==on,"open flare count="+lights.size()+" blocked="+lights.contains(q.east(4)));
     }
     default -> throw new AssertionError(i);
   }
 }
 private void passage(){
   var base=Block.byItem(s.getItem()).defaultBlockState().setValue(HORIZONTAL_FACING,Direction.NORTH);
   boolean door=f==Imbuement.Family.DOOR;
   if(door)base=base.setValue(DoorBlock.HALF,DoubleBlockHalf.LOWER).setValue(DoorBlock.HINGE,DoorHingeSide.LEFT);
   place(base);
   if(door)w.setBlock(q.above(),base.setValue(DoorBlock.HALF,DoubleBlockHalf.UPPER),18);
   if(i==Imbuement.THRESHOLD){
     var owner=click(q,Direction.NORTH);EnvironmentPowers.door(owner);
     s.getOrCreateTag().putUUID("luminancy:placer",UUID.randomUUID());
     var stranger=click(q.above(),Direction.NORTH);EnvironmentPowers.door(stranger);
     check(!owner.isCanceled()&&stranger.isCanceled()==on,"blocked owner/stranger="+owner.isCanceled()+"/"+stranger.isCanceled());return;
   }
   if(i==Imbuement.PAIRED_OPENING){
     var second=door?base.setValue(DoorBlock.HINGE,DoorHingeSide.RIGHT):base;
     w.setBlock(q.east(),second,18);
     if(door)w.setBlock(q.east().above(),second.setValue(DoorBlock.HALF,DoubleBlockHalf.UPPER),18);
   }
   if(i==Imbuement.SOFT_DROP){move(q.above());p.setDeltaMovement(0,-.1,0);}
   var cow=i==Imbuement.STOCK_GUARD?mob(EntityType.COW,q):null;
   state().use(w,p,InteractionHand.MAIN_HAND,click(q,Direction.SOUTH).getHitVec());env(0);
   if(!state().getValue(OPEN))throw new AssertionError("door failed to open");
   switch(i){
     case PAIRED_OPENING -> {
       boolean open=w.getBlockState(q.east()).getValue(OPEN);
       state().use(w,p,InteractionHand.MAIN_HAND,click(q,Direction.SOUTH).getHitVec());env(1);
       check(open==on&&!w.getBlockState(q.east()).getValue(OPEN),"paired open/close="+open+"/"+w.getBlockState(q.east()).getValue(OPEN));
     }
     case SELF_CLOSING -> {
       for(int t=1;t<59;t++)env(t);boolean before=state().getValue(OPEN);env(59);
       check(before&&state().getValue(OPEN)!=on,"open after 59/60 ticks="+before+"/"+state().getValue(OPEN));
     }
     case SOFT_DROP -> {
       var effect=p.getEffect(MobEffects.SLOW_FALLING);check(on?effect!=null&&effect.getDuration()==60:effect==null,"slow falling="+effect);
     }
     case STOCK_GUARD -> check(Math.abs(Math.abs(cow.getDeltaMovement().z)-(on?.22:0))<.001,"cow motion="+cow.getDeltaMovement());
     default -> throw new AssertionError(i);
   }
 }
 private void bed(){
   var foot=Block.byItem(s.getItem()).defaultBlockState().setValue(BedBlock.PART,BedPart.FOOT).setValue(HORIZONTAL_FACING,Direction.NORTH);
   place(foot);w.setBlock(q.north(),foot.setValue(BedBlock.PART,BedPart.HEAD),18);day(18000);
   switch(i){
     case NIGHT_WATCH -> {
       var monster=mob(EntityType.ZOMBIE,q.south(3).east(3));packets.clear();
       EnvironmentPowers.watch(new PlayerSleepInBedEvent(p,Optional.of(q.north())));
       check(messages().contains("east 3 m")==on&&updates("outline",100).contains(monster.blockPosition())==on,"bearing="+messages()+" marked="+updates("outline",100).size());
     }
     case RESTFUL_SLEEP -> {
       p.startSleeping(q.north());
       try{p.setHealth(10);p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,120));
         EnvironmentPowers.sleep(new SleepFinishedTimeEvent(w,24000,18000));
         check(p.getHealth()==(on?14:10)&&p.hasEffect(MobEffects.WEAKNESS)!=on,"after dawn HP="+p.getHealth()+" weakness="+p.hasEffect(MobEffects.WEAKNESS));
       }finally{p.stopSleeping();}
     }
     case BEDSIDE_CACHE -> {
       put(q.east(),Blocks.CHEST);var chest=(Container)w.getBlockEntity(q.east());chest.setItem(2,new ItemStack(Items.IRON_HELMET));
       p.setShiftKeyDown(true);EnvironmentPowers.door(click(q,Direction.UP));p.setShiftKeyDown(false);
       p.setRespawnPosition(w.dimension(),q.north(),0,false,false);
       EnvironmentPowers.spawn(new PlayerEvent.PlayerRespawnEvent(p,false));
       check(p.getItemBySlot(EquipmentSlot.HEAD).is(Items.IRON_HELMET)==on&&chest.getItem(2).isEmpty()==on,
           "equipped="+p.getItemBySlot(EquipmentSlot.HEAD)+" remaining="+chest.getItem(2));
     }
     default -> throw new AssertionError(i);
   }
 }
 private void bell(){
   place();var bell=(BellBlockEntity)w.getBlockEntity(q);
   var villager=mob(EntityType.VILLAGER,q.east(5));villager.setOnGround(true);
   var raider=mob(EntityType.PILLAGER,q.west(4));raider.setTarget(p);
   packets.clear();bell.onHit(Direction.NORTH);
   switch(i){
     case ROLL_CALL -> check(messages().contains("Villagers outside 1")==on,"roll call="+messages());
     case RALLY_POINT -> {
       boolean first=villager.getNavigation().isDone();time(20);bell.onHit(Direction.NORTH);
       var path=villager.getNavigation().getPath();
       check(first&&(on?path!=null&&path.getTarget().distSqr(q)<=1:path==null),"first idle="+first+" target="+(path==null?"none":path.getTarget()));
     }
     case REPULSE -> check((raider.getTarget()==null)==on&&(raider.getDeltaMovement().x<-.9)==on,"raider velocity="+raider.getDeltaMovement()+" interrupted="+(raider.getTarget()==null));
     default -> throw new AssertionError(i);
   }
 }
 private void wet(Entity entity,BlockPos where){
   put(where,Blocks.WATER);put(where.above(),Blocks.WATER);
   entity.baseTick();entity.baseTick();
 }
 private void conduit(){
   for(var offset:BlockPos.betweenClosed(-2,-2,-2,2,2,2)){
     int x=Math.abs(offset.getX()),y=Math.abs(offset.getY()),z=Math.abs(offset.getZ());
     if(Math.max(x,Math.max(y,z))<=1)put(q.offset(offset),Blocks.WATER);
     else if(x*y*z==0)put(q.offset(offset),Blocks.PRISMARINE);
   }
   place(Blocks.CONDUIT.defaultBlockState().setValue(WATERLOGGED,true));
   var b=(ConduitBlockEntity)w.getBlockEntity(q);
   if(i==Imbuement.DEPTH_FINDER)put(q.east(2),Blocks.AIR);
   ConduitBlockEntity.serverTick(w,q,state(),b);
   if(!b.isActive())throw new AssertionError("conduit not active");
   var loc=i==Imbuement.TIDAL_REACH?q.east(104):q.south(3);
   try{
     for(int cx=-1;cx<=1;cx++)for(int cz=-1;cz<=1;cz++)w.getChunkAt(loc.offset(cx*16,0,cz*16));move(loc);wet(p,loc);p.removeEffect(MobEffects.CONDUIT_POWER);
     switch(i){
       case DEPTH_FINDER -> {
         p.setShiftKeyDown(true);packets.clear();env(0);
         check(messages().contains("Conduit 41/42")==on&&updates("outline",100).contains(q.east(2))==on,
             "frame="+messages()+" outlines="+updates("outline",100).size());
       }
       case TIDAL_REACH -> {
         env(0);var effect=p.getEffect(MobEffects.CONDUIT_POWER);
         check(p.isInWater()&&(on?effect!=null&&effect.getDuration()==260:effect==null),"swimming="+p.isInWater()+" at 104 blocks="+effect);
       }
       case SHOAL_WARD -> {
         var a=mob(EntityType.DROWNED,q.south(6));wet(a,q.south(6));a.setDeltaMovement(Vec3.ZERO);env(0);
         check(a.isInWater()&&Math.abs(a.getDeltaMovement().z-(on?.8:0))<.01,"drowned velocity="+a.getDeltaMovement());
       }
       case MENDING_CURRENT -> {
         p.setHealth(10);p.tickCount=300;env(0);
         check(p.isUnderWater()&&p.getHealth()==(on?12:10),"submerged="+p.isUnderWater()+" hp 10 -> "+p.getHealth());
       }
       default -> throw new AssertionError(i);
     }
   }finally{if(i==Imbuement.TIDAL_REACH){move(q.south(3));put(loc,Blocks.AIR);put(loc.above(),Blocks.AIR);}}
 }
 private void anchor(){
   var old=w;var here=q;
   try{
     w=w.getServer().getLevel(Level.NETHER);q=new BlockPos(8,100,8);w.getChunkAt(q);
     p.setServerLevel(w);move(q.south(3));
     for(var pos:BlockPos.betweenClosed(q.offset(-4,-1,-4),q.offset(4,4,4)))
       put(pos.immutable(),pos.getY()<q.getY()?Blocks.STONE:Blocks.AIR);
     place(Blocks.RESPAWN_ANCHOR.defaultBlockState().setValue(RespawnAnchorBlock.CHARGE,2));
     p.setRespawnPosition(Level.NETHER,q,0,false,false);
     switch(i){
       case CHARGE_SIGHT -> {
         packets.clear();EnvironmentPowers.nether(new PlayerEvent.PlayerChangedDimensionEvent(p,Level.OVERWORLD,Level.NETHER));
         check(messages().contains("Anchor charges 2")==on,"anchor notice="+messages());
       }
       case REFUEL -> {
         put(q.east(),Blocks.CHEST);var c=(Container)w.getBlockEntity(q.east());c.setItem(0,new ItemStack(Items.GLOWSTONE,2));
         EnvironmentPowers.spawn(new PlayerEvent.PlayerRespawnEvent(p,false));
         int charge=state().getValue(RespawnAnchorBlock.CHARGE);
         check(charge==(on?3:2)&&c.getItem(0).getCount()==(on?1:2),"charge="+charge+" reserve="+c.getItem(0).getCount());
       }
       case SAFE_ARRIVAL -> {
         for(var pos:BlockPos.betweenClosed(q.offset(-1,0,-1),q.offset(1,3,1)))if(!pos.equals(q))put(pos.immutable(),Blocks.STONE);
         if(RespawnAnchorBlock.findStandUpPosition(EntityType.PLAYER,w,q).isPresent())throw new AssertionError("vanilla positions not blocked");
         var respawn=net.minecraft.world.entity.player.Player.findRespawnPositionAndUseSpawnBlock(w,q,0,false,false);
         int charge=state().getValue(RespawnAnchorBlock.CHARGE);
         check(respawn.isPresent()==on&&charge==(on?1:2),"fallback="+respawn+" charge="+charge);
       }
       default -> throw new AssertionError(i);
     }
   }finally{PlacedPowers.put(w,q,ItemStack.EMPTY,null);w=old;q=here;p.setServerLevel(w);move(q.south(3));}
 }
 private void flames(){
   if(f==Imbuement.Family.TORCH){
     s.getOrCreateTag().putInt("luminancy:facing",Direction.NORTH.get3DDataValue());place();
     if(i==Imbuement.TRAIL_SIGN){
       p.setYRot(90);packets.clear();env(0);
       var arrow=packets.stream().filter(a->a instanceof ClientboundLevelParticlesPacket).map(a->(ClientboundLevelParticlesPacket)a).filter(a->a.getParticle().getType()==ParticleTypes.ELECTRIC_SPARK).toList();
       check(arrow.size()==(on?7:0)&&(!on||arrow.get(5).getZ()<q.getCenter().z&&arrow.get(6).getZ()<q.getCenter().z),
           "north arrow after turning="+arrow.size()+" sparks");
     }else{
       put(q.east(),Blocks.TORCH);PlacedPowers.put(w,q.east(),s.copy(),p.getUUID());
       p.setShiftKeyDown(true);EnvironmentPowers.door(click(q,Direction.UP));
       int count=p.getInventory().countItem(Items.TORCH);
       check(w.isEmptyBlock(q)==on&&w.isEmptyBlock(q.east())==on&&count==(on?2:0),"recalled="+count+" original removed="+w.isEmptyBlock(q));
     }
     return;
   }
   place(Blocks.CANDLE.defaultBlockState().setValue(LIT,true).setValue(CANDLES,i==Imbuement.HEARTH?4:1));
   switch(i){
     case WAX_TIMER -> {
       for(int k=1;k<300;k++)circuit(k);
       int before=w.getSignal(q,Direction.DOWN);circuit(300);int pulse=w.getSignal(q,Direction.DOWN);
       for(int k=301;k<=304;k++)circuit(k);
       check(before==0&&pulse==(on?15:0)&&w.getSignal(q,Direction.DOWN)==0&&state().getValue(LIT)!=on,
           "tick 299/300 strength="+before+"/"+pulse+" lit at 304="+state().getValue(LIT));
     }
     case VIGIL -> {
       var mob=mob(EntityType.ZOMBIE,q.west(2));mob.setInvisible(true);mob.xo=mob.getX()-.3;
       packets.clear();env(4);long flashes=sparks();
       check(flashes==(on?1:0),"moving invisible zombie flicker="+flashes);
     }
     case HEARTH -> {
       p.addEffect(new MobEffectInstance(MobEffects.POISON,120));env(40);
       int left=p.getEffect(MobEffects.POISON).getDuration();check(left==(on?100:120),"poison 120 -> "+left);
     }
     default -> throw new AssertionError(i);
   }
 }
 private void dispenser(){
   place(Block.byItem(s.getItem()).defaultBlockState().setValue(FACING,Direction.NORTH));
   var b=(DispenserBlockEntity)w.getBlockEntity(q);
   b.setItem(1,new ItemStack(i==Imbuement.AIM?Items.ARROW:Items.STICK,4));
   if(i==Imbuement.SEQUENCE){
     b.setItem(7,new ItemStack(Items.CLAY_BALL,4));var expected=new ArrayList<Integer>();
     var actual=new ArrayList<Integer>();
     for(int step=0;step<6;step++){
       int seed=step+1;var random=net.minecraft.util.RandomSource.create(seed);random.nextInt(1);
       expected.add(on?(step%2==0?1:7):(random.nextInt(2)==0?7:1));
       int a=b.getItem(1).getCount(),z=b.getItem(7).getCount();
       w.random.setSeed(seed);
       state().tick(w,q,w.random);
       actual.add(b.getItem(1).getCount()==a-1?1:b.getItem(7).getCount()==z-1?7:-1);
       if(b.getItem(1).isEmpty())b.setItem(1,new ItemStack(Items.STICK,4));
       if(b.getItem(7).isEmpty())b.setItem(7,new ItemStack(Items.CLAY_BALL,4));
     }
     check(actual.equals(expected),"spent slots="+actual+" expected="+expected);return;
   }
   var target=i==Imbuement.AIM?mob(EntityType.ZOMBIE,q.north(7).east(2)):null;
   if(i==Imbuement.REARM){
     put(q.south(),Blocks.CHEST);((Container)w.getBlockEntity(q.south())).setItem(4,new ItemStack(Items.STICK,5));
   }
   state().tick(w,q,w.random);
   switch(i){
     case REARM -> {
       int left=b.getItem(1).getCount();int rear=((Container)w.getBlockEntity(q.south())).getItem(4).getCount();
       check(left==(on?4:3)&&rear==(on?4:5),"loaded/reserve="+left+"/"+rear);
     }
     case BURST -> {
       var count=new ArrayList<Integer>();for(int t:new int[]{0,3,4,7,8,12}){circuit(t);count.add(b.getItem(1).getCount());}
       check(count.equals(on?List.of(3,3,2,2,1,1):List.of(3,3,3,3,3,3)),"stock at t0/3/4/7/8/12="+count);
     }
     case AIM -> {
       var shot=w.getEntitiesOfClass(AbstractArrow.class,new AABB(q).inflate(2)).get(0);
       double score=shot.getDeltaMovement().normalize().dot(target.getEyePosition().subtract(shot.position()).normalize());
       check((score>.999999)==on,"arrow aim dot="+score+" speed="+shot.getDeltaMovement().length());
     }
     case LONG_TOSS -> {
       var drop=w.getEntitiesOfClass(ItemEntity.class,new AABB(q).inflate(2)).get(0);
       check((Math.abs(drop.getDeltaMovement().z+.68)<.001)==on,"drop velocity="+drop.getDeltaMovement());
     }
     default -> throw new AssertionError(i);
   }
 }
 private void piston(){
   place(Block.byItem(s.getItem()).defaultBlockState().setValue(FACING,Direction.NORTH));
   switch(i){
     case LOAD_GAUGE -> {
       put(q.north(),Blocks.STONE);put(q.north(2),Blocks.STONE);
       p.setShiftKeyDown(true);p.tickCount=300;
       p.moveTo(q.getX()+.5,q.getY(),q.getZ()+3.5,180,20);
       p.setYHeadRot(180);p.xRotO=20;p.yRotO=180;packets.clear();
       var seen=PlacedPowers.target(p);
       if(seen==null||!seen.pos().equals(q))throw new AssertionError("aim "+p.getLookAngle()+" hit "+p.pick(p.getBlockReach(),1,false)+" expected "+q);
       CircuitPowers.inspect(new TickEvent.PlayerTickEvent(TickEvent.Phase.END,p));
       check(messages().contains("Load 2/"+(all?16:12))==on,"load gauge="+messages());
     }
     case HEAVY_LIFT -> {
       try{
         for(int n=1;n<=16;n++)put(q.north(n),Blocks.STONE);
         var r=new PistonStructureResolver(w,q,Direction.NORTH,true);boolean good=r.resolve();
         put(q.north(17),Blocks.STONE);
         boolean more=new PistonStructureResolver(w,q,Direction.NORTH,true).resolve();
         check(good==on&&(!on||r.getToPush().size()==16)&&!more,"can push 16/17="+good+"/"+more+" moved="+r.getToPush().size());
       }finally{for(int n=1;n<=17;n++)put(q.north(n),Blocks.AIR);}
     }
     case STROKE_DELAY -> {
       setup(q,Direction.UP);setup(q,Direction.UP);
       put(q.south(),Blocks.REDSTONE_BLOCK);
       var powered=new ArrayList<Boolean>();for(int k:new int[]{0,3,4}){time(k);powered.add(CircuitPowers.delay(w.hasNeighborSignal(q),w,q,Direction.NORTH));}
       check(powered.equals(List.of(!on,!on,true)),"extension admitted t0/3/4="+powered);
     }
     case RELEASE -> {
       put(q.east(),Blocks.REDSTONE_BLOCK);int mode=CircuitPowers.release(1,w,q);
       boolean extend=CircuitPowers.delay(true,w,q,Direction.NORTH);
       check(mode==(on?2:1)&&extend!=on,"east control retract event="+mode+" extension="+extend);
     }
     default -> throw new AssertionError(i);
   }
 }
 private boolean observe(int t){circuit(t);return state().getValue(POWERED);}
 private void observer(){
   place(Blocks.OBSERVER.defaultBlockState().setValue(FACING,Direction.NORTH));
   if(i==Imbuement.PULSE_LENGTH){setup(q,Direction.EAST);setup(q,Direction.EAST);}
   if(i==Imbuement.RATE_LIMIT){setup(q,Direction.SOUTH);setup(q,Direction.SOUTH);}
   var front=q.north(i==Imbuement.DISTANT_EYE?4:1);
   put(front,Blocks.STONE);
   if(i==Imbuement.STATE_FILTER)setup(q,Direction.NORTH);
   circuit(0);put(front,Blocks.GLASS);circuit(1);boolean wrong=observe(3);
   circuit(6);put(front,Blocks.STONE);circuit(7);boolean back=observe(9);
   switch(i){
     case PULSE_LENGTH -> {
       boolean last=observe(12),over=observe(13);
       check(back==on&&last==on&&!over,"pulse t9/12/13="+back+"/"+last+"/"+over);
     }
     case DISTANT_EYE -> check(back==on,"pulse at distance 4="+back);
     case STATE_FILTER -> check(!wrong&&back==on,"glass/stone pulse="+wrong+"/"+back);
     case RATE_LIMIT -> {
       circuit(12);put(front,Blocks.GLASS);circuit(13);boolean mid=observe(15);
       put(front,Blocks.STONE);circuit(30);boolean late=observe(32);
       check(!mid&&late==on&&(on?all?back&&!wrong:wrong&&!back:!back&&!wrong),
           "accepted t3/9/15/32="+wrong+"/"+back+"/"+mid+"/"+late);
     }
     default -> throw new AssertionError(i);
   }
 }
 private void link(BlockPos other){
   p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.REDSTONE));setup(q,Direction.UP);setup(other,Direction.UP);
   p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
 }
 private void lamp(){
   place();
   if(i==Imbuement.LIGHT_LINK){put(q.east(4),Blocks.REDSTONE_LAMP);link(q.east(4));}
   if(i==Imbuement.DIMMER){
     w.setBlock(q.west(),Blocks.DAYLIGHT_DETECTOR.defaultBlockState().setValue(POWER,7),18);
     circuit(0);int input=w.getBestNeighborSignal(q);int actual=state().getLightEmission(w,q);
     check(input==7&&actual==(on?7:0),"detector input="+input+" brightness="+actual);return;
   }
   put(q.west(),Blocks.REDSTONE_BLOCK);circuit(0);
   if(i==Imbuement.LIGHT_LINK){
     int actual=w.getBlockState(q.east(4)).getLightEmission(w,q.east(4));
     check(actual==(on?15:0),"remote brightness="+actual);return;
   }
   put(q.west(),Blocks.AIR);circuit(30);int half=state().getLightEmission(w,q);circuit(60);int end=state().getLightEmission(w,q);
   check(half==(on?8:0)&&end==0,"fade at 30/60 ticks="+half+"/"+end);
 }
 private int sunPower(int t){circuit(t);return state().getValue(POWER);}
 private void daylight(){
   place();
   if(i==Imbuement.SET_POINT||all)setup(q,Direction.UP);
   if(i==Imbuement.SUN_CLOCK||all)setup(q,Direction.EAST);
   if(i==Imbuement.SET_POINT){
     day(0);int low=sunPower(0);low=sunPower(100);
     day(6000);sunPower(101);int high=sunPower(201);
     check(low==0&&high==(on?15:0),"sampled noon low/high="+low+"/"+high);
   }else if(i==Imbuement.DEBOUNCE){
     int first=sunPower(0),early=sunPower(99),stable=sunPower(100);
     check(first==0&&early==0&&stable==(on?15:0),"stable daylight t0/99/100="+first+"/"+early+"/"+stable);
   }else{
     int start=all?100:0;sunPower(0);int a=sunPower(start),b=sunPower(start+9),c=sunPower(start+10);
     check(a==(on?15:0)&&b==a&&c==0,"noon pulse t"+start+"/+9/+10="+a+"/"+b+"/"+c);
   }
 }
 private void plate(){
   place();
   if(i==Imbuement.SELECTIVE_STEP){
     setup(q,Direction.UP);move(q);circuit(0);boolean player=state().getValue(POWERED);
     move(q.south(3));mob(EntityType.ZOMBIE,q);circuit(1);boolean enemy=state().getValue(POWERED);
     check(!player&&enemy==on,"player/hostile signal="+player+"/"+enemy);
   }else if(i==Imbuement.WIDE_STEP){
     move(q.east());circuit(0);boolean lit=state().getValue(POWERED);check(lit==on,"adjacent player signal="+lit);
   }else{
     setup(q,Direction.EAST);setup(q,Direction.EAST);move(q);circuit(0);move(q.south(3));
     circuit(19);boolean last=state().getValue(POWERED);circuit(20);boolean end=state().getValue(POWERED);
     check(last==on&&!end,"held t19/20="+last+"/"+end);
   }
 }
 private boolean press(){
   var e=click(q,Direction.UP);CircuitPowers.setup(e);
   if(!e.isCanceled())state().use(w,p,InteractionHand.MAIN_HAND,e.getHitVec());
   return state().getValue(POWERED);
 }
 private void controls(){
   var base=Block.byItem(s.getItem()).defaultBlockState().setValue(ATTACH_FACE,AttachFace.FLOOR);
   place(base);
   switch(i){
     case PULSE_LENGTH -> {
       setup(q,Direction.EAST);setup(q,Direction.EAST);if(!press())press();
       circuit(0);circuit(3);boolean held=state().getValue(POWERED);circuit(4);boolean after=state().getValue(POWERED);
       check(held&&after!=on,"button powered t3/4="+held+"/"+after);
     }
     case DOUBLE_TAP -> {
       boolean first=press();time(5);boolean second=press();
       check(first!=on&&second,"first/second press="+first+"/"+second);
     }
     case PILOT_LIGHT -> {
       press();packets.clear();circuit(4);long lit=sparks();press();packets.clear();circuit(8);
       check(lit==(on?1:0)&&sparks()==0,"on/off sparks="+lit+"/"+sparks());
     }
     case REGULATOR -> {
       for(int n=0;n<6;n++)setup(q,Direction.UP);
       press();int v=w.getSignal(q,Direction.DOWN);press();int off=w.getSignal(q,Direction.DOWN);
       check(v==(on?6:15)&&off==0,"on/off strength="+v+"/"+off);
     }
     case REMOTE_PAIR -> {
       var at=q.east(4);w.setBlock(at,base,18);PlacedPowers.put(w,at,s.copy(),p.getUUID());link(at);
       press();circuit(1);boolean a=w.getBlockState(at).getValue(POWERED);press();circuit(2);
       check(a==on&&!w.getBlockState(at).getValue(POWERED),"remote on/off="+a+"/"+w.getBlockState(at).getValue(POWERED));
     }
     default -> throw new AssertionError(i);
   }
 }
}

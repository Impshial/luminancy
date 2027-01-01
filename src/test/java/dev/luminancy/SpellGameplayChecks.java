package dev.luminancy;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.*;
import static dev.luminancy.Spell.*;

/** Tick-driven survival fixture, with an empty 39 x 39 stone pad six blocks deep. */
public final class SpellGameplayChecks {
  private final ServerPlayer p;
  private final ServerLevel level;
  private final BlockPos q;
  private Mob victim,outer;
  private net.minecraft.world.entity.item.ItemEntity boundary,outside;
  private boolean landed;
  private double apex;
  private SpellCompanion luggage;
  private StoneFigure stone;
  private ItemStack wand;
  private final Set<UUID> nearbyDrops=new HashSet<>();
  public SpellGameplayChecks(ServerPlayer p,BlockPos q){this.p=p;this.q=q;level=p.serverLevel();}
  private static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
  private void turn(float yaw){
    // Vanilla ray picks read head rotation. Simulate both parts of a player look packet.
    p.setYRot(yaw);p.setYHeadRot(yaw);
  }
  private void face(Vec3 pos){
    var d=pos.subtract(p.getEyePosition());
    turn((float)Math.toDegrees(Math.atan2(-d.x,d.z)));
    p.setXRot((float)-Math.toDegrees(Math.atan2(d.y,d.horizontalDistance())));
  }
  private <T extends Mob> T spawn(EntityType<T> type,int x,int z){
    T m=type.create(level);
    m.setPos(Vec3.atBottomCenterOf(q.offset(x,0,z)));m.setNoAi(true);m.setOnGround(true);
    level.addFreshEntity(m);return m;
  }
  private boolean use(Spell spell){
    var wand=p.getMainHandItem();prepare(wand,0,spell);select(wand,spell);Lumina.add(p,2000);
    p.getPersistentData().remove(Spell.COOLDOWNS);
    var r=spell.recipe(level);int before=Lumina.balance(p);
    boolean ok=spell.cast(p).consumesAction();
    check(before-Lumina.balance(p)==(ok?r.lumina():0),"cost "+spell);
    long end=p.getPersistentData().getCompound(Spell.COOLDOWNS).getLong(spell.id);
    check(end==(ok?level.getGameTime()+r.cooldown():0),"timer "+spell);
    System.out.println("Spell check "+spell+" success="+ok);return ok;
  }
  private void useOn(Spell s,Entity m){face(m.getBoundingBox().getCenter());check(use(s),"cast "+s);}
  private void clear(){
    for(var m:level.getEntitiesOfClass(Mob.class,new AABB(q).inflate(30)))if(!(m instanceof SpellCompanion))m.discard();
  }
  private SpellCompanion companion(Spell spell){
    return level.getEntitiesOfClass(SpellCompanion.class,new AABB(q).inflate(12)).stream().filter(m->m.spell()==spell).findFirst().orElseThrow();
  }
  private List<Entity> drops(){
    return level.getEntities(stone,stone.getBoundingBox().inflate(1),e->e instanceof net.minecraft.world.entity.item.ItemEntity||e instanceof ExperienceOrb);
  }
  private net.minecraft.world.entity.item.ItemEntity loose(Item item,double dx){
    var drop=new net.minecraft.world.entity.item.ItemEntity(level,p.getX()+dx,p.getY()+1,p.getZ(),new ItemStack(item));
    drop.setDeltaMovement(Vec3.ZERO);drop.setNoGravity(true);level.addFreshEntity(drop);return drop;
  }
  private void doubleChest(Direction facing,boolean aimRight){
    var right=Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING,facing).setValue(ChestBlock.TYPE,ChestType.RIGHT);
    var left=right.setValue(ChestBlock.TYPE,ChestType.LEFT);
    var a=q.south(3).east(3);var b=a.relative(ChestBlock.getConnectedDirection(right));
    level.setBlock(a,right,Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);
    level.setBlock(b,left,Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);
    ((ChestBlockEntity)level.getBlockEntity(a)).setItem(15,new ItemStack(Items.EMERALD,7));
    ((ChestBlockEntity)level.getBlockEntity(b)).setItem(2,new ItemStack(Items.DIAMOND,4));
    var hit=aimRight?a:b;
    face(hit.getCenter().add(0,.3,0));
    check(p.pick(6,1,false) instanceof BlockHitResult pick&&pick.getBlockPos().equals(hit),"aim "+facing+" "+aimRight);
    check(use(LUGGAGE),"pickup "+facing);
    var c=companion(LUGGAGE);
    check(c.wide()&&level.isEmptyBlock(a)&&level.isEmptyBlock(b),"double capture");
    var held=p.getMainHandItem();
    p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
    c.interact(p,InteractionHand.MAIN_HAND);
    check(p.containerMenu instanceof net.minecraft.world.inventory.ChestMenu menu&&menu.getRowCount()==6
        &&menu.getSlot(15).getItem().is(Items.EMERALD)&&menu.getSlot(29).getItem().is(Items.DIAMOND),"double slot order");
    p.containerMenu.getSlot(53).set(new ItemStack(Items.GOLD_INGOT,5));
    p.closeContainer();
    p.setItemInHand(InteractionHand.MAIN_HAND,held);
    c.interact(p,InteractionHand.MAIN_HAND);
    check(level.getBlockState(a)==right&&level.getBlockState(b)==left,"paired restore "+facing+" "+aimRight);
    var combined=ChestBlock.getContainer((ChestBlock)Blocks.CHEST,left,level,b,false);
    check(combined!=null&&combined.getContainerSize()==54&&combined.getItem(15).getCount()==7
        &&combined.getItem(29).getCount()==4&&combined.getItem(53).getCount()==5,"restored slot order");
    combined.clearContent();level.removeBlock(a,false);level.removeBlock(b,false);
  }
  public boolean tick(int age){
    var target=q.south(4);
    switch(age){
      case 1 -> {
        clear();
        // Keep the expiry witnesses out of the line of fire during single-target checks.
        int x=0;
        for(var c:level.getEntitiesOfClass(SpellCompanion.class,new AABB(q).inflate(12))){
          check(c.getHealth()==8&&c.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE)==12,"legion stats");
          c.setNoAi(true);c.setPos(Vec3.atBottomCenterOf(q.offset(-9+x++,0,-8)));
        }
        var animal=spawn(EntityType.COW,0,4);animal.setAge(-6000);
        check(use(SHEPHERD),"shepherd");
        face(animal.getBoundingBox().getCenter());
        check(Spell.aim(p,16)==animal,"wrong aim "+Spell.aim(p,16)+" from "+p.position()+" to "+animal.position());
        useOn(MOLTING,animal);check(!animal.isBaby(),"molting");
        animal.setSecondsOnFire(10);
        check(use(EXTINGUISH)&&!animal.isOnFire(),"extinguish");
        animal.discard();
        check(use(LINE_DRAWN),"line");
        check(!use(LAUNCH),"empty launch");
        level.setBlockAndUpdate(target,Blocks.CRAFTING_TABLE.defaultBlockState());
        face(target.getCenter());
        check(!use(MIMIC),"reject workstation");
        level.setBlockAndUpdate(target,Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS,Direction.Axis.X));
        check(use(MIMIC)&&level.isEmptyBlock(target),"mimic");
      }
      case 6 -> {
        var m=companion(MIMIC);var pos=m.blockPosition();m.kill();
        check(level.getBlockState(pos).is(Blocks.OAK_LOG)&&level.getBlockState(pos).getValue(RotatedPillarBlock.AXIS)==Direction.Axis.X,"mimic restore");
        level.removeBlock(pos,false);
        level.setBlockAndUpdate(target,Blocks.CHEST.defaultBlockState());
        ((ChestBlockEntity)level.getBlockEntity(target)).setItem(26,new ItemStack(Items.DIAMOND,3));
        face(target.getCenter());check(use(LUGGAGE),"single");luggage=companion(LUGGAGE);
      }
      case 12 -> {
        var pos=luggage.blockPosition();luggage.interact(p,InteractionHand.MAIN_HAND);
        check(level.getBlockEntity(pos) instanceof ChestBlockEntity be&&be.getItem(26).getCount()==3,"single cancellation");
        level.removeBlock(pos,false);
        var right=Blocks.CHEST.defaultBlockState().setValue(ChestBlock.TYPE,ChestType.RIGHT);
        var other=target.relative(ChestBlock.getConnectedDirection(right));
        level.setBlock(target,right,18);level.setBlock(other,right.setValue(ChestBlock.TYPE,ChestType.LEFT),18);
        ((ChestBlockEntity)level.getBlockEntity(target)).setItem(15,new ItemStack(Items.EMERALD,7));
        ((ChestBlockEntity)level.getBlockEntity(other)).setItem(2,new ItemStack(Items.DIAMOND,4));
        face(other.getCenter());check(use(LUGGAGE),"double");luggage=companion(LUGGAGE);
      }
      case 19 -> {
        var pos=luggage.blockPosition();luggage.interact(p,InteractionHand.MAIN_HAND);
        int count=0;
        for(var cell:BlockPos.withinManhattan(pos,4,2,4))if(level.getBlockEntity(cell) instanceof ChestBlockEntity be){
          count+=be.getItem(15).getCount()+be.getItem(2).getCount();be.clearContent();level.removeBlock(cell,false);
        }
        check(count==11,"double contents "+count);
        victim=spawn(EntityType.COW,2,6);useOn(PETRIFICATION,victim);
      }
      case 31 -> {
        stone=level.getEntitiesOfClass(StoneFigure.class,new AABB(q).inflate(12)).get(0);
        wand=p.getMainHandItem();
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.DIAMOND_PICKAXE));
        drops().forEach(e->nearbyDrops.add(e.getUUID()));
        stone.hurt(level.damageSources().playerAttack(p),1);
        check(stone.progress()>0,"mining");
      }
      case 35,39,43,47,51,55,59,63,67 -> {
        if(!stone.isRemoved())stone.hurt(level.damageSources().playerAttack(p),1);
      }
      case 71 -> {
        p.setItemInHand(InteractionHand.MAIN_HAND,wand);
        check(stone.isRemoved(),"statue still present after mining "+stone.progress());
        var created=drops().stream().filter(e->!nearbyDrops.contains(e.getUUID())).toList();
        check(created.isEmpty(),"statue produced "+created);
        clear();
        victim=spawn(EntityType.COW,0,6);useOn(FIREBALL,victim);
      }
      case 82 -> {
        check(!victim.isAlive(),"fireball damage");clear();
        victim=spawn(EntityType.COW,0,6);useOn(MAGIC_MISSILE,victim);
      }
      case 88 -> {
        check(victim.getHealth()==6,"missile damage "+victim.getHealth());clear();
        victim=spawn(EntityType.COW,0,5);
        level.setBlockAndUpdate(q.south(5).above(5),Blocks.STONE.defaultBlockState());
        useOn(LAUNCH,victim);
      }
      case 98 -> {
        check(victim.getY()<q.getY()+5&&victim.getHealth()<10,"ceiling");clear();
        level.removeBlock(q.south(5).above(5),false);
        victim=spawn(EntityType.COW,0,5);victim.setNoAi(false);useOn(LAUNCH,victim);
      }
      case 140 -> {
        check(apex>=255&&apex<=257,"apex "+apex);victim.discard();
        victim=spawn(EntityType.COW,0,5);useOn(DARK_HAND,victim);
      }
      case 183 -> {
        check(victim.getY()<q.getY()-1,"burial");clear();
        turn(0);p.setXRot(20);check(use(FAULT_LINE),"fissure");
      }
      case 206 -> {
        check(level.getBlockState(q.south(2).below()).is(EarthSpells.GAP.get()),"fissure open");
        turn(90);p.setXRot(31);check(use(ERUPTION),"eruption");
        turn(-90);p.setXRot(30);check(use(SINGULARITY),"singularity");
        check(use(GUST),"gust");
        var center=p.pick(32,1,false).getLocation().add(0,2,0);
        victim=spawn(EntityType.HUSK,3,0);victim.setNoGravity(true);victim.setPos(center);
        outer=spawn(EntityType.HUSK,11,0);outer.setNoGravity(true);
      }
      case 207 -> {
        double speed=outer.getDeltaMovement().length();
        check(outer.getDeltaMovement().x<0&&speed<.09,"gentle pull "+speed);
      }
      case 259 -> check(victim.getHealth()==20,"premature core damage");
      case 275 -> check(victim.getHealth()==18,"first core pulse "+victim.getHealth());
      case 325 -> check(victim.getHealth()==18,"extra core pulse");
      case 398 -> check(victim.getHealth()==14,"three core pulses "+victim.getHealth());
      case 410 -> {
        check(!victim.isAlive(),"implosion");outer.discard();
      }
      case 505 -> {
        check(level.getBlockState(q.south(2).below()).is(Blocks.STONE),"fissure closed");
        check(level.getBlockState(q.west(3)).isAir(),"lava cleared");
      }
      case 651 -> {
        clear();check(level.getEntitiesOfClass(SpellCompanion.class,new AABB(q).inflate(24)).isEmpty(),"legion expired");
        level.setDayTime(18000);
        var a=spawn(EntityType.ZOMBIE,0,6);var b=spawn(EntityType.ZOMBIE,4,6);victim=a;
        face(a.position());check(use(CONFUSION),"confusion");check(use(MOB_MAGNET),"magnet");
        check(use(THE_JERICHO),"volley");check(use(FIRESTARTER),"firestarter");
      }
      case 682 -> {
        check(victim.getHealth()<20,"volley damage");
        boundary=loose(Items.DIAMOND,-12);outside=loose(Items.EMERALD,12.1);
        check(use(GRAVITY),"gravity");
      }
      case 696 -> {
        check(Math.abs(p.getY()-q.getY())<.01,"caster lifted");
        check(boundary.getY()>q.getY()+2&&Math.abs(outside.getY()-q.getY()-1)<.01,"gravity radius");
        boundary.discard();outside.discard();
      }
      case 900 -> {
        clear();
        victim=spawn(EntityType.HUSK,0,5);victim.setNoAi(false);victim.setInvulnerable(true);
        check(!victim.isPersistenceRequired(),"launch must test a despawnable mob");
        useOn(LAUNCH,victim);
      }
      case 930 -> check(victim.isAlive()&&victim.getY()>q.getY()+230,"mob lost above despawn range");
      case 1080 -> {
        check(landed&&victim.isAlive()&&!victim.isPersistenceRequired(),"mob did not return "+victim);
        victim.discard();
        for(var facing:Direction.Plane.HORIZONTAL)for(boolean aimRight:new boolean[]{true,false})doubleChest(facing,aimRight);
        level.setBlockAndUpdate(target,Blocks.GRASS_BLOCK.defaultBlockState());
        face(target.getCenter());check(use(MIMIC)&&level.isEmptyBlock(target),"grass capture");
        var c=companion(MIMIC);c.setNoAi(true);
        check(c.skin().is(Blocks.GRASS_BLOCK),"grass skin");
      }
      case 1140 -> {
        var c=companion(MIMIC);var cell=c.blockPosition();c.kill();
        check(level.getBlockState(cell).is(Blocks.GRASS_BLOCK),"grass restore");level.removeBlock(cell,false);
      }
      case 1266 -> {
        check(level.getEntitiesOfClass(SpellCompanion.class,new AABB(q).inflate(25)).isEmpty(),"expiry");
        return true;
      }
      default -> {}
    }
    if(age>=99&&age<=139)apex=Math.max(apex,victim.getY()-q.getY());
    if(age>930&&age<1080&&victim.isAlive()&&victim.onGround())landed=true;
    if(age>681){p.fallDistance=0;p.setHealth(20);}
    return false;
  }
}

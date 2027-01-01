package dev.luminancy;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.*;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID)
final class SpellFields extends TimedSpell {
  private static final UUID SPEED=UUID.fromString("4d1295f7-a8ca-4258-ad33-e61baec11ac0");
  private static final List<SpellFields> rings=new ArrayList<>();
  private static final Set<SpellFields> magnets=new HashSet<>();
  private final List<Mob> group=new ArrayList<>();
  private final Set<UUID> peaceful=new HashSet<>(),impacts=new HashSet<>();
  private final Map<Mob,LivingEntity> former=new HashMap<>(),forced=new HashMap<>();
  private final Map<UUID,Vec3> previous=new HashMap<>();
  private final Spell spell;
  private SpellFields(ServerPlayer p,Spell spell,Vec3 center,int duration){
    super(p,center,duration);this.spell=spell;
  }
  static boolean cast(ServerPlayer p,Spell s){
    var l=p.serverLevel();
    switch(s){
      case MOLTING -> {
        if(!(Spell.aim(p,16) instanceof Animal a)||!a.isBaby())return false;
        a.setAge(0);burst(l,a.getBoundingBox().getCenter(),ParticleTypes.HAPPY_VILLAGER,16,.32);return true;
      }
      case HELLO_KITTY -> {
        var cat=EntityType.OCELOT.create(l);if(cat==null)return false;
        for(var pos:BlockPos.withinManhattan(p.blockPosition(),3,2,3)){
          if(!l.hasChunkAt(pos)||!l.getBlockState(pos.below()).isFaceSturdy(l,pos.below(),Direction.UP))continue;
          cat.setPos(Vec3.atBottomCenterOf(pos));
          if(!l.noCollision(cat)||l.containsAnyLiquid(cat.getBoundingBox())||!l.getWorldBorder().isWithinBounds(pos))continue;
          cat.setPersistenceRequired();
          if(!l.addFreshEntity(cat))return false;
          burst(l,cat.position(),ParticleTypes.HEART,10,.23);
          l.playSound(null,pos,SoundEvents.CAT_AMBIENT,SoundSource.NEUTRAL,.8f,1.2f);
          return true;
        }
        return false;
      }
      case EXTINGUISH -> {
        boolean changed=false;
        for(var e:l.getEntitiesOfClass(Entity.class,p.getBoundingBox().inflate(8),e->e.isOnFire()&&e.distanceToSqr(p)<=64)){
          e.clearFire();changed=true;
        }
        for(var q:BlockPos.betweenClosed(p.blockPosition().offset(-8,-8,-8),p.blockPosition().offset(8,8,8))){
          if(q.getCenter().distanceToSqr(p.position())>64||!l.hasChunkAt(q))continue;
          var state=l.getBlockState(q);
          if(state.is(BlockTags.FIRE)&&SpellTerrain.canBreak(p,q.immutable())){
            l.removeBlock(q,false);changed=true;
          }else if((state.getBlock() instanceof CampfireBlock||state.getBlock() instanceof AbstractCandleBlock)
              &&state.getValue(BlockStateProperties.LIT)&&SpellTerrain.allowed(p,q)){
            if(state.getBlock() instanceof CampfireBlock)CampfireBlock.dowse(p,l,q,state);
            l.setBlockAndUpdate(q,state.setValue(BlockStateProperties.LIT,false));changed=true;
          }
        }
        if(changed)l.playSound(null,p.blockPosition(),SoundEvents.FIRE_EXTINGUISH,SoundSource.PLAYERS,.75f,1);
        return changed;
      }
      case SPEED -> {return new SpellFields(p,s,p.position(),200).start();}
      case SHEPHERD -> {
        var f=new SpellFields(p,s,p.position(),600);
        for(var mob:Spell.nearby(p,p.position(),16))if(mob instanceof Animal&&!(mob instanceof net.minecraft.world.entity.monster.Enemy)
            &&(!(mob instanceof OwnableEntity pet)||pet.getOwnerUUID()==null||p.getUUID().equals(pet.getOwnerUUID())))f.group.add(mob);
        return !f.group.isEmpty()&&f.start();
      }
      case MOB_MAGNET,CONFUSION -> {
        var center=point(p,24);
        var f=new SpellFields(p,s,center,300);
        for(var m:Spell.nearby(p,center,8))if(hostile(p,m)){
          f.group.add(m);f.former.put(m,m.getTarget());
        }
        if(f.group.size()<(s==Spell.CONFUSION?2:1))return false;
        if(s==Spell.MOB_MAGNET)magnets.add(f);
        return f.start();
      }
      case GRAVITY -> {return new SpellFields(p,s,p.position(),200).start();}
      case LINE_DRAWN -> {
        if(!p.onGround())return false;
        var f=new SpellFields(p,s,p.position(),600);
        rings.add(f);f.ring(true);return f.start();
      }
      default -> {return false;}
    }
  }
  @SubscribeEvent public static void target(LivingChangeTargetEvent e){
    if(e.getNewTarget() instanceof ServerPlayer p)
      for(var f:rings)if(f.owner==p&&f.peaceful.contains(e.getEntity().getUUID())){e.setCanceled(true);return;}
  }
  @SubscribeEvent public static void cramming(LivingAttackEvent e){
    if(e.getSource().is(net.minecraft.world.damagesource.DamageTypes.CRAMMING))
      for(var f:magnets)if(f.group.contains(e.getEntity())){e.setCanceled(true);return;}
  }
  static boolean crosses(Vec3 a,Vec3 b){
    double x=b.x-a.x,z=b.z-a.z,len=x*x+z*z;
    if(len<1e-9)return false;
    double t=-(a.x*x+a.z*z)/len,d=4-Math.pow(a.x+t*x,2)-Math.pow(a.z+t*z,2);
    if(d<=0)return false;
    double h=Math.sqrt(d/len);
    for(double r:new double[]{t-h,t+h})if(r>0&&r<=1&&Math.abs(a.y+(b.y-a.y)*r)<1.75)return true;
    return false;
  }
  private void ring(boolean initial){
    if(age%4==0)for(int i=0;i<48;i++){
      double a=i*Math.PI/24;
      dust(world,at.add(2*Math.cos(a),.06,2*Math.sin(a)),0xba53ff,.78f);
    }
    for(var m:world.getEntitiesOfClass(Mob.class,new AABB(at,at).inflate(18,5,18))){
      var b=m.position().subtract(at);
      var a=previous.put(m.getUUID(),b);
      if(!initial&&crosses(a==null?new Vec3(m.xo,m.yo,m.zo).subtract(at):a,b))peaceful.add(m.getUUID());
      if(peaceful.contains(m.getUUID())&&m.getTarget()==owner){m.setTarget(null);m.getNavigation().stop();}
    }
  }
  private static final int GRAVITY_RADIUS=12;
  private static boolean carriesPlayer(Entity e){
    if(e instanceof Player)return true;
    if(e.isVehicle())for(var rider:e.getIndirectPassengers())if(rider instanceof Player)return true;
    return false;
  }
  private void gravity(){
    for(var e:world.getEntities((Entity)null,new AABB(at,at.add(0,33,0)).inflate(GRAVITY_RADIUS,0,GRAVITY_RADIUS))){
      if(e.isPassenger()||carriesPlayer(e)||e.isSpectator()||e.isRemoved()||e.getY()<at.y-.1||e.getY()>at.y+32.1||
          e.position().subtract(at).horizontalDistanceSqr()>GRAVITY_RADIUS*GRAVITY_RADIUS||e instanceof net.minecraft.world.entity.decoration.ArmorStand
          ||!(e instanceof LivingEntity||e instanceof ItemEntity||e instanceof ExperienceOrb||e instanceof Projectile||
              e instanceof FallingBlockEntity||e instanceof Boat||e instanceof AbstractMinecart||e instanceof PrimedTnt))continue;
      var v=e.getDeltaMovement();
      double rise=Math.min(Math.max(0,at.y+32-e.getY()),Math.max(.12,v.y+.16));
      if(!world.noCollision(e,e.getBoundingBox().expandTowards(0,rise,0))){
        if(e instanceof LivingEntity&&v.y>.3&&impacts.add(e.getUUID()))e.hurt(world.damageSources().flyIntoWall(),(float)(v.y*4));
        rise=.035;
      }
      e.fallDistance=0;
      velocity(e,new Vec3(v.x,rise,v.z));
    }
  }
  @Override boolean loaded(){return spell==Spell.SPEED||super.loaded();}
  @Override boolean step(){
    switch(spell){
      case LINE_DRAWN -> ring(false);
      case GRAVITY -> gravity();
      case SPEED -> {
        var speed=owner.getAttribute(Attributes.MOVEMENT_SPEED);
        if(speed==null)return false;
        boolean running=owner.isSprinting()&&!owner.isPassenger()&&!owner.getAbilities().flying&&!owner.isFallFlying()&&owner.onGround();
        if(!running)speed.removeModifier(SPEED);
        else{
          if(speed.getModifier(SPEED)==null)speed.addTransientModifier(new AttributeModifier(SPEED,"Speed",1,AttributeModifier.Operation.MULTIPLY_TOTAL));
          if(age%2==0)dust(world,owner.position().add(0,.08,0),0xdc3644,.6f);
        }
      }
      case SHEPHERD,MOB_MAGNET,CONFUSION -> {
        for(var m:group){
          if(!m.isAlive()||m.level()!=world)continue;
          if(spell==Spell.SHEPHERD){
            if(age%5==0&&m.distanceToSqr(owner)>4)m.getNavigation().moveTo(owner,1.23);
          }else if(spell==Spell.MOB_MAGNET){
            m.getNavigation().stop();
            Vec3 offset=at.subtract(m.position());
            var move=offset.scale(Math.min(.4,.65/Math.max(.01,offset.length())));
            velocity(m,move.add(0,.04,0));
            if(age%5==0)dust(world,m.position(),0x20c6c9,1);
          }else{
            if(age%5==0)dust(world,m.getEyePosition(),0x5bffff,1);
            var other=group.stream().filter(x->x!=m&&x.isAlive()&&x.level()==world)
                .min(Comparator.comparingDouble(x->x.distanceToSqr(m))).orElse(null);
            if(other!=null){m.setTarget(other);forced.put(m,other);}
          }
        }
      }
      default -> {}
    }
    return true;
  }
  @Override void finish(){
    rings.remove(this);magnets.remove(this);
    if(spell==Spell.SPEED&&owner.getAttribute(Attributes.MOVEMENT_SPEED)!=null)owner.getAttribute(Attributes.MOVEMENT_SPEED).removeModifier(SPEED);
    for(var m:group)if(m.isAlive()){
      if(spell==Spell.SHEPHERD)m.getNavigation().stop();
      if(spell==Spell.CONFUSION&&m.getTarget()==forced.get(m)){
        var prior=former.get(m);m.setTarget(prior!=null&&prior.isAlive()?prior:null);
      }
    }
  }
}

package dev.luminancy;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID)
final class SpellCombat extends TimedSpell {
  // Launch goes well beyond the normal mob despawn range. Protect only the
  // original mob during this flight, without changing its saved persistence.
  private static final Set<Mob> airborne=new HashSet<>();
  @SubscribeEvent public static void despawn(MobSpawnEvent.AllowDespawn event){
    if(!airborne.isEmpty()&&airborne.contains(event.getEntity()))event.setResult(Event.Result.DENY);
  }
  private final Spell spell;
  private final Mob target;
  private Vec3 pos,dir;
  private boolean descending;
  private double travel;
  private SpellCombat(ServerPlayer p,Spell s,Vec3 pos,Mob target,int duration){
    super(p,pos,duration);this.spell=s;this.pos=pos;this.target=target;dir=p.getLookAngle();
  }
  static boolean cast(ServerPlayer p,Spell s){
    var l=p.serverLevel();
    var eye=p.getEyePosition();
    switch(s){
      case LAUNCH -> {
        var m=Spell.aim(p,24);
        if(!eligible(p,m)||m.isPassenger()||m.isVehicle()||!p.hasLineOfSight(m)||!airborne.add(m))return false;
        for(int i=0;i<30;i++)dust(l,m.position().add(Vec3.directionFromRotation(0,12*i).scale(1.25)),0xff5441,1);
        return new SpellCombat(p,s,m.position(),m,1200).start();
      }
      case SINGULARITY -> {
        var hit=p.pick(32,1,false);
        if(!(hit instanceof BlockHitResult b)||b.getType()==HitResult.Type.MISS||b.getDirection()!=Direction.UP)return false;
        var center=hit.getLocation().add(0,2,0);
        return l.noCollision(new AABB(center,center).inflate(.5))&&new SpellCombat(p,s,center,null,200).start();
      }
      case GUST -> {
        var dir=p.getLookAngle();
        var start=eye.add(dir.scale(.35)).add(0,-.2,0);
        double length=Math.min(16,clip(p,start,start.add(dir.scale(16))).distanceTo(start));
        for(int i=0;i<92;i++){
          double d=length*i/92,r=d/16;
          var offset=Vec3.directionFromRotation(0,p.getYRot()+90).scale(r);
          var v=start.add(dir.scale(d)).add(offset.scale(Math.cos(d*3))).add(dir.cross(offset).scale(Math.sin(d*3)));
          dust(l,v,0xcef5ff,.78f);
          if(i%6==0)burst(l,v,ParticleTypes.CLOUD,1,.02);
        }
        for(var e:l.getEntities(p,new AABB(start,start.add(dir.scale(length))).inflate(1.1))){
          var box=e.getBoundingBox();double d=Math.max(0,Math.min(length,box.getCenter().subtract(start).dot(dir)));
          if(box.distanceToSqr(start.add(dir.scale(d)))>d*d/256)continue;
          if(e instanceof Projectile)velocity(e,dir.scale(Math.max(1,e.getDeltaMovement().length())));
          else if(e.isPushable())velocity(e,e.getDeltaMovement().add(dir.scale(1.45)));
        }
        return true;
      }
      case THE_JERICHO -> {
        var list=Spell.nearby(p,p.position(),16).stream().filter(m->hostile(p,m)).toList();
        for(var m:list)new SpellCombat(p,s,eye,m,100).start();
        return !list.isEmpty();
      }
      default -> {return new SpellCombat(p,s,eye,null,90).start();}
    }
  }
  static Vec3 clip(ServerPlayer p,Vec3 a,Vec3 b){
    return p.serverLevel().clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getLocation();
  }
  private void fire(Mob m,float amount){
    if(amount>0){m.hurt(world.damageSources().indirectMagic(owner,owner),amount);m.setSecondsOnFire(5);}
  }
  private void explode(Mob hit){
    int scale=target==null?2:1;
    if(hit!=null)fire(hit,6*scale);
    for(var m:world.getEntitiesOfClass(Mob.class,new AABB(pos,pos).inflate(4)))
      if(m!=hit&&eligible(owner,m)&&world.clip(new ClipContext(pos,m.getEyePosition(),ClipContext.Block.COLLIDER,
          ClipContext.Fluid.NONE,owner)).getType()==HitResult.Type.MISS)
        fire(m,(float)(4-pos.distanceTo(m.getBoundingBox().getCenter()))*scale);
    burst(world,pos,ParticleTypes.FLAME,15,.38);
    world.playSound(null,BlockPos.containing(pos),SoundEvents.FIRECHARGE_USE,SoundSource.PLAYERS,.7f,.65f);
  }
  private boolean projectile(){
    boolean bolt=spell==Spell.MAGIC_MISSILE;
    if(target!=null){
      if(!target.isAlive()||target.level()!=world||!hostile(owner,target))return false;
      dir=target.getBoundingBox().getCenter().subtract(pos).normalize();
    }
    double speed=bolt?2:target==null?.74:.93;
    var end=pos.add(dir.scale(speed));
    if(!world.hasChunkAt(BlockPos.containing(end)))return false;
    var stop=clip(owner,pos,end);
    var hit=ProjectileUtil.getEntityHitResult(owner,pos,stop,new AABB(pos,stop).inflate(1),
        e->e instanceof Mob m&&eligible(owner,m)&&(target==null||target==m),pos.distanceToSqr(stop));
    boolean blocked=stop.distanceToSqr(end)>.000001;
    var next=hit==null?stop:hit.getLocation();
    if(bolt){
      for(int i=0;i<9;i++){
        var v=pos.lerp(next,i/9.);
        dust(world,v,0xffd124,.95f);dust(world,v,0xffffff,.54f);
      }
      for(int side:new int[]{-1,1})for(int i=1;i<=3;i++)
        dust(world,next.subtract(dir.scale(i*.095)).add(Vec3.directionFromRotation(0,owner.getYRot()+90).scale(side*i*.063)),0xffffac,.85f);
      burst(world,next,ParticleTypes.END_ROD,1,0);
    }else{
      double size=target==null?.27:.11;
      burst(world,next,ParticleTypes.FLAME,target==null?10:3,size*.65);
      dust(world,next.add(Math.sin(age)*size,Math.cos(age)*size,0),0xff640d,target==null?2.7f:1.2f);
    }
    pos=next;travel+=speed;
    if(hit!=null||blocked){
      if(!bolt)explode(hit==null?null:(Mob)hit.getEntity());
      else if(hit!=null)hit.getEntity().hurt(world.damageSources().indirectMagic(owner,owner),4);
      return false;
    }
    return target!=null||travel<32;
  }
  static void fx(ServerLevel l,Vec3 v,String kind,int age,int entity){
    var tag=new CompoundTag();
    tag.putString("effect",kind);tag.putInt("age",age);tag.putInt("entity",entity);
    tag.putDouble("x",v.x);tag.putDouble("y",v.y);tag.putDouble("z",v.z);
    if(l.hasChunkAt(BlockPos.containing(v)))LuminaNetwork.tracking(l,BlockPos.containing(v),"spell_fx",tag);
  }
  private boolean launch(){
    if(!target.isAlive()||target.level()!=world)return false;
    if(descending){
      if(target.onGround()||target.isInWaterOrBubble())return false;
      if(target.getDeltaMovement().y<0&&age%4==0)fx(world,target.position(),"whistle",age,target.getId());
      return true;
    }
    target.getNavigation().stop();
    double speed=Math.min(10,at.y+256-target.getY());
    var box=target.getBoundingBox();
    double allowed=net.minecraft.world.phys.shapes.Shapes.collide(Direction.Axis.Y,box,
        world.getBlockCollisions(target,box.expandTowards(0,speed,0)),speed);
    if(speed<=.01||allowed<speed-.001){
      if(allowed<speed-.001){
        target.move(MoverType.SELF,new Vec3(0,allowed,0));
        target.hurt(world.damageSources().flyIntoWall(),(float)speed*1.5f);
      }
      velocity(target,Vec3.ZERO);descending=true;return true;
    }
    burst(world,target.position(),ParticleTypes.CLOUD,Math.max(1,12-age/2),.36);
    velocity(target,new Vec3(0,speed,0));return true;
  }
  private boolean singularity(){
    double t=age/(double)duration;
    if(age%3==0)fx(world,at,"singularity",age,owner.getId());
    if(age%32==0)world.playSound(null,BlockPos.containing(at),SoundEvents.WARDEN_HEARTBEAT,SoundSource.PLAYERS,(float)(.35+t),.58f);
    // Keep the particle spokes coherent as the core shrinks.
    if(age%2==0)for(int i=0;i<6;i++){
      double a=i*Math.PI/3+age*.02;
      Vec3 tip=at.add(new Vec3(1.65*Math.cos(a),Math.sin(2*a),1.65*Math.sin(a)).scale(Math.min(1,(duration-age)/36.)));
      var dir=at.subtract(tip).scale(.045+.09*t);
      world.sendParticles(ParticleTypes.SQUID_INK,tip.x,tip.y,tip.z,0,dir.x,dir.y,dir.z,1);
      for(int k=1;k<=5;k++)dust(world,at.lerp(tip,k*.2).add(0,.14*Math.sin(age*.12+i*11+k*7),0),0x983cff,.9f);
    }
    for(var m:Spell.nearby(owner,at,16))if(hostile(owner,m)){
      Vec3 d=at.subtract(m.position());
      double distance=d.length();
      // Counter the gravity component of the retained velocity. Even the
      // gentler pull needs to lift a target to the core above the ground.
      double gravity=m.isNoGravity()?0:m.getAttributeValue(ForgeMod.ENTITY_GRAVITY.get());
      double pull=Math.min(distance,.04+.14/(1+distance));
      velocity(m,m.getDeltaMovement().add(0,gravity,0).scale(.6).add(d.normalize().scale(pull)));
      if(age==duration-1&&distance<=6)m.hurt(world.damageSources().indirectMagic(owner,owner),20);
      else if(age>0&&age%60==0&&distance<2)m.hurt(world.damageSources().indirectMagic(owner,owner),2);
    }
    if(age==duration-1){burst(world,at,ParticleTypes.EXPLOSION,2,.1);world.playSound(null,BlockPos.containing(at),SoundEvents.GENERIC_EXPLODE,SoundSource.PLAYERS,1,.6f);}
    return true;
  }
  @Override boolean loaded(){
    return spell==Spell.LAUNCH?target.isAlive()&&world.hasChunkAt(target.blockPosition()):world.hasChunkAt(BlockPos.containing(pos));
  }
  @Override boolean step(){
    return switch(spell){case LAUNCH->launch();case SINGULARITY->singularity();default->projectile();};
  }
  @Override void finish(){
    if(spell==Spell.LAUNCH){
      airborne.remove(target);
      if(target.level()==world)fx(world,target.position(),"whistle",-1,target.getId());
    }
  }
}

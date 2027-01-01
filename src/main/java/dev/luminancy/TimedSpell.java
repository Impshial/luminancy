package dev.luminancy;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Short-lived server effects. Anything that changes terrain has its own recovery record. */
abstract class TimedSpell {
  private static final List<TimedSpell> effects=new ArrayList<>();
  final ServerPlayer owner;
  final ServerLevel world;
  final Vec3 at;
  final int duration;
  int age;
  TimedSpell(ServerPlayer owner,Vec3 at,int duration){
    this.owner=owner;this.at=at;world=owner.serverLevel();this.duration=duration;
  }
  boolean start(){effects.add(this);return true;}
  abstract boolean step();
  boolean loaded(){return world.hasChunkAt(BlockPos.containing(at));}
  void finish(){}
  static void stop(TimedSpell effect){if(effects.remove(effect))effect.finish();}
  // Forge also registers inherited public handlers on subscribing subclasses.
  // Keep the shared clock separate so an effect advances once per level tick.
  @Mod.EventBusSubscriber(modid=Luminancy.MOD_ID)
  public static final class Events {
    @SubscribeEvent public static void tick(TickEvent.LevelTickEvent e){
      if(e.phase!=TickEvent.Phase.END||!(e.level instanceof ServerLevel level)||effects.isEmpty())return;
      for(var f:List.copyOf(effects))if(f.world==level){
        if(f.owner.level()!=level||!f.owner.isAlive()||f.owner.hasDisconnected()||
            !f.loaded()||!f.step()||++f.age>=f.duration)stop(f);
      }
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){
      if(e.getEntity() instanceof ServerPlayer p)for(var f:List.copyOf(effects))if(f.owner==p)stop(f);
    }
    @SubscribeEvent public static void unload(LevelEvent.Unload e){
      if(!e.getLevel().isClientSide())for(var f:List.copyOf(effects))if(f.world==e.getLevel())stop(f);
    }
  }
  static final net.minecraft.tags.TagKey<EntityType<?>> IMMUNE=net.minecraft.tags.TagKey.create(
      net.minecraft.core.registries.Registries.ENTITY_TYPE,Luminancy.id("spell_immune"));
  static boolean boss(Mob mob){
    return mob.getType().is(net.minecraftforge.common.Tags.EntityTypes.BOSSES)||mob.getType().is(IMMUNE)
        ||mob.getType()==EntityType.WITHER||mob.getType()==EntityType.ENDER_DRAGON;
  }
  static boolean eligible(ServerPlayer p,Mob m){
    return m!=null&&m.isAlive()&&!boss(m)&&!Spell.ally(p,m)&&!(m instanceof SpellCompanion)
        &&!(m instanceof TamableAnimal animal&&animal.isTame())
        &&!net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES.getKey(m.getType()).getNamespace().equals("luminancy_automatons");
  }
  static boolean hostile(ServerPlayer p,Mob m){return m instanceof Enemy&&eligible(p,m);}
  static Vec3 point(ServerPlayer p,int range){
    var m=Spell.aim(p,range);
    return m!=null?m.position():p.pick(range,1,false).getLocation();
  }
  static void dust(ServerLevel l,Vec3 at,int rgb,float size){
    l.sendParticles(new DustParticleOptions(new org.joml.Vector3f((rgb>>16&255)/255f,(rgb>>8&255)/255f,(rgb&255)/255f),size),
        at.x,at.y,at.z,1,0,0,0,0);
  }
  static void burst(ServerLevel l,Vec3 v,ParticleOptions type,int n,double r){
    l.sendParticles(type,v.x,v.y,v.z,n,r,r,r,.025);
  }
  static void velocity(Entity e,Vec3 v){e.setDeltaMovement(v);e.hurtMarked=true;e.hasImpulse=true;}
}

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

@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID)
public final class Powers {
  static boolean edit(ServerPlayer p,BlockPos pos){
    return ToolTargets.allowed(p,pos) && !RitualAreas.get(p.serverLevel()).locked(pos,p.level().getGameTime());
  }
  static void done(PlayerInteractEvent e){e.setCancellationResult(InteractionResult.SUCCESS);e.setCanceled(true);}
  static void hint(ServerPlayer p,String message){p.displayClientMessage(Component.literal(message),true);}
  static boolean friend(LivingEntity a,LivingEntity b){return a==b || a.isAlliedTo(b)
      || b instanceof TamableAnimal pet && pet.isOwnedBy(a);}
  static boolean enemy(LivingEntity a,LivingEntity b){return b.isAlive() && b instanceof Enemy && !friend(a,b);}
  static boolean boss(Entity e){return e.getType().is(net.minecraftforge.common.Tags.EntityTypes.BOSSES)
      || e.getType()==EntityType.WITHER || e.getType()==EntityType.ENDER_DRAGON;}
  static boolean ready(Entity e,Imbuement i){return e.getPersistentData().getLong(i.id)<=e.level().getGameTime();}
  static boolean use(Entity e,Imbuement i,int ticks){
    if(!ready(e,i))return false;
    e.getPersistentData().putLong(i.id,e.level().getGameTime()+ticks);return true;
  }
  static List<LivingEntity> nearby(ServerLevel level,Vec3 center,double radius){
    return level.getEntitiesOfClass(LivingEntity.class,new AABB(center,center).inflate(radius),
        t->t.isAlive() && !t.isSpectator() && t.distanceToSqr(center)<=radius*radius);
  }
  static void spark(ServerLevel level,Vec3 pos){
    level.sendParticles(ParticleTypes.ELECTRIC_SPARK,pos.x,pos.y,pos.z,2,.08,.08,.08,.02);
  }
  static void mark(ServerPlayer p,Vec3 v){
    p.serverLevel().sendParticles(p,ParticleTypes.END_ROD,true,v.x,v.y,v.z,1,.05,.05,.05,0);
  }
  static void push(Entity e,Vec3 v){e.setDeltaMovement(v);e.hurtMarked=true;}
  static void shift(Entity e,Vec3 delta){e.move(MoverType.SELF,delta);e.hurtMarked=true;}
  static boolean open(ServerLevel w,BlockPos q){
    return ToolTargets.loaded(w,q) && w.isEmptyBlock(q) && w.isEmptyBlock(q.above());
  }
  static String bearing(Vec3 from,Vec3 to){
    Vec3 d=to.subtract(from);
    return Direction.getNearest(d.x,d.y,d.z).getName()+" "+Math.round(d.length())+" m";
  }
  // Resolve Forge SRG field names once in development and in the reobfuscated release.
  private static final Map<String,java.lang.reflect.Field> fields=new java.util.concurrent.ConcurrentHashMap<>();
  static java.lang.reflect.Field field(Class<?> type,String id){
    return fields.computeIfAbsent(id,key->net.minecraftforge.fml.util.ObfuscationReflectionHelper.findField(type,key));
  }
  static Object read(Object obj,Class<?> type,String id){
    try{return field(type,id).get(obj);}catch(IllegalAccessException e){throw new IllegalStateException(e);}
  }
  static int number(Object obj,String id){return (int)read(obj,obj.getClass(),id);}
  static void set(Object obj,Class<?> type,String id,Object value){
    try{field(type,id).set(obj,value);}catch(IllegalAccessException e){throw new IllegalStateException(e);}
  }
  static void set(Object obj,String id,Object value){set(obj,obj.getClass(),id,value);}
  static void sound(ServerLevel level,BlockPos q,SoundEvent sound){
    level.playSound(null,q,sound,SoundSource.BLOCKS,.6f,1);
  }
  static void wear(ServerPlayer p,InteractionHand hand){
    p.getItemInHand(hand).hurtAndBreak(1,p,u->u.broadcastBreakEvent(hand));
  }
  static ItemStack snapshot(ItemStack s){return s.copyWithCount(1);}
  static CompoundTag state(ItemStack s,Imbuement i){return s.getOrCreateTagElement(i.id);}
  static boolean powered(ServerLevel w,BlockPos q,Imbuement i){return i.enabled(PlacedPowers.at(w,q));}
  static void dirty(ServerLevel w){PlacedPowers.get(w).setDirty();}
  static boolean exposed(ServerLevel w,BlockPos q){
    for(Direction d:Direction.values()){
      var adj=q.relative(d);
      if(w.hasChunkAt(adj) && (w.isEmptyBlock(adj)||w.getBlockState(adj).is(Blocks.WATER)))return true;
    }
    return false;
  }
}

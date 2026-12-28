package dev.luminancy;

import java.util.*;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegistryObject;

@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID)
public final class Afterimage extends PathfinderMob {
  public static final RegistryObject<EntityType<Afterimage>> TYPE=Luminancy.ENTITIES.register("afterimage",
      ()->EntityType.Builder.<Afterimage>of(Afterimage::new,MobCategory.MISC)
          .sized(.6f,1.8f).noSave().noSummon().clientTrackingRange(8).updateInterval(1).build("luminancy:afterimage"));
  static void register(net.minecraftforge.eventbus.api.IEventBus bus){
    bus.addListener(Afterimage::attributes);
  }
  private static void attributes(EntityAttributeCreationEvent event){
    event.put(TYPE.get(),Mob.createMobAttributes().add(Attributes.MOVEMENT_SPEED,.28).build());
  }
  private static final EntityDataAccessor<Integer> OWNER=SynchedEntityData.defineId(Afterimage.class,EntityDataSerializers.INT);
  private static final Map<UUID,Afterimage> active=new HashMap<>();
  private Mob lure;
  private Vec3 away=Vec3.ZERO;
  private long until;
  private Afterimage(EntityType<? extends Afterimage> type,Level level){
    super(type,level);
    setInvulnerable(true);
    setPersistenceRequired();
  }
  @Override protected void defineSynchedData(){super.defineSynchedData();entityData.define(OWNER,-1);}
  public int ownerId(){return entityData.get(OWNER);}
  @Override public net.minecraft.world.item.ItemStack getItemBySlot(EquipmentSlot slot){
    if(level()!=null && level().isClientSide && level().getEntity(ownerId()) instanceof net.minecraft.world.entity.player.Player p)
      return p.getItemBySlot(slot);
    return super.getItemBySlot(slot);
  }
  @Override public boolean isPushable(){return false;}
  @Override public boolean canBeLeashed(net.minecraft.world.entity.player.Player player){return false;}
  @Override protected boolean shouldDropLoot(){return false;}

  static void cast(ServerPlayer p,Mob target){
    var level=p.serverLevel();
    var image=new Afterimage(TYPE.get(),level);
    image.away=target.position().subtract(p.position()).multiply(1,0,1).normalize();
    if(image.away.lengthSqr()<.01)image.away=Vec3.atLowerCornerOf(p.getDirection().getNormal());
    image.lure=target;
    image.until=level.getGameTime()+ImbuementBalance.DECOY_TICKS;
    image.entityData.set(OWNER,p.getId());
    var spot=target.position().add(image.away.scale(.65+target.getBbWidth()/2));
    float yaw=(float)Math.toDegrees(Math.atan2(-image.away.x,image.away.z));
    image.moveTo(spot.x,spot.y,spot.z,yaw,0);
    if(!level.noCollision(image))image.moveTo(target.getX(),target.getY(),target.getZ(),yaw,0);
    image.setYHeadRot(yaw);
    image.setYBodyRot(yaw);
    if(!level.addFreshEntity(image))return;
    var previous=active.put(p.getUUID(),image);
    if(previous!=null)previous.finish();
    for(var entity:level.getAllEntities())if(entity instanceof Mob mob){
      if(mob.getTarget()==p){mob.setTarget(null);mob.getNavigation().stop();}
      if(mob.getBrain().hasMemoryValue(MemoryModuleType.ATTACK_TARGET) && mob.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null)==p)
        mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
    }
    image.attract();
  }
  private void attract(){
    if(lure==null || !lure.isAlive() || lure.level()!=level())return;
    if(lure.getTarget()!=this)lure.setTarget(this);
    if(lure.getTarget()==this && tickCount%5==0)lure.getNavigation().moveTo(this,1.1);
  }
  @Override public void tick(){
    if(!level().isClientSide){
      if(level().getGameTime()>=until || !(level().getEntity(ownerId()) instanceof ServerPlayer player)
          || !player.isAlive() || active.get(player.getUUID())!=this){finish();return;}
      if(tickCount%5==0){
        var to=position().add(away.scale(4));
        if(level().hasChunkAt(net.minecraft.core.BlockPos.containing(to)))getNavigation().moveTo(to.x,to.y,to.z,.85);
      }
      attract();
    }
    super.tick();
  }
  private void finish(){
    if(lure!=null && lure.getTarget()==this){lure.setTarget(null);lure.getNavigation().stop();}
    active.values().remove(this);
    discard();
  }
  @Override public void onRemovedFromWorld(){
    if(!level().isClientSide)active.values().remove(this);
    super.onRemovedFromWorld();
  }
  private static boolean concealed(LivingEntity who){
    if(!(who instanceof ServerPlayer p))return false;
    var image=active.get(p.getUUID());
    return image!=null && image.level()==p.level() && !image.isRemoved() && image.until>p.level().getGameTime();
  }
  @SubscribeEvent public static void hide(LivingEvent.LivingVisibilityEvent event){
    if(event.getLookingEntity() instanceof Mob && concealed(event.getEntity()))event.modifyVisibility(0);
  }
  @SubscribeEvent public static void retarget(LivingChangeTargetEvent event){
    if(event.getEntity() instanceof Mob && concealed(event.getNewTarget())){
      if(event.getTargetType()==LivingChangeTargetEvent.LivingTargetType.BEHAVIOR_TARGET)event.setCanceled(true);
      else event.setNewTarget(null);
    }
  }
  @SubscribeEvent public static void leave(PlayerEvent.PlayerLoggedOutEvent event){
    if(event.getEntity() instanceof ServerPlayer p){
      var image=active.get(p.getUUID());
      if(image!=null)image.finish();
    }
  }
}

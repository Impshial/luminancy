package dev.luminancy;

import net.minecraft.core.particles.*;
import net.minecraft.nbt.*;
import net.minecraft.network.protocol.*;
import net.minecraft.network.protocol.game.*;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.registries.RegistryObject;

/** An inert world entity, never a portable item or a second living mob. */
public final class StoneFigure extends Entity {
  public static final RegistryObject<EntityType<StoneFigure>> TYPE=Luminancy.ENTITIES.register("stone_figure",
      ()->EntityType.Builder.of(StoneFigure::new,MobCategory.MISC).sized(.6f,1.8f).clientTrackingRange(10)
          .fireImmune().build("luminancy:stone_figure"));
  static void register(){}
  private static final EntityDataAccessor<CompoundTag> MODEL=SynchedEntityData.defineId(StoneFigure.class,EntityDataSerializers.COMPOUND_TAG);
  private static final EntityDataAccessor<Float> CRACKS=SynchedEntityData.defineId(StoneFigure.class,EntityDataSerializers.FLOAT);
  private long lastHit=-100;
  public StoneFigure(EntityType<? extends StoneFigure> type,Level world){super(type,world);}
  @Override public Packet<ClientGamePacketListener> getAddEntityPacket(){return NetworkHooks.getEntitySpawningPacket(this);}
  @Override protected void defineSynchedData(){entityData.define(MODEL,new CompoundTag());entityData.define(CRACKS,0f);}
  public CompoundTag model(){return entityData.get(MODEL);}
  public float progress(){return entityData.get(CRACKS);}
  @Override protected void readAdditionalSaveData(CompoundTag tag){entityData.set(MODEL,tag.getCompound("Model"));}
  @Override protected void addAdditionalSaveData(CompoundTag tag){tag.put("Model",model());}
  @Override public EntityDimensions getDimensions(Pose pose){
    if(entityData!=null&&model()!=null&&model().contains("Width"))
      return EntityDimensions.fixed(model().getFloat("Width"),model().getFloat("Height"));
    return super.getDimensions(pose);
  }
  @Override public void onSyncedDataUpdated(EntityDataAccessor<?> id){
    super.onSyncedDataUpdated(id);if(MODEL.equals(id))refreshDimensions();
  }
  @Override public boolean canChangeDimensions(){return false;}
  @Override public boolean canBeCollidedWith(){return true;}
  @Override public boolean isPickable(){return true;}
  @Override public boolean isPushable(){return false;}
  @Override public boolean isAttackable(){return true;}
  @Override public void tick(){
    if(!level().isClientSide&&progress()>0&&level().getGameTime()-lastHit>20)entityData.set(CRACKS,0f);
  }
  @Override public boolean hurt(DamageSource source,float damage){
    if(!(source.getDirectEntity() instanceof ServerPlayer p)||!p.mayBuild()||!SpellTerrain.allowed(p,blockPosition()))return false;
    long now=level().getGameTime();
    if(now-lastHit<3)return false;
    var stone=Blocks.STONE.defaultBlockState();
    if(!p.isCreative()&&!p.getMainHandItem().is(net.minecraft.tags.ItemTags.PICKAXES))return false;
    lastHit=now;
    float amount=progress()+p.getDestroySpeed(stone)*4/45;
    playSound(SoundEvents.STONE_HIT,.8f,.85f);
    if(p.isCreative()||amount>=1){
      TimedSpell.burst(p.serverLevel(),getBoundingBox().getCenter(),new BlockParticleOption(ParticleTypes.BLOCK,stone),25,.45);
      if(!p.isCreative())p.getMainHandItem().hurtAndBreak(1,p,e->e.broadcastBreakEvent(net.minecraft.world.InteractionHand.MAIN_HAND));
      playSound(SoundEvents.STONE_BREAK,1,1);discard();
    }else entityData.set(CRACKS,amount);
    return true;
  }
  static boolean cast(ServerPlayer p){
    var m=Spell.aim(p,24);
    if(!TimedSpell.eligible(p,m)||m.isPassenger()||m.isVehicle()||m.isLeashed()||!SpellTerrain.allowed(p,m.blockPosition()))return false;
    var l=p.serverLevel();
    var tag=new CompoundTag();
    if(!m.save(tag))return false;
    for(var key:new String[]{"ForgeCaps","ForgeData","Brain","Items","Inventory","Leash","Passengers","UUID","DeathLootTable"})tag.remove(key);
    if(tag.sizeInBytes()>24000)return false;
    tag.putFloat("Width",m.getBbWidth());tag.putFloat("Height",m.getBbHeight());
    tag.putFloat("Body",m.yBodyRot);tag.putFloat("Head",m.yHeadRot);tag.putString("Pose",m.getPose().name());
    tag.putInt("Time",m.tickCount);tag.putLong("Cast",l.getGameTime());
    tag.putFloat("Stride",m.walkAnimation.speed());tag.putFloat("Swing",m.attackAnim);
    var statue=TYPE.get().create(l);
    if(statue==null)return false;
    statue.entityData.set(MODEL,tag);statue.moveTo(m.getX(),m.getY(),m.getZ(),m.getYRot(),m.getXRot());
    if(!l.addFreshEntity(statue))return false;
    m.discard();statue.playSound(SoundEvents.STONE_PLACE,1,.65f);return true;
  }
}

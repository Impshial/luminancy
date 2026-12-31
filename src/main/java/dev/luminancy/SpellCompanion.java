package dev.luminancy;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.*;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegistryObject;

@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID,bus=Mod.EventBusSubscriber.Bus.MOD)
public final class SpellCompanion extends PathfinderMob {
  public static final RegistryObject<EntityType<SpellCompanion>> TYPE=Luminancy.ENTITIES.register("spell_companion",
      ()->EntityType.Builder.of(SpellCompanion::new,MobCategory.CREATURE).sized(.65f,1.8f).clientTrackingRange(8)
          .updateInterval(2).build("luminancy:spell_companion"));
  static void register(){}
  @SubscribeEvent public static void attributes(EntityAttributeCreationEvent e){
    e.put(TYPE.get(),Mob.createMobAttributes().add(Attributes.MOVEMENT_SPEED,.34)
        .add(Attributes.ATTACK_DAMAGE,12).add(Attributes.FOLLOW_RANGE,32).build());
  }
  private static final EntityDataAccessor<String> KIND=SynchedEntityData.defineId(SpellCompanion.class,EntityDataSerializers.STRING);
  private static final EntityDataAccessor<BlockState> SKIN=SynchedEntityData.defineId(SpellCompanion.class,EntityDataSerializers.BLOCK_STATE);
  private static final EntityDataAccessor<Boolean> OPEN=SynchedEntityData.defineId(SpellCompanion.class,EntityDataSerializers.BOOLEAN);
  private static final EntityDataAccessor<Boolean> DOUBLE=SynchedEntityData.defineId(SpellCompanion.class,EntityDataSerializers.BOOLEAN);
  private UUID owner;
  private long until;
  private int nextBite;
  private Mob previous;
  private CompanionCargo cargo;
  private boolean pending;
  public SpellCompanion(EntityType<? extends SpellCompanion> type,Level world){
    super(type,world);setPersistenceRequired();setCanPickUpLoot(false);
  }
  @Override protected void defineSynchedData(){
    super.defineSynchedData();
    entityData.define(KIND,"");entityData.define(SKIN,Blocks.STONE.defaultBlockState());
    entityData.define(OPEN,false);entityData.define(DOUBLE,false);
  }
  @Override public void onSyncedDataUpdated(EntityDataAccessor<?> id){
    super.onSyncedDataUpdated(id);
    if(KIND.equals(id)||DOUBLE.equals(id))refreshDimensions();
  }
  public Spell spell(){return Spell.byId(entityData.get(KIND));}
  public boolean opened(){return entityData.get(OPEN);}
  void opened(boolean value){entityData.set(OPEN,value);}
  public boolean wide(){return entityData.get(DOUBLE);}
  public BlockState skin(){return entityData.get(SKIN);}
  void skin(BlockState state){
    entityData.set(SKIN,state);
    entityData.set(DOUBLE,state.is(Blocks.CHEST)&&state.getValue(ChestBlock.TYPE)!=net.minecraft.world.level.block.state.properties.ChestType.SINGLE);
  }
  @Override public EntityDimensions getDimensions(Pose pose){
    if(KIND!=null&&entityData!=null&&(spell()==Spell.MIMIC||spell()==Spell.LUGGAGE))return EntityDimensions.fixed(wide()?1.8f:.94f,1.03f);
    return super.getDimensions(pose);
  }
  @Override public int getTeamColor(){return 0xac5cff;}
  @Override public boolean canBeLeashed(Player p){return false;}
  @Override public boolean canChangeDimensions(){return false;}
  @Override public boolean canHoldItem(ItemStack s){return false;}
  @Override public boolean fireImmune(){return spell()==Spell.FIRESTARTER||spell()==Spell.LUGGAGE;}
  @Override public boolean isOnFire(){return spell()==Spell.FIRESTARTER||super.isOnFire();}
  @Override public boolean isAlliedTo(Entity other){
    return owner!=null&&(other.getUUID().equals(owner)||other instanceof SpellCompanion c&&owner.equals(c.owner))||super.isAlliedTo(other);
  }
  @Override public void addAdditionalSaveData(CompoundTag n){
    super.addAdditionalSaveData(n);
    if(owner!=null)n.putUUID("Caster",owner);
    n.putString("Kind",entityData.get(KIND));n.putLong("Until",until);n.putBoolean("Pending",pending);
    if(cargo!=null)n.put("Cargo",cargo.save());
  }
  @Override public void readAdditionalSaveData(CompoundTag n){
    super.readAdditionalSaveData(n);
    if(n.hasUUID("Caster"))owner=n.getUUID("Caster");
    entityData.set(KIND,n.getString("Kind"));until=n.getLong("Until");pending=n.getBoolean("Pending");
    if(n.contains("Cargo")){cargo=new CompanionCargo(this);cargo.read(n.getCompound("Cargo"));}
  }
  private void sound(SoundEvent sound,float pitch){playSound(sound,.62f,pitch);}
  static boolean cast(ServerPlayer p,Spell spell){
    var l=p.serverLevel();
    int count=spell==Spell.LEGION?3:1;
    var group=new ArrayList<SpellCompanion>();
    for(int i=0;i<count;i++){
      var c=TYPE.get().create(l);if(c==null)return false;
      c.owner=p.getUUID();c.entityData.set(KIND,spell.id);
      c.until=l.getGameTime()+(spell==Spell.MIMIC||spell==Spell.LUGGAGE?1200:600);
      if(spell==Spell.MIMIC||spell==Spell.LUGGAGE){
        c.cargo=new CompanionCargo(c);
        if(!c.cargo.capture(p,spell==Spell.LUGGAGE))return false;
        c.sound(SoundEvents.EVOKER_PREPARE_SUMMON,1.9f);return true;
      }
      if(spell==Spell.LEGION){
        c.getAttribute(Attributes.MAX_HEALTH).setBaseValue(8);c.setHealth(8);c.setGlowingTag(true);
      }
      group.add(c);
    }
    // Rotate the formation together so that an obstacle cannot crowd two allies together.
    boolean ready=false;
    for(int attempt=0;attempt<(count==1?48:16)&&!ready;attempt++){
      ready=true;
      for(int i=0;i<count;i++){
        var c=group.get(i);
        var offset=Vec3.directionFromRotation(0,i*120+p.getYRot()+attempt*15).scale(1.75+attempt/(24/count));
        var base=BlockPos.containing(p.position().add(offset));
        boolean safe=false;
        for(int dy:new int[]{0,1,-1}){
          var q=base.above(dy);
          c.setPos(Vec3.atBottomCenterOf(q));
          if(l.hasChunkAt(q)&&l.getBlockState(q.below()).isFaceSturdy(l,q.below(),Direction.UP)
              &&l.getWorldBorder().isWithinBounds(q)&&l.noCollision(c)&&!l.containsAnyLiquid(c.getBoundingBox())){
            safe=true;
            break;
          }
        }
        if(!safe){ready=false;break;}
      }
    }
    if(!ready)return false;
    for(var c:group){
      if(!l.addFreshEntity(c)){group.forEach(Entity::discard);return false;}
      c.smoke();
    }
    return true;
  }
  private void smoke(){
    if(level() instanceof ServerLevel l)TimedSpell.burst(l,getBoundingBox().getCenter(),net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE,14,.32);
  }
  private void end(){
    if(isRemoved()||!(level() instanceof ServerLevel l))return;
    if(cargo!=null){
      if(!pending)sound(SoundEvents.BEACON_DEACTIVATE,1.4f);
      pending=true;getNavigation().stop();setHealth(getMaxHealth());
      if(!cargo.restore(l,l.getServer().getPlayerList().getPlayer(owner)))return;
      cargo=null;
    }else smoke();
    discard();
  }
  @Override public boolean hurt(DamageSource source,float amount){
    if(pending||spell()==Spell.LUGGAGE)return false;
    boolean result=super.hurt(source,amount);
    if(result&&!isRemoved()&&spell()==Spell.MIMIC)sound(SoundEvents.FOX_HURT,.7f);
    return result;
  }
  @Override public void die(DamageSource source){end();}
  @Override public void kill(){end();}
  @Override protected InteractionResult mobInteract(Player p,InteractionHand hand){
    if(spell()!=Spell.LUGGAGE)return InteractionResult.PASS;
    if(!level().isClientSide&&cargo!=null){
      if(p.getUUID().equals(owner)&&WheelEntry.wand(p.getItemInHand(hand)))end();
      else cargo.show(p);
    }
    return InteractionResult.sidedSuccess(level().isClientSide);
  }
  private Mob enemy(ServerPlayer p){
    if(spell()==Spell.LEGION){
      if(p.getLastHurtMob() instanceof Mob m&&TimedSpell.eligible(p,m)&&m.distanceToSqr(this)<900)return m;
      if(p.getLastHurtByMob() instanceof Mob m&&TimedSpell.eligible(p,m)&&m.distanceToSqr(this)<900)return m;
    }
    return level().getEntitiesOfClass(Mob.class,getBoundingBox().inflate(16),m->TimedSpell.hostile(p,m))
        .stream().min(Comparator.comparingDouble(m->distanceToSqr(m)+(m==previous?1024:0))).orElse(null);
  }
  @Override public void tick(){
    super.tick();
    if(!(level() instanceof ServerLevel l)||isRemoved())return;
    var p=owner==null?null:l.getServer().getPlayerList().getPlayer(owner);
    if(pending){if(tickCount%20==0)end();return;}
    if(p==null||p.level()!=l||!p.isAlive()||l.getGameTime()>=until){end();return;}
    if(cargo!=null&&cargo.open()){getNavigation().stop();setDeltaMovement(Vec3.ZERO);return;}
    if(spell()!=Spell.LUGGAGE&&(tickCount%6==1||getTarget()!=null&&!getTarget().isAlive())){
      var m=enemy(p);
      if(spell()==Spell.MIMIC&&getTarget()==null&&m!=null)sound(SoundEvents.WOLF_GROWL,.65f);
      setTarget(m);
    }
    Mob m=getTarget() instanceof Mob mob?mob:null;
    if(m!=null&&!TimedSpell.eligible(p,m)){m=null;setTarget(null);}
    if(m==null&&spell()==Spell.MIMIC){
      if(tickCount%94==0)sound(SpectraEquipment.GROWL.get(),.88f);
      return;
    }
    if(spell()==Spell.FIRESTARTER&&tickCount%3==0){
      var pos=blockPosition();var state=l.getBlockState(pos);
      if((state.is(Blocks.GRASS)||state.is(Blocks.FERN)||state.is(Blocks.DEAD_BUSH))&&SpellTerrain.canBreak(p,pos)){
        TimedSpell.burst(l,position(),ParticleTypes.FLAME,10,.27);l.removeBlock(pos,false);
      }
    }
    LivingEntity goal=m==null?p:m;
    if(tickCount%5==1){
      if(m!=null||distanceToSqr(goal)>5)getNavigation().moveTo(goal,spell()==Spell.FIRESTARTER?1.46:1.12);
      else getNavigation().stop();
    }
    if(m==null)return;
    getLookControl().setLookAt(m,55,55);
    if(spell()==Spell.MIMIC&&onGround()&&tickCount%8==0){
      getJumpControl().jump();sound(SoundEvents.SLIME_JUMP,.51f);
      if(tickCount%40==0)sound(SoundEvents.FOX_BITE,1.4f);
    }
    if(tickCount>=nextBite&&distanceToSqr(m)<Math.pow(1.2+m.getBbWidth()*.5,2)&&hasLineOfSight(m)){
      if(spell()==Spell.FIRESTARTER){m.setSecondsOnFire(5);previous=m;setTarget(null);nextBite=tickCount+4;}
      else{
        swing(InteractionHand.MAIN_HAND);
        m.hurt(damageSources().mobAttack(this),spell()==Spell.MIMIC?6:12);
        if(spell()==Spell.MIMIC)sound(SoundEvents.FOX_BITE,.6f);
        nextBite=tickCount+18;
      }
    }
  }
}

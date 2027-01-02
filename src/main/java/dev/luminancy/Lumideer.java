package dev.luminancy;

import java.util.EnumSet;
import java.util.Comparator;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.phys.Vec3;

public final class Lumideer extends Animal implements SoulBinding.Display {
  private static final EntityDataAccessor<Boolean> BUCK=SynchedEntityData.defineId(Lumideer.class,EntityDataSerializers.BOOLEAN);
  private static final EntityDataAccessor<Integer> RACK=SynchedEntityData.defineId(Lumideer.class,EntityDataSerializers.INT);
  private long clipped=-1;
  private Vec3 lastStep;
  Lumideer(EntityType<? extends Lumideer> t,Level l){super(t,l);if(!l.isClientSide)buck(random.nextBoolean());}
  static AttributeSupplier.Builder stats(){return createMobAttributes().add(Attributes.MAX_HEALTH,18).add(Attributes.MOVEMENT_SPEED,.27);}
  @Override protected void defineSynchedData(){super.defineSynchedData();entityData.define(BUCK,false);entityData.define(RACK,3);}
  void buck(boolean value){entityData.set(BUCK,value);}
  public boolean buck(){return entityData.get(BUCK);}
  public int rack(){return isBaby()||!buck()?-1:entityData.get(RACK);}
  @Override public void writeDisplay(CompoundTag n){n.putBoolean("Buck",buck());n.putInt("Rack",rack());}
  @Override public void addAdditionalSaveData(CompoundTag n){
    super.addAdditionalSaveData(n);writeDisplay(n);n.putLong("Clipped",clipped);
  }
  void regrow(){
    int days=clipped<0?3:(int)Mth.clamp((level().getGameTime()-clipped)/24000,0,3);
    if(days==3)clipped=-1;
    entityData.set(RACK,days);
  }
  @Override public void readAdditionalSaveData(CompoundTag n){
    super.readAdditionalSaveData(n);
    if(n.contains("Buck"))buck(n.getBoolean("Buck"));
    if(n.contains("Clipped")){clipped=n.getLong("Clipped");regrow();}
    else if(n.contains("Rack"))entityData.set(RACK,Mth.clamp(n.getInt("Rack"),0,3));
  }
  @Override protected SoundEvent getAmbientSound(){return Wildlife.sound("lumideer");}
  @Override protected SoundEvent getHurtSound(DamageSource d){return SoundEvents.GOAT_HURT;}
  @Override protected SoundEvent getDeathSound(){return SoundEvents.GOAT_DEATH;}
  @Override protected void registerGoals(){
    goalSelector.addGoal(0,new FloatGoal(this));
    goalSelector.addGoal(1,new PanicGoal(this,1.7));
    goalSelector.addGoal(2,new BreedGoal(this,1));
    goalSelector.addGoal(3,new TemptGoal(this,1.1,net.minecraft.world.item.crafting.Ingredient.of(Wildlife.APPLE.get()),false));
    goalSelector.addGoal(4,new Goal(){
      Lumideer mother;
      {setFlags(EnumSet.of(Flag.MOVE));}
      @Override public boolean canUse(){
        if(!isBaby()||random.nextInt(5)!=0)return false;
        mother=level().getEntitiesOfClass(Lumideer.class,getBoundingBox().inflate(16),d->!d.isBaby()&&!d.buck())
            .stream().min(Comparator.comparingDouble(d->distanceToSqr(d))).orElse(null);
        return mother!=null&&distanceToSqr(mother)>10;
      }
      @Override public boolean canContinueToUse(){return isBaby()&&mother.isAlive()&&distanceToSqr(mother)>5&&distanceToSqr(mother)<400;}
      @Override public void tick(){if(getNavigation().isDone()||tickCount%10==0)getNavigation().moveTo(mother,1.15);}
    });
    goalSelector.addGoal(5,new WaterAvoidingRandomStrollGoal(this,1));
    goalSelector.addGoal(6,new LookAtPlayerGoal(this,Player.class,6));
    goalSelector.addGoal(7,new RandomLookAroundGoal(this));
  }
  @Override public boolean isFood(ItemStack s){return !isBaby()&&s.is(Wildlife.APPLE.get());}
  @Override public boolean canMate(Animal a){return a instanceof Lumideer d&&d.buck()!=buck()&&super.canMate(a);}
  @Override public Lumideer getBreedOffspring(ServerLevel l,AgeableMob other){return Wildlife.DEER.get().create(l);}
  @Override public InteractionResult mobInteract(Player p,InteractionHand hand){
    var tool=p.getItemInHand(hand);
    if(!tool.is(Items.SHEARS)||!isAlive()||rack()!=3)return super.mobInteract(p,hand);
    if(!level().isClientSide){
      if(!(p instanceof ServerPlayer sp)||!SoulVessel.allowed(sp,blockPosition())||!p.canReach(this,1.5))return InteractionResult.FAIL;
      clipped=level().getGameTime();regrow();
      spawnAtLocation(new ItemStack(Wildlife.ANTLER.get(),2));playSound(SoundEvents.SHEEP_SHEAR,1,1);
      tool.hurtAndBreak(1,p,who->who.broadcastBreakEvent(hand));
    }
    return InteractionResult.sidedSuccess(level().isClientSide);
  }
  @Override public void aiStep(){
    super.aiStep();
    if(!(level() instanceof ServerLevel l)||!isAlive()||isBaby())return;
    if(clipped>=0)regrow();
    if(tickCount%20!=0||!onGround()||isNoAi())return;
    Vec3 pos=position(),prev=lastStep;lastStep=pos;
    if(prev==null||pos.distanceToSqr(prev)<.4||pos.distanceToSqr(prev)>16||random.nextInt(16)!=0
        ||!net.minecraftforge.event.ForgeEventFactory.getMobGriefingEvent(l,this))return;
    var p=BlockPos.containing(prev);var soil=p.below();
    if(SourceReserves.get(l).isPlacedPlant(soil.asLong())||!l.isEmptyBlock(p)||!l.canSeeSky(p)||l.getMaxLocalRawBrightness(p)<9)return;
    if(l.getBlockState(soil).is(Blocks.DIRT)){place(l,soil,Blocks.GRASS_BLOCK);return;}
    if(!l.getBlockState(soil).is(Blocks.GRASS_BLOCK))return;
    var biome=l.getBiome(p);
    Block plant=switch(random.nextInt(6)){
      case 0 -> biome.is(net.minecraft.world.level.biome.Biomes.FLOWER_FOREST)?Blocks.ALLIUM:
          biome.is(net.minecraft.world.level.biome.Biomes.MEADOW)?Blocks.OXEYE_DAISY:Blocks.DANDELION;
      case 1 -> Blocks.TALL_GRASS;
      default -> Blocks.GRASS;
    };
    if(!plant.defaultBlockState().canSurvive(l,p))return;
    if(plant==Blocks.TALL_GRASS){
      if(!l.isEmptyBlock(p.above())||!permitted(l,p.above())||!permitted(l,p))return;
      DoublePlantBlock.placeAt(l,plant.defaultBlockState(),p,3);
    }else place(l,p,plant);
  }
  private boolean permitted(ServerLevel l,BlockPos p){
    return LuminaHooks.get().canProcess(l,p,getUUID())&&!net.minecraftforge.event.ForgeEventFactory.onBlockPlace(this,
        net.minecraftforge.common.util.BlockSnapshot.create(l.dimension(),l,p),Direction.UP);
  }
  private void place(ServerLevel l,BlockPos p,Block b){if(permitted(l,p))l.setBlockAndUpdate(p,b.defaultBlockState());}
}

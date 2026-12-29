package dev.luminancy;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.particles.DustParticleOptions;
import org.joml.Vector3f;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.minecraftforge.network.NetworkHooks;

/** XP-orb motion/denominations, with independent identity, merging and accounting. */
public final class LuminaOrb extends Entity {
  private static final EntityDataAccessor<Integer> VALUE =
      SynchedEntityData.defineId(LuminaOrb.class, EntityDataSerializers.INT);
  private static final EntityDataAccessor<Boolean> SMALL =
      SynchedEntityData.defineId(LuminaOrb.class, EntityDataSerializers.BOOLEAN);
  public int age, count = 1;
  private int health = 5;
  private boolean harvested;
  private static final int LIFETIME = 200;
  private long born;
  // Credit already removed from the first piece of this denomination.
  private long paidThirds;

  public LuminaOrb(EntityType<? extends LuminaOrb> type, Level level) {
    super(type, level);
    born = level.getGameTime();
  }

  @Override
  protected void defineSynchedData() {
    entityData.define(VALUE, 1);
    entityData.define(SMALL, false);
  }

  public int value() {
    return entityData.get(VALUE);
  }

  public void setValue(int value) {
    entityData.set(VALUE, Math.max(1, value));
  }

  public boolean small() {
    return entityData.get(SMALL);
  }

  public void setSmall(boolean value) {
    entityData.set(SMALL, value);
  }

  public long valueThirds() {
    return value() * (small() ? 1L : 3L);
  }

  public long totalThirds() {
    return valueThirds() * count - paidThirds;
  }

  public double total() {
    return totalThirds() / 3.0;
  }

  public static void drop(ServerLevel level, Vec3 position, int largeValue, boolean small) {
    if (largeValue <= 0) return;
    LuminaOrb orb = Luminancy.LUMINA_ORB.get().create(level);
    orb.harvested = true;
    orb.setValue(largeValue);
    orb.setSmall(small);
    orb.setPos(position);
    orb.setYRot(level.random.nextFloat() * 360);
    orb.setDeltaMovement(
        level.random.nextDouble() * .4 - .2,
        level.random.nextDouble() * .4,
        level.random.nextDouble() * .4 - .2);
    level.addFreshEntity(orb);
  }

  public static void award(ServerLevel level, Vec3 position, int amount) {
    while (amount > 0) {
      int value = ExperienceOrb.getExperienceValue(amount);
      amount -= value;
      int group = level.random.nextInt(40);
      var matches =
          level.getEntitiesOfClass(
              LuminaOrb.class,
              AABB.ofSize(position, 1, 1, 1),
              e ->
                  !e.isRemoved()
                      && !e.small()
                      && !e.harvested
                      && e.born == level.getGameTime() && e.age == 0 && e.paidThirds == 0
                      && e.count < Integer.MAX_VALUE
                      && (e.getId() - group) % 40 == 0
                      && e.value() == value);
      if (!matches.isEmpty()) {
        LuminaOrb orb = matches.get(0);
        orb.count++;
        continue;
      }
      LuminaOrb orb = Luminancy.LUMINA_ORB.get().create(level);
      orb.setValue(value);
      orb.setPos(position);
      orb.setYRot(level.random.nextFloat() * 360);
      orb.setDeltaMovement(
          (level.random.nextDouble() * .2 - .1) * 2,
          level.random.nextDouble() * .4,
          (level.random.nextDouble() * .2 - .1) * 2);
      level.addFreshEntity(orb);
    }
  }

  public boolean merge(LuminaOrb other) {
    if (other == this || isRemoved()
        || born != other.born || paidThirds != 0 || other.paidThirds != 0
        || other.isRemoved()
        || value() != other.value()
        || small() != other.small()
        || harvested != other.harvested
        || (other.getId() - getId()) % 40 != 0
        || (long) count + other.count > Math.min(Integer.MAX_VALUE, Long.MAX_VALUE / valueThirds())) return false;
    count += other.count;
    age = Math.max(age, other.age);
    other.discard();
    return true;
  }

  @Override
  protected MovementEmission getMovementEmission() {
    return MovementEmission.NONE;
  }

  @Override
  protected void doWaterSplashEffect() {}

  @Override
  protected BlockPos getBlockPosBelowThatAffectsMyMovement() {
    return getOnPos(.999999f);
  }

  private ServerPlayer recipient(ServerLevel level) {
    ServerPlayer best = null;
    double distance = 64;
    for (var player : level.getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(8))) {
      double d = player.distanceToSqr(this);
      if (d > distance || !Lumina.canCollect(player)) continue;
      if (d == distance && best != null && player.getUUID().compareTo(best.getUUID()) >= 0) continue;
      best = player;
      distance = d;
    }
    return best;
  }

  private void debit(int thirds) {
    paidThirds += thirds;
    count -= (int) (paidThirds / valueThirds());
    paidThirds %= valueThirds();
    if (count == 0) discard();
  }

  private boolean expired(ServerLevel world) {
    return age >= LIFETIME || world.getGameTime() - born >= LIFETIME;
  }

  private void attract(ServerLevel world) {
    ServerPlayer player = recipient(world);
    Vec3 target;
    if (player != null) {
      target = player.position().add(0, player.getEyeHeight() / 2, 0);
    } else {
      var tank = LuminaCollection.nearest(world, position(), true);
      if (tank == null) return;
      if (new AABB(tank.getBlockPos()).inflate(.08).intersects(getBoundingBox())) {
        int accepted = tank.collectOrb(totalThirds());
        if (accepted > 0) debit(accepted);
        return;
      }
      target = Vec3.atCenterOf(tank.getBlockPos());
    }
    Vec3 toward = target.subtract(position());
    double speed = Math.min(.42, toward.length() * .45);
    setDeltaMovement(getDeltaMovement().lerp(toward.normalize().scale(speed), .35));
  }

  @Override
  public void tick() {
    super.tick();
    age++;
    if (level() instanceof ServerLevel world && expired(world)) {
      world.sendParticles(new DustParticleOptions(new Vector3f(.72f, .19f, 1f), .85f),
          getX(), getY() + .12, getZ(), 8, .14, .14, .14, 0);
      discard();
      return;
    }
    xo = getX();
    yo = getY();
    zo = getZ();
    Vec3 movement = getDeltaMovement();
    if (isEyeInFluid(FluidTags.WATER))
      setDeltaMovement(movement.x * .99, Math.min(movement.y + .0005, .06), movement.z * .99);
    else if (!isNoGravity()) setDeltaMovement(movement.add(0, -.03, 0));
    if (level().getFluidState(blockPosition()).is(FluidTags.LAVA))
      setDeltaMovement(
          (random.nextFloat() - random.nextFloat()) * .2,
          .2,
          (random.nextFloat() - random.nextFloat()) * .2);
    if (!level().noCollision(getBoundingBox()))
      moveTowardsClosestSpace(getX(), (getBoundingBox().minY + getBoundingBox().maxY) / 2, getZ());
    if (level() instanceof ServerLevel world) {
      if (tickCount % 20 == 1)
        for (LuminaOrb orb : world.getEntitiesOfClass(LuminaOrb.class, getBoundingBox().inflate(.5)))
          merge(orb);
      attract(world);
      if (isRemoved()) return;
    }
    move(MoverType.SELF, getDeltaMovement());
    float friction = .98f;
    if (onGround()) {
      BlockPos below = getBlockPosBelowThatAffectsMyMovement();
      friction = level().getBlockState(below).getFriction(level(), below, this) * .98f;
    }
    setDeltaMovement(getDeltaMovement().multiply(friction, .98, friction));
    if (onGround()) setDeltaMovement(getDeltaMovement().multiply(1, -.9, 1));
  }

  @Override
  public void playerTouch(Player player) {
    if (!(player instanceof ServerPlayer p) || isRemoved() || level() != p.level()
        || expired(p.serverLevel()) || recipient(p.serverLevel()) != p) return;
    long now = p.serverLevel().getGameTime();
    if (p.getPersistentData().getLong("LuminaPickupAt") > now) return;
    int accepted = Lumina.collect(p, totalThirds());
    if (accepted <= 0) return;
    GuideProgress.mark(p,"orbs");
    // Send the particle cue while clients are still tracking this entity.
    LuminaNetwork.pickup(this, p);
    debit(accepted);
    p.getPersistentData().putLong("LuminaPickupAt", now + 2);
    if (harvested) LuminaHooks.get().harvested(p);
    level()
        .playSound(
            null,
            position().x,
            position().y,
            position().z,
            SoundEvents.EXPERIENCE_ORB_PICKUP,
            SoundSource.PLAYERS,
            .1f,
            (random.nextFloat() - random.nextFloat()) * .35f + .9f);
  }

  @Override
  public boolean hurt(DamageSource source, float amount) {
    if (level().isClientSide || isRemoved() || isInvulnerableTo(source)) return false;
    markHurt();
    health = (int) (health - amount);
    if (health <= 0) discard();
    return true;
  }

  @Override
  protected void addAdditionalSaveData(CompoundTag n) {
    n.putBoolean("Harvested", harvested);
    n.putInt("Value", value());
    n.putBoolean("Small", small());
    n.putInt("Count", count);
    n.putInt("Age", age);
    n.putLong("SpawnTick", born);
    n.putLong("PaidThirds", paidThirds);
    n.putInt("Health", health);
  }

  @Override
  protected void readAdditionalSaveData(CompoundTag n) {
    harvested = n.getBoolean("Harvested");
    setValue(n.getInt("Value"));
    setSmall(n.getBoolean("Small"));
    count = Math.max(1, n.getInt("Count"));
    count = (int) Math.min(count, Long.MAX_VALUE / valueThirds());
    paidThirds = Math.max(0, Math.min(valueThirds() - 1, n.getLong("PaidThirds")));
    age = Math.max(0, Math.min(LIFETIME, n.getInt("Age")));
    born = n.contains("SpawnTick") ? n.getLong("SpawnTick") : level().getGameTime() - age;
    health = n.getInt("Health");
  }

  @Override
  public Packet<ClientGamePacketListener> getAddEntityPacket() {
    return NetworkHooks.getEntitySpawningPacket(this);
  }
}

package dev.luminancy;

import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.capabilities.*;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;

public final class LuminallTankBlockEntity extends TankCell {
  public final boolean collector, creative;
  java.util.UUID standOwner;
  public ItemStack stand = ItemStack.EMPTY;
  public int machineFuelThirds;
  public double machineFuelFraction;
  // Plants contribute three sixths per reserve unit, orbs two per third of a Lumina.
  private int collectedSixths;

  public int pendingSixths() {
    return collectedSixths;
  }

  public boolean hasHalfMillibucket() {
    return collectedSixths >= 3;
  }
  public long lastTick = Long.MIN_VALUE, lastCollection = Long.MIN_VALUE;
  public BlockPos lastProducer;
  private boolean dirtyVisuals;
  public final FluidTank tank;
  private LazyOptional<IFluidHandler> capability;

  public LuminallTankBlockEntity(BlockPos pos, BlockState state) {
    super(
        state.is(Luminall.COLLECTOR.get()) ? Luminall.COLLECTOR_BE.get() : Luminall.TANK_BE.get(),
        pos,
        state);
    collector = state.is(Luminall.COLLECTOR.get());
    creative = state.is(Luminall.CREATIVE_TANK.get());
    tank =
        creative
            ? new CreativeLuminallTank(capacity())
            : new FluidTank(
                capacity(), fluid -> !collector || fluid.getFluid().isSame(Luminall.SOURCE.get())) {
              @Override
              public int fill(FluidStack resource, FluidAction action) {
                // Retain saved contents if a server lowers capacity; accept nothing until below the
                // limit.
                if (ordinary() && level != null && !level.isClientSide && !resource.isEmpty())
                  return insert(new FluidStack(resource,1),resource.getAmount(),action.execute());
                setCapacity(capacity());
                int free = getSpace() - (collectedSixths > 0 ? 1 : 0);
                if (free <= 0) return 0;
                return super.fill(resource.getAmount() > free ? new FluidStack(resource, free) : resource, action);
              }
              @Override public FluidStack drain(int max, FluidAction action) {
                if (!ordinary() || level==null || level.isClientSide) return super.drain(max,action);
                FluidStack sample=getFluid().copy();
                int n=withdraw(kind(),max,action.execute());
                return n==0?FluidStack.EMPTY:new FluidStack(sample,n);
              }
              @Override public FluidStack drain(FluidStack fluid,FluidAction action) {
                return fluid.isFluidEqual(getFluid()) ? drain(fluid.getAmount(),action) : FluidStack.EMPTY;
              }
              @Override public FluidStack getFluidInTank(int index) {
                if (!ordinary() || level==null || level.isClientSide) return super.getFluidInTank(index);
                return index==0 && sharedType() instanceof FluidStack f ? new FluidStack(f,bounded(total())) : FluidStack.EMPTY;
              }
              @Override public int getTankCapacity(int index) {
                return ordinary() && level!=null && !level.isClientSide ? bounded(limit()) : super.getTankCapacity(index);
              }
              @Override public boolean isFluidValid(int index,FluidStack fluid) {
                return index==0 && super.isFluidValid(index,fluid) && (!ordinary() || accepts(fluid));
              }

              @Override
              protected void onContentsChanged() {
                changed();
              }
            };
    capability = LazyOptional.of(() -> collector ? extraction : tank);
  }

  private static int bounded(long n){return (int)Math.min(Integer.MAX_VALUE,n);}
  @Override public boolean ordinary(){return !collector && !creative;}
  @Override public int amount(){return tank.getFluidAmount();}
  @Override Object kind(){return tank.isEmpty()?null:new FluidStack(tank.getFluid(),1);}
  @Override void store(Object type,int units){
    tank.setFluid(units==0?FluidStack.EMPTY:new FluidStack((FluidStack)type,units));
  }

  public int capacity() {
    return (collector ? LuminaConfig.COLLECTOR_CAPACITY : LuminaConfig.TANK_CAPACITY).get();
  }

  public int space() {
    if(ordinary() && level!=null && !level.isClientSide)
      return insert(new FluidStack(Luminall.SOURCE.get(),1),Integer.MAX_VALUE,false);
    return Math.max(0, capacity() - tank.getFluidAmount());
  }

  private int freeSixths() {
    if (!collector || isRemoved() || (level != null && level.isClientSide)) return 0;
    if (!tank.isEmpty() && !tank.getFluid().getFluid().isSame(Luminall.SOURCE.get())) return 0;
    return Math.max(0, space() * 6 - collectedSixths);
  }

  boolean canCollectPlant() {
    return freeSixths() >= 3;
  }

  boolean canCollectOrb() {
    return freeSixths() >= 2;
  }

  int collectOrb(long offeredThirds) {
    int accepted = (int) Math.min(freeSixths() / 2, Math.max(0, offeredThirds));
    return accepted > 0 && creditSixths(accepted * 2) ? accepted : 0;
  }

  boolean collectPlantUnit() {
    return creditSixths(3);
  }

  private boolean creditSixths(int amount) {
    if (freeSixths() < amount) return false;
    int previous = collectedSixths;
    int whole = (previous + amount) / 6;
    collectedSixths = (previous + amount) % 6;
    if (whole > 0) {
      var fluid = new FluidStack(Luminall.SOURCE.get(), whole);
      if (tank.fill(fluid, IFluidHandler.FluidAction.SIMULATE) != whole) {
        collectedSixths = previous;
        return false;
      }
      tank.fill(fluid, IFluidHandler.FluidAction.EXECUTE);
    }
    setChanged();
    return true;
  }

  public void changed() {
    setChanged();
    if (!ordinary()) dirtyVisuals = true;
  }

  public void synchronize() {
    if (level != null && !level.isClientSide)
      level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    dirtyVisuals = false;
  }

  private final IFluidHandler extraction =
      new IFluidHandler() {
        public int getTanks() {
          return 1;
        }

        public FluidStack getFluidInTank(int index) {
          return tank.getFluid().copy();
        }

        public int getTankCapacity(int index) {
          return capacity();
        }

        public boolean isFluidValid(int index, FluidStack stack) {
          return false;
        }

        public int fill(FluidStack stack, FluidAction action) {
          return 0;
        }

        public FluidStack drain(FluidStack stack, FluidAction action) {
          return tank.drain(stack, action);
        }

        public FluidStack drain(int amount, FluidAction action) {
          return tank.drain(Math.max(0, amount), action);
        }
      };

  @Override
  public <T> LazyOptional<T> getCapability(Capability<T> cap, @Nullable Direction side) {
    if (cap == ForgeCapabilities.FLUID_HANDLER && (!collector || side != Direction.UP))
      return capability.cast();
    return super.getCapability(cap, side);
  }

  @Override
  public void invalidateCaps() {
    super.invalidateCaps();
    capability.invalidate();
  }

  @Override
  public void reviveCaps() {
    super.reviveCaps();
    capability = LazyOptional.of(() -> collector ? extraction : tank);
  }

  @Override
  public void onLoad() {
    super.onLoad();
    if (collector) LuminaCollection.loaded(this);
  }

  @Override
  public void setRemoved() {
    LuminaCollection.unloaded(this);
    super.setRemoved();
  }

  @Override
  public void onChunkUnloaded() {
    LuminaCollection.unloaded(this);
    super.onChunkUnloaded();
  }

  public static void tick(Level level, BlockPos pos, BlockState state, LuminallTankBlockEntity machine) {
    if (level.isClientSide) return;
    machine.lastTick = level.getGameTime();
    if (machine.collector && !machine.stand.isEmpty()) machine.processStand();
    else if (machine.collector) machine.fillTankAbove();
    if (machine.dirtyVisuals && level.getGameTime() % 5 == 0) machine.synchronize();
  }

  public void processStand() {
    if (!collector || level==null || level.isClientSide || isRemoved() || tank.isEmpty()) return;
    if (stand.is(Luminancy.LUMINANCE_WAND.get())) {
      if (standOwner!=null && level instanceof net.minecraft.server.level.ServerLevel server
          && LuminaHooks.get().canProcess(server,worldPosition,standOwner)
          && LuminaHooks.get().canDraw(server,worldPosition,standOwner)
          && Lumina.draw(stand,this,null)) {
        Knowledge.get(server.getServer()).mark(standOwner,"direct");
        changed();
        synchronize();
      }
    } else if (stand.is(Items.GLASS_BOTTLE)) {
      ItemStack filled = LuminaHooks.get().fillServing(tank);
      if (!filled.isEmpty()) {
        stand = filled;
        changed();
      }
    }
  }

  /** A placed tank receives five mB per tick without mixing or creating fluid. */
  public void fillTankAbove() {
    if (!collector
        || level == null
        || level.isClientSide
        || !level.hasChunkAt(worldPosition.above())
        || !(level.getBlockEntity(worldPosition.above()) instanceof LuminallTankBlockEntity receiver)
        || receiver.collector) return;
    FluidStack available =
        tank.drain(new FluidStack(Luminall.SOURCE.get(), 5), IFluidHandler.FluidAction.SIMULATE);
    int accepted = receiver.tank.fill(available, IFluidHandler.FluidAction.SIMULATE);
    if (accepted > 0)
      receiver.tank.fill(
          tank.drain(accepted, IFluidHandler.FluidAction.EXECUTE),
          IFluidHandler.FluidAction.EXECUTE);
  }

  @Override
  protected void saveAdditional(CompoundTag n) {
    super.saveAdditional(n);
    n.put("Tank", tank.writeToNBT(new CompoundTag()));
    // Preserve the original stand slot key in placed and packed Collectors.
    if (standOwner!=null) n.putUUID("StandOwner",standOwner);
    n.put("Bottle", stand.save(new CompoundTag()));
    if (collectedSixths > 0) n.putInt("CollectedSixths", collectedSixths);
    n.putInt("MachineFuelThirds", machineFuelThirds);
    n.putDouble("MachineFuelFraction", machineFuelFraction);
  }

  @Override
  public void load(CompoundTag n) {
    super.load(n);
    readFaces(n);
    tank.readFromNBT(
        n.getCompound("Tank")); // Do not clamp away paid contents after config changes.
    refreshed();
    standOwner = n.hasUUID("StandOwner") ? n.getUUID("StandOwner") : null;
    stand = ItemStack.of(n.getCompound("Bottle"));
    collectedSixths = !collector ? 0 : n.contains("CollectedSixths")
        ? Math.max(0, Math.min(5, n.getInt("CollectedSixths")))
        : n.getBoolean("HalfCollectedMb") ? 3 : 0;
    machineFuelThirds = Math.max(0, n.getInt("MachineFuelThirds"));
    double fraction = n.getDouble("MachineFuelFraction");
    machineFuelFraction =
        Double.isFinite(fraction) ? Math.max(0, Math.min(.999999999, fraction)) : 0;
    lastCollection = n.contains("LastCollection") ? n.getLong("LastCollection") : Long.MIN_VALUE;
    lastProducer = n.contains("LastProducer") ? BlockPos.of(n.getLong("LastProducer")) : null;
  }

  @Override
  public CompoundTag getUpdateTag() {
    var n = saveWithoutMetadata();
    writeFaces(n);
    n.putLong("LastCollection", lastCollection);
    if (lastProducer != null) n.putLong("LastProducer", lastProducer.asLong());
    return n;
  }

  @Override
  public ClientboundBlockEntityDataPacket getUpdatePacket() {
    return ClientboundBlockEntityDataPacket.create(this);
  }

  @Override
  public AABB getRenderBoundingBox() {
    return new AABB(worldPosition).inflate(collector ? 6 : 0);
  }
}

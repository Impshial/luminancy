package dev.luminancy;

import java.util.*;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;

public final class Infuser extends BlockEntity {
  boolean beingPacked;
  private UUID automationOwner;
  private final net.minecraftforge.items.IItemHandler corners = new net.minecraftforge.items.IItemHandler() {
    public int getSlots() { return shards.length; }
    public int getSlotLimit(int slot) { return 1; }
    public ItemStack getStackInSlot(int slot) { return shards[slot].copy(); }
    public boolean isItemValid(int slot, ItemStack stack) {
      var recipe = PedestalInfusion.forInput(stack);
      return recipe != null && (stack.getCount() == 1 || recipe.paid(stack) == 0);
    }
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
      if (!automationAllowed() || !shards[slot].isEmpty() || !isItemValid(slot, stack)) return stack;
      if (!simulate && !place(slot, stack, null)) return stack;
      return stack.copyWithCount(stack.getCount() - 1);
    }
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
      var item = shards[slot];
      if (amount <= 0 || !automationAllowed() || !PedestalInfusion.isOutput(item)) return ItemStack.EMPTY;
      if (donors[slot] != null && !automationOwner.equals(owner(slot))) return ItemStack.EMPTY;
      var result = item.copy();
      if (!simulate) clearCorner(slot);
      return result;
    }
  };
  private net.minecraftforge.common.util.LazyOptional<net.minecraftforge.items.IItemHandler> itemPort =
      net.minecraftforge.common.util.LazyOptional.of(() -> corners);
  @Override public <T> net.minecraftforge.common.util.LazyOptional<T> getCapability(net.minecraftforge.common.capabilities.Capability<T> cap, net.minecraft.core.Direction side) {
    return cap == net.minecraftforge.common.capabilities.ForgeCapabilities.ITEM_HANDLER ? itemPort.cast() : super.getCapability(cap,side);
  }
  @Override public void invalidateCaps(){super.invalidateCaps();itemPort.invalidate();}
  @Override public void reviveCaps(){super.reviveCaps();itemPort=net.minecraftforge.common.util.LazyOptional.of(() -> corners);}
  void authorize(ServerPlayer player, boolean placement) {
    if ((placement || automationOwner == null) && level instanceof ServerLevel world && player.mayBuild()
        && !player.isSpectator() && world.mayInteract(player,worldPosition)
        && LuminaHooks.get().canProcess(world,worldPosition,player.getUUID())) {
      automationOwner = player.getUUID();
      setChanged();
    }
  }
  private boolean automationAllowed() {
    if (automationOwner == null || isRemoved() || !(level instanceof ServerLevel world)) return false;
    var actor = net.minecraftforge.common.util.FakePlayerFactory.get(world,new com.mojang.authlib.GameProfile(automationOwner,"[Luminancy]"));
    return world.mayInteract(actor,worldPosition) && LuminaHooks.get().canProcess(world,worldPosition,automationOwner);
  }
  UUID authority(int slot) { return donors[slot] == null ? automationOwner : donors[slot]; }
  void clearCorner(int slot) {
    shards[slot]=ItemStack.EMPTY;
    donors[slot]=null;
    transferring[slot]=false;
    transferSources[slot]=null;
    lastTransfer[slot]=-1000;
    changed();
  }
  public static final int RESERVOIR_RANGE = 8;

  /** The actual payer of a transfer. Entity IDs are only sent to tracking clients. */
  public record TransferSource(BlockPos block, int entityId) {
    public static TransferSource block(BlockPos pos) { return new TransferSource(pos, -1); }
    public static TransferSource entity(int id) { return new TransferSource(null, id); }

    void write(CompoundTag corner) {
      if (block != null) corner.putLong("SourceBlock", block.asLong());
      else corner.putInt("SourceEntity", entityId);
    }

    static TransferSource read(CompoundTag corner) {
      if (corner.contains("SourceBlock")) return block(BlockPos.of(corner.getLong("SourceBlock")));
      return corner.contains("SourceEntity") ? entity(corner.getInt("SourceEntity")) : null;
    }
  }

  private final TransferSource[] transferSources = new TransferSource[4];
  private BlockPos fluidCreditSource;
  public final ItemStack[] shards = {
    ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY
  };
  public final UUID[] donors = new UUID[4];
  public final long[] lastTransfer = {-1000, -1000, -1000, -1000};
  public final boolean[] transferring = new boolean[4];
  private int transferTicks, nextCorner;
  private long nextTransferSound;
  public int fluidCreditThirds;
  private final Map<UUID, Integer> donorCredit = new HashMap<>();
  private final List<BlockPos> sources = new ArrayList<>();
  private long nextSourceScan;

  public Infuser(BlockPos pos, BlockState state) {
    super(Luminancy.INFUSER_BE.get(), pos, state);
  }

  public static Vec3 offset(int corner) {
    return new Vec3((corner & 1) == 0 ? .25 : .75, 1.17 + 3.0 / 16, (corner & 2) == 0 ? .25 : .75);
  }

  public Vec3 shardPosition(int corner) {
    return Vec3.atLowerCornerOf(worldPosition).add(offset(corner));
  }

  public TransferSource transferSource(int corner) {
    return transferring[corner] ? transferSources[corner] : null;
  }

  public void changed() {
    setChanged();
    if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
  }

  public static void tick(Level level, BlockPos pos, BlockState state, Infuser s) {
    if (level instanceof ServerLevel server)
      s.advance(id -> server.getServer().getPlayerList().getPlayer(id));
  }

  private boolean eligible(int i, ServerPlayer p) {
    return p != null
        && p.getUUID().equals(donors[i])
        && p.isAlive()
        && p.level() == level
        && p.distanceToSqr(shardPosition(i)) <= Math.pow(LuminaConfig.INFUSE_RANGE.get(), 2)
        && Lumina.thirds(p) > 0;
  }

  private UUID owner(int corner) {
    UUID donor = donors[corner];
    if (donor == null) return automationOwner;
    return LuminaHooks.get().owner((ServerLevel) level, donor);
  }

  private void scanSources() {
    if (level.getGameTime() < nextSourceScan) return;
    nextSourceScan = level.getGameTime() + 40;
    sources.clear();
    for (BlockPos at :
        BlockPos.betweenClosed(worldPosition.offset(-RESERVOIR_RANGE, -RESERVOIR_RANGE, -RESERVOIR_RANGE),
            worldPosition.offset(RESERVOIR_RANGE, RESERVOIR_RANGE, RESERVOIR_RANGE)))
      if (at.distSqr(worldPosition) <= RESERVOIR_RANGE * RESERVOIR_RANGE
          && level.hasChunkAt(at)
          && level.getBlockEntity(at) instanceof LuminallTankBlockEntity) sources.add(at.immutable());
    sources.sort(
        Comparator.comparingDouble((BlockPos p) -> p.distSqr(worldPosition))
            .thenComparingLong(BlockPos::asLong));
  }

  private TransferSource fluidPayment(int corner) {
    if (fluidCreditThirds > 0) {
      fluidCreditThirds--;
      // Portable credit may have no recorded position.
      return TransferSource.block(fluidCreditSource == null ? worldPosition : fluidCreditSource);
    }
    UUID owner = owner(corner);
    if (owner == null) return null;
    ServerLevel server = (ServerLevel) level;
    var actor =
        net.minecraftforge.common.util.FakePlayerFactory.get(
            server, new com.mojang.authlib.GameProfile(owner, "[Luminancy]"));
    for (BlockPos at : sources) {
      if (!level.hasChunkAt(at) || !(level.getBlockEntity(at) instanceof LuminallTankBlockEntity luminallTank))
        continue;
      if (!LuminaHooks.get().canDraw(server, at, owner) || !server.mayInteract(actor, at)) continue;
      var handler =
          luminallTank
              .getCapability(
                  net.minecraftforge.common.capabilities.ForgeCapabilities.FLUID_HANDLER,
                  net.minecraft.core.Direction.DOWN)
              .orElse(null);
      if (handler == null) continue;
      var paid =
          handler.drain(
              new net.minecraftforge.fluids.FluidStack(Luminall.SOURCE.get(), 1),
              net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
      if (paid.getAmount() == 1 && paid.getFluid().isSame(Luminall.SOURCE.get())) {
        fluidCreditThirds = 2;
        fluidCreditSource = at;
        return TransferSource.block(at);
      }
    }
    return null;
  }

  private TransferSource payment(int corner, ServerPlayer player) {
    if (eligible(corner, player) && -Lumina.addThirds(player, -1) == 1) {
      GuideProgress.mark(player,"donor");
      return TransferSource.entity(player.getId());
    }
    InfusionDonor contributor = entityDonor(corner);
    if (donorPayment(contributor)) return TransferSource.entity(contributor.donorEntity().getId());
    return fluidPayment(corner);
  }

  private InfusionDonor entityDonor(int corner) {
    if (donors[corner] == null) return null;
    var entity = ((ServerLevel) level).getEntity(donors[corner]);
    return entity instanceof InfusionDonor donor && donor.canDonate(shardPosition(corner)) ? donor : null;
  }

  private boolean donorPayment(InfusionDonor donor) {
    if (donor == null) return false;
    UUID id = donor.donorEntity().getUUID();
    int carry = donor.payThird(donorCredit.getOrDefault(id, 0));
    if (carry < 0) return false;
    if (carry == 0) donorCredit.remove(id);
    else donorCredit.put(id, carry);
    return true;
  }

  private void completed(int corner, ServerPlayer player) {
    if (player != null && shards[corner].is(Luminancy.INFUSED_LUMITE.get())) LuminaHooks.get().infused(player);
    Vec3 at = shardPosition(corner);
    ((ServerLevel) level)
        .sendParticles(
            net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER,
            at.x,
            at.y,
            at.z,
            8,
            .08,
            .12,
            .08,
            .02);
    level.playSound(
        null, worldPosition, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, .5f, 1.2f);
  }

  public void advance(Function<UUID, ServerPlayer> players) {
    if (!(level instanceof ServerLevel server)) return;
    boolean any = Arrays.stream(shards).anyMatch(s -> PedestalInfusion.forInput(s) != null);
    boolean update = false;
    for (int i = 0; i < 4; i++)
      if (transferring[i]
          && (level.getGameTime() - lastTransfer[i] > LuminaConfig.INFUSE_INTERVAL.get() + 1
              || PedestalInfusion.forInput(shards[i]) == null)) {
        transferring[i] = false;
        update = true;
      }
    if (!any) transferTicks = 0;
    else if (++transferTicks >= LuminaConfig.INFUSE_INTERVAL.get()) {
      transferTicks = 0;
      scanSources();
      int budget = 6; // Two points shared across four corners per interval.
      while (budget > 0) {
        int selected = -1;
        ServerPlayer player = null;
        for (int n = 0; n < 4; n++) {
          int i = (nextCorner + n) % 4;
          if (PedestalInfusion.forInput(shards[i]) == null || donors[i] == null && !automationAllowed()) continue;
          ServerPlayer candidate = donors[i] == null ? null : players.apply(donors[i]);
          TransferSource source = payment(i, candidate);
          if (source != null) {
            transferSources[i] = source;
            selected = i;
            player = candidate;
            break;
          }
        }
        if (selected < 0) break;
        int i = selected;
        nextCorner = (i + 1) % 4;
        var recipe = PedestalInfusion.forInput(shards[i]);
        shards[i] = recipe.payThird(shards[i]);
        // Extra paid transfers apply only to this donor.
        InfusionDonor contributor = entityDonor(i);
        int rate = contributor == null ? 1 : contributor.transferRate();
        for (int extra = 1; extra < rate && PedestalInfusion.forInput(shards[i]) != null; extra++) {
          if (!donorPayment(contributor)) break;
          shards[i] = recipe.payThird(shards[i]);
        }
        lastTransfer[i] = level.getGameTime();
        transferring[i] = PedestalInfusion.forInput(shards[i]) != null;
        if (!transferring[i]) completed(i, player);
        budget--;
        update = true;
      }
      if (budget < 6) transferSound();
    }
    if (update) changed();
    else if (any) setChanged();
  }

  public boolean place(int corner, ItemStack raw, UUID donor) {
    var recipe = PedestalInfusion.forInput(raw);
    if (!(level instanceof ServerLevel)
        || corner < 0
        || corner >= 4
        || !shards[corner].isEmpty()
        || recipe == null
        || (raw.getCount() > 1 && recipe.paid(raw) > 0)) return false;
    shards[corner] = raw.copyWithCount(1);
    donors[corner] = donor;
    transferring[corner] = false;
    lastTransfer[corner] = -1000;
    changed();
    level.playSound(
        null, worldPosition, SoundEvents.AMETHYST_BLOCK_PLACE, SoundSource.BLOCKS, .5f, 1.35f);
    return true;
  }

  public boolean infuseFrom(InfusionDonor contributor, int corner) {
    if (!(level instanceof ServerLevel)
        || corner < 0
        || corner >= 4
        || contributor.donorEntity().level() != level
        || PedestalInfusion.forInput(shards[corner]) == null
        || !contributor.canDonate(shardPosition(corner))) return false;
    UUID id = contributor.donorEntity().getUUID();
    if (donors[corner] != null && !id.equals(donors[corner])
        && !contributor.sharesCornerWith(donors[corner])) return false;
    // The block's interval owns payment and fair scheduling for every donor type.
    donors[corner] = id;
    setChanged();
    return true;
  }

  private void transferSound() {
    if (level.getGameTime() < nextTransferSound) return;
    level.playSound(
        null,
        worldPosition,
        SoundEvents.AMETHYST_BLOCK_CHIME,
        SoundSource.BLOCKS,
        LuminaConfig.INFUSION_VOLUME,
        .65f + level.random.nextFloat() * .12f);
    nextTransferSound = level.getGameTime() + 12;
  }

  @Override
  protected void saveAdditional(CompoundTag n) {
    super.saveAdditional(n);
    if (automationOwner != null) n.putUUID("AutomationOwner", automationOwner);
    n.putInt("FluidCreditThirds", fluidCreditThirds);
    if (fluidCreditThirds > 0 && fluidCreditSource != null)
      n.putLong("FluidCreditSource", fluidCreditSource.asLong());
    ListTag credits = new ListTag();
    donorCredit.forEach(
        (id, amount) -> {
          CompoundTag c = new CompoundTag();
          c.putUUID("Id", id);
          c.putInt("Credit", amount);
          credits.add(c);
        });
    n.put("DonorCredits", credits);
    n.putInt("TransferTicks", transferTicks);
    n.putInt("NextCorner", nextCorner);
    ListTag contents = new ListTag();
    for (int i = 0; i < 4; i++) {
      CompoundTag c = new CompoundTag();
      c.put("Item", shards[i].save(new CompoundTag()));
      if (donors[i] != null) c.putUUID("Donor", donors[i]);
      contents.add(c);
    }
    n.put("Corners", contents);
  }

  @Override
  public void load(CompoundTag n) {
    super.load(n);
    automationOwner = n.hasUUID("AutomationOwner") ? n.getUUID("AutomationOwner") : null;
    sources.clear();
    nextSourceScan = 0;
    fluidCreditThirds = Math.max(0, Math.min(2, n.getInt("FluidCreditThirds")));
    fluidCreditSource = fluidCreditThirds > 0 && n.contains("FluidCreditSource")
        ? BlockPos.of(n.getLong("FluidCreditSource")) : null;
    if (fluidCreditSource != null && fluidCreditSource.distSqr(worldPosition) > RESERVOIR_RANGE * RESERVOIR_RANGE)
      fluidCreditSource = null;
    donorCredit.clear();
    for (Tag value : n.getList("DonorCredits", 10)) {
      CompoundTag c = (CompoundTag) value;
      if (c.hasUUID("Id"))
        donorCredit.put(c.getUUID("Id"), Math.max(0, Math.min(2, c.getInt("Credit"))));
    }
    Arrays.fill(shards, ItemStack.EMPTY);
    Arrays.fill(donors, null);
    Arrays.fill(transferring, false);
    Arrays.fill(transferSources, null);
    transferTicks =
        Math.max(0, Math.min(LuminaConfig.INFUSE_INTERVAL.get() - 1, n.getInt("TransferTicks")));
    nextCorner = Math.floorMod(n.getInt("NextCorner"), 4);
    ListTag list = n.getList("Corners", 10);
    for (int i = 0; i < Math.min(4, list.size()); i++) {
      CompoundTag c = list.getCompound(i);
      shards[i] = Fabric.restore(ItemStack.of(c.getCompound("Item").copy()));
      donors[i] = c.hasUUID("Donor") ? c.getUUID("Donor") : null;
      transferring[i] = c.getBoolean("Transferring");
      transferSources[i] = TransferSource.read(c);
      lastTransfer[i] = c.contains("LastTransfer") ? c.getLong("LastTransfer") : -1000;
    }
  }

  @Override
  public CompoundTag getUpdateTag() {
    CompoundTag n = saveWithoutMetadata();
    ListTag list = n.getList("Corners", 10);
    for (int i = 0; i < 4; i++) {
      CompoundTag corner = list.getCompound(i);
      corner.putBoolean("Transferring", transferring[i]);
      corner.putLong("LastTransfer", lastTransfer[i]);
      TransferSource source = transferSource(i);
      if (source != null) source.write(corner);
    }
    return n;
  }

  @Override
  public ClientboundBlockEntityDataPacket getUpdatePacket() {
    return ClientboundBlockEntityDataPacket.create(this);
  }

  @Override
  public AABB getRenderBoundingBox() {
    return new AABB(worldPosition).inflate(Math.max(RESERVOIR_RANGE, LuminaConfig.INFUSE_RANGE.get()) + 2);
  }
}

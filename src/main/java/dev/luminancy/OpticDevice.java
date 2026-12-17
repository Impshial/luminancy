package dev.luminancy;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.capabilities.*;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import net.minecraftforge.items.ItemStackHandler;

public final class OpticDevice extends BlockEntity implements MenuProvider {
  boolean beingPacked;
  private int selection, storedUnits;
  private boolean simulating, powered, sampledPower;
  private UUID operator;
  private Optics.Color storedColor;
  private BeamTrace.Preview guide = BeamTrace.Preview.EMPTY;
  public final ItemStackHandler parts = new ItemStackHandler(2) {
    @Override public int getSlotLimit(int slot) { return 1; }
    @Override public boolean isItemValid(int slot, ItemStack stack) {
      if (slot == 1) return kind() == Optics.Kind.SPLITTER && stack.is(Optics.DAMPENER.get());
      var lens = Optics.lens(stack);
      return lens != null && (kind() == Optics.Kind.RESONATOR && lens == Optics.Color.WHITE
          || kind() == Optics.Kind.SPLITTER && lens != Optics.Color.WHITE);
    }
    @Override public void setStackInSlot(int slot, ItemStack stack) {
      if (stack.isEmpty() || stack.getCount() == 1 && isItemValid(slot, stack)) super.setStackInSlot(slot, stack);
    }
    @Override protected void onContentsChanged(int slot) { refresh(); }
  };
  public final FluidTank tank = new FluidTank(LuminaConfig.RESONATOR_CAPACITY.get(), f -> f.getFluid().isSame(Luminall.SOURCE.get())) {
    @Override protected void onContentsChanged() { dirty(); }
  };
  private LazyOptional<net.minecraftforge.fluids.capability.IFluidHandler> fluid = LazyOptional.of(() -> tank);

  public OpticDevice(BlockPos pos, BlockState state) { super(Optics.ENTITY.get(),pos,state); }
  public Optics.Kind kind() { return ((OpticBlock)getBlockState().getBlock()).kind; }
  public static final int ROTATION_STEPS = 16;
  public static final float STEP_DEGREES = 360f / ROTATION_STEPS;
  public int heading() { return selection % ROTATION_STEPS; }
  public float degrees() {return selection*STEP_DEGREES;}
  public String angleText(){float angle=degrees();return (angle==(int)angle?Integer.toString((int)angle):Float.toString(angle))+"°";}
  public List<BeamTrace.Segment> beams(){return guide.segments();}
  public BeamTrace.Preview previewAt(float angle,java.util.function.Predicate<BlockPos> mayCollect){
    if(!simulating||net.minecraft.util.Mth.wrapDegrees(angle-degrees())==0)return guide;
    double heading=((angle%360.0+360)%360)/STEP_DEGREES;
    return BeamTrace.preview(this,heading,mayCollect);
  }
  public SpectraContents contents(){return new SpectraContents(storedColor,storedUnits);}
  public void setContents(SpectraContents value){storedColor=value.color();storedUnits=value.units();dirty();}
  public boolean simulating() { return simulating; }
  public boolean dampened() { return !parts.getStackInSlot(1).isEmpty(); }
  public String model() {
    String base = kind().id();
    var lens = Optics.lens(parts.getStackInSlot(0));
    return switch(kind()) {
      case RESONATOR -> base+(lens==Optics.Color.WHITE?"_lens":"_empty")+(tank.getFluidAmount()>0?"_filled":"");
      case SPLITTER -> lens == null ? base : base+"_"+lens.id();
      case SPECTRA_COLLECTOR -> base;
      case MIRROR -> base;
    };
  }
  public Component status() {
    return kind() == Optics.Kind.SPECTRA_COLLECTOR
        ? contents().label(SpectraEquipment.collectorCapacity())
        : Component.literal(degrees()+"°");
  }
  public boolean allowed(ServerPlayer p) {
    return level == p.level() && !p.isSpectator() && p.mayBuild() && p.canReach(worldPosition,0)
        && level.mayInteract(p,worldPosition) && LuminaHooks.get().canProcess(p.serverLevel(),worldPosition,p.getUUID());
  }
  public void rotate(int step) {
    if(ExtractionCycles.locked(level,worldPosition))return;
    int next = net.minecraft.util.Mth.clamp(selection + Integer.signum(step), 0, ROTATION_STEPS);
    if (selection == next) return;
    selection = next;
    refresh();
  }
  static int readSelection(CompoundTag data, boolean mirror) {
    if (data.contains("OpticStep16")) return net.minecraft.util.Mth.clamp(data.getInt("OpticStep16"), 0, ROTATION_STEPS);
    if (data.contains("OpticSelection")) return 2 * net.minecraft.util.Mth.clamp(data.getInt("OpticSelection"), 0, 8);
    int step = mirror && data.contains("MirrorStep")
        ? Math.floorMod(data.getInt("MirrorStep"), 16) : 2 * Math.floorMod(data.getInt("Heading"), 8);
    return step == 0 && data.getBoolean("NorthAtEnd") ? ROTATION_STEPS : step;
  }
  void authorize(ServerPlayer p, boolean placement) {
    if ((placement || operator == null) && allowed(p)) {
      operator = p.getUUID();
      setChanged();
    }
  }
  void checkPower() {
    if (kind() != Optics.Kind.RESONATOR || !(level instanceof net.minecraft.server.level.ServerLevel server)) return;
    boolean high = server.hasChunkAt(worldPosition) &&
        (server.getBestNeighborSignal(worldPosition) == 15 || server.getBestNeighborSignal(worldPosition.below()) == 15);
    boolean edge = sampledPower && high && !powered;
    sampledPower = true;
    powered = high;
    if (edge && operator != null) ExtractionCycles.start(this, server, operator);
  }

  void stopPreview(){simulating=false;guide=BeamTrace.Preview.EMPTY;dirty();}
  public void toggle(){if(!ExtractionCycles.locked(level,worldPosition)){simulating=!simulating;refresh();}}
  private BeamTrace.Preview preview(){
    return simulating&&Optics.lens(parts.getStackInSlot(0))==Optics.Color.WHITE
        ?BeamTrace.preview(this,heading(),p->!ExtractionCycles.locked(level,p)):BeamTrace.Preview.EMPTY;
  }
  private void refresh(){if(level!=null&&!level.isClientSide&&kind()==Optics.Kind.RESONATOR)guide=preview();dirty();}
  private void dirty(){setChanged();if(level!=null&&!level.isClientSide)level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),2);}
  public static void tick(Level level,BlockPos pos,BlockState state,OpticDevice device){
    if (!device.sampledPower) device.checkPower();
    if(!device.simulating||level.getGameTime()%10!=0)return;var result=device.preview();
    if(!result.equals(device.guide)){device.guide=result;device.dirty();}
  }
  public void dropParts() {
    if (beingPacked) return;
    for (int i=0;i<parts.getSlots();i++)
      Containers.dropItemStack(level,worldPosition.getX()+.5,worldPosition.getY()+.5,worldPosition.getZ()+.5,parts.extractItem(i,1,false));
  }
  @Override public <T> LazyOptional<T> getCapability(Capability<T> cap, Direction dir) {
    if (cap == ForgeCapabilities.FLUID_HANDLER && kind() == Optics.Kind.RESONATOR) return fluid.cast();
    return super.getCapability(cap,dir);
  }
  @Override public void invalidateCaps() { super.invalidateCaps(); fluid.invalidate(); }
  @Override public void reviveCaps() { super.reviveCaps(); fluid = LazyOptional.of(() -> tank); }
  @Override public Component getDisplayName() { return getBlockState().getBlock().getName(); }
  @Override public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) { return new OpticMenu(id,inv,this); }
  @Override protected void saveAdditional(CompoundTag n) {
    super.saveAdditional(n);
    // BlockItem merges packed NBT over a freshly saved device. Leave the default absent
    // so an old packed OpticSelection or MirrorStep can supply its original direction.
    if(selection!=0)n.putInt("OpticStep16", selection);
    if (operator != null) n.putUUID("Operator", operator);
    n.putBoolean("Simulate",simulating); n.put("Parts",parts.serializeNBT()); n.put("Tank",tank.writeToNBT(new CompoundTag()));
    if (storedColor != null) n.putString("Spectra",storedColor.name());
    n.putInt("Units",storedUnits);
  }
  @Override public void load(CompoundTag n) {
    super.load(n);
    selection = readSelection(n, kind() == Optics.Kind.MIRROR);
    operator = n.hasUUID("Operator") ? n.getUUID("Operator") : null;
    simulating = n.getBoolean("Simulate"); if(n.contains("Parts")) parts.deserializeNBT(n.getCompound("Parts"));
    tank.readFromNBT(n.getCompound("Tank")); storedColor = null;
    storedColor=Optics.Color.stored(n.getString("Spectra"));
    storedUnits = storedColor == null ? 0 : Math.max(0,n.getInt("Units"));
    guide=BeamTrace.Preview.EMPTY;
    if(n.contains("GuideV2")){
      var buf=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.wrappedBuffer(n.getByteArray("GuideV2")));
      try{guide=new BeamTrace.Preview(BeamState.readSegments(buf),n.contains("GuideSample")?BlockPos.of(n.getLong("GuideSample")):null);}finally{buf.release();}
    }
    trackClient();
  }
  @Override public void onLoad(){super.onLoad();trackClient();}
  private void trackClient(){
    if(level!=null&&level.isClientSide)net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT,
        ()->()->dev.luminancy.client.OpticalEffects.track(this));
  }
  @Override public CompoundTag getUpdateTag(){
    var n=saveWithoutMetadata();
    if(!beams().isEmpty()){
      var buf=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
      try{BeamState.writeSegments(buf,beams());var bytes=new byte[buf.readableBytes()];buf.readBytes(bytes);n.putByteArray("GuideV2",bytes);}finally{buf.release();}
      if(guide.samplePlatform()!=null)n.putLong("GuideSample",guide.samplePlatform().asLong());
    }return n;
  }
  @Override public ClientboundBlockEntityDataPacket getUpdatePacket(){return ClientboundBlockEntityDataPacket.create(this);}
  @Override public AABB getRenderBoundingBox(){return new AABB(worldPosition).inflate(.18);}
}

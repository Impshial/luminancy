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
  private int heading, storedUnits;
  private boolean northAtEnd, simulating;
  private Optics.Color storedColor;
  private List<BeamTrace.Segment> beams = List.of();
  public final ItemStackHandler parts = new ItemStackHandler(2) {
    @Override public int getSlotLimit(int slot) { return 1; }
    @Override public boolean isItemValid(int slot, ItemStack stack) {
      if (slot == 1) return kind() == Optics.Kind.SPLITTER && stack.is(Optics.DAMPENER.get());
      var lens = Optics.lens(stack);
      return lens != null && (kind() == Optics.Kind.RESONATOR && lens == Optics.Color.WHITE
          || kind() == Optics.Kind.SPLITTER && lens != Optics.Color.WHITE);
    }
    @Override protected void onContentsChanged(int slot) { refresh(); }
  };
  public final FluidTank tank = new FluidTank(LuminaConfig.RESONATOR_CAPACITY.get(), f -> f.getFluid().isSame(Luminall.SOURCE.get())) {
    @Override protected void onContentsChanged() { dirty(); }
  };
  private LazyOptional<net.minecraftforge.fluids.capability.IFluidHandler> fluid = LazyOptional.of(() -> tank);

  public OpticDevice(BlockPos pos, BlockState state) { super(Optics.ENTITY.get(),pos,state); }
  public Optics.Kind kind() { return ((OpticBlock)getBlockState().getBlock()).kind; }
  public int heading() { return heading; }
  public float degrees() {return northAtEnd && heading==0?360:heading*(kind()==Optics.Kind.MIRROR?22.5f:45f);}
  public String angleText(){float angle=degrees();return (angle==(int)angle?Integer.toString((int)angle):Float.toString(angle))+"°";}
  public List<BeamTrace.Segment> beams(){return beams;}
  public SpectraContents contents(){return new SpectraContents(storedColor,storedUnits);}
  public void setContents(SpectraContents value){storedColor=value.color();storedUnits=value.units();dirty();}
  public boolean simulating() { return simulating; }
  public boolean dampened() { return !parts.getStackInSlot(1).isEmpty(); }
  public String model() {
    String base = kind().id();
    var lens = Optics.lens(parts.getStackInSlot(0));
    return switch(kind()) {
      case RESONATOR -> base+"_empty";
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
    heading = Math.floorMod(heading+step,kind()==Optics.Kind.MIRROR?16:8);
    northAtEnd = heading == 0 && step > 0;
    refresh();
  }
  void stopPreview(){simulating=false;beams=List.of();dirty();}
  public void toggle(){if(!ExtractionCycles.locked(level,worldPosition)){simulating=!simulating;refresh();}}
  private List<BeamTrace.Segment> preview(){
    return simulating&&Optics.lens(parts.getStackInSlot(0))==Optics.Color.WHITE?List.copyOf(BeamTrace.solve(this,true).segments):List.of();
  }
  private void refresh(){if(level!=null&&!level.isClientSide&&kind()==Optics.Kind.RESONATOR)beams=preview();dirty();}
  private void dirty(){setChanged();if(level!=null&&!level.isClientSide)level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),2);}
  public static void tick(Level level,BlockPos pos,BlockState state,OpticDevice device){
    if(!device.simulating||level.getGameTime()%10!=0)return;var result=device.preview();
    if(!result.equals(device.beams)){device.beams=result;device.dirty();}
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
    super.saveAdditional(n); n.putInt("Heading",kind()==Optics.Kind.MIRROR?heading/2:heading); if(kind()==Optics.Kind.MIRROR)n.putInt("MirrorStep",heading); n.putBoolean("NorthAtEnd",northAtEnd);
    n.putBoolean("Simulate",simulating); n.put("Parts",parts.serializeNBT()); n.put("Tank",tank.writeToNBT(new CompoundTag()));
    if (storedColor != null) n.putString("Spectra",storedColor.name());
    n.putInt("Units",storedUnits);
  }
  @Override public void load(CompoundTag n) {
    super.load(n); heading = kind()==Optics.Kind.MIRROR ? Math.floorMod(n.contains("MirrorStep")?n.getInt("MirrorStep"):2*n.getInt("Heading"),16) : Math.floorMod(n.getInt("Heading"),8); northAtEnd = n.getBoolean("NorthAtEnd");
    simulating = n.getBoolean("Simulate"); if(n.contains("Parts")) parts.deserializeNBT(n.getCompound("Parts"));
    tank.readFromNBT(n.getCompound("Tank")); storedColor = null;
    storedColor=Optics.Color.stored(n.getString("Spectra"));
    storedUnits = storedColor == null ? 0 : Math.max(0,n.getInt("Units"));
    beams=List.of();
    if(n.contains("Guide")){
      var buf=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.wrappedBuffer(n.getByteArray("Guide")));
      try{beams=BeamState.readSegments(buf);}finally{buf.release();}
    }
  }
  @Override public void onLoad(){super.onLoad();
    if(level!=null&&level.isClientSide)net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT,
        ()->()->dev.luminancy.client.OpticalEffects.track(this));
  }
  @Override public CompoundTag getUpdateTag(){
    var n=saveWithoutMetadata();
    if(!beams.isEmpty()){
      var buf=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
      try{BeamState.writeSegments(buf,beams);var bytes=new byte[buf.readableBytes()];buf.readBytes(bytes);n.putByteArray("Guide",bytes);}finally{buf.release();}
    }return n;
  }
  @Override public ClientboundBlockEntityDataPacket getUpdatePacket(){return ClientboundBlockEntityDataPacket.create(this);}
  @Override public AABB getRenderBoundingBox(){AABB box=new AABB(worldPosition);for(var b:beams)box=box.minmax(new AABB(b.from(),b.to()));return box;}
}

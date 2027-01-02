package dev.luminancy;

import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;

public final class PlatformSample extends BlockEntity {
  private ItemStack stack=ItemStack.EMPTY;
  private java.util.Map<Optics.Color,Integer> clientSpectra=java.util.Map.of();
  java.util.Map<Optics.Color,Integer> spectra(){
    return level!=null&&level.isClientSide?clientSpectra:SpectraProfiles.lookup(stack);
  }
  private ResourceLocation overheadFeed;
  private LazyOptional<IItemHandler> input=LazyOptional.of(()->new SampleInput(false));
  private LazyOptional<IItemHandler> topInput=LazyOptional.of(()->new SampleInput(true));
  public PlatformSample(BlockPos p,BlockState s){super(SpectraEquipment.SAMPLE.get(),p,s);}
  public ItemStack stack(){return stack;}
  // Only live extraction consumes the contents. Retrieval and breaking take the whole jar.
  ItemStack commitExtraction(){
    if(!(stack.getItem() instanceof SampleJar))return take();
    var filled=stack;
    stack=SampleJar.empty(filled);
    sync();
    return filled;
  }
  public ItemStack take(){var old=stack;stack=ItemStack.EMPTY;overheadFeed=null;sync();return old;}
  boolean fedThrough(BlockState state){
    return overheadFeed!=null&&overheadFeed.equals(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
  }
  private void displayOne(ItemStack offered){stack=offered.copyWithCount(1);sync();}
  private void sync(){setChanged();if(level!=null&&!level.isClientSide)level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),2);}
  private static boolean sampleItem(ItemStack item){
    return !item.isEmpty()&&!(item.getItem() instanceof OpticMountItem)&&!LuminaHooks.get().packingTool(item);
  }

  private final class SampleInput implements IItemHandler {
    private final boolean fromAbove;
    SampleInput(boolean fromAbove){this.fromAbove=fromAbove;}
    @Override public int getSlots(){return 1;}
    @Override public int getSlotLimit(int slot){return slot==0?1:0;}
    @Override public ItemStack getStackInSlot(int slot){return slot==0?stack.copy():ItemStack.EMPTY;}
    @Override public boolean isItemValid(int slot,ItemStack offered){return slot==0&&sampleItem(offered);}
    @Override public ItemStack extractItem(int slot,int amount,boolean simulate){return ItemStack.EMPTY;}

    @Override public ItemStack insertItem(int slot,ItemStack offered,boolean simulate){
      if(!stack.isEmpty()||!isItemValid(slot,offered)||isRemoved()||!(level instanceof ServerLevel world)
          ||ExtractionCycles.locked(world,worldPosition))return offered;
      var above=worldPosition.above();
      var cover=world.getBlockState(above);
      if(cover.getBlock() instanceof OpticBlock)return offered;
      boolean topFeeder=fromAbove&&(cover.hasBlockEntity()||!cover.isCollisionShapeFullBlock(world,above));
      if(!cover.isAir()&&!topFeeder){
        var feeder=world.getBlockEntity(above);
        if(feeder==null||!feeder.getCapability(ForgeCapabilities.ITEM_HANDLER,Direction.DOWN).isPresent())return offered;
      }
      var actor=FakePlayerFactory.getMinecraft(world);
      if(!world.mayInteract(actor,worldPosition)||!LuminaHooks.get().canProcess(world,worldPosition,actor.getUUID()))return offered;
      if(!simulate){
        overheadFeed=cover.isAir()?null:BuiltInRegistries.BLOCK.getKey(cover.getBlock());
        displayOne(offered);
      }
      return ItemHandlerHelper.copyStackWithSize(offered,offered.getCount()-1);
    }
  }

  @Override public <T> LazyOptional<T> getCapability(Capability<T> cap,Direction side){
    return cap==ForgeCapabilities.ITEM_HANDLER?(side==Direction.UP?topInput:input).cast():super.getCapability(cap,side);
  }
  @Override public void invalidateCaps(){super.invalidateCaps();input.invalidate();topInput.invalidate();}
  @Override public void reviveCaps(){
    super.reviveCaps();
    input=LazyOptional.of(()->new SampleInput(false));topInput=LazyOptional.of(()->new SampleInput(true));
  }
  static InteractionResult use(Level w,BlockPos p,Player player,InteractionHand hand,BlockHitResult hit){
    var held=player.getItemInHand(hand);
    if(hand==InteractionHand.MAIN_HAND && held.isEmpty() && player.getOffhandItem().getItem() instanceof OpticMountItem)return InteractionResult.PASS;
    if(player.isShiftKeyDown()||(!held.isEmpty()&&!sampleItem(held)))return InteractionResult.PASS;
    if(!(w.getBlockEntity(p) instanceof PlatformSample s)||!top(p,hit))return InteractionResult.PASS;
    var cover=w.getBlockState(p.above());
    if(!cover.isAir()&&!s.fedThrough(cover))return InteractionResult.PASS;
    if(w.isClientSide)return InteractionResult.SUCCESS;
    if(!(player instanceof ServerPlayer sp)||!sp.canReach(p,0)||sp.isSpectator()||!sp.mayBuild()||!w.mayInteract(sp,p)
        ||!LuminaHooks.get().canProcess(sp.serverLevel(),p,sp.getUUID())||ExtractionCycles.locked(w,p))return InteractionResult.FAIL;
    if(held.isEmpty()&&!s.stack.isEmpty()){player.setItemInHand(hand,s.take());return InteractionResult.CONSUME;}
    if(!held.isEmpty()&&s.stack.isEmpty()){
      GuideProgress.mark(sp,"sample");
      s.displayOne(held);if(!player.getAbilities().instabuild||SampleJar.occupied(held))held.shrink(1);return InteractionResult.CONSUME;
    }
    return InteractionResult.FAIL;
  }
  static boolean top(BlockPos p,BlockHitResult hit){
    var v=hit.getLocation();return hit.getDirection()==Direction.UP || v.y>=p.getY()+.875 || v.y>=p.getY()+.75&&
      Math.abs(v.x-p.getX()-.5)<=.064&&Math.abs(v.z-p.getZ()-.5)<=.064;
  }
  @Override protected void saveAdditional(CompoundTag n){
    super.saveAdditional(n);
    if(!stack.isEmpty())n.put("Sample",stack.save(new CompoundTag()));
    if(overheadFeed!=null)n.putString("OverheadFeed",overheadFeed.toString());
  }
  @Override public void load(CompoundTag n){
    super.load(n);stack=ItemStack.of(n.getCompound("Sample"));
    if(!stack.isEmpty())stack.setCount(1);
    if(n.contains("GuideSpectra")){
      var mix=new java.util.EnumMap<Optics.Color,Integer>(Optics.Color.class);
      var tag=n.getCompound("GuideSpectra");
      for(var color:Optics.Color.values())if(tag.contains(color.id()))mix.put(color,tag.getInt(color.id()));
      clientSpectra=mix;
    }else clientSpectra=java.util.Map.of();
    overheadFeed=!stack.isEmpty()&&n.contains("OverheadFeed")?ResourceLocation.tryParse(n.getString("OverheadFeed")):null;
  }
  @Override public CompoundTag getUpdateTag(){
    var tag=saveWithoutMetadata();
    // An empty update tag is omitted from the block entity packet. Send the cleared slot explicitly.
    if(stack.isEmpty())tag.put("Sample",new CompoundTag());
    else{
      // The animated client preview also needs yields from server data packs.
      var mix=new CompoundTag();
      SpectraProfiles.lookup(stack).forEach((color,units)->mix.putInt(color.id(),units));
      tag.put("GuideSpectra",mix);
    }
    return tag;
  }
  @Override public ClientboundBlockEntityDataPacket getUpdatePacket(){return ClientboundBlockEntityDataPacket.create(this);}
}

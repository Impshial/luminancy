package dev.luminancy;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
public final class SpectraReservoirBlockEntity extends BlockEntity {
  // Keep custom names and item data across legacy conversion and shift pickup.
  // Units live only in this block entity, never in a second saved item stack.
  private CompoundTag itemData=new CompoundTag();
  void remember(ItemStack item){
    itemData=item.hasTag()?item.getTag().copy():new CompoundTag();
    itemData.remove("BlockEntityTag");
    setChanged();
  }
  ItemStack packed(){
    var item=new ItemStack(SpectraEquipment.CONTAINER.get());
    if(!itemData.isEmpty())item.setTag(itemData.copy());
    contents.set(item);
    return item;
  }
  private boolean initialized;
  public boolean initialized(){return initialized;}
  private SpectraContents contents=SpectraContents.EMPTY;
  public SpectraReservoirBlockEntity(BlockPos p,BlockState s){super(SpectraEquipment.STORAGE.get(),p,s);}
  public SpectraContents contents(){return contents;}
  public boolean mounted(){return getBlockState().getValue(SpectraReservoirBlock.MOUNTED);}
  boolean locked(){return mounted() && level instanceof net.minecraft.server.level.ServerLevel server
      && RitualAreas.get(server).locked(worldPosition.below(),server.getGameTime());}
  void settle(SpectraContents value){initialized=true;contents=value;setChanged();}
  void sync(){if(level!=null&&!level.isClientSide)level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),2);}
  public void set(SpectraContents value){settle(value);sync();}
  @Override public net.minecraft.world.phys.AABB getRenderBoundingBox(){
    return new net.minecraft.world.phys.AABB(worldPosition).expandTowards(0,mounted()?.5:0,0);
  }
  @Override public void load(CompoundTag n){super.load(n);initialized=true;contents=SpectraContents.read(n);itemData=n.getCompound("VesselItem").copy();}
  @Override protected void saveAdditional(CompoundTag n){super.saveAdditional(n);contents.write(n);if(!itemData.isEmpty())n.put("VesselItem",itemData.copy());}
  @Override public void onLoad(){super.onLoad();
    if(level!=null&&level.isClientSide)net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT,
        ()->()->dev.luminancy.client.OpticalEffects.track(this));
  }
  @Override public CompoundTag getUpdateTag(){
    var tag=new CompoundTag();contents.write(tag);
    // Empty tags are omitted from update packets. Send zero so clients clear the last Spectra.
    if(contents.units()==0)tag.putInt("Units",0);
    return tag;
  }
  @Override public ClientboundBlockEntityDataPacket getUpdatePacket(){return ClientboundBlockEntityDataPacket.create(this);}
}

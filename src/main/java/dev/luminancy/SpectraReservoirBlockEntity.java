package dev.luminancy;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
public final class SpectraReservoirBlockEntity extends BlockEntity {
  private SpectraContents contents=SpectraContents.EMPTY;
  public SpectraReservoirBlockEntity(BlockPos p,BlockState s){super(SpectraEquipment.STORAGE.get(),p,s);}
  public SpectraContents contents(){return contents;}
  public void set(SpectraContents value){contents=value;setChanged();if(level!=null&&!level.isClientSide)level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),2);}
  @Override public void load(CompoundTag n){super.load(n);contents=SpectraContents.read(n);}
  @Override protected void saveAdditional(CompoundTag n){super.saveAdditional(n);contents.write(n);}
  @Override public void onLoad(){super.onLoad();
    if(level!=null&&level.isClientSide)net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT,
        ()->()->dev.luminancy.client.OpticalEffects.track(this));
  }
  @Override public CompoundTag getUpdateTag(){
    var tag=saveWithoutMetadata();
    // Empty tags are omitted from update packets. Send zero so clients clear the last Spectra.
    if(contents.units()==0)tag.putInt("Units",0);
    return tag;
  }
  @Override public ClientboundBlockEntityDataPacket getUpdatePacket(){return ClientboundBlockEntityDataPacket.create(this);}
}

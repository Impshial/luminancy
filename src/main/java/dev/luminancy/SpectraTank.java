package dev.luminancy;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.state.BlockState;

public final class SpectraTank extends TankCell {
  public static final int CAPACITY=16000;
  private SpectraContents value=SpectraContents.EMPTY;
  public SpectraTank(BlockPos pos,BlockState state){super(Industry.STORAGE.get(),pos,state);}
  @Override public int capacity(){return CAPACITY;}
  @Override public int amount(){return value.units();}
  @Override public Optics.Color kind(){return value.color();}
  @Override void store(Object color,int n){value=new SpectraContents((Optics.Color)color,n);}
  @Override public void load(CompoundTag n){super.load(n);value=SpectraContents.read(n);readFaces(n);refreshed();}
  @Override protected void saveAdditional(CompoundTag tag){super.saveAdditional(tag);value.write(tag);}
  @Override public CompoundTag getUpdateTag(){var n=saveWithoutMetadata();writeFaces(n);return n;}
  @Override public ClientboundBlockEntityDataPacket getUpdatePacket(){return ClientboundBlockEntityDataPacket.create(this);}
}

package dev.luminancy;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.state.BlockState;

public final class SpectraTank extends TankCell {
  public static final int CAPACITY=16000;
  private final boolean creative;
  private SpectraContents value;
  public SpectraTank(BlockPos pos,BlockState state){
    super(Industry.STORAGE.get(),pos,state);
    var block=(SpectraTankBlock)state.getBlock();
    creative=block.creative();
    value=block.supply;
  }
  static Component unlimited(Optics.Color color){
    return Component.translatable("luminancy.spectra.unlimited",color.spectrumName()).withStyle(style->style.withColor(color.rgb));
  }
  @Override public Component inspection(){return creative?unlimited(kind()):super.inspection();}
  @Override public boolean ordinary(){return !creative;}
  @Override boolean accepts(Object type){return !creative && super.accepts(type);}
  @Override int withdraw(Object type,int wanted,boolean commit){
    if(!creative)return super.withdraw(type,wanted,commit);
    return !isRemoved() && type==kind() ? Math.max(0,Math.min(wanted,CAPACITY)) : 0;
  }
  @Override public int capacity(){return CAPACITY;}
  @Override public int amount(){return value.units();}
  @Override public Optics.Color kind(){return value.color();}
  @Override void store(Object color,int n){if(!creative)value=new SpectraContents((Optics.Color)color,n);}
  @Override public void load(CompoundTag n){super.load(n);if(!creative){value=SpectraContents.read(n);readFaces(n);refreshed();}}
  @Override protected void saveAdditional(CompoundTag tag){super.saveAdditional(tag);if(!creative)value.write(tag);}
  @Override public CompoundTag getUpdateTag(){var n=saveWithoutMetadata();writeFaces(n);return n;}
  @Override public ClientboundBlockEntityDataPacket getUpdatePacket(){return ClientboundBlockEntityDataPacket.create(this);}
}

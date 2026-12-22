package dev.luminancy;

import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;

/** Committed, single-color storage shared by item and block serialization. */
public record SpectraContents(Optics.Color color,int units) {
  public static final SpectraContents EMPTY=new SpectraContents(null,0);
  public SpectraContents {if(color==null||color==Optics.Color.WHITE||units<=0){color=null;units=0;}}
  public static SpectraContents read(CompoundTag n){return n==null?EMPTY:new SpectraContents(Optics.Color.stored(n.getString("Spectra")),n.getInt("Units"));}
  public void write(CompoundTag n){
    if(units==0){n.remove("Spectra");n.remove("Units");}
    else{n.putString("Spectra",color.name());n.putInt("Units",units);}
  }
  private static CompoundTag data(ItemStack s){return (s.getItem() instanceof SpectraReservoirItem || s.getItem() instanceof SpectraTankItem)?BlockItem.getBlockEntityData(s):s.getTag();}
  public static int rawUnits(ItemStack s){var n=data(s);return n==null?0:n.getInt("Units");}
  public static SpectraContents of(ItemStack stack){
    if(stack.getItem() instanceof SpectraTankItem t && t.supply.color()!=null)return t.supply;
    return read(data(stack));
  }
  public boolean accepts(Optics.Color incoming){return incoming!=null&&incoming!=Optics.Color.WHITE&&(units==0||color==incoming);}
  public static int capacity(ItemStack stack){return stack.getItem() instanceof SpectraTankItem?SpectraTank.CAPACITY:stack.is(SpectraEquipment.VIAL.get())?LuminaConfig.VIAL_SU.get():LuminaConfig.RESERVOIR_SU.get();}
  public void set(ItemStack stack){
    if(stack.getItem() instanceof SpectraTankItem t && t.supply.color()!=null)return;
    if(stack.getItem() instanceof SpectraReservoirItem || stack.getItem() instanceof SpectraTankItem){
      var old=BlockItem.getBlockEntityData(stack);var n=old==null?new CompoundTag():old.copy();n.remove("id");write(n);
      BlockItem.setBlockEntityData(stack,stack.getItem() instanceof SpectraTankItem ? Industry.STORAGE.get() : SpectraEquipment.STORAGE.get(),n);
    }else{write(stack.getOrCreateTag());if(stack.getTag().isEmpty())stack.setTag(null);}
  }
  public Component label(int cap){return label(color,units,cap);}
  public static Component label(Optics.Color color,int units,int cap){return color==null?Component.translatable("luminancy.spectra.empty",cap):
      Component.translatable("luminancy.spectra.contents",color.spectrumName(),units,cap);}
  public static void tooltip(ItemStack stack,List<Component> out){out.add(of(stack).label(capacity(stack)));}
}

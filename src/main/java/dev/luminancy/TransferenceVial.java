package dev.luminancy;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
public final class TransferenceVial extends Item {
  TransferenceVial(){super(new Properties());}
  @Override public int getMaxStackSize(ItemStack s){return SpectraContents.rawUnits(s)>0?1:super.getMaxStackSize(s);}
  @Override public void appendHoverText(ItemStack s,Level w,List<Component> lines,TooltipFlag f){SpectraContents.tooltip(s,lines);}
}

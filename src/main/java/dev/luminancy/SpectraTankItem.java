package dev.luminancy;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;

public final class SpectraTankItem extends BlockItem {
  SpectraTankItem(){super(Industry.TANK.get(),new Properties());}
  @Override public int getMaxStackSize(ItemStack stack){return SpectraContents.rawUnits(stack)>0 ? 1 : super.getMaxStackSize(stack);}
  @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flags){SpectraContents.tooltip(stack,lines);}
  @Override public void initializeClient(java.util.function.Consumer<net.minecraftforge.client.extensions.common.IClientItemExtensions> out){
    out.accept(new dev.luminancy.client.SpectraContainerItemRenderer.Extension());
  }
}

package dev.luminancy;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;

public final class SpectraTankItem extends BlockItem {
  final SpectraContents supply;
  SpectraTankItem(SpectraTankBlock block){super(block,new Properties());supply=block.supply;}
  @Override public int getMaxStackSize(ItemStack stack){return supply.color()==null && SpectraContents.rawUnits(stack)>0 ? 1 : super.getMaxStackSize(stack);}
  @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flags){
    if(supply.color()==null)SpectraContents.tooltip(stack,lines);
    else lines.add(SpectraTank.unlimited(supply.color()));
  }
  @Override public void initializeClient(java.util.function.Consumer<net.minecraftforge.client.extensions.common.IClientItemExtensions> out){
    out.accept(new dev.luminancy.client.SpectraContainerItemRenderer.Extension());
  }
}

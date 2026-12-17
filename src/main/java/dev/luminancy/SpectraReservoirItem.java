package dev.luminancy;
import java.util.List;
import java.util.function.Consumer;
import dev.luminancy.client.SpectraContainerItemRenderer;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
public final class SpectraReservoirItem extends BlockItem {
  SpectraReservoirItem(){super(SpectraEquipment.RESERVOIR.get(),new Properties());}
  @Override public int getMaxStackSize(ItemStack stack){return SpectraContents.rawUnits(stack)>0?1:super.getMaxStackSize(stack);}
  @Override public void appendHoverText(ItemStack s,Level w,List<Component> lines,TooltipFlag flag){SpectraContents.tooltip(s,lines);}
  @Override public void initializeClient(Consumer<IClientItemExtensions> consumer){
    consumer.accept(new SpectraContainerItemRenderer.Extension());
  }
}

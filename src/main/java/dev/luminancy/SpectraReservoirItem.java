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
  @Override public net.minecraft.world.InteractionResult useOn(net.minecraft.world.item.context.UseOnContext context){
    // Sneaking normally bypasses Block.use. Consume the click even when a transfer is refused.
    var level=context.getLevel();
    var pos=context.getClickedPos();
    if(context.getPlayer()!=null && level.getBlockState(pos).getBlock() instanceof SpectraTankBlock)
      return SpectraReservoirBlock.transferTank(level,pos,context.getPlayer(),context.getHand());
    if(context.getPlayer()!=null && level.getBlockEntity(pos) instanceof SpectraReservoirBlockEntity store)
      return SpectraReservoirBlock.transfer(level,pos,context.getPlayer(),context.getHand(),store);
    // Side clicks on the pylon still mount on top, through ordinary BlockItem placement.
    if(context.getLevel().getBlockState(context.getClickedPos()).is(Ritual.PYLON.get()))
      return place(net.minecraft.world.item.context.BlockPlaceContext.at(
          new net.minecraft.world.item.context.BlockPlaceContext(context),context.getClickedPos(),net.minecraft.core.Direction.UP));
    return super.useOn(context);
  }
  @Override public int getMaxStackSize(ItemStack stack){return SpectraContents.rawUnits(stack)>0?1:super.getMaxStackSize(stack);}
  @Override public void appendHoverText(ItemStack s,Level w,List<Component> lines,TooltipFlag flag){SpectraContents.tooltip(s,lines);}
  @Override public void initializeClient(Consumer<IClientItemExtensions> consumer){
    consumer.accept(new SpectraContainerItemRenderer.Extension());
  }
}

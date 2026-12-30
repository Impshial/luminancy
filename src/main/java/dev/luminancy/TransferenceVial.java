package dev.luminancy;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
public final class TransferenceVial extends Item {
  TransferenceVial(){super(new Properties());}
  @Override public net.minecraft.world.InteractionResult useOn(net.minecraft.world.item.context.UseOnContext context){
    var level=context.getLevel();
    var pos=context.getClickedPos();
    if(context.getPlayer()!=null && !context.getPlayer().isShiftKeyDown() && level.getBlockState(pos).getBlock() instanceof SpectraTankBlock)
      return SpectraReservoirBlock.transferTank(level,pos,context.getPlayer(),context.getHand());
    return super.useOn(context);
  }
  @Override public int getMaxStackSize(ItemStack s){return SpectraContents.rawUnits(s)>0?1:super.getMaxStackSize(s);}
  @Override public void appendHoverText(ItemStack s,Level w,List<Component> lines,TooltipFlag f){SpectraContents.tooltip(s,lines);}
}

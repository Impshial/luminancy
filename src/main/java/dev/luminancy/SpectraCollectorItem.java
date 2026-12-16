package dev.luminancy;

import dev.luminancy.client.CollectorItemRenderer;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

public final class SpectraCollectorItem extends OpticMountItem {
  SpectraCollectorItem(Block block) {
    super(block);
  }

  public static SpectraContents contents(ItemStack stack) {
    return SpectraContents.read(BlockItem.getBlockEntityData(stack));
  }

  @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
    super.appendHoverText(stack, level, lines, flag);
    lines.add(contents(stack).label(SpectraEquipment.collectorCapacity()));
  }

  @Override public void initializeClient(Consumer<IClientItemExtensions> consumer) {
    consumer.accept(new IClientItemExtensions() {
      @Override public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
        return CollectorItemRenderer.INSTANCE;
      }
    });
  }
}

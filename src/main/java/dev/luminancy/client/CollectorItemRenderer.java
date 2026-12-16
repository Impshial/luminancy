package dev.luminancy.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.luminancy.Luminancy;
import dev.luminancy.SpectraCollectorItem;
import dev.luminancy.SpectraEquipment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

public final class CollectorItemRenderer extends BlockEntityWithoutLevelRenderer {
  public static final CollectorItemRenderer INSTANCE = new CollectorItemRenderer(Minecraft.getInstance());
  private static final ResourceLocation HOUSING = Luminancy.id("block/spectra_collector");

  private CollectorItemRenderer(Minecraft mc) {
    super(mc.getBlockEntityRenderDispatcher(), mc.getEntityModels());
  }

  @Override public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose,
                                     MultiBufferSource buffers, int light, int overlay) {
    var mc = Minecraft.getInstance();
    var contents = SpectraCollectorItem.contents(stack);
    if (contents.units() > 0) {
      float fill = Math.min(1, contents.units() / (float)SpectraEquipment.collectorCapacity());
      long ticks = mc.level == null ? 0 : mc.level.getGameTime();
      SpectraReservoirRenderer.renderFill(pose, buffers, ticks, 0, contents.color(), fill, true);
    }
    var housing = mc.getModelManager().getModel(HOUSING);
    for (var part : housing.getRenderPasses(stack, true)) {
      for (var layer : part.getRenderTypes(stack, true)) {
        var vertices = ItemRenderer.getFoilBufferDirect(buffers, layer, true, stack.hasFoil());
        mc.getItemRenderer().renderModelLists(part, stack, light, overlay, pose, vertices);
      }
    }
  }
}

package dev.luminancy.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.luminancy.Luminancy;
import dev.luminancy.Luminall;
import dev.luminancy.SpectraCollectorItem;
import dev.luminancy.SpectraContents;
import dev.luminancy.SpectraEquipment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.common.capabilities.ForgeCapabilities;

public final class SpectraContainerItemRenderer extends BlockEntityWithoutLevelRenderer {
  private static final SpectraContainerItemRenderer INSTANCE = new SpectraContainerItemRenderer(Minecraft.getInstance());
  private static final ResourceLocation COLLECTOR = Luminancy.id("block/spectra_collector");
  private static final ResourceLocation RESERVOIR = Luminancy.id("block/reservoir");

  public static final class Extension implements IClientItemExtensions {
    @Override public BlockEntityWithoutLevelRenderer getCustomRenderer() { return INSTANCE; }
  }

  private SpectraContainerItemRenderer(Minecraft mc) {
    super(mc.getBlockEntityRenderDispatcher(), mc.getEntityModels());
  }

  @Override public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose,
                                     MultiBufferSource buffers, int light, int overlay) {
    if (stack.is(dev.luminancy.Industry.PIPE.get().asItem())) {
      IndustryRenderer.pipeItem(pose, buffers, light);
      return;
    }
    if (stack.is(Luminall.TANK_ITEM.get())) {
      IndustryRenderer.fluidTankItem(stack.getCapability(ForgeCapabilities.FLUID_HANDLER_ITEM)
          .orElse(null), pose, buffers, light);
      return;
    }
    var mc = Minecraft.getInstance();
    boolean collector = stack.getItem() instanceof SpectraCollectorItem;
    var contents = collector ? SpectraCollectorItem.contents(stack) : SpectraContents.of(stack);
    if (stack.getItem() instanceof dev.luminancy.SpectraTankItem) {
      IndustryRenderer.tankItem(contents,pose,buffers,light);
      return;
    }
    if (contents.units() > 0) {
      int capacity = collector ? SpectraEquipment.collectorCapacity() : SpectraContents.capacity(stack);
      float fill = Math.min(1, contents.units() / (float)capacity);
      long ticks = mc.level == null ? 0 : mc.level.getGameTime();
      SpectraReservoirRenderer.renderFill(pose, buffers, ticks, 0, contents.color(), fill, collector);
    }
    var housing = mc.getModelManager().getModel(collector ? COLLECTOR : RESERVOIR);
    for (var part : housing.getRenderPasses(stack, true)) {
      for (var layer : part.getRenderTypes(stack, true)) {
        var vertices = ItemRenderer.getFoilBufferDirect(buffers, layer, true, stack.hasFoil());
        mc.getItemRenderer().renderModelLists(part, stack, light, overlay, pose, vertices);
      }
    }
  }
}

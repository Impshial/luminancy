package dev.luminancy.compat.jade;

import dev.luminancy.Luminancy;
import dev.luminancy.OpticBlock;
import dev.luminancy.OpticDevice;
import dev.luminancy.Optics;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

@WailaPlugin
public final class LuminancyJade implements IWailaPlugin {
  @Override public void registerClient(IWailaClientRegistration registration) {
    registration.registerBlockComponent(CollectorContents.INSTANCE, OpticBlock.class);
  }

  private enum CollectorContents implements IBlockComponentProvider {
    INSTANCE;
    private static final ResourceLocation ID = Luminancy.id("collector_contents");

    @Override public ResourceLocation getUid() { return ID; }

    @Override public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
      if (accessor.getBlockEntity() instanceof OpticDevice device && device.kind() == Optics.Kind.SPECTRA_COLLECTOR)
        tooltip.add(dev.luminancy.client.OpticalEffects.collectorFill(device,0).label());
    }
  }
}

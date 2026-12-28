package dev.luminancy.compat.jade;

import dev.luminancy.Luminancy;
import dev.luminancy.OpticBlock;
import dev.luminancy.OpticDevice;
import dev.luminancy.Optics;
import dev.luminancy.RitualBlock;
import dev.luminancy.RitualEntity;
import dev.luminancy.SpectraReservoirBlock;
import dev.luminancy.SpectraReservoirBlockEntity;
import dev.luminancy.client.RitualView;
import dev.luminancy.client.SpectraReservoirRenderer;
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
    registration.registerBlockComponent(Storage.INSTANCE,dev.luminancy.SpectraTankBlock.class);
    registration.registerBlockComponent(Storage.INSTANCE,dev.luminancy.LuminallTankBlock.class);
    registration.registerBlockComponent(CollectorContents.INSTANCE, OpticBlock.class);
    registration.registerBlockComponent(ReservoirContents.INSTANCE, SpectraReservoirBlock.class);
    registration.registerBlockComponent(PylonContents.INSTANCE, RitualBlock.class);
    registration.usePickedResult(dev.luminancy.Ritual.MOUNTED_CATALYST.get());
  }

  private enum PylonContents implements IBlockComponentProvider {
    INSTANCE;
    private static final ResourceLocation ID=Luminancy.id("pylon_contents");
    @Override public ResourceLocation getUid(){return ID;}
    @Override public void appendTooltip(ITooltip tooltip,BlockAccessor accessor,IPluginConfig config){
      if(accessor.isFakeBlock() || !(accessor.getBlockEntity() instanceof RitualEntity mount) || !mount.pylon())return;
      var reservoir=mount.vessel();
      if(reservoir!=null){
        tooltip.add(reservoir.getBlockState().getBlock().getName());
        tooltip.add(SpectraReservoirRenderer.label(reservoir));
      }else if(!mount.stack().isEmpty()){
        var state=RitualView.forPylon(mount.getBlockPos());
        if(state==null || !state.running(accessor.getLevel().getGameTime()) || state.lane(mount.getBlockPos())>=0)
          tooltip.add(mount.stack().getHoverName());
      }
    }
  }

  private enum Storage implements IBlockComponentProvider {
    INSTANCE;
    @Override public ResourceLocation getUid() { return Luminancy.id("storage"); }
    @Override public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
      if (accessor.getBlockEntity() instanceof dev.luminancy.TankCell tank && (tank.ordinary() || tank instanceof dev.luminancy.SpectraTank))
        tooltip.add(tank.inspection());
    }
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

  private enum ReservoirContents implements IBlockComponentProvider {
    INSTANCE;
    private static final ResourceLocation ID = Luminancy.id("reservoir_contents");

    @Override public ResourceLocation getUid() { return ID; }

    @Override public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
      if (accessor.getBlockEntity() instanceof SpectraReservoirBlockEntity reservoir)
        tooltip.add(SpectraReservoirRenderer.label(reservoir));
    }
  }
}

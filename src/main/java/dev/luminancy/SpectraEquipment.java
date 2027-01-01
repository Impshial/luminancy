package dev.luminancy;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.*;

public final class SpectraEquipment {
  public static final RegistryObject<SpectraReservoirBlock> RESERVOIR=Luminancy.BLOCKS.register("reservoir",SpectraReservoirBlock::new);
  public static final RegistryObject<Item> CONTAINER=Luminancy.ITEMS.register("reservoir",SpectraReservoirItem::new);
  public static final RegistryObject<Item> VIAL=Luminancy.ITEMS.register("transference_vial",TransferenceVial::new);
  public static final RegistryObject<BlockEntityType<PlatformSample>> SAMPLE=Luminancy.BES.register("platform_sample",
      ()->BlockEntityType.Builder.of(PlatformSample::new,Optics.PLATFORM.get()).build(null));
  public static final RegistryObject<BlockEntityType<SpectraReservoirBlockEntity>> STORAGE=Luminancy.BES.register("spectra_reservoir",
      ()->BlockEntityType.Builder.of(SpectraReservoirBlockEntity::new,RESERVOIR.get()).build(null));
  static final RegistryObject<CenteredSocketRecipe.Serializer> SOCKET=Luminancy.SERIALIZERS.register("centered_socket",CenteredSocketRecipe.Serializer::new);
  static final DeferredRegister<SoundEvent> SOUNDS=DeferredRegister.create(ForgeRegistries.SOUND_EVENTS,Luminancy.MOD_ID);
  public static final RegistryObject<SoundEvent> BINDER_WHOOSH=SOUNDS.register("binder_whoosh",()->SoundEvent.createVariableRangeEvent(Luminancy.id("binder_whoosh")));
  public static final RegistryObject<SoundEvent> WHISTLE=SOUNDS.register("falling_whistle",()->SoundEvent.createVariableRangeEvent(Luminancy.id("falling_whistle")));
  public static final RegistryObject<SoundEvent> GROWL=SOUNDS.register("mimic_growl",()->SoundEvent.createVariableRangeEvent(Luminancy.id("mimic_growl")));
  public static final RegistryObject<SoundEvent> BEAM=SOUNDS.register("resonator_beam",()->SoundEvent.createVariableRangeEvent(Luminancy.id("resonator_beam")));
  public static final RegistryObject<SoundEvent> SHUTDOWN=SOUNDS.register("resonator_shutdown",()->SoundEvent.createVariableRangeEvent(Luminancy.id("resonator_shutdown")));
  public static final RegistryObject<Item> MECHANICAL_SOCKET =
      Luminancy.ITEMS.register("platform_socket", () -> new Item(new Item.Properties()));
  static void register(IEventBus bus){
    for(String id:new String[]{"iron_gear","binding_glass","binding_glass_pane"})
      Luminancy.ITEMS.register(id,()->new Item(new Item.Properties()));
    SOUNDS.register(bus);
  }
  public static int collectorCapacity(){return Math.max(2000,Math.max(LuminaConfig.SPECTRA_CAPACITY.get(),LuminaConfig.RESERVOIR_SU.get()));}
}

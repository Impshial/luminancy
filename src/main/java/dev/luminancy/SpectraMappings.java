package dev.luminancy;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.*;

@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID)
public final class SpectraMappings {
  @SubscribeEvent public static void remap(MissingMappingsEvent e){
    for(var m:e.getMappings(ForgeRegistries.Keys.BLOCKS,Luminancy.MOD_ID))
      if(m.getKey().getPath().equals("pedestal"))m.remap(Optics.PLATFORM.get());
      else if(m.getKey().getPath().equals("wandcrafting_cradle"))m.remap(Magic.BLOCKS.get(Magic.Kind.WAND_CRAFTER).get());
    for (var m : e.getMappings(ForgeRegistries.Keys.ITEMS,"luminancy_automatons")) {
      switch (m.getKey().getPath()) {
        case "coal_piece" -> m.remap(Luminancy.COAL_PIECE.get());
        case "charcoal_piece" -> m.remap(Luminancy.CHARCOAL_PIECE.get());
      }
    }
    for(var m:e.getMappings(ForgeRegistries.Keys.ITEMS,Luminancy.MOD_ID)){
      if(m.getKey().getPath().equals("pedestal"))m.remap(Optics.PLATFORM.get().asItem());
      if(m.getKey().getPath().equals("wandcrafting_cradle"))m.remap(Magic.BLOCKS.get(Magic.Kind.WAND_CRAFTER).get().asItem());
      if(m.getKey().getPath().equals("star_salt"))m.remap(Magic.FLUX.get());
      if(m.getKey().getPath().equals("indigo_focal_lens"))m.remap(Optics.LENSES.get(Optics.Color.CYAN).get());
    }
  }
}

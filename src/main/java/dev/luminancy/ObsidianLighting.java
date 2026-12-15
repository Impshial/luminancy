package dev.luminancy;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Luminancy.MOD_ID)
public final class ObsidianLighting {
  @SubscribeEvent
  public static void clearOldLight(ChunkEvent.Load event) {
    if (event.isNewChunk() || !(event.getLevel() instanceof ServerLevel level)) return;
    var chunk = event.getChunk();
    var light = level.getChunkSource().getLightEngine();
    var blockLight = light.getLayerListener(LightLayer.BLOCK);
    // Old saves can retain level 10 inside these opaque blocks until the source is rechecked.
    chunk.findBlocks(state -> state.is(Blocks.CRYING_OBSIDIAN) || state.is(Luminancy.POLISHED_CRYING_OBSIDIAN.get()),
        (pos, state) -> {
          if (blockLight.getLightValue(pos) > 0) {
            light.checkBlock(pos);
            chunk.setUnsaved(true);
          }
        });
  }
}

package dev.luminancy;

import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Cache the emission in block states so lighting threads never have to access inventories. */
@Mod.EventBusSubscriber(modid = Luminancy.MOD_ID)
public final class StorageLight {
  private static final Optics.Color[] COLORS = Optics.Color.values();
  // WHITE (zero) is not storable and represents an empty vessel or an idle duct.
  static final IntegerProperty SPECTRA = IntegerProperty.create("spectra_glow", 0, COLORS.length - 1);
  static final IntegerProperty FLUID = IntegerProperty.create("fluid_light", 0, 15);
  private static final Map<ServerLevel, Set<BlockEntity>> pending = new IdentityHashMap<>();

  static int emission(BlockState state) {
    return state.getValue(SPECTRA) == 0 ? 0 : 6;
  }

  public static int hue(BlockState state) {
    return state.hasProperty(SPECTRA) ? COLORS[state.getValue(SPECTRA)].rgb : Optics.Color.WHITE.rgb;
  }

  // Coalesce transfers and gravity balancing. Loading old chunks also repairs missing light
  // and clears any saved duct glow if the network is no longer moving Spectra.
  static void refresh(BlockEntity entity) {
    if (entity.getLevel() instanceof ServerLevel world && !entity.isRemoved())
      pending.computeIfAbsent(world, key -> new HashSet<>()).add(entity);
  }

  @SubscribeEvent(priority = EventPriority.LOWEST)
  public static void tick(TickEvent.LevelTickEvent event) {
    if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel world)) return;
    var changes = pending.remove(world);
    if (changes == null) return;
    for (var entity : changes) {
      var pos = entity.getBlockPos();
      if (entity.isRemoved() || !world.hasChunkAt(pos) || world.getBlockEntity(pos) != entity) continue;
      var state = entity.getBlockState();
      var next = state;
      if (entity instanceof LuminallTankBlockEntity tank && !tank.collector) {
        var fluid = tank.tank.getFluid();
        int light = fluid.isEmpty() ? 0 : fluid.getFluid().getFluidType().getLightLevel(fluid);
        next = state.setValue(FLUID, Math.max(0, Math.min(15, light)));
      } else if (state.hasProperty(SPECTRA)) {
        var color = entity instanceof Line line ? line.movingColor()
            : entity instanceof SpectraTank tank ? tank.kind()
            : ((SpectraReservoirBlockEntity)entity).contents().color();
        next = state.setValue(SPECTRA, color == null ? 0 : color.ordinal());
      }
      // A glow change doesn't affect the physical connections of neighboring pipes.
      if (next != state) {
        world.setBlock(pos, next, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
      } else if (entity instanceof SpectraTank tank && !tank.ordinary()
          && world.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, pos) < emission(state)) {
        // Older saves already decode to the new creative default but still have unlit light data.
        world.getChunkSource().getLightEngine().checkBlock(pos);
      }
    }
  }

  @SubscribeEvent
  public static void unload(LevelEvent.Unload event) {
    if (event.getLevel() instanceof ServerLevel world) pending.remove(world);
  }

  private StorageLight() {}
}

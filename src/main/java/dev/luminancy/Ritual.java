package dev.luminancy;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.registries.RegistryObject;

public final class Ritual {
  public enum Part { PLATFORM, CORNERSTONE, ALTAR, FOUNDATION, PYLON }
  public static final RegistryObject<RitualBlock> PLATFORM = block("ritual_platform", Part.PLATFORM);
  public static final RegistryObject<StairBlock> STAIRS = Luminancy.BLOCKS.register("ritual_platform_stairs",
      () -> new StairBlock(() -> PLATFORM.get().defaultBlockState(),
          net.minecraft.world.level.block.state.BlockBehaviour.Properties.copy(Blocks.STONE_BRICK_STAIRS)){
        @Override public void onPlace(BlockState s,Level w,BlockPos pos,BlockState old,boolean moving){
          super.onPlace(s,w,pos,old,moving);
          if(w instanceof ServerLevel level)RitualAreas.changed(level,pos);
        }
        @Override public void onRemove(BlockState s,Level w,BlockPos pos,BlockState next,boolean moving){
          super.onRemove(s,w,pos,next,moving);
          if(w instanceof ServerLevel level)RitualAreas.changed(level,pos);
        }
      });
  public static final RegistryObject<RitualBlock> CORNERSTONE = Luminancy.BLOCKS.register("ritual_cornerstone",RitualBlock.Corner::new);
  public static final RegistryObject<RitualBlock> ALTAR = Luminancy.BLOCKS.register("imbuement_altar", () -> new RitualBlock.WithEntity(Part.ALTAR));
  public static final Map<Rank,RegistryObject<RitualBlock>> ALTARS=new EnumMap<>(Rank.class);
  static {
    ALTARS.put(Rank.NOVICE,ALTAR);
    for(var rank:Rank.values())if(rank!=Rank.NOVICE)
      ALTARS.put(rank,Luminancy.BLOCKS.register(rank.id()+"_imbuement_altar",()->new RitualBlock.WithEntity(Part.ALTAR)));
  }
  public static final RegistryObject<RitualBlock> FOUNDATION = block("ring_foundation", Part.FOUNDATION);
  public static final RegistryObject<RitualBlock> PYLON = Luminancy.BLOCKS.register("pylon", () -> new RitualBlock.WithEntity(Part.PYLON));
  public static final RegistryObject<Block> MOUNTED_CATALYST=Luminancy.BLOCKS.register("mounted_catalyst",MountedCatalystBlock::new);
  public static final RegistryObject<BlockEntityType<RitualEntity>> ENTITY = Luminancy.BES.register("ritual_component",
      () -> BlockEntityType.Builder.of(RitualEntity::new, java.util.stream.Stream.concat(ALTARS.values().stream(),java.util.stream.Stream.of(PYLON)).map(RegistryObject::get).toArray(Block[]::new)).build(null));
  public static final List<BlockPos> OFFSETS = RitualLayout.EQUIPMENT;
  public static final int COMPLETE = (1 << 17) - 1;
  public static final int DURATION = 12 * 20;
  // Ring, mist and lightning keyframes share a single animation clock.
  public static final int FRAMES = 160;
  // Spend at impact, leaving one second of rotation and 1.5 seconds for the descent.
  public static final int PAYMENT_TICK = DURATION - 50;
  public static final float IMPACT_FRAME = (float)PAYMENT_TICK * FRAMES / DURATION;

  private static RegistryObject<RitualBlock> block(String id, Part part) {
    return Luminancy.BLOCKS.register(id, () -> new RitualBlock(part));
  }
  static void register() {
    for(var entry:ALTARS.values())if(entry!=ALTAR)
      Luminancy.ITEMS.register(entry.getId().getPath(),()->new BlockItem(entry.get(),new Item.Properties()));
    for (var entry : List.of(PLATFORM, STAIRS, CORNERSTONE, ALTAR, FOUNDATION, PYLON))
      Luminancy.ITEMS.register(entry.getId().getPath(), () -> new BlockItem(entry.get(), new Item.Properties()));
  }
  public static Block required(int index) {
    return index == 0 ? ALTAR.get() : index < 9 ? FOUNDATION.get() : PYLON.get();
  }
}

package dev.luminancy;

import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.common.SoundActions;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fluids.*;
import net.minecraftforge.registries.*;

/** Common registrations; client rendering is initialized only by Forge on the client. */
public final class Luminall {
  public static final int COLOR = 0xffd9bbf5;
  public static final DeferredRegister<FluidType> TYPES =
      DeferredRegister.create(ForgeRegistries.Keys.FLUID_TYPES, Luminancy.MOD_ID);
  public static final DeferredRegister<Fluid> FLUIDS =
      DeferredRegister.create(Registries.FLUID, Luminancy.MOD_ID);
  public static final RegistryObject<FluidType> TYPE =
      TYPES.register(
          "luminall",
          () ->
              new FluidType(
                  FluidType.Properties.create()
                      .density(1100)
                      .viscosity(1500)
                      .canConvertToSource(false)
                      .canHydrate(false)
                      .lightLevel(3)
                      .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)
                      .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY)) {
                @Override
                public void initializeClient(
                    java.util.function.Consumer<
                            net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions>
                        consumer) {
                  dev.luminancy.client.LuminallClient.fluid(consumer);
                }
              });
  public static final RegistryObject<ForgeFlowingFluid.Source> SOURCE =
      FLUIDS.register("luminall", () -> new ForgeFlowingFluid.Source(properties()));
  public static final RegistryObject<ForgeFlowingFluid.Flowing> FLOWING =
      FLUIDS.register("flowing_luminall", () -> new ForgeFlowingFluid.Flowing(properties()));
  public static final RegistryObject<LiquidBlock> LIQUID =
      Luminancy.BLOCKS.register(
          "luminall",
          () ->
              new LiquidBlock(
                  SOURCE, BlockBehaviour.Properties.copy(Blocks.WATER).lightLevel(s -> 3)));
  public static final RegistryObject<Item> BUCKET =
      Luminancy.ITEMS.register(
          "luminall_bucket",
          () ->
              new BucketItem(
                  SOURCE, new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1)));
  public static final RegistryObject<Item> BOTTLE =
      Luminancy.ITEMS.register("luminall_bottle", LuminallBottle::new);
  public static final RegistryObject<LuminallTankBlock> TANK =
      Luminancy.BLOCKS.register("tank", () -> new LuminallTankBlock(false));
  public static final RegistryObject<LuminallTankBlock> CREATIVE_TANK =
      Luminancy.BLOCKS.register("creative_luminall_tank", () -> new LuminallTankBlock(false));
  public static final RegistryObject<LuminallTankBlock> COLLECTOR =
      Luminancy.BLOCKS.register("lumina_collector", () -> new LuminallTankBlock(true));
  public static final RegistryObject<BlockEntityType<LuminallTankBlockEntity>> TANK_BE =
      Luminancy.BES.register(
          "tank", () -> BlockEntityType.Builder.of(LuminallTankBlockEntity::new, TANK.get(), CREATIVE_TANK.get()).build(null));
  public static final RegistryObject<BlockEntityType<LuminallTankBlockEntity>> COLLECTOR_BE =
      Luminancy.BES.register(
          "lumina_collector",
          () -> BlockEntityType.Builder.of(LuminallTankBlockEntity::new, COLLECTOR.get()).build(null));
  public static final RegistryObject<Item> TANK_ITEM =
      Luminancy.ITEMS.register("tank", () -> new LuminallTankItem(TANK.get()));
  public static final RegistryObject<Item> CREATIVE_TANK_ITEM =
      Luminancy.ITEMS.register("creative_luminall_tank", () -> new LuminallTankItem(CREATIVE_TANK.get()));
  public static final RegistryObject<Item> COLLECTOR_ITEM =
      Luminancy.ITEMS.register("lumina_collector", () -> new LuminallTankItem(COLLECTOR.get()));
  public static final RegistryObject<LuminaDrain> DRAIN =
      Luminancy.BLOCKS.register("lumina_drain", LuminaDrain::new);
  public static final RegistryObject<Item> DRAIN_ITEM =
      Luminancy.ITEMS.register(
          "lumina_drain", () -> new BlockItem(DRAIN.get(), new Item.Properties()));
  public static final RegistryObject<FluidSpill> SPILL =
      Luminancy.BLOCKS.register("fluid_spill", FluidSpill::new);

  private static ForgeFlowingFluid.Properties properties() {
    return new ForgeFlowingFluid.Properties(TYPE, SOURCE, FLOWING)
        .bucket(BUCKET)
        .block(LIQUID)
        .tickRate(10)
        .slopeFindDistance(3)
        .levelDecreasePerBlock(1);
  }

  public static void register(IEventBus bus) {
    DeadVegetation.register();
    CollectorRecipe.register();
    TYPES.register(bus);
    FLUIDS.register(bus);
    net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(LuminaCollection.class);
    net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(FluidSpill.class);
  }
}

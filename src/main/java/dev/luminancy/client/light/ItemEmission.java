package dev.luminancy.client.light;

import dev.luminancy.LightingConfig;
import dev.luminancy.SpectraCollectorItem;
import dev.luminancy.SpectraContents;
import dev.luminancy.SpectraEquipment;
import dev.luminancy.SpectraReservoirItem;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.capabilities.ForgeCapabilities;

record ItemEmission(int level, int rgb) {
  static final ItemEmission NONE = new ItemEmission(0, LightSources.WHITE);

  static ItemEmission of(Entity carrier) {
    if (carrier.isSpectator()) return NONE;
    if(carrier instanceof dev.luminancy.Wisp w)return new ItemEmission(14,w.color().rgb);
    if(carrier instanceof dev.luminancy.EnderJelly j)return new ItemEmission(4+j.size()*2,0xba70ff);
    ItemEmission light = NONE;
    if (carrier instanceof LivingEntity living)
      light = stack(living.getMainHandItem(), carrier).mix(stack(living.getOffhandItem(), carrier));
    else if (carrier instanceof ItemEntity drop) light = stack(drop.getItem(), carrier);
    if (carrier.isOnFire()) light = light.mix(new ItemEmission(15, hue(Blocks.FIRE.defaultBlockState())));
    return light;
  }

  private static int hue(BlockState state) {
    return LightSources.hue(state, LightingConfig.STATIC.get(), LightingConfig.VANILLA.get());
  }

  private static ItemEmission stack(ItemStack stack, Entity carrier) {
    if (stack.isEmpty()) return NONE;
    var world = carrier.level();
    BlockPos pos = carrier.blockPosition();
    var captive=dev.luminancy.SampleJar.color(stack);
    if(captive!=null)return new ItemEmission(7,captive.rgb);
    ItemEmission light = NONE;
    if (stack.getItem() instanceof BlockItem item) {
      var state = item.getBlock().defaultBlockState();
      var properties = stack.getTagElement("BlockStateTag");
      if (properties != null) for (String key : properties.getAllKeys()) {
        var property = state.getBlock().getStateDefinition().getProperty(key);
        if (property != null) state = withProperty(state, property, properties.getString(key));
      }
      int level = state.getLightEmission(new CarriedBlockView(world, pos, state, stack), pos);
      if (level > 0) light = new ItemEmission(level, hue(state));
      if (item instanceof SpectraCollectorItem || item instanceof SpectraReservoirItem) {
        var contents = SpectraContents.read(BlockItem.getBlockEntityData(stack));
        int capacity = item instanceof SpectraCollectorItem ? SpectraEquipment.collectorCapacity() : SpectraContents.capacity(stack);
        if (contents.units() > 0)
          light = light.mix(new ItemEmission(2 + LightSources.storageBand(contents.units(), capacity), contents.color().rgb));
      }
    }
    var tank = stack.getCapability(ForgeCapabilities.FLUID_HANDLER_ITEM).resolve();
    if (tank.isPresent()) for (int i = 0; i < tank.get().getTanks(); i++) {
      var fluid = tank.get().getFluidInTank(i);
      if (fluid.isEmpty()) continue;
      int level = fluid.getFluid().getFluidType().getLightLevel(fluid);
      if (level <= 0) continue;
      int rgb = hue(fluid.getFluid().defaultFluidState().createLegacyBlock());
      if (rgb == LightSources.WHITE && LightingConfig.VANILLA.get())
        rgb = IClientFluidTypeExtensions.of(fluid.getFluid()).getTintColor(fluid) & 0xffffff;
      light = light.mix(new ItemEmission(level, rgb));
    }
    var event = new CarriedLightEvent(carrier, stack, light.level, light.rgb);
    MinecraftForge.EVENT_BUS.post(event);
    return event.getLightLevel() == 0 ? NONE : new ItemEmission(event.getLightLevel(), event.getColor());
  }

  private static <T extends Comparable<T>> BlockState withProperty(BlockState state, Property<T> property, String text) {
    return property.getValue(text).map(value -> state.setValue(property, value)).orElse(state);
  }

  private ItemEmission mix(ItemEmission other) {
    if (other.level == 0) return this;
    if (level == 0) return other;
    int total = level + other.level;
    int r = ((rgb >> 16) * level + (other.rgb >> 16) * other.level) / total;
    int g = ((rgb >> 8 & 255) * level + (other.rgb >> 8 & 255) * other.level) / total;
    int b = ((rgb & 255) * level + (other.rgb & 255) * other.level) / total;
    return new ItemEmission(Math.max(level, other.level), r << 16 | g << 8 | b);
  }
}

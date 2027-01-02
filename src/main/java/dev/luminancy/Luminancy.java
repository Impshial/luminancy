package dev.luminancy;

import com.mojang.logging.LogUtils;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.crafting.CraftingHelper;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.*;

@Mod(Luminancy.MOD_ID)
public final class Luminancy {
  public static final String MOD_ID = "luminancy";

  public static ResourceLocation id(String path) {
    return new ResourceLocation(MOD_ID, path);
  }

  public static final DeferredRegister<net.minecraft.world.level.levelgen.feature.Feature<?>>
      FEATURES = DeferredRegister.create(ForgeRegistries.FEATURES, MOD_ID);
  public static final RegistryObject<LumiteFeature> LUMITE_FEATURE =
      FEATURES.register("lumite", LumiteFeature::new);
  public static final DeferredRegister<Block> BLOCKS =
      DeferredRegister.create(ForgeRegistries.BLOCKS, MOD_ID);
  public static final DeferredRegister<Item> ITEMS =
      DeferredRegister.create(ForgeRegistries.ITEMS, MOD_ID);
  public static final DeferredRegister<EntityType<?>> ENTITIES =
      DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MOD_ID);
  public static final DeferredRegister<BlockEntityType<?>> BES =
      DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, MOD_ID);
  public static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
      DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS, MOD_ID);
  public static final DeferredRegister<CreativeModeTab> TABS =
      DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MOD_ID);
  public static final RegistryObject<Block> INFUSER =
      BLOCKS.register("infusing_pedestal", InfuserBlock::new);
  public static final RegistryObject<Block> INFUSED_GLOWSTONE =
      BLOCKS.register("infused_glowstone", () -> new Block(BlockBehaviour.Properties.copy(Blocks.GLOWSTONE)));
  public static final RegistryObject<Block> POLISHED_CRYING_OBSIDIAN =
      BLOCKS.register("polished_crying_obsidian",
          () -> new Block(BlockBehaviour.Properties.copy(Blocks.CRYING_OBSIDIAN).lightLevel(s -> 0)));
  public static final RegistryObject<Item> INFUSED_DUST =
      ITEMS.register("infused_glowstone_dust", () -> new Item(new Item.Properties()));
  public static final RegistryObject<BlockEntityType<Infuser>> INFUSER_BE =
      BES.register(
          "infuser", () -> BlockEntityType.Builder.of(Infuser::new, INFUSER.get()).build(null));
  public static final RegistryObject<Item> COAL_PIECE = ITEMS.register("coal_piece", () -> new FuelPieceItem(Items.COAL));
  public static final RegistryObject<Item> CHARCOAL_PIECE = ITEMS.register("charcoal_piece", () -> new FuelPieceItem(Items.CHARCOAL));
  public static final RegistryObject<Item> OCULUS_LENS = ITEMS.register("oculus_lens", () -> new Item(new Item.Properties()));
  public static final RegistryObject<OculusItem> OCULUS = ITEMS.register("oculus", OculusItem::new);
  public static final RegistryObject<LibrumItem> LIBRUM = ITEMS.register("librum", LibrumItem::new);
  public static final RegistryObject<FixedGridRecipe.Serializer> OCULUS_RECIPE = SERIALIZERS.register("oculus", FixedGridRecipe.Serializer::new);
  public static final RegistryObject<FixedGridRecipe.Serializer> VESTMENT_RECIPE = SERIALIZERS.register("vestment", FixedGridRecipe.Serializer::new);
  public static final RegistryObject<Item> INFUSED_FABRIC = ITEMS.register("infused_fabric", () -> new Item(new Item.Properties()));
  public static final RegistryObject<VestmentItem> HAT = ITEMS.register("hat", () -> new VestmentItem(ArmorItem.Type.HELMET));
  public static final RegistryObject<VestmentItem> ROBES = ITEMS.register("robes", () -> new VestmentItem(ArmorItem.Type.CHESTPLATE));
  public static final RegistryObject<VestmentItem> LEGGINGS = ITEMS.register("leggings", () -> new VestmentItem(ArmorItem.Type.LEGGINGS));
  public static final RegistryObject<VestmentItem> BOOTS = ITEMS.register("boots", () -> new VestmentItem(ArmorItem.Type.BOOTS));
  public static final RegistryObject<Item> EMPTY_CORE =
      ITEMS.register("empty_core", () -> new Item(new Item.Properties()));
  public static final RegistryObject<Item> LUMINANCE_WAND_HEAD =
      ITEMS.register("luminance_wand_head", () -> new Item(new Item.Properties()));
  public static final RegistryObject<Item> LUMINANCE_WAND =
      ITEMS.register("luminance_wand", LuminanceWandItem::new);
  public static final RegistryObject<Item> LUMINA_CORE =
      ITEMS.register("lumina_core", () -> new Item(new Item.Properties()));
  public static final RegistryObject<Block> LUMITE_ORE =
      BLOCKS.register(
          "lumite_ore",
          () ->
              new net.minecraft.world.level.block.DropExperienceBlock(
                  net.minecraft.world.level.block.state.BlockBehaviour.Properties.copy(
                          net.minecraft.world.level.block.Blocks.IRON_ORE)
                      .lightLevel(s -> 0)));
  public static final RegistryObject<Block> DEEPSLATE_LUMITE_ORE =
      BLOCKS.register(
          "deepslate_lumite_ore",
          () ->
              new net.minecraft.world.level.block.DropExperienceBlock(
                  net.minecraft.world.level.block.state.BlockBehaviour.Properties.copy(
                          net.minecraft.world.level.block.Blocks.DEEPSLATE_IRON_ORE)
                      .lightLevel(s -> 0)));
  public static final RegistryObject<Item> LUMITE_SHARD =
      ITEMS.register("lumite_shard", LumiteShardItem::new);
  public static final RegistryObject<SoulVessel> SOUL_VESSEL = ITEMS.register("soul_vessel", SoulVessel::new);
  public static final RegistryObject<SoulCradle> SOUL_CRADLE = BLOCKS.register("soul_cradle", SoulCradle::new);
  public static final RegistryObject<Item> SOUL_CRADLE_ITEM =
      ITEMS.register("soul_cradle", () -> new BlockItem(SOUL_CRADLE.get(), new Item.Properties()));
  public static final RegistryObject<BlockEntityType<SoulCradle.Seat>> SOUL_SEAT =
      BES.register("soul_cradle", () -> BlockEntityType.Builder.of(SoulCradle.Seat::new, SOUL_CRADLE.get()).build(null));
  public static final RegistryObject<MortarBlock> MORTAR = BLOCKS.register("mortar_and_pestle", MortarBlock::new);
  public static final RegistryObject<BlockEntityType<MortarBlock.Placed>> MORTAR_BE =
      BES.register("mortar_and_pestle", () -> BlockEntityType.Builder.of(MortarBlock.Placed::new, MORTAR.get()).build(null));
  public static final RegistryObject<MortarItem> MORTAR_ITEM = ITEMS.register("mortar_and_pestle", MortarItem::new);
  public static final RegistryObject<FixedGridRecipe.Serializer> MORTAR_RECIPE =
      SERIALIZERS.register("mortar_and_pestle", FixedGridRecipe.Serializer::new);
  public static final RegistryObject<Item> LUMITE_DUST = ITEMS.register("lumite_dust", () -> new Item(new Item.Properties()));
  public static final RegistryObject<Item> OXIDIZED_COPPER_INGOT =
      ITEMS.register("oxidized_copper_ingot", () -> new Item(new Item.Properties()));
  public static final RegistryObject<Item> INFUSED_LUMITE =
      ITEMS.register("infused_lumite_shard", () -> new Item(new Item.Properties()));
  public static final RegistryObject<EntityType<LuminaOrb>> LUMINA_ORB =
      ENTITIES.register(
          "lumina_orb",
          () ->
              EntityType.Builder.<LuminaOrb>of(LuminaOrb::new, MobCategory.MISC)
                  .sized(.5f, .5f)
                  .clientTrackingRange(6)
                  .updateInterval(3)
                  .build("lumina_orb"));

  public static final RegistryObject<Block> LANTERN =
      BLOCKS.register("lumina_lantern", () -> new LanternBlock(BlockBehaviour.Properties.copy(Blocks.LANTERN)));

  public Luminancy(FMLJavaModLoadingContext context) {
    var info = context.getContainer().getModInfo();
    LogUtils.getLogger().info("Loaded {} ({}) {}", info.getDisplayName(), info.getModId(), info.getVersion());
    var bus = context.getModEventBus();
    dev.luminancy.felling.Felling.register();
    Wildlife.register(bus);
    Optics.register(bus);
    Ritual.register();
    ITEMS.register("lumite_ore", () -> new BlockItem(LUMITE_ORE.get(), new Item.Properties()));
    ITEMS.register(
        "deepslate_lumite_ore",
        () -> new BlockItem(DEEPSLATE_LUMITE_ORE.get(), new Item.Properties()));
    ITEMS.register("infusing_pedestal", () -> new BlockItem(INFUSER.get(), new Item.Properties()));
    SpectraEquipment.register(bus);
    Fabric.register();
    VestmentsBench.register();
    WandParts.register();
    Magic.register(bus);
    SpellLights.register();
    SpellCompanion.register();
    StoneFigure.register();
    EarthSpells.register();
    Industry.register(bus);
    Afterimage.register(bus);
    ITEMS.register("infused_glowstone", () -> new BlockItem(INFUSED_GLOWSTONE.get(), new Item.Properties()));
    ITEMS.register("polished_crying_obsidian",
        () -> new BlockItem(POLISHED_CRYING_OBSIDIAN.get(), new Item.Properties()));

    ITEMS.register("lumina_lantern", () -> new BlockItem(LANTERN.get(), new Item.Properties()));
    TABS.register("luminancy", () -> CreativeModeTab.builder()
        .title(Component.translatable("itemGroup.luminancy"))
        .icon(() -> new ItemStack(LUMINANCE_WAND.get()))
        .displayItems((parameters, output) -> ITEMS.getEntries().stream().filter(item -> item != INFUSED_FABRIC)
            .forEach(item -> output.accept(item.get())))
        .build());
    net.minecraftforge.common.ForgeMod.enableMilkFluid();
    Luminall.register(bus);
    FEATURES.register(bus);
    BLOCKS.register(bus);
    ITEMS.register(bus);
    ENTITIES.register(bus);
    BES.register(bus);
    SERIALIZERS.register(bus);
    TABS.register(bus);
    context.registerConfig(ModConfig.Type.CLIENT, LightingConfig.SPEC);
    context.registerConfig(ModConfig.Type.SERVER, LuminaConfig.SPEC);
    bus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(() -> {
      Blocks.CRYING_OBSIDIAN.defaultBlockState().lightEmission = 0;
      SpectraIngredient.register();
      WorkshopIngredient.register();
      CraftingHelper.register(id("empty_tank"), EmptyTankIngredient.SERIALIZER);
      CraftingHelper.register(id("usable_mortar"), MortarItem.Usable.SERIALIZER);
    }));
    MinecraftForge.EVENT_BUS.register(LuminaHarvest.class);
    LuminaNetwork.init();
  }
}

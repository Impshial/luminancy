package dev.luminancy;

import java.util.EnumMap;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.*;

public final class Industry {
  static final TagKey<Item> STEEL_TAG = TagKey.create(Registries.ITEM, new net.minecraft.resources.ResourceLocation("forge","ingots/steel"));
  public static final RegistryObject<Item> STEEL = material("steel_ingot");
  public static final RegistryObject<Item> INFUSED_STEEL = material("infused_steel_ingot");
  public static final RegistryObject<Item> CARBON = material("carbonized_iron");
  public static final RegistryObject<SpectraTankBlock> TANK = Luminancy.BLOCKS.register("spectra_tank", SpectraTankBlock::new);
  public static final Map<Optics.Color,RegistryObject<SpectraTankBlock>> CREATIVE_TANKS=new EnumMap<>(Optics.Color.class);
  public static final RegistryObject<LineBlock> CONDUIT = Luminancy.BLOCKS.register("spectra_conduit", () -> new LineBlock(true));
  public static final RegistryObject<LineBlock> PIPE = Luminancy.BLOCKS.register("luminall_pipe", () -> new LineBlock(false));
  public static final RegistryObject<AthanorBlock> ATHANOR = Luminancy.BLOCKS.register("athanor", AthanorBlock::new);
  public static final RegistryObject<BlockEntityType<SpectraTank>> STORAGE = Luminancy.BES.register("spectra_tank",
      () -> BlockEntityType.Builder.of(SpectraTank::new,Stream.concat(Stream.of(TANK),CREATIVE_TANKS.values().stream())
          .map(RegistryObject::get).toArray(Block[]::new)).build(null));
  public static final RegistryObject<BlockEntityType<Line>> LINE = Luminancy.BES.register("transport",
      () -> BlockEntityType.Builder.of(Line::new,PIPE.get(),CONDUIT.get()).build(null));
  public static final RegistryObject<BlockEntityType<Athanor>> FURNACE = Luminancy.BES.register("athanor",
      () -> BlockEntityType.Builder.of(Athanor::new,ATHANOR.get()).build(null));
  static final DeferredRegister<RecipeType<?>> TYPES = DeferredRegister.create(Registries.RECIPE_TYPE,Luminancy.MOD_ID);
  public static final RegistryObject<RecipeType<AthanorRecipe>> TYPE = TYPES.register("athanor", () -> RecipeType.simple(Luminancy.id("athanor")));
  static final RegistryObject<AthanorRecipe.Serializer> SERIALIZER = Luminancy.SERIALIZERS.register("athanor",AthanorRecipe.Serializer::new);
  static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU,Luminancy.MOD_ID);
  public static final RegistryObject<MenuType<AthanorMenu>> MENU = MENUS.register("athanor", () -> IForgeMenuType.create(AthanorMenu::new));

  public static final RegistryObject<ArtisanBlock> ARTISAN = Luminancy.BLOCKS.register("artisans_bench",ArtisanBlock::new);
  public static final RegistryObject<BlockEntityType<ArtisanBench>> BENCH = Luminancy.BES.register("artisans_bench",
      () -> BlockEntityType.Builder.of(ArtisanBench::new,ARTISAN.get()).build(null));
  public static final RegistryObject<MenuType<AltarMenu>> ALTAR_MENU = MENUS.register("imbuement_altar", () -> IForgeMenuType.create(AltarMenu::new));
  public static final RegistryObject<MenuType<ArtisanMenu>> ARTISAN_MENU = MENUS.register("artisans_bench", () -> IForgeMenuType.create(ArtisanMenu::new));
  public static final RegistryObject<RecipeType<ArtisanRecipe>> ARTISAN_TYPE = TYPES.register("artisan",()->RecipeType.simple(Luminancy.id("artisan")));
  static final RegistryObject<ArtisanRecipe.Serializer> ARTISAN_SERIALIZER = Luminancy.SERIALIZERS.register("artisan",ArtisanRecipe.Serializer::new);
  public static final RegistryObject<Item> BASE=material("catalyst_base");
  public enum Catalyst {
    ATTRACTION(Optics.Color.CYAN,Items.IRON_BLOCK),
    EXPANSION(Optics.Color.BLUE,Items.TNT),
    COMBUSTION(Optics.Color.ORANGE,Items.FIRE_CHARGE),
    PROPAGATION(Optics.Color.VIOLET,Items.REPEATER),
    COMPACTION(Optics.Color.YELLOW,Items.PISTON),
    GROWTH(Optics.Color.GREEN,Items.BONE_MEAL),
    SEPARATION(Optics.Color.VIOLET,Items.IRON_BARS),
    PASSAGE(Optics.Color.GREEN,Items.LEATHER),
    SWEEP(Optics.Color.RED,Items.FEATHER),
    DIFFUSION(Optics.Color.YELLOW,Items.HONEYCOMB),
    PERCEPTION(Optics.Color.YELLOW,Items.PRISMARINE_CRYSTALS),
    TRACTION(Optics.Color.RED,Items.LEAD),
    ACCELERATION(Optics.Color.RED,Items.SUGAR),
    INSIGHT(Optics.Color.VIOLET,Items.SPYGLASS),
    RENEWAL(Optics.Color.GREEN,Items.GOLDEN_APPLE),
    QUENCHING(Optics.Color.GREEN,Items.SNOWBALL),
    SOUL_BINDING(Optics.Color.VIOLET,Items.SOUL_SAND),
    DISPLACEMENT(Optics.Color.BLUE,Items.ENDER_PEARL),
    ABSORPTION(Optics.Color.GREEN,Items.GHAST_TEAR),
    CONDUCTION(Optics.Color.YELLOW,Items.LIGHTNING_ROD),
    RUPTURE(Optics.Color.RED,Items.POINTED_DRIPSTONE);

    public final RegistryObject<Item> item;
    public final Optics.Color color;
    public final Item ingredient;
    Catalyst(Optics.Color color,Item ingredient){
      this.color=color;
      this.ingredient=ingredient;
      item=material(name().toLowerCase(java.util.Locale.ROOT)+"_catalyst");
    }
  }
  // Load the complete family during deferred registration.
  private static final Catalyst[] CATALYSTS=Catalyst.values();
  public static final RegistryObject<Item> ATTRACTION=Catalyst.ATTRACTION.item,
      EXPANSION=Catalyst.EXPANSION.item, COMBUSTION=Catalyst.COMBUSTION.item;

  public static Optics.Color catalyst(ItemStack stack){
    if(!stack.isEmpty())for(var type:CATALYSTS)if(stack.is(type.item.get()))return type.color;
    return null;
  }

  private static RegistryObject<Item> material(String id) { return Luminancy.ITEMS.register(id, () -> new Item(new Item.Properties())); }
  static void register(IEventBus bus) {
    Luminancy.ITEMS.register("spectra_tank",() -> new SpectraTankItem(TANK.get()));
    for(var color:Optics.Color.values()){
      if(color==Optics.Color.WHITE)continue;
      String id="creative_"+color.id()+"_spectra_tank";
      var tank=Luminancy.BLOCKS.register(id,()->new SpectraTankBlock(color));
      CREATIVE_TANKS.put(color,tank);
      Luminancy.ITEMS.register(id,()->new SpectraTankItem(tank.get()));
    }
    Luminancy.ITEMS.register("luminall_pipe", () -> new BlockItem(PIPE.get(), new Item.Properties()) {
      @Override public void initializeClient(java.util.function.Consumer<net.minecraftforge.client.extensions.common.IClientItemExtensions> out) {
        out.accept(new dev.luminancy.client.SpectraContainerItemRenderer.Extension());
      }
    });
    for (var block : java.util.List.of(CONDUIT,ATHANOR,ARTISAN))
      Luminancy.ITEMS.register(block.getId().getPath(), () -> new BlockItem(block.get(),new Item.Properties()));
    MENUS.register(bus);
    TYPES.register(bus);
  }
}

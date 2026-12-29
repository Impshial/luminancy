package dev.luminancy;

import java.util.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.*;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.*;

public final class Magic {
  public enum Kind { ORRERY, ALCHEMY_TABLE, WAND_CRAFTER }
  public static final Map<Kind,RegistryObject<StationBlock>> BLOCKS=new EnumMap<>(Kind.class);
  public static final Map<Rank,RegistryObject<Item>> THREAD=new EnumMap<>(Rank.class);
  public static final RegistryObject<BlockEntityType<Station>> ENTITY=Luminancy.BES.register("workstation",()->
      BlockEntityType.Builder.of(Station::new,BLOCKS.values().stream().map(RegistryObject::get).toArray(StationBlock[]::new)).build(null));
  public static final RegistryObject<MenuType<StationMenu>> MENU=Industry.MENUS.register("workstation",()->IForgeMenuType.create(StationMenu::new));
  public static final RegistryObject<RecipeType<MagicRecipe>> TYPE=Industry.TYPES.register("magic",()->RecipeType.simple(Luminancy.id("magic")));
  static final RegistryObject<MagicRecipe.Serializer> SERIALIZER=Luminancy.SERIALIZERS.register("magic",MagicRecipe.Serializer::new);

  static final RegistryObject<Item> FLUX=Luminancy.ITEMS.register("astral_flux",()->new Item(new Item.Properties()));
  static void register(IEventBus bus){
    SpellTerrain.register();
    for(var kind:Kind.values()){
      var id=kind.name().toLowerCase(Locale.ROOT);
      var block=Luminancy.BLOCKS.register(id,()->new StationBlock(kind));
      BLOCKS.put(kind,block);
      Luminancy.ITEMS.register(id,()->new BlockItem(block.get(),new Item.Properties()));
    }
    for(var rank:Rank.values())if(rank!=Rank.NOVICE)
      THREAD.put(rank,Luminancy.ITEMS.register(List.of("","infused","gilded","prismatic","celestial").get(rank.ordinal())+"_thread",()->new Item(new Item.Properties())));

    DeferredRegister<Potion> potions=DeferredRegister.create(Registries.POTION,Luminancy.MOD_ID);
    potions.register("starlight",()->new Potion(new MobEffectInstance(MobEffects.NIGHT_VISION,7200),new MobEffectInstance(MobEffects.MOVEMENT_SPEED,2400)));
    potions.register("aegis",()->new Potion(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE,3600,1),new MobEffectInstance(MobEffects.FIRE_RESISTANCE,3600)));
    potions.register(bus);
  }
}

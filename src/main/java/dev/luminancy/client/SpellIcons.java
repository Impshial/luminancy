package dev.luminancy.client;

import dev.luminancy.Spell;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

final class SpellIcons {
  static ItemStack of(Spell spell){
    return new ItemStack(switch(spell){
      case SIGHT -> Items.SPYGLASS;
      case LIFT -> Items.RABBIT_FOOT;
      case RAIN -> Items.WATER_BUCKET;
      case CLEAR -> Items.SUNFLOWER;
      case BOLT -> Items.LIGHTNING_ROD;
      case FLOAT -> Items.GRASS_BLOCK;
      case SHATTER -> Items.DIAMOND_PICKAXE;
      case STORM -> Items.TRIDENT;
      case CREATE -> Items.STONE;
      case KINDLE -> Items.FLINT_AND_STEEL;
      case MAGE_LIGHT -> Items.TORCH;
      case FEATHER_FALL -> Items.FEATHER;
      case FLOURISH -> Items.BONE_MEAL;
      case FROSTWALK -> Items.BLUE_ICE;
      case REPULSION -> Items.PISTON;
      case SHIELD -> Items.IRON_CHESTPLATE;
      case CONJURE_BRIDGE -> Items.OAK_SLAB;
      case GRAVITY_WELL -> Items.LODESTONE;
      case MASS_LEVITATION -> Items.SHULKER_SHELL;
      case SANCTUARY -> Items.AMETHYST_CLUSTER;
      case FLIGHT -> Items.ELYTRA;
      case GENESIS -> Items.OAK_SAPLING;
      case METEOR -> Items.MAGMA_BLOCK;
      case POLYMORPH -> Items.WHITE_WOOL;
      case TEMPORAL_STASIS -> Items.CLOCK;
      case MAGIC_MISSILE -> Items.SPECTRAL_ARROW;
      case SHEPHERD -> Items.WHEAT;
      case SPEED -> Items.SUGAR;
      case HELLO_KITTY -> Items.COD;
      case EXTINGUISH -> Items.SNOWBALL;
      case POCKET_MAGE_LIGHT -> Items.LANTERN;
      case GUST -> Items.PAPER;
      case MOLTING -> Items.EGG;
      case MOB_MAGNET -> Items.COMPASS;
      case FIREFLY -> Items.GLOW_BERRIES;
      case FIREBALL -> Items.FIRE_CHARGE;
      case CONFUSION -> Items.FERMENTED_SPIDER_EYE;
      case MIMIC -> Items.SLIME_BLOCK;
      case LUGGAGE -> Items.OAK_PLANKS;
      case FIRESTARTER -> Items.BLAZE_POWDER;
      case FAULT_LINE -> Items.CRACKED_STONE_BRICKS;
      case LEGION -> Items.BLACK_CONCRETE;
      case LAUNCH -> Items.FIREWORK_ROCKET;
      case GRAVITY -> Items.PHANTOM_MEMBRANE;
      case LINE_DRAWN -> Items.PURPLE_DYE;
      case PETRIFICATION -> Items.STONE_BRICKS;
      case ERUPTION -> Items.LAVA_BUCKET;
      case DARK_HAND -> Items.BLACK_DYE;
      case SINGULARITY -> Items.ENDER_PEARL;
      case THE_JERICHO -> Items.ENDER_EYE;
    });
  }
}

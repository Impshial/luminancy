package dev.luminancy;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.*;
import net.minecraft.world.food.Foods;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.*;
import static dev.luminancy.Luminancy.*;

public final class Wildlife {
  public static final RegistryObject<EntityType<Wisp>> WISP=mob("wisp",Wisp::new,MobCategory.AMBIENT,.28f,.28f,0xd989ff,0xffffff);
  public static final RegistryObject<EntityType<Lumiray>> RAY=mob("lumiray",Lumiray::new,MobCategory.WATER_CREATURE,2,.35f,0x17243a,0x3ffaff);
  public static final RegistryObject<EntityType<Nest>> NEST=mob("nest",Nest::new,MobCategory.MONSTER,2,2.5f,0x513028,0xbc5cff);
  public static final RegistryObject<EntityType<Brood>> BROOD=mob("brood",Brood::new,MobCategory.MONSTER,.44f,.36f,0x230f25,0xe739ff);
  public static final RegistryObject<EntityType<Lumideer>> DEER=mob("lumideer",Lumideer::new,MobCategory.CREATURE,.9f,1.6f,0x985437,0xe8bfff);
  public static final RegistryObject<EntityType<WhiteWidow>> WIDOW=mob("white_widow",WhiteWidow::new,MobCategory.MONSTER,1.12f,.77f,0xeee4de,0xff541b);
  public static final RegistryObject<EntityType<Nethermare>> MARE=mob("nethermare",Nethermare::new,MobCategory.CREATURE,1.39648f,1.6f,0x211921,0xff860b);
  public static final RegistryObject<EntityType<EnderJelly>> JELLY=mob("ender_jelly",EnderJelly::new,MobCategory.AMBIENT,1.5f,.75f,0xcaaaff,0x911aff);
  public static final RegistryObject<EntityType<EnderCube>> CUBE=mob("ender_cube",EnderCube::new,MobCategory.MONSTER,.5f,.5f,0x191023,0xc542ff);

  public static final RegistryObject<SampleJar> JAR=ITEMS.register("sample_jar",SampleJar::new);
  public static final RegistryObject<Item> ANTLER=item("antler"), INFUSED_ANTLER=item("infused_antler"), APPLE=item("infused_apple");
  public static final RegistryObject<Block> WEB=BLOCKS.register("nether_web",NetherWeb::new);
  public static final RegistryObject<Block> GEL=BLOCKS.register("ender_gel_block",EnderGel::new);
  private static final DeferredRegister<SoundEvent> SOUNDS=DeferredRegister.create(ForgeRegistries.SOUND_EVENTS,MOD_ID);
  private static final Map<String,RegistryObject<SoundEvent>> calls=new HashMap<>();
  private static RegistryObject<Item> item(String name){return ITEMS.register(name,()->new Item(new Item.Properties()));}
  private static <T extends Mob> RegistryObject<EntityType<T>> mob(String name, EntityType.EntityFactory<T> factory,
      MobCategory category,float width,float height,int primary,int spots){
    var type=ENTITIES.register(name,()->{
      var builder=EntityType.Builder.of(factory,category).sized(width,height).clientTrackingRange(10).updateInterval(3);
      if(name.equals("white_widow")||name.equals("nethermare"))builder.fireImmune();
      return builder.build(id(name).toString());
    });
    ITEMS.register(name+"_spawn_egg",()->new ForgeSpawnEggItem(type,primary,spots,new Item.Properties()));
    return type;
  }
  static SoundEvent sound(String name){return calls.get(name).get();}
  static void register(IEventBus bus){
    for(String name:List.of("brood_membrane","nest_heart","ender_membrane","ender_gel"))item(name);
    ITEMS.register("nether_silk",()->new Item(new Item.Properties().fireResistant()));
    ITEMS.register("raw_venison",()->new Item(new Item.Properties().food(Foods.PORKCHOP)));
    ITEMS.register("cooked_venison",()->new Item(new Item.Properties().food(Foods.COOKED_PORKCHOP)));
    ITEMS.register("nether_web",()->new BlockItem(WEB.get(),new Item.Properties().fireResistant()));
    ITEMS.register("ender_gel_block",()->new BlockItem(GEL.get(),new Item.Properties()));
    for(var key:List.of("wisp","lumiray","nest_pulse","nest_scratch","nest_alarm","brood","lumideer","jelly","cube","blink","gel")){
      calls.put(key,SOUNDS.register(key,()->SoundEvent.createVariableRangeEvent(id(key))));
    }
    FEATURES.register("nether_web",NetherWeb.Patches::new);
    SOUNDS.register(bus);
    bus.addListener(Wildlife::attributes);
  }
  static void attributes(EntityAttributeCreationEvent event){
    event.put(WISP.get(),Wisp.stats().build());
    event.put(RAY.get(),Lumiray.stats().build());
    event.put(NEST.get(),Nest.stats().build());
    event.put(BROOD.get(),Brood.stats().build());
    event.put(DEER.get(),Lumideer.stats().build());
    event.put(WIDOW.get(),WhiteWidow.stats().build());
    event.put(MARE.get(),net.minecraft.world.entity.animal.horse.AbstractHorse.createBaseHorseAttributes().build());
    event.put(JELLY.get(),EnderJelly.stats().build());
    event.put(CUBE.get(),EnderCube.stats().build());
  }
  static AABB placementBox(Mob mob){
    return mob instanceof EnderJelly jelly?jelly.space():mob.getBoundingBox();
  }
  static boolean loaded(ServerLevel l,AABB box){
    return l.getWorldBorder().isWithinBounds(box.minX,box.minZ)&&l.getWorldBorder().isWithinBounds(box.maxX,box.maxZ)
        &&box.minY>=l.getMinBuildHeight()&&box.maxY<l.getMaxBuildHeight()
        &&l.hasChunksAt(BlockPos.containing(box.minX,box.minY,box.minZ),BlockPos.containing(box.maxX,box.maxY,box.maxZ));
  }
  static boolean water(ServerLevel l,AABB box){
    if(!loaded(l,box))return false;
    for(var p:BlockPos.betweenClosed(BlockPos.containing(box.minX,box.minY,box.minZ),BlockPos.containing(box.maxX,box.maxY,box.maxZ)))
      if(!l.getFluidState(p).is(FluidTags.WATER))return false;
    return true;
  }
  static boolean suitable(ServerLevel l,Mob mob,AABB box){
    if(mob instanceof Nest n)return n.anchored()&&!l.containsAnyLiquid(box);
    if(mob instanceof Lumiray)return water(l,box.deflate(.001));
    if(mob instanceof EnderJelly||mob instanceof Brood||mob instanceof Wisp)return !l.containsAnyLiquid(box);
    if(mob instanceof EnderCube)return SafeLanding.ground(l,mob,box);
    return true;
  }
}

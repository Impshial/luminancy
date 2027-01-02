package dev.luminancy.felling;

import com.mojang.authlib.GameProfile;
import dev.luminancy.Luminancy;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.*;

/** Shared animated timber. Add-ons supply their work area, actor and claim checks. */
public final class Felling {
  public static final RegistryObject<EntityType<Timber>> TIMBER=Luminancy.ENTITIES.register("fallen_timber",
      ()->EntityType.Builder.of(Timber::new,MobCategory.MISC).sized(1,1).clientTrackingRange(12)
          .updateInterval(5).build("luminancy:fallen_timber"));
  public static void register(){
    MinecraftForge.EVENT_BUS.register(PlayerFelling.class);
    MinecraftForge.EVENT_BUS.register(Felling.class);
  }
  @SubscribeEvent public static void remap(MissingMappingsEvent event){
    for(var m:event.getMappings(ForgeRegistries.Keys.ENTITY_TYPES,"luminancy_automatons"))
      if(m.getKey().getPath().equals("fallen_timber"))m.remap(TIMBER.get());
  }
  static boolean axe(ItemStack s){
    return !s.isEmpty()&&(s.getItem() instanceof AxeItem||s.is(ItemTags.AXES)
        ||s.is(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM,Luminancy.id("axes"))))
        &&(!s.isDamageableItem()||s.getDamageValue()<s.getMaxDamage());
  }
  public interface Area {
    BlockPos getBlockPos();
    int workRange();
    UUID fellingOwner();
    void reportFelling(String reason);
    default boolean approves(BlockPos root){return false;}
    default boolean approves(Timber timber){return false;}
  }
  public interface Worker {
    UUID getUUID();
    UUID fellingOwner();
    boolean inReach(BlockPos p);
    ItemStack activeTool();
    boolean workingOn(UUID timber);
    void moveClearOf(Timber timber);
    ItemStack storeTimber(ItemStack stack);
    void cargoFull();
    void wear(int amount);
  }
  public enum Action { CUT,FALL,PROCESS }
  public interface Restrictions {
    default boolean reserved(ServerLevel l,BlockPos p){return false;}
    default boolean protectedAt(ServerLevel l,BlockPos p){return false;}
    default boolean building(ServerLevel l,BlockPos p){return false;}
    default boolean structure(ServerLevel l,BlockPos p,Object project){return false;}
    default void changed(ServerLevel l,BlockPos p){}
    default boolean allowed(ServerLevel l,BlockPos p,UUID owner,Action action){return true;}
  }
  private static final java.util.List<Restrictions> policies=new java.util.concurrent.CopyOnWriteArrayList<>();
  public static void registerRestrictions(Restrictions policy){policies.add(java.util.Objects.requireNonNull(policy));}
  static boolean allowed(ServerLevel l,BlockPos p,UUID owner,Action action){
    if(owner==null||!l.hasChunkAt(p)||l.isOutsideBuildHeight(p)||!l.getWorldBorder().isWithinBounds(p))return false;
    for(var policy:policies)if(!policy.allowed(l,p,owner,action))return false;
    var actor=FakePlayerFactory.get(l,new GameProfile(owner,"[Luminancy]"));
    return l.mayInteract(actor,p)&&!MinecraftForge.EVENT_BUS.post(new BlockEvent.BreakEvent(l,p,l.getBlockState(p),actor));
  }
  static boolean reserved(ServerLevel l,BlockPos p){return policies.stream().anyMatch(r->r.reserved(l,p));}
  static boolean protectedAt(ServerLevel l,BlockPos p){return policies.stream().anyMatch(r->r.protectedAt(l,p));}
  static boolean building(ServerLevel l,BlockPos p){return policies.stream().anyMatch(r->r.building(l,p));}
  static boolean structure(ServerLevel l,BlockPos p,Object project){return policies.stream().anyMatch(r->r.structure(l,p,project));}
  static void changed(ServerLevel l,BlockPos p){for(var policy:policies)policy.changed(l,p);}
}

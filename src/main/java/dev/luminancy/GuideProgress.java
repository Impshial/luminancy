package dev.luminancy;

import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/** Server evidence only. Inventory sightings are deliberately distinct from crafts and builds. */
@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID)
final class GuideProgress {
  private static final Set<String> CRAFTS=Set.of(
      "oculus","oculus_lens","lumina_collector","infusing_pedestal","empty_core","lumina_core",
      "luminance_wand_head","luminance_wand","lumina_drain","binding_glass","reservoir","transference_vial",
      "iron_gear","platform_socket","platform","resonator","white_focal_lens","spectra_collector",
      "mirror","splitter","dampener","tank","luminall_pipe","spectra_tank","spectra_conduit","athanor",
      "artisans_bench","orrery","vestments_bench","wand_crafter","alchemy_table","imbuement_altar",
      "ritual_platform","ritual_cornerstone","ring_foundation","pylon","catalyst_base","infused_thread");
  private static final Set<String> GOODS=Set.of("infused_lumite_shard","luminall_bucket","carbonized_iron",
      "steel_ingot","infused_steel_ingot","hat","robes","leggings","boots");
  static void mark(ServerPlayer p,String key){Knowledge.get(p.server).mark(p.getUUID(),key);}
  private static String item(ItemStack s){
    var id=ForgeRegistries.ITEMS.getKey(s.getItem());
    return id!=null&&id.getNamespace().equals(Luminancy.MOD_ID)?id.getPath():"";
  }
  @SubscribeEvent public static void crafted(PlayerEvent.ItemCraftedEvent e){
    if(e.getEntity() instanceof ServerPlayer p){
      String id=item(e.getCrafting());
      if(CRAFTS.contains(id))mark(p,id);
    }
  }

  private static void inspect(ServerPlayer p,ItemStack s){
    if(s.isEmpty())return;
    if(s.is(net.minecraft.tags.ItemTags.WOOL))mark(p,"wool");
    var id=item(s);
    if(id.isEmpty())return;
    if(SpectraIngredient.raw(s)){
      // Vanilla inventory_changed cannot test a missing OR zero partial charge.
      var k=Knowledge.get(p.server);
      if(!k.history(p.getUUID()).getBoolean("lumite_shard")){
        var recipe=p.server.getAdvancements().getAdvancement(Luminancy.id("recipes/librum"));
        if(recipe!=null)p.getAdvancements().award(recipe,"has_raw_shard");
        mark(p,"lumite_shard");
      }
    }
    if(GOODS.contains(id))mark(p,id);
    if(id.endsWith("_fabric"))mark(p,id.contains("infused")?"infused_fabric":"fabric");
    if(id.equals("attraction_catalyst"))mark(p,"catalyst");
    if(id.endsWith("_focal_lens")&&!id.equals("white_focal_lens"))mark(p,"filter");
    if(s.getItem() instanceof VestmentItem){
      if(VestmentItem.hasLens(s))mark(p,"hat_lens");
      if(Rank.of(s)!=Rank.NOVICE)mark(p,"upgrade_clothes");
      if(Rank.outfit(p)!=null)mark(p,"outfit");
    }
    if(s.getItem() instanceof TransmutationCrystal)mark(p,"transmutation");
    if(s.getItem() instanceof WandParts.Crystal)mark(p,"wand_crystal");
    if(id.equals("luminance_wand")){
      if(Lumina.charge(s)>0)mark(p,"charge");
      if(!Spell.prepared(s).isEmpty())mark(p,"prepare");
      if(Spell.active(s)!=null)mark(p,"select");
      if(Rank.of(s)!=Rank.NOVICE)mark(p,"upgrade_wand");
    }
    if(id.equals("transference_vial")||id.equals("reservoir")){
      var content=SpectraContents.of(s);
      if(content.units()>0)mark(p,"spectra");
      if(content.color()==Optics.Color.ORANGE)mark(p,id.equals("reservoir")?"ignis":"ignis_vial");
    }
  }
  private static void watch(ServerPlayer p){
    p.inventoryMenu.addSlotListener(new ContainerListener(){
      public void slotChanged(AbstractContainerMenu menu,int slot,ItemStack stack){
        // Exclude the crafting result preview and all inputs.
        if(menu.getSlot(slot).container==p.getInventory())inspect(p,stack);
      }
      public void dataChanged(AbstractContainerMenu menu,int key,int value){}
    });
    for(int i=0;i<p.getInventory().getContainerSize();i++)inspect(p,p.getInventory().getItem(i));
  }
  static void join(ServerPlayer p,Knowledge k){
    var id=p.getUUID();
    k.history(id);
    for(var name:CRAFTS){
      var item=ForgeRegistries.ITEMS.getValue(Luminancy.id(name));
      if(item!=null&&p.getStats().getValue(Stats.ITEM_CRAFTED,item)>0)k.mark(id,name);
    }
    if(!k.members(id).equals(Set.of(id)))k.mark(id,"member");
    mined(p,k);
    watch(p);
    k.syncGuide(p,true);
  }
  private static void mined(ServerPlayer p,Knowledge k){
    if(!k.history(p.getUUID()).getBoolean("ore")&&
        (p.getStats().getValue(Stats.BLOCK_MINED,Luminancy.LUMITE_ORE.get())>0||
        p.getStats().getValue(Stats.BLOCK_MINED,Luminancy.DEEPSLATE_LUMITE_ORE.get())>0))mark(p,"ore");
  }
  @SubscribeEvent public static void respawn(PlayerEvent.PlayerRespawnEvent e){
    if(e.getEntity() instanceof ServerPlayer p)watch(p);
  }
  @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e){
    if(e.phase!=TickEvent.Phase.END||!(e.player instanceof ServerPlayer p))return;
    var k=Knowledge.get(p.server);
    if(p.tickCount%10==0)mined(p,k);
    k.syncGuide(p,false);
  }
  static void usedStation(ServerPlayer p,Magic.Kind kind){
    if(Knowledge.get(p.server).history(p.getUUID()).getBoolean("legacy"))station(p,kind);
  }
  static void station(ServerPlayer p,Magic.Kind kind){
    if(kind!=Magic.Kind.ORRERY)mark(p,kind==Magic.Kind.ALCHEMY_TABLE?"alchemy_station":"wand_station");
  }
  static void usedAltar(ServerPlayer p,net.minecraft.core.BlockPos floor){
    if(Knowledge.get(p.server).history(p.getUUID()).getBoolean("legacy")
        &&RitualAreas.get(p.serverLevel()).formed(p.serverLevel(),floor))mark(p,"formed");
  }
}

package dev.luminancy;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;

/** Run with fresh players in a disposable Forge server after a data reload. */
public final class SpellChecks {
  private static void check(boolean ok,Object what){if(!ok)throw new AssertionError(what);}
  public static void learn(ServerPlayer player,BlockPos pos){
    var world=player.serverLevel();
    var knowledge=Knowledge.get(player.server);
    var id=player.getUUID();
    var recipes=MagicRecipe.all(world,MagicRecipe.Kind.LEARN);
    check(recipes.size()==50&&world.getRecipeManager().getAllRecipesFor(Magic.TYPE.get()).size()==50,"Learn recipe count");
    check(SpellFields.crosses(new Vec3(-5,0,0),new Vec3(4,0,0)),"fast crossing");
    check(!SpellFields.crosses(Vec3.ZERO,new Vec3(.5,0,0)),"inside");
    check(SpellFields.crosses(new Vec3(5,0,0),Vec3.ZERO)&&SpellFields.crosses(Vec3.ZERO,new Vec3(5,0,0)),"entry and exit");
    knowledge.reset(player);
    world.setBlock(pos,Magic.BLOCKS.get(Magic.Kind.WAND_CRAFTER).get().defaultBlockState(),18);
    var station=(Station)world.getBlockEntity(pos);
    var menu=new StationMenu(94,player.getInventory(),station);
    player.containerMenu=menu;
    var inv=station.inventory;
    inv.setItem(0,Rank.MASTER.apply(new ItemStack(Luminancy.LUMINANCE_WAND.get())));
    check(menu.clickMenuButton(player,21)&&menu.options().size()==50,"Learn list");
    var fuel=station.getCapability(ForgeCapabilities.FLUID_HANDLER).orElseThrow(IllegalStateException::new);
    for(var r:recipes){
      var s=r.spell();
      int i=1;
      for(var e:r.items().entrySet())inv.setItem(i++,new ItemStack(e.getKey(),e.getValue()));
      fuel.fill(new FluidStack(Luminall.SOURCE.get(),r.fluid()-1),IFluidHandler.FluidAction.EXECUTE);
      int cell=0;
      for(var e:r.spectra().entrySet()){
        int remaining=e.getValue();
        while(remaining>0){
          var vial=new ItemStack(SpectraEquipment.VIAL.get());
          new SpectraContents(e.getKey(),Math.min(100,remaining)).set(vial);
          station.tanks.transfer(cell++,vial);remaining-=100;
        }
      }
      check(!menu.canLearn(r)&&!station.start(player,r),"low fuel "+s);
      fuel.fill(new FluidStack(Luminall.SOURCE.get(),1),IFluidHandler.FluidAction.EXECUTE);
      var vial=station.tanks.transfer(0,new ItemStack(SpectraEquipment.VIAL.get()));
      check(!menu.canLearn(r)&&!station.start(player,r),"low SU "+s);
      station.tanks.transfer(0,vial);
      var missing=inv.removeItem(1,64);
      check(!menu.canLearn(r)&&!station.start(player,r),"missing ingredient "+s);
      inv.setItem(1,missing);
      check(menu.canLearn(r)&&menu.request(player,StationMenu.Action.LEARN,s.id,-1,menu.wand().copy()),"start "+s);
      for(int tick=1;tick<r.ticks();tick++)station.tick();
      check(!knowledge.knows(id,r)&&station.amount()==r.fluid()&&station.busy(),"duration "+s);
      station.tick();
      check(knowledge.knows(id,r)&&!station.busy()&&station.amount()==0&&inv.getItem(0).isEmpty(),"completion "+s);
      for(int k=0;k<7;k++)check(station.tanks.get(k).units()==0&&inv.getItem(k).isEmpty(),"deduction "+s);
      inv.setItem(0,inv.removeItem(7,1));
      check(menu.clickMenuButton(player,22)&&menu.request(player,StationMenu.Action.PREPARE,s.id,9,menu.wand().copy())
          &&menu.prepared(9)==s&&Spell.enabled(menu.wand(),s),"attune "+s);
      check(menu.clickMenuButton(player,21)&&!menu.canLearn(r),"repeat "+s);
    }
    check(menu.options().isEmpty()&&knowledge.learned(id).size()==50,"final catalog");
    inv.clearContent();menu.removed(player);player.containerMenu=player.inventoryMenu;
    world.removeBlock(pos,false);
  }
}

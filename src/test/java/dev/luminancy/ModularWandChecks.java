package dev.luminancy;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import static dev.luminancy.Optics.Color;

/** Forge integration fixture. Run with fresh survival players and an empty floor in a disposable world. */
public final class ModularWandChecks {
  private final ServerPlayer p;
  private final ServerLevel world;
  private final BlockPos pos;
  public ModularWandChecks(ServerPlayer p,BlockPos pos){
    this.p=p;world=p.serverLevel();this.pos=pos;
  }
  private static void check(boolean ok,String message){
    if(!ok)throw new AssertionError(message);
  }
  private static FluidStack fuel(int n){return new FluidStack(Luminall.SOURCE.get(),n);}
  private static ItemStack vial(Color c,int n){
    var v=new ItemStack(SpectraEquipment.VIAL.get());
    new SpectraContents(c,n).set(v);
    return v;
  }
  private void colors(){
    var block=Industry.ATHANOR.get().defaultBlockState();
    world.setBlock(pos,block,18);
    var a=(Athanor)world.getBlockEntity(pos);
    for(var color:Color.values())if(color!=Color.WHITE){
      var gem=WandParts.crystal(Rank.NOVICE,color);
      a.items.setStackInSlot(0,new ItemStack(Luminancy.INFUSED_LUMITE.get(),2));
      a.tank.setFluid(fuel(99));
      a.setContents(new SpectraContents(color,10));
      for(int i=0;i<101;i++)Athanor.tick(world,pos,block,a);
      check(a.items.getStackInSlot(6).isEmpty() && a.contents().units()==10,"fuel gate");
      a.tank.setFluid(fuel(200));
      a.setContents(new SpectraContents(color,9));
      for(int i=0;i<101;i++)Athanor.tick(world,pos,block,a);
      check(a.items.getStackInSlot(6).isEmpty() && a.workStatus().contains(color.spectrumName().getString()),"Spectra gate "+color);
      a.setContents(new SpectraContents(color,20));
      a.items.setStackInSlot(6,new ItemStack(Items.DIRT));
      for(int i=0;i<101;i++)Athanor.tick(world,pos,block,a);
      check(a.tank.getFluidAmount()==200 && a.contents().units()==20,"blocked");
      a.items.setStackInSlot(6,ItemStack.EMPTY);
      for(int i=0;i<99;i++)Athanor.tick(world,pos,block,a);
      check(a.items.getStackInSlot(6).isEmpty(),"early result");
      a.load(a.saveWithoutMetadata());
      Athanor.tick(world,pos,block,a);
      check(ItemStack.isSameItemSameTags(a.items.getStackInSlot(6),gem) && a.contents().units()==10 && a.tank.getFluidAmount()==100,"infusion "+color);
      for(int i=0;i<100;i++)Athanor.tick(world,pos,block,a);
      check(ItemStack.isSameItemSameTags(a.items.getStackInSlot(6),gem) && a.items.getStackInSlot(6).getCount()==2
          && a.contents().units()==0 && a.items.getStackInSlot(0).isEmpty() && a.tank.getFluidAmount()==0,"batch "+color);
      a.items.setStackInSlot(6,ItemStack.EMPTY);
      for(var base:List.of(Items.DIAMOND,Items.AMETHYST_SHARD,Items.EMERALD)){
        a.items.setStackInSlot(0,new ItemStack(base));
        a.items.setStackInSlot(1,new ItemStack(Items.SUGAR));
        a.items.setStackInSlot(2,new ItemStack(Items.GUNPOWDER));
        a.tank.setFluid(fuel(100));a.setContents(new SpectraContents(color,10));
        for(int i=0;i<100;i++)Athanor.tick(world,pos,block,a);
        check(ItemStack.matches(a.items.getStackInSlot(6),TransmutationCrystal.of(color))
            &&a.tank.getFluidAmount()==0&&a.contents().units()==0,"transmutation "+color+" "+base);
        a.items.setStackInSlot(6,ItemStack.EMPTY);
      }
    }
    world.removeBlock(pos,false);
  }
  private void craft(){
    world.setBlock(pos,Industry.ARTISAN.get().defaultBlockState(),18);
    var machine=(ArtisanBench)world.getBlockEntity(pos);
    var m=new ArtisanMenu(88,p.getInventory(),machine);
    var grid=(CraftingContainer)m.getSlot(1).container;
    var recipes=world.getRecipeManager();
    var head=Luminancy.LUMINANCE_WAND_HEAD.get();
    var iron=Items.IRON_INGOT;
    grid.setItem(1,new ItemStack(Luminancy.INFUSED_LUMITE.get()));
    grid.setItem(3,new ItemStack(iron));
    grid.setItem(4,new ItemStack(Luminancy.LUMINA_CORE.get()));
    grid.setItem(5,new ItemStack(iron));
    check(m.quickMoveStack(p,0).is(head) && grid.isEmpty(),"starter head");
    grid.setItem(2,new ItemStack(head));
    grid.setItem(4,new ItemStack(Items.STICK));
    grid.setItem(5,new ItemStack(Items.LEATHER));
    grid.setItem(6,new ItemStack(Items.GOLD_INGOT));
    check(m.getSlot(0).getItem().isEmpty(),"gold pattern");
    grid.setItem(6,new ItemStack(iron));
    var starter=recipes.getRecipeFor(RecipeType.CRAFTING,grid,world).orElseThrow().assemble(grid,world.registryAccess());
    check(starter.is(Luminancy.LUMINANCE_WAND.get()) && ItemStack.matches(m.quickMoveStack(p,0),starter)
        && grid.isEmpty() && Lumina.charge(starter)==0 && Lumina.capacity(starter)==100 && Rank.of(starter).slots==3
        && WandParts.of(starter).equals(new WandParts(Rank.NOVICE,Color.WHITE,0,1,0)),"starter wand");
    for(var name:WandParts.BODY){
      var recipe=(CraftingRecipe)recipes.byKey(Luminancy.id("wand/"+name)).orElseThrow();
      int i=0;
      for(var ingredient:recipe.getIngredients())grid.setItem(i++,ingredient.getItems()[0].copyWithCount(1));
      var out=m.quickMoveStack(p,0);
      check(out.getCount()==1 && ItemStack.matches(out,recipe.assemble(grid,world.registryAccess())) && grid.isEmpty(),name);
    }
    for(var color:Color.values())if(color!=Color.WHITE)for(var rank:Rank.values())if(rank!=Rank.NOVICE){
      int n=rank.ordinal();
      p.getInventory().clearContent();
      var r=(ArtisanRecipe)recipes.byKey(Luminancy.id("wand/"+color.id()+"_wand_crystal_"+rank.id())).orElseThrow();
      int i=0;
      for(var ingredient:r.pattern().getIngredients())grid.setItem(i++,ingredient.getItems()[0].copyWithCount(1));
      check(recipes.getRecipeFor(RecipeType.CRAFTING,grid,world).isEmpty(),"free upgrade");
      machine.tank.setFluid(fuel(250*n-1));m.getSlot(10).set(vial(Color.BLUE,25*n));
      check(m.quickMoveStack(p,0).isEmpty(),"short fuel");
      machine.tank.setFluid(fuel(250*n));m.getSlot(10).set(vial(Color.RED,25*n));
      check(m.quickMoveStack(p,0).isEmpty(),"wrong vial");
      m.getSlot(10).set(vial(Color.BLUE,25*n-1));
      check(m.quickMoveStack(p,0).isEmpty(),"short SU");
      m.getSlot(10).set(vial(Color.BLUE,25*n));
      var original=grid.getItem(0);
      check(ItemStack.matches(original,WandParts.crystal(Rank.values()[n-1],color)),"rank input");
      grid.setItem(0,starter.copy());check(m.quickMoveStack(p,0).isEmpty(),"whole wand");
      grid.setItem(0,WandParts.crystal(Rank.MASTER,color));
      check(m.quickMoveStack(p,0).isEmpty(),"invalid rank");
      for(var invalid:List.of(TransmutationCrystal.of(color),new ItemStack(Luminancy.INFUSED_LUMITE.get()),
          WandParts.crystal(Rank.values()[n-1],color==Color.RED?Color.BLUE:Color.RED))){
        grid.setItem(0,invalid);
        check(!r.pattern().matches(grid,world),"invalid upgrade "+invalid);
      }
      for(var wrong:Rank.values()){
        grid.setItem(0,WandParts.crystal(wrong,color));
        check(r.pattern().matches(grid,world)==(wrong.ordinal()==n-1),"rank gate "+color+" "+wrong+" to "+rank);
      }
      grid.setItem(0,original);
      var last=grid.removeItem(i-1,1);
      check(m.quickMoveStack(p,0).isEmpty(),"missing ingredient");grid.setItem(i-1,last);
      var made=m.quickMoveStack(p,0);
      check(ItemStack.matches(made,WandParts.crystal(rank,color)) && made.getCount()==1 && grid.isEmpty()
          && machine.tank.getFluidAmount()==0 && m.contents().units()==0 && m.quickMoveStack(p,0).isEmpty(),r.getId().toString());
    }
    m.removed(p);world.removeBlock(pos,false);p.getInventory().clearContent();
  }
  private boolean apply(StationMenu m){
    return m.craft(p,m.wand().copy(),java.util.stream.IntStream.range(0,4).mapToObj(i->m.edit.getItem(i).copy()).toList());
  }
  private void swaps(Station s,ServerPlayer other){
    var m=new StationMenu(90,p.getInventory(),s);p.containerMenu=m;
    for(var rank:Rank.values()){
      var legacy=new ItemStack(Luminancy.LUMINANCE_WAND.get());
      legacy.getOrCreateTag().putInt("luminancy:rank",rank.ordinal());
      var before=legacy.copy();
      var parts=WandParts.of(legacy);
      check(parts.rank()==rank && parts.color()==(rank==Rank.NOVICE?Color.WHITE:Color.VIOLET)
          && ItemStack.matches(legacy,before),"legacy read");
      s.inventory.setItem(0,legacy);s.inventory.setItem(1,new ItemStack(Items.IRON_INGOT));
      var saved=s.saveWithoutMetadata();
      saved.putString("Work","luminancy:magic/wand_apprentice");
      s.load(saved);
      check(!s.busy() && ItemStack.matches(m.wand(),before) && s.inventory.getItem(1).is(Items.IRON_INGOT),"old job");
      s.inventory.clearContent();
      var body=new WandParts(rank,Color.CYAN,rank.ordinal(),6,5);
      for(int i=0;i<4;i++)m.edit.setItem(i,body.part(i));
      check(apply(m) && !apply(m) && WandParts.of(m.wand()).equals(body) && Lumina.charge(m.wand())==0,"assembly "+rank);
      s.inventory.clearContent();
    }
    for(var color:Color.values())if(color!=Color.WHITE)for(var rank:Rank.values()){
      p.getInventory().clearContent();
      var parts=new WandParts(rank,color,0,0,0);
      var installed=parts.fit(ItemStack.EMPTY);
      check(WandParts.of(installed).equals(parts),"wand serialization");
      s.inventory.setItem(0,installed);
      var next=rank==Rank.MASTER?Rank.NOVICE:rank.next();
      m.edit.setItem(0,WandParts.crystal(next,color));
      check(apply(m)&&Rank.of(m.wand())==next,"change rank");
      var returned=p.getInventory().getItem(0);
      check(ItemStack.matches(returned,parts.part(0))&&returned.hasTag()==(rank!=Rank.NOVICE),"return "+rank);
      s.inventory.clearContent();
    }
    p.getInventory().clearContent();
    var wand=new WandParts(Rank.MASTER,Color.VIOLET,0,1,0).fit(ItemStack.EMPTY);
    wand.getOrCreateTag().putInt("Other",17);
    Lumina.setWholeCharge(wand,1650);
    for(int i=0;i<10;i++)Spell.prepare(wand,i,Spell.values()[i]);
    Spell.prepare(wand,0,Spell.METEOR);
    check(Spell.select(wand,Spell.METEOR.bit()),"select master");
    s.inventory.setItem(0,wand);
    m.edit.setItem(0,WandParts.of(wand).part(0));
    check(!apply(m),"identical");
    m.edit.setItem(0,new ItemStack(Items.COAL));
    check(!apply(m),"invalid");
    m.edit.setItem(0,new ItemStack(Luminancy.INFUSED_LUMITE.get()));
    for(int i=0;i<36;i++)p.getInventory().setItem(i,new ItemStack(Items.STONE,64));
    check(!apply(m) && m.edit.getItem(0).getCount()==1 && Lumina.charge(m.wand())==4950,"return space");
    p.getInventory().clearContent();
    check(apply(m) && !apply(m) && Spell.active(m.wand())==null && Spell.slot(m.wand(),0)==null
        && Spell.slot(m.wand(),9)==null && Spell.METEOR.known(m.wand()) && Lumina.charge(m.wand())==300,"shard");
    var crystal=p.getInventory().removeItem(0,1);
    check(crystal.hasTag() && ItemStack.matches(crystal,WandParts.crystal(Rank.MASTER,Color.VIOLET)),"loose crystal");
    m.edit.setItem(0,crystal);
    check(apply(m) && Spell.slot(m.wand(),0)==Spell.METEOR && Spell.slot(m.wand(),9)==Spell.values()[9]
        && m.wand().getTag().getInt("Other")==17 && Lumina.charge(m.wand())==300,"restore");
    Spell.prepare(m.wand(),9,Spell.METEOR);
    check(Spell.slot(m.wand(),0)==null && Spell.slot(m.wand(),9)==Spell.METEOR,"move");
    var newLook=new WandParts(Rank.MASTER,Color.RED,7,7,7);
    for(int i=0;i<4;i++)m.edit.setItem(i,newLook.part(i));
    StationMenu second=null;
    if(other!=null){
      other.connection.teleport(p.getX(),p.getY(),p.getZ(),180,20);
      other.getInventory().clearContent();
      second=new StationMenu(91,other.getInventory(),s);other.containerMenu=second;
      second.edit.setItem(1,newLook.part(1));
    }
    check(apply(m) && p.getInventory().getFreeSlot()==5 && WandParts.of(m.wand()).equals(newLook),"multi swap");
    if(other!=null){
      check(second.edit.stale(),"stale edit");
      second.broadcastChanges();second.removed(other);other.containerMenu=other.inventoryMenu;
      check(second.edit.isEmpty() && other.getInventory().countItem(newLook.part(1).getItem())==1,"refund once");
    }
    var saved=s.saveWithoutMetadata();
    s.load(saved);
    check(Spell.slot(m.wand(),9)==Spell.METEOR && WandParts.of(m.wand()).equals(newLook),"round trip");
    m.edit.setItem(1,newLook.part(1));m.setCarried(new ItemStack(Items.APPLE));
    check(!m.clickMenuButton(p,9),"old action");
    m.removed(p);m.removed(p);p.containerMenu=p.inventoryMenu;
    check(p.getInventory().countItem(Items.APPLE)==1 && p.getInventory().countItem(newLook.part(1).getItem())==1,"close");
    s.inventory.clearContent();p.getInventory().clearContent();
  }
  private void learn(Station s){
    var m=new StationMenu(92,p.getInventory(),s);p.containerMenu=m;
    s.inventory.setItem(0,new ItemStack(Luminancy.LUMINANCE_WAND.get()));
    check(m.clickMenuButton(p,21),"learn tab");
    var r=m.options().stream().filter(t->t.fluid()>0&&!t.spectra().isEmpty()).findFirst().orElseThrow();
    int slot=1;
    for(var e:r.items().entrySet())s.inventory.setItem(slot++,new ItemStack(e.getKey(),e.getValue()));
    var tank=s.getCapability(ForgeCapabilities.FLUID_HANDLER).orElseThrow(IllegalStateException::new);
    tank.fill(fuel(r.fluid()-1),IFluidHandler.FluidAction.EXECUTE);
    check(!m.canLearn(r),"lack of fuel");
    tank.fill(fuel(1),IFluidHandler.FluidAction.EXECUTE);
    check(!m.canLearn(r),"lack of spectra");
    int cell=0;
    for(var e:r.spectra().entrySet())s.tanks.transfer(cell++,vial(e.getKey(),e.getValue()));
    var first=s.inventory.removeItem(1,1);
    check(!m.canLearn(r),"missing material");
    if(s.inventory.getItem(1).isEmpty())s.inventory.setItem(1,first);else s.inventory.getItem(1).grow(1);
    s.inventory.setItem(7,new ItemStack(Items.STICK));check(!m.canLearn(r),"blocked spell");
    s.inventory.setItem(7,ItemStack.EMPTY);
    check(m.canLearn(r) && m.request(p,StationMenu.Action.LEARN,r.spell().ordinal(),-1,m.wand().copy()),"learn");
    for(int i=0;i<r.ticks();i++)s.tick();
    check(!s.busy() && s.amount()==0 && r.spell().known(s.inventory.getItem(7)) && m.wand().isEmpty(),"paid result");
    s.inventory.setItem(0,s.inventory.removeItem(7,1));
    check(!m.canLearn(r) && m.clickMenuButton(p,22),"attune tab");
    check(m.request(p,StationMenu.Action.PREPARE,r.spell().ordinal(),2,m.wand().copy()) && m.prepared(2)==r.spell(),"assign");
    check(m.request(p,StationMenu.Action.CLEAR_SLOT,-1,2,m.wand().copy()) && m.prepared(2)==null,"clear");
    m.removed(p);p.containerMenu=p.inventoryMenu;s.inventory.clearContent();
  }
  private void use(){
    p.gameMode.useItemOn(p,world,p.getMainHandItem(),net.minecraft.world.InteractionHand.MAIN_HAND,
        new net.minecraft.world.phys.BlockHitResult(pos.getCenter(),net.minecraft.core.Direction.UP,pos,false));
  }
  private void chargeAndCast(){
    var spec=new WandParts(Rank.MASTER,Color.CYAN,7,6,5);
    var wand=spec.fit(ItemStack.EMPTY);
    p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,wand);
    for(var block:List.of(Luminall.TANK.get(),Luminall.COLLECTOR.get())){
      world.setBlock(pos,block.defaultBlockState(),18);
      var tank=(LuminallTankBlockEntity)world.getBlockEntity(pos);
      tank.tank.setFluid(fuel(700));
      use();
      if(block==Luminall.COLLECTOR.get()){
        check(p.getMainHandItem().isEmpty() && tank.stand.is(Luminancy.LUMINANCE_WAND.get()),"Collector stand");
        tank.processStand();use();
      }
      check(tank.amount()==0 && WandParts.of(p.getMainHandItem()).equals(spec),"charging "+block);
      world.removeBlock(pos,false);
    }
    wand=p.getMainHandItem();
    check(Lumina.charge(wand)==4200,"charge total");
    for(int i=0;i<10;i++)Spell.prepare(wand,i,Spell.values()[i]);
    Spell.prepare(wand,9,Spell.FEATHER_FALL);
    var mask=WheelEntry.installed(wand);
    check(WheelEntry.entries(wand).size()==10,"wheel size");
    WheelSession.open(p,42,p.getInventory().selected,Item.getId(wand.getItem()),mask);
    WheelSession.edit(p,42,mask^Spell.FEATHER_FALL.bit());
    check(Spell.active(wand)==Spell.FEATHER_FALL && Spell.FEATHER_FALL.cast(p).consumesAction()
        && Lumina.charge(wand)<4200,"slot ten cast");
    WheelSession.edit(p,42,-1);
    p.getInventory().clearContent();
  }
  public void run(ServerPlayer other){
    for(var spell:Spell.values())check(spell.recipe(world).rank()==spell.minimum(),"spell rank "+spell);
    chargeAndCast();
    colors();
    craft();
    world.setBlock(pos,Magic.BLOCKS.get(Magic.Kind.WAND_CRAFTER).get().defaultBlockState(),18);
    var s=(Station)world.getBlockEntity(pos);
    swaps(s,other);
    learn(s);
  }
}

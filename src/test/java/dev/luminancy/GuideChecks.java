package dev.luminancy;

import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Integration fixture. Requires two new players and a disposable, loaded, clear 31 x 15 area. */
public final class GuideChecks {
  private final ServerPlayer reader,other;
  private final ServerLevel level;
  private final Knowledge knowledge;
  private final BlockPos origin;
  private boolean cancel;
  public GuideChecks(ServerPlayer reader,ServerPlayer other,BlockPos origin){
    this.reader=reader;this.other=other;this.origin=origin;
    level=reader.serverLevel();knowledge=Knowledge.get(reader.server);
  }
  private static void check(boolean ok,String test){if(!ok)throw new AssertionError(test);}
  private boolean earned(String key){return knowledge.history(reader.getUUID()).getBoolean(key);}
  private void hold(ItemStack stack){
    reader.setItemInHand(InteractionHand.MAIN_HAND,stack);reader.inventoryMenu.broadcastChanges();
  }

  public void book(){
    var recipe=level.getRecipeManager().byKey(Luminancy.id("librum")).orElseThrow();
    check(recipe instanceof ShapelessRecipe,"shapeless");
    var book=new ItemStack(Items.BOOK);
    var raw=new ItemStack(Luminancy.LUMITE_SHARD.get());
    var partial=LumiteShardItem.charge(raw,3);
    hold(partial);
    check(!reader.getRecipeBook().contains(recipe)&&!earned("lumite_shard"),"charged shard ignored");
    hold(raw);
    check(reader.getRecipeBook().contains(recipe)&&earned("lumite_shard"),"raw shard unlock");
    for(int size:new int[]{2,3}){
      var grid=new TransientCraftingContainer(reader.inventoryMenu,size,size);
      for(int i=0;i<size*size;i++)for(int j=0;j<size*size;j++)if(i!=j){
        grid.clearContent();grid.setItem(i,book);grid.setItem(j,raw);
        check(((ShapelessRecipe)recipe).matches(grid,level),"pair "+size+" "+i+" "+j);
        grid.setItem(j,partial);check(!((ShapelessRecipe)recipe).matches(grid,level),"partial");
        grid.setItem(j,new ItemStack(Luminancy.INFUSED_LUMITE.get()));
        check(!((ShapelessRecipe)recipe).matches(grid,level),"infused");
        grid.setItem(j,raw);
        grid.setItem(i!=0&&j!=0?0:i!=1&&j!=1?1:2,new ItemStack(Items.STICK));
        check(!((ShapelessRecipe)recipe).matches(grid,level),"extra");
      }
      if(size==3){
        for(int i=0;i<9;i++)grid.setItem(i,new ItemStack(i==4?Luminancy.LUMINA_CORE.get():
            i==1||i==7?Luminancy.INFUSED_LUMITE.get():i==3||i==5?Items.WRITABLE_BOOK:Items.LEATHER));
        check(!((ShapelessRecipe)recipe).matches(grid,level),"retired pattern");
      }
    }
    var inv=reader.inventoryMenu;
    inv.getSlot(1).set(book.copy());inv.getSlot(4).set(raw.copy());
    check(inv.getSlot(0).getItem().is(Luminancy.LIBRUM.get())&&!Librum.unlocked(reader),"preview");
    inv.clicked(0,0,ClickType.QUICK_MOVE,reader);
    check(Librum.unlocked(reader)&&reader.getInventory().countItem(Luminancy.LIBRUM.get())==1,"shift take");
    var table=new CraftingMenu(8,reader.getInventory(),ContainerLevelAccess.create(level,origin));
    table.getSlot(2).set(raw.copy());table.getSlot(8).set(book.copy());
    table.clicked(0,0,ClickType.PICKUP,reader);
    check(table.getCarried().is(Luminancy.LIBRUM.get())&&table.getCarried().getMaxStackSize()==1,"replacement");
    reader.getInventory().clearContent();
    check(!Librum.unlocked(other),"personal shortcut");
  }

  @SubscribeEvent public void cancel(BlockEvent.EntityPlaceEvent e){
    if(cancel&&e.getEntity()==reader)e.setCanceled(true);
  }
  private void set(BlockPos pos,Block block){level.setBlock(pos,block.defaultBlockState(),18);}
  private void place(BlockPos pos,Block block){
    set(pos.below(),Blocks.STONE);
    use(pos,block);
  }
  private void use(BlockPos pos,Block block){
    hold(new ItemStack(block));
    reader.setShiftKeyDown(true);
    reader.gameMode.useItemOn(reader,level,reader.getMainHandItem(),InteractionHand.MAIN_HAND,
        new BlockHitResult(Vec3.atCenterOf(pos.below()).add(0,.5,0),Direction.UP,pos.below(),false));
    reader.setShiftKeyDown(false);
    RitualAreas.get(level).flush(level);
    check(level.getBlockState(pos).is(block)!=cancel,"placement "+block+" cancel "+cancel);
  }

  public void structures(){
    MinecraftForge.EVENT_BUS.register(this);
    try{
      var pos=origin.east(5).above();
      var wand=Magic.BLOCKS.get(Magic.Kind.WAND_CRAFTER).get();
      cancel=true;place(pos,wand);cancel=false;
      check(!earned("wand_station"),"canceled station");
      place(pos,wand);
      check(earned("wand_station")&&!earned("alchemy_station"),"placed Wand Crafter");
      set(pos,Blocks.AIR);
      place(pos.north(4),Magic.BLOCKS.get(Magic.Kind.ALCHEMY_TABLE).get());
      check(earned("alchemy_station")&&earned("wand_station"),"independent stations");
      var center=origin.west(9);
      var areas=RitualAreas.get(level);
      for(int x=-4;x<=4;x++)for(int z=-4;z<=4;z++)
        set(center.offset(x,0,z),Math.abs(x)==4&&Math.abs(z)==4?Ritual.CORNERSTONE.get():Ritual.PLATFORM.get());
      areas.flush(level);
      check(!earned("formed"),"floor alone");
      for(int i=0;i<16;i++)set(center.offset(Ritual.OFFSETS.get(i)),i==0?Ritual.ALTARS.get(Rank.MASTER).get():Ritual.required(i));
      check(!areas.formed(level,center)&&!earned("formed"),"incomplete");
      use(center.offset(Ritual.OFFSETS.get(16)),Ritual.PYLON.get());
      check(areas.formed(level,center)&&earned("formed"),"higher rank formation");
      set(center.above(),Blocks.AIR);
      check(!areas.formed(level,center)&&earned("formed"),"persistent formation");
      var table=new CraftingMenu(9,reader.getInventory(),ContainerLevelAccess.create(level,origin));
      var recipe=level.getRecipeManager().byKey(Luminancy.id("oculus")).orElseThrow();
      int index=1;
      for(var input:recipe.getIngredients()){
        if(!input.isEmpty())table.getSlot(index).set(input.getItems()[0].copy());
        index++;
      }
      check(table.getSlot(0).getItem().is(Luminancy.OCULUS.get())&&!earned("oculus"),"Oculus preview");
      table.clicked(0,0,ClickType.QUICK_MOVE,reader);
      check(earned("oculus"),"Oculus shift take");
      saved(reader,other);
    }finally{MinecraftForge.EVENT_BUS.unregister(this);}
  }
  public static void saved(ServerPlayer p,ServerPlayer other){
    var k=Knowledge.get(p.server);
    for(String key:new String[]{"formed","oculus","wand_station","alchemy_station"}){
      check(k.history(p.getUUID()).getBoolean(key),"missing "+key);
      if(other!=null)check(!k.history(other.getUUID()).getBoolean(key),"bystander "+key);
    }
    check(Librum.unlocked(p),"crafted key");
  }
}

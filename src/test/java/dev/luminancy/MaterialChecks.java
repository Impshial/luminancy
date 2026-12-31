package dev.luminancy;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.GameType;
import net.minecraftforge.registries.ForgeRegistries;

/** Run only with an expendable Forge test player. Exercises the real result slot and recipe book. */
public final class MaterialChecks {
  private final ServerPlayer player;
  private final Inventory inventory;
  private final Item mortar=Luminancy.MORTAR_ITEM.get(), shard=Luminancy.LUMITE_SHARD.get(),
      dust=Luminancy.LUMITE_DUST.get(), ingot=Luminancy.OXIDIZED_COPPER_INGOT.get();
  private final CraftingRecipe tool, grind, copper;

  public MaterialChecks(ServerPlayer player) {
    this.player=player;
    inventory=player.getInventory();
    tool=recipe("mortar_and_pestle");
    grind=recipe("lumite_dust");
    copper=recipe("oxidized_copper_ingot");
  }
  private CraftingRecipe recipe(String path) {
    return (CraftingRecipe)player.level().getRecipeManager().byKey(Luminancy.id(path)).orElseThrow();
  }
  private static void require(boolean ok,String message) {
    if(!ok)throw new AssertionError(message);
  }
  private boolean matches(CraftingRecipe recipe,CraftingContainer grid) { return recipe.matches(grid,player.level()); }
  private static ItemStack worn(Item item,int damage) {
    var stack=new ItemStack(item);
    stack.setDamageValue(damage);
    stack.setHoverName(Component.literal("Granite"));
    stack.getOrCreateTag().putString("Craftsman","Test");
    return stack;
  }
  private void exactLayouts() {
    var grid=new TransientCraftingContainer(player.inventoryMenu,3,3);
    var pattern="  PSPS S ";
    for(int i=0;i<9;i++) {
      char c=pattern.charAt(i);
      if(c!=' ')grid.setItem(i,new ItemStack(c=='P'?Items.STICK:Items.STONE));
    }
    require(matches(tool,grid),"fixed layout");
    var fresh=tool.assemble(grid,player.level().registryAccess());
    require(fresh.is(mortar)&&fresh.getCount()==1&&fresh.getMaxStackSize()==1&&fresh.getMaxDamage()==256
        &&fresh.getDamageValue()==0,"fresh mortar");
    for(int i=0;i<9;i++) {
      var before=grid.getItem(i);
      grid.setItem(i,before.isEmpty()?new ItemStack(Items.STONE):ItemStack.EMPTY);
      require(!matches(tool,grid),"unexpected recipe cell "+i);
      grid.setItem(i,before);
    }
    grid.setItem(0,grid.removeItemNoUpdate(2));
    require(!matches(tool,grid),"mirrored tool");
    grid.setItem(2,grid.removeItemNoUpdate(0));
    grid.setItem(7,new ItemStack(Items.COBBLESTONE));
    require(!matches(tool,grid),"cobblestone");
    require(!tool.canCraftInDimensions(2,2)&&dust.getDefaultInstance().getMaxStackSize()==64
        &&ingot.getDefaultInstance().getMaxStackSize()==64,"dimensions and stacking");
    for(int n:new int[]{2,3}) {
      var g=new TransientCraftingContainer(player.inventoryMenu,n,n);
      for(int i=0;i<n*n;i++)for(int j=0;j<n*n;j++)if(i!=j) {
        g.clearContent();
        var original=worn(mortar,254);
        g.setItem(i,original);
        g.setItem(j,new ItemStack(shard,64));
        require(matches(grind,g),"grind slots "+i+" "+j);
        for(int k=0;k<2;k++) {
          var result=grind.assemble(g,player.level().registryAccess());
          var remaining=grind.getRemainingItems(g);
          require(result.is(dust)&&result.getCount()==2&&ItemStack.matches(remaining.get(i),worn(mortar,255))
              &&remaining.stream().filter(s->!s.isEmpty()).count()==1,"preview remainder");
          require(ItemStack.matches(g.getItem(i),worn(mortar,254))&&g.getItem(j).getCount()==64,"input mutated");
        }
      }
      g.clearContent();
      g.setItem(0,new ItemStack(mortar));
      for(var wrong:new ItemStack[]{LumiteShardItem.charge(new ItemStack(shard),1),
          new ItemStack(Luminancy.INFUSED_LUMITE.get()),new ItemStack(mortar),ItemStack.EMPTY}) {
        g.setItem(1,wrong);
        require(!matches(grind,g),"invalid shard "+wrong);
      }
      g.setItem(1,new ItemStack(shard));
      g.setItem(0,worn(mortar,256));
      require(!matches(grind,g),"spent tool");
      g.setItem(0,worn(mortar,255));
      require(matches(grind,g)&&grind.getRemainingItems(g).stream().allMatch(ItemStack::isEmpty),"last use");
      for(var extra:new Item[]{mortar,shard,Items.DIRT}) {
        g.setItem(2,new ItemStack(extra));
        require(!matches(grind,g),"extra input");
      }
      g.clearContent();
      for(var item:ForgeRegistries.ITEMS.getValues()) {
        var key=ForgeRegistries.ITEMS.getKey(item);
        if(key==null||!key.getNamespace().equals("minecraft")||!key.getPath().contains("copper"))continue;
        g.setItem(0,new ItemStack(item));
        require(matches(copper,g)==(item==Items.OXIDIZED_COPPER),"wrong copper "+key);
      }
      g.setItem(0,new ItemStack(Items.OXIDIZED_COPPER));
      var result=copper.assemble(g,player.level().registryAccess());
      require(result.is(ingot)&&result.getCount()==9&&copper.getRemainingItems(g).get(0).isEmpty(),"nine ingots");
      g.setItem(1,new ItemStack(Items.OXIDIZED_COPPER));
      require(!matches(copper,g),"two copper slots");
    }
    require(!Ingredient.of(Items.COPPER_INGOT).test(new ItemStack(ingot))
        &&!Ingredient.of(ingot).test(new ItemStack(Items.COPPER_INGOT)),"ordinary ingot substitution");
  }
  private void reset(RecipeBookMenu<?> menu) {
    inventory.clearContent();
    menu.clearCraftingContent();
    menu.setCarried(ItemStack.EMPTY);
  }
  private void shift(RecipeBookMenu<?> menu) { menu.clicked(0,0,ClickType.QUICK_MOVE,player); }
  private void batches(RecipeBookMenu<?> menu) {
    reset(menu);
    menu.getSlot(1).set(new ItemStack(mortar));
    for(int batch=1;batch<=4;batch++) {
      menu.getSlot(2).set(new ItemStack(shard,64));
      shift(menu);
      require(inventory.countItem(dust)==batch*128&&!menu.getSlot(2).hasItem(),"batch "+batch);
      var left=menu.getSlot(1).getItem();
      require(batch==4?left.isEmpty():left.is(mortar)&&left.getDamageValue()==batch*64,"wear "+batch);
    }
    reset(menu);
    menu.getSlot(1).set(worn(mortar,254));
    menu.getSlot(2).set(new ItemStack(shard,5));
    shift(menu);
    require(inventory.countItem(dust)==4&&!menu.getSlot(1).hasItem()&&menu.getSlot(2).getItem().getCount()==3,"last two uses");
    reset(menu);
    menu.getSlot(1).set(new ItemStack(Items.OXIDIZED_COPPER,12));
    shift(menu);
    require(inventory.countItem(ingot)==108&&!menu.getSlot(1).hasItem(),"shift copper");
    reset(menu);
    menu.getSlot(1).set(worn(mortar,12));
    menu.getSlot(2).set(new ItemStack(shard,3));
    for(int i=0;i<36;i++)inventory.setItem(i,new ItemStack(Items.STONE,64));
    shift(menu);
    require(menu.getSlot(1).getItem().getDamageValue()==12&&menu.getSlot(2).getItem().getCount()==3,"no space");
    inventory.setItem(0,new ItemStack(dust,62));
    shift(menu);
    require(inventory.countItem(dust)==64&&menu.getSlot(1).getItem().getDamageValue()==13
        &&menu.getSlot(2).getItem().getCount()==2,"one batch fits");
    reset(menu);
    menu.getSlot(1).set(worn(mortar,24));
    menu.getSlot(2).set(new ItemStack(shard,3));
    for(int i=1;i<=2;i++){
      menu.clicked(0,0,ClickType.PICKUP,player);
      require(menu.getCarried().getCount()==2*i&&ItemStack.matches(menu.getSlot(1).getItem(),worn(mortar,24+i)),"normal clicks");
    }
    menu.clicked(menu.slots.size()-2,0,ClickType.PICKUP,player);
    menu.removed(player);
    require(inventory.countItem(dust)==4&&inventory.countItem(shard)==1&&inventory.countItem(mortar)==1,"cancel and close");
    reset(menu);
    inventory.setItem(0,worn(mortar,235));
    inventory.setItem(1,new ItemStack(shard,3));
    menu.handlePlacement(false,grind,player);
    require(menu.getSlot(0).getItem().getCount()==2&&ItemStack.matches(menu.getSlot(2).getItem(),worn(mortar,235))
        &&inventory.countItem(mortar)==0,"book places named worn mortar");
    shift(menu);
    require(ItemStack.matches(menu.getSlot(2).getItem(),worn(mortar,236))&&inventory.countItem(dust)==2,"book craft");
    reset(menu);
  }
  public void run() {
    player.setGameMode(GameType.SURVIVAL);
    exactLayouts();
    System.out.println("QA_PASS exact layout, raw shards, previews, metadata, copper exclusions, both grid sizes");
    reset(player.inventoryMenu);
    inventory.setItem(0,new ItemStack(Items.STONE,3));
    inventory.setItem(1,new ItemStack(Items.STICK,2));
    inventory.setItem(2,new ItemStack(shard,3));
    inventory.setItem(3,new ItemStack(Items.OXIDIZED_COPPER));
    player.inventoryMenu.broadcastChanges();
    for(var recipe:new CraftingRecipe[]{tool,grind,copper})require(player.getRecipeBook().contains(recipe),"unlock "+recipe.getId());
    var table=new CraftingMenu(91,inventory,ContainerLevelAccess.create(player.level(),player.blockPosition()));
    table.handlePlacement(false,tool,player);
    require(table.getSlot(0).getItem().is(mortar)&&table.getSlot(3).getItem().is(Items.STICK)
        &&table.getSlot(1).getItem().isEmpty(),"fixed recipe book orientation");
    System.out.println("QA_PASS discovery and recipe book orientation");
    batches(player.inventoryMenu);
    batches(table);
    System.out.println("QA_PASS recipe book worn tool, 256 crafts = 512 dust, partial, full, interrupted, last use and copper shift in both grids");
  }
}

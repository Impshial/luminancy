package dev.luminancy;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.tags.*;
import net.minecraft.world.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.*;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.player.*;
import net.minecraftforge.event.entity.player.PlayerInteractEvent.*;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import static dev.luminancy.Imbuement.*;
import static dev.luminancy.Powers.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.item.enchantment.*;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.wrapper.InvWrapper;
import net.minecraftforge.items.ItemHandlerHelper;

@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID)
public final class WorkshopPowers {
  private record Open(BlockPos pos,long tick){}
  private record Draw(IItemHandler from,int slot,int target,ItemStack item){}
  private static final class Session {
    final ServerPlayer p;
    final BlockPos q;
    ItemStack[] before;
    int quantity=1,signature;
    Item typing;
    Session(ServerPlayer p,BlockPos q){this.p=p;this.q=q;}
    ItemStack stack(){return PlacedPowers.at(p.serverLevel(),q);}
  }
  private static final Map<ServerPlayer,Open> clicking=new WeakHashMap<>();
  private static final Map<AbstractContainerMenu,Session> sessions=new WeakHashMap<>();
  private static boolean correct(AbstractContainerMenu m,ItemStack s){
    if(family(s)==null)return false;
    return switch(family(s)){
      case CRAFTING_TABLE->m instanceof CraftingMenu;
      case STONECUTTER->m instanceof StonecutterMenu;
      case SMITHING_TABLE->m instanceof SmithingMenu;
      case GRINDSTONE->m instanceof GrindstoneMenu;
      case ANVIL->m instanceof AnvilMenu;
      case ENCHANTING_TABLE->m instanceof EnchantmentMenu;
      default->false;
    };
  }
  @SubscribeEvent(priority=EventPriority.LOWEST) public static void click(RightClickBlock e){
    if(e.getEntity() instanceof ServerPlayer p && !PlacedPowers.at(p.serverLevel(),e.getPos()).isEmpty())
      clicking.put(p,new Open(e.getPos().immutable(),p.level().getGameTime()));
  }
  @SubscribeEvent public static void open(PlayerContainerEvent.Open e){
    if(!(e.getEntity() instanceof ServerPlayer p))return;
    var a=clicking.remove(p);var m=e.getContainer();
    if(a==null || a.tick!=p.level().getGameTime() || !edit(p,a.pos))return;
    var s=PlacedPowers.at(p.serverLevel(),a.pos);
    if(!correct(m,s))return;
    sessions.put(m,new Session(p,a.pos));display(m,s,"");
    if(BOOKSHELF_SENSE.enabled(s))for(var relative:EnchantmentTableBlock.BOOKSHELF_OFFSETS){
      var point=a.pos.offset(relative);
      var w=p.serverLevel();if(!w.hasChunkAt(point))continue;
      if(EnchantmentTableBlock.isValidBookShelf(w,a.pos,relative))WearablePowers.outline(p,point,160);
      else if(w.getBlockState(point).is(Blocks.BOOKSHELF))WearablePowers.outline(p,a.pos.offset(relative.getX()/2,relative.getY(),relative.getZ()/2),160);
    }
  }
  @SubscribeEvent public static void close(PlayerContainerEvent.Close e){sessions.remove(e.getContainer());}
  private static Session session(AbstractContainerMenu m){
    var x=sessions.get(m);
    return x!=null && x.p.containerMenu==m && x.p.isAlive() && !x.p.isSpectator() && m.stillValid(x.p)
        && edit(x.p,x.q) && correct(m,x.stack())?x:null;
  }
  static void display(AbstractContainerMenu m,ItemStack s,String message){
    var x=sessions.get(m);if(x==null)return;
    var n=new CompoundTag();n.putInt("Menu",m.containerId);n.putInt("Quantity",x.quantity);var lines=new ArrayList<String>();
    if(BULK_ORDER.enabled(s))lines.add("Alt+1 Quantity "+x.quantity+"\nAlt+2 Craft");
    if(RECIPE_MEMORY.enabled(s))lines.add("Alt+3 Clear pattern");
    if(SHARED_BENCH.enabled(s))lines.add("Alt+4 Fetch pattern");
    if(OFFCUT_RECOVERY.enabled(s))lines.add("Alt+3 Rejoin slabs");
    if(TRIM_LIFTER.enabled(s))lines.add("Alt+1 Remove trim");
    if(NEW_LEAF.enabled(s))lines.add("Alt+1 Reroll (3 lapis, 3 levels)");
    if(SELECTIVE_GRINDING.enabled(s))lines.add("Remove enchantment");
    if(REFORGE.enabled(s))lines.add("Transfer to book (10 levels)");
    if(!message.isEmpty())lines.add(message);
    n.putString("Preview",String.join("\n",lines));
    if(RECIPE_MEMORY.enabled(s))n.put("Pattern",s.getTag().getList(RECIPE_MEMORY.id,10).copy());
    LuminaNetwork.update(x.p,"bench",n);
  }
  private static int start(AbstractContainerMenu m){return m instanceof CraftingMenu?1:0;}
  private static int inputs(AbstractContainerMenu m){return m instanceof CraftingMenu?9:3;}
  public static void before(Player player){
    if(!(player instanceof ServerPlayer p))return;
    var m=p.containerMenu;var x=session(m);if(x==null || !(m instanceof CraftingMenu || m instanceof SmithingMenu))return;
    var a=x.before=new ItemStack[inputs(m)];var pattern=new ListTag();
    for(int i=0;i<a.length;i++){
      a[i]=m.getSlot(start(m)+i).getItem().copy();pattern.add(snapshot(a[i]).save(new CompoundTag()));
    }
    var s=x.stack();
    if(RECIPE_MEMORY.enabled(s)||SHARED_BENCH.enabled(s)){
      if(RECIPE_MEMORY.enabled(s))s.getOrCreateTag().put(RECIPE_MEMORY.id,pattern);
      if(SHARED_BENCH.enabled(s))s.getOrCreateTag().put(SHARED_BENCH.id,pattern.copy());
      dirty(p.serverLevel());display(m,s,"");
    }
  }
  public static void after(Player player){
    if(!(player instanceof ServerPlayer p))return;
    var m=p.containerMenu;var x=session(m);if(x==null || x.before==null)return;
    var old=x.before;x.before=null;
    if(RESTOCK.enabled(x.stack()))refill(m,x,old,false);
  }
  private static void refill(AbstractContainerMenu m,Session x,ItemStack[] requested,boolean shared){
    var p=x.p;var w=p.serverLevel();var stores=new ArrayList<IItemHandler>();
    if(!shared)stores.add(new net.minecraftforge.items.wrapper.PlayerMainInvWrapper(p.getInventory()));
    else for(var d:Direction.values()){
      var at=x.q.relative(d);if(!edit(p,at)||StoragePowers.inventory(p,at)==null)continue;
      var h=StoragePowers.handler(w,at,d.getOpposite());if(h!=null)stores.add(h);
    }
    var draws=new ArrayList<Draw>();
    for(int i=0;i<requested.length;i++){
      int target=start(m)+i;var stack=requested[i];var slot=m.getSlot(target);
      if(!slot.getItem().isEmpty()){
        if(shared && !ItemStack.isSameItemSameTags(stack,slot.getItem()))return;
        continue;
      }
      if(stack.isEmpty())continue;
      if(!slot.mayPlace(stack))return;
      boolean found=false;
      for(var store:stores){
        for(int j=0;j<store.getSlots();j++){
          int needed=1;for(var d:draws)if(d.from==store && d.slot==j)needed++;
          var test=store.extractItem(j,needed,true);
          if(test.getCount()<needed || !ItemStack.isSameItemSameTags(stack,test))continue;
          draws.add(new Draw(store,j,target,snapshot(test)));found=true;break;
        }
        if(found)break;
      }
      if(!found)return;
    }
    var paid=new ArrayList<ItemStack>();
    for(var d:draws){
      var item=d.from.extractItem(d.slot,1,false);paid.add(item);
      if(!ItemStack.matches(d.item,item)){
        for(int i=0;i<paid.size();i++){
          var src=draws.get(i);var rem=src.from.insertItem(src.slot,paid.get(i),false);
          if(!rem.isEmpty())p.getInventory().placeItemBackInInventory(rem);
        }
        return;
      }
    }
    for(int i=0;i<draws.size();i++)m.getSlot(draws.get(i).target).set(paid.get(i));
  }
  private static void bulk(AbstractContainerMenu m,ServerPlayer p,Session x){
    int output=m instanceof CraftingMenu?0:1;
    var expected=m.getSlot(output).getItem().copy();
    var inv=new net.minecraftforge.items.wrapper.PlayerMainInvWrapper(p.getInventory());
    if(expected.isEmpty() || !m.getCarried().isEmpty())return;
    for(int i=0;i<x.quantity;i++){
      if(session(m)!=x || !BULK_ORDER.enabled(x.stack()))break;
      var slot=m.getSlot(output);
      if(!slot.mayPickup(p)||!ItemStack.matches(expected,slot.getItem()) ||
          !ItemHandlerHelper.insertItemStacked(inv,expected.copy(),true).isEmpty())break;
      m.clicked(output,0,ClickType.PICKUP,p);
      if(m.getCarried().isEmpty())break;
      // A recipe can return containers while resolving onTake. Leave any
      // unexpected remainder on the cursor instead of dropping or voiding it.
      var take=m.getCarried();
      m.setCarried(ItemHandlerHelper.insertItemStacked(inv,take,false));
      if(!m.getCarried().isEmpty())break;
    }
  }
  public static void action(ServerPlayer p,int id,int key){
    var m=p.containerMenu;if(m.containerId!=id || key<1 || key>9)return;
    var x=session(m);if(x==null || x.p!=p)return;
    var s=x.stack();var left=m.getSlot(0).getItem();var right=m.getSlot(1).getItem();
    if(BULK_ORDER.enabled(s) && key<=2){
      if(key==1)x.quantity=x.quantity%16+1;else bulk(m,p,x);
    }else if(m instanceof CraftingMenu){
      if(key==3 && RECIPE_MEMORY.enabled(s) && java.util.stream.IntStream.rangeClosed(1,9).allMatch(i->!m.getSlot(i).hasItem())){
        s.removeTagKey(RECIPE_MEMORY.id);
        if(SHARED_BENCH.enabled(s))s.removeTagKey(SHARED_BENCH.id);
        dirty(p.serverLevel());
      }
      if(key==4 && SHARED_BENCH.enabled(s)){
        var pattern=s.getTag().getList(SHARED_BENCH.id,10);
        if(pattern.isEmpty() && RECIPE_MEMORY.enabled(s))pattern=s.getTag().getList(RECIPE_MEMORY.id,10);
        if(pattern.size()==9)refill(m,x,pattern.stream().map(v->ItemStack.of((CompoundTag)v)).toArray(ItemStack[]::new),true);
      }
    }else if(m instanceof EnchantmentMenu en && key==1 && NEW_LEAF.enabled(s) && !left.isEmpty()
        && right.is(Items.LAPIS_LAZULI) && right.getCount()>=3 && p.experienceLevel>=3){
      if(Arrays.stream(en.costs).noneMatch(cost->cost>0))return;
      int levels=p.experienceLevel,seed=p.getEnchantmentSeed();
      p.onEnchantmentPerformed(left,3);
      // Forge can cancel the level debit independently of the vanilla seed update.
      if(p.experienceLevel!=levels-3){set(p,Player.class,"f_36081_",seed);return;}
      m.getSlot(1).remove(3);
      ((DataSlot)read(en,EnchantmentMenu.class,"f_39452_")).set(p.getEnchantmentSeed());
      en.slotsChanged(m.getSlot(0).container);
    }else if(m instanceof SmithingMenu && key==1 && TRIM_LIFTER.enabled(s) && right.getItem() instanceof ArmorItem
        && right.hasTag() && right.getTag().contains("Trim")){
      for(var a:p.getInventory().items)if(a.is(Items.SHEARS)){
        right.removeTagKey("Trim");a.hurtAndBreak(1,p,u->{});m.getSlot(1).setChanged();
        m.slotsChanged(m.getSlot(1).container);break;
      }
    }else if(m instanceof StonecutterMenu && key==3 && OFFCUT_RECOVERY.enabled(s) && left.getCount()>=2
        && !left.hasTag() && Block.byItem(left.getItem()) instanceof SlabBlock){
      for(var recipe:p.level().getRecipeManager().getAllRecipesFor(RecipeType.STONECUTTING)){
        if(recipe.getIngredients().size()!=1)continue;
        var slab=recipe.getResultItem(p.level().registryAccess());
        if(!slab.is(left.getItem()) || slab.getCount()!=2 || slab.hasTag())continue;
        var choices=recipe.getIngredients().get(0).getItems();
        if(choices.length!=1 || !(choices[0].getItem() instanceof BlockItem) || choices[0].hasTag())continue;
        var block=snapshot(choices[0]);
        if(!recipe.matches(new SimpleContainer(block),p.level()) ||
            !ItemStack.matches(slab,recipe.assemble(new SimpleContainer(block),p.level().registryAccess())))continue;
        m.getSlot(0).remove(2);p.getInventory().placeItemBackInInventory(block);m.slotsChanged(m.getSlot(0).container);break;
      }
    }else if(left.getCount()==1 && (REFORGE.enabled(s) && right.is(Items.BOOK) && p.experienceLevel>=10
        || SELECTIVE_GRINDING.enabled(s) && right.isEmpty())){
      var enchants=EnchantmentHelper.getEnchantments(left);
      var chosen=enchants.keySet().stream().filter(a->!a.isCurse()).skip(key-1).findFirst().orElse(null);
      if(chosen==null || left.is(Items.ENCHANTED_BOOK))return;
      int value=enchants.get(chosen);
      var stored=left.getEnchantmentTags();
      var keyId=net.minecraftforge.registries.ForgeRegistries.ENCHANTMENTS.getKey(chosen);
      if(keyId==null || stored.stream().filter(t->keyId.toString().equals(((CompoundTag)t).getString("id"))).count()!=1)return;
      if(m instanceof AnvilMenu){
        var book=EnchantedBookItem.createForEnchantment(new EnchantmentInstance(chosen,value));
        if(p.getInventory().getFreeSlot()<0 || right.hasTag())return;
        int levels=p.experienceLevel;p.giveExperienceLevels(-10);
        if(p.experienceLevel!=levels-10)return;
        m.getSlot(1).remove(1);p.getInventory().placeItemBackInInventory(book);
      }else if(m instanceof GrindstoneMenu){
        int half=(chosen.getMinCost(value)+1)/2;
        if(half>0)p.giveExperiencePoints(half+p.getRandom().nextInt(half));
      }else return;
      // Preserve unknown tags and enchantments belonging to unloaded mods.
      stored.removeIf(t->keyId.toString().equals(((CompoundTag)t).getString("id")));
      if(stored.isEmpty())left.removeTagKey("Enchantments");
      m.getSlot(0).setChanged();m.slotsChanged(m.getSlot(0).container);
    }
    m.broadcastChanges();display(m,s,preview(m,s,x));
  }
  public static void result(AbstractContainerMenu m){
    var x=session(m);if(x==null)return;
    var s=x.stack();var a=m.getSlot(0).getItem();var b=m.getSlot(1).getItem();var out=m.getSlot(2).getItem();
    if(out.isEmpty() || !a.isDamageableItem() || !a.is(out.getItem()))return;
    if(m instanceof AnvilMenu anvil && FINE_REPAIR.enabled(s) && anvil.repairItemCountCost>0 && a.getItem().isValidRepairItem(a,b)){
      int per=a.getMaxDamage()/4+Math.max(1,a.getMaxDamage()/10);
      int used=Math.min(anvil.repairItemCountCost,(a.getDamageValue()+per-1)/per);
      out.setDamageValue(Math.max(0,a.getDamageValue()-per*used));
      anvil.setMaximumCost(anvil.getCost()-anvil.repairItemCountCost+used);
      anvil.repairItemCountCost=used;
    }
    if(m instanceof GrindstoneMenu && SALVAGE_EDGE.enabled(s) && a.is(b.getItem()) && a.isDamaged() && b.isDamaged())
      out.setDamageValue(Math.max(0,a.getDamageValue()+b.getDamageValue()-a.getMaxDamage()-a.getMaxDamage()*15/100));
  }
  @SubscribeEvent public static void repair(AnvilRepairEvent e){
    var x=session(e.getEntity().containerMenu);if(x==null || !TEMPER.enabled(x.stack()) || e.getOutput().getDamageValue()>=e.getLeft().getDamageValue())return;
    var n=state(x.stack(),TEMPER);int repairs=(n.getInt("Repairs")+1)%3;n.putInt("Repairs",repairs);
    if(repairs==0)e.setBreakChance(0);dirty(x.p.serverLevel());
  }
  static String names(ItemStack item){
    return String.join(", ",EnchantmentHelper.getEnchantments(item).entrySet().stream().map(a->a.getKey().getFullname(a.getValue()).getString()).toList());
  }
  static String preview(AbstractContainerMenu m,ItemStack s,Session x){
    var p=x.p;var a=m.getSlot(0).getItem();var b=m.getSlot(1).getItem();
    var lines=new ArrayList<String>();
    if(m instanceof AnvilMenu anvil && PROOFREAD.enabled(s) && !a.isEmpty()){
      var out=m.getSlot(2).getItem();
      lines.add(out.isEmpty()?"No valid repair":out.getHoverName().getString()+" "+(out.getMaxDamage()-out.getDamageValue())+
          "/"+out.getMaxDamage()+"  "+anvil.getCost()+" levels  "+names(out));
      for(var i:EnchantmentHelper.getEnchantments(b).keySet())
        for(var j:EnchantmentHelper.getEnchantments(a).keySet())if(i!=j && !i.isCompatibleWith(j))lines.add("Conflict "+i.getFullname(1).getString());
    }
    if(REFORGE.enabled(s)||SELECTIVE_GRINDING.enabled(s)){
      int index=0;for(var entry:EnchantmentHelper.getEnchantments(a).entrySet())
        if(!entry.getKey().isCurse())lines.add("Alt+"+(++index)+" "+entry.getKey().getFullname(entry.getValue()).getString());
    }
    if(m instanceof GrindstoneMenu && ASSAY.enabled(s)){
      int xp=0;
      for(var item:List.of(a,b)){
        for(var entry:EnchantmentHelper.getEnchantments(item).entrySet()){
          var i=entry.getKey();if(!i.isCurse())xp+=i.getMinCost(entry.getValue());
          lines.add((i.isCurse()?"Keep ":"Remove ")+i.getFullname(entry.getValue()).getString());
        }
        for(var power:installedOn(item))lines.add("Keep "+power.title().getString());
      }
      int half=(xp+1)/2;lines.add("XP "+half+"–"+Math.max(0,half*2-1));
    }
    if(m instanceof EnchantmentMenu en && !a.isEmpty() && (READ_AHEAD.enabled(s)||FULL_DISCLOSURE.enabled(s))){
      var method=net.minecraftforge.fml.util.ObfuscationReflectionHelper.findMethod(EnchantmentMenu.class,"m_39471_",ItemStack.class,int.class,int.class);
      for(int i=0;i<3;i++)if(en.costs[i]>0){
        if(READ_AHEAD.enabled(s))lines.add("Offer "+(i+1)+" requires "+en.costs[i]+", spends "+(i+1)+" levels and lapis");
        if(FULL_DISCLOSURE.enabled(s))try{
          var list=(List<?>)method.invoke(en,a,i,en.costs[i]);
          for(var raw:list){var enchant=(EnchantmentInstance)raw;lines.add((i+1)+" "+enchant.enchantment.getFullname(enchant.level).getString());}
        }catch(ReflectiveOperationException ex){throw new IllegalStateException(ex);}
      }
    }
    if(PATTERN_GUIDE.enabled(s) && !a.isEmpty()&&!b.isEmpty()){
      var valid=new TreeSet<String>();
      for(var recipe:p.level().getRecipeManager().getAllRecipesFor(RecipeType.SMITHING)){
        if(!recipe.isTemplateIngredient(a)||!recipe.isBaseIngredient(b))continue;
        for(var item:net.minecraftforge.registries.ForgeRegistries.ITEMS){
          var test=new ItemStack(item);
          if(recipe.isAdditionIngredient(test) && recipe.matches(new SimpleContainer(a,b,test),p.level()))valid.add(test.getHoverName().getString());
        }
      }
      lines.add(String.join(", ",valid));
    }
    return String.join("\n",lines);
  }
  @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e){
    if(e.phase!=TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || p.containerMenu==p.inventoryMenu || p.tickCount%5!=0)return;
    var m=p.containerMenu;var x=session(m);if(x==null)return;
    var s=x.stack();
    if(m instanceof StonecutterMenu cutter && BLUEPRINT.enabled(s)){
      var a=m.getSlot(0).getItem();
      var n=state(s,BLUEPRINT);String key=a.getItem().getDescriptionId();
      if(x.typing!=a.getItem() && !a.isEmpty() && cutter.getSelectedRecipeIndex()<0){
        for(int i=0;i<cutter.getNumRecipes();i++)if(cutter.getRecipes().get(i).getId().toString().equals(n.getString(key))){
          cutter.clickMenuButton(p,i);break;
        }
      }
      x.typing=a.getItem();
      int i=cutter.getSelectedRecipeIndex();
      if(i>=0 && i<cutter.getNumRecipes()){
        var recipe=cutter.getRecipes().get(i).getId().toString();
        if(!recipe.equals(n.getString(key))){n.putString(key,recipe);dirty(p.serverLevel());}
      }
    }
    int signature=Objects.hash(installedMask(s),disabledMask(s));
    if(m instanceof EnchantmentMenu en)signature=31*signature+en.getEnchantmentSeed();
    for(int i=0;i<3;i++)signature=31*signature+m.getSlot(i).getItem().save(new CompoundTag()).hashCode();
    if(x.signature!=signature){x.signature=signature;display(m,s,preview(m,s,x));}
  }
}

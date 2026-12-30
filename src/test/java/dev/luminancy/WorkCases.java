package dev.luminancy;

import java.util.*;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.network.protocol.game.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.*;
import net.minecraft.world.item.enchantment.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.player.*;
import static dev.luminancy.Imbuement.*;

public class WorkCases extends EffectCase {
  public void test() throws Exception {
    place();
    long now=w.getGameTime();
    try {
      switch(f) {
        case FURNACE,SMOKER,BLAST_FURNACE -> furnace();
        case CAMPFIRE -> fire();
        case BREWING_STAND -> brewing();
        case COMPOSTER -> compost();
        case CAULDRON -> cauldron();
        case CRAFTING_TABLE -> craft();
        case ANVIL -> anvil();
        case SMITHING_TABLE -> smith();
        case GRINDSTONE -> grind();
        case STONECUTTER -> cut();
        case ENCHANTING_TABLE -> enchant();
        default -> throw new AssertionError(f);
      }
    } finally { time(now); }
  }
  void time(long now){w.getServer().getWorldData().overworldData().setGameTime(now);}
  boolean active(Imbuement a){return on && (i==a || all && f.choices.contains(a));}
  int duration(int base,int batch){
    return base*(10-(active(QUICKFIRE)?2:0)-(active(MOMENTUM)&&batch>=3?3:0))/10;
  }
  BlockHitResult hit(){return new BlockHitResult(q.getCenter(),Direction.UP,q,false);}
  void setup(ItemStack held){
    p.setItemInHand(InteractionHand.MAIN_HAND,held);
    p.setShiftKeyDown(true);
    TimedPowers.setup(new PlayerInteractEvent.RightClickBlock(p,InteractionHand.MAIN_HAND,q,hit()));
    p.setShiftKeyDown(false);
  }
  TickEvent.PlayerTickEvent end(){
    p.tickCount=100;
    return new TickEvent.PlayerTickEvent(TickEvent.Phase.END,p);
  }
  String hint(){
    p.lookAt(EntityAnchorArgument.Anchor.EYES,q.getCenter().add(0,-0.25,0));
    packets.clear();
    TimedPowers.gauge(end());
    return packets.stream().filter(x->x instanceof ClientboundSystemChatPacket)
       .map(x->((ClientboundSystemChatPacket)x).content().getString()).findFirst().orElse("");
  }
  void eat(ItemStack meal){
    p.getFoodData().setSaturation(0);
    TimedPowers.eat(new LivingEntityUseItemEvent.Finish(p,meal,0,ItemStack.EMPTY));
    float sat=p.getFoodData().getSaturationLevel();
    check(meal.is(Items.COOKED_BEEF) && sat==(on?1:0),"steak saturation bonus="+sat);
  }
  void furnace(){
    var a=(AbstractFurnaceBlockEntity)w.getBlockEntity(q);
    boolean smoker=f==Family.SMOKER;
    a.setItem(0,new ItemStack(smoker?Items.BEEF:Items.RAW_IRON,6));
    a.setItem(1,new ItemStack(Items.COAL,3));
    if(i==BATCH_GAUGE){
      var msg=hint();
      check(msg.equals(on?"Fuel for 6 of 6":""),"fuel preview="+msg);
    }
    List<Integer> ticks=new ArrayList<>();
    boolean match=true;
    for(int batch=0;batch<6;batch++){
      int t=0;
      while(a.getItem(0).getCount()==6-batch && t<250){
        AbstractFurnaceBlockEntity.serverTick(w,q,w.getBlockState(q),a);
        t++;
      }
      ticks.add(t); match&=t==duration(f==Family.FURNACE?200:100,batch);
    }
    check(match,"cook ticks="+ticks);
    var out=a.getItem(2);
    check(out.is(smoker?Items.COOKED_BEEF:Items.IRON_INGOT)&&out.getCount()==(active(RECLAMATION)?7:6),"output="+out);
    if(i==BANKED_HEAT){
      int was=a.saveWithoutMetadata().getInt("BurnTime");
      for(int t=0;t<10;t++)AbstractFurnaceBlockEntity.serverTick(w,q,w.getBlockState(q),a);
      int now=a.saveWithoutMetadata().getInt("BurnTime");
      check(was>10&&was-now==(on?0:10),"idle fuel="+was+"->"+now);
    }
    if(i==HEARTY_MEAL)eat(out.copyWithCount(1));
  }
  void brewing(){
    var a=(BrewingStandBlockEntity)w.getBlockEntity(q);
    a.setItem(3,new ItemStack(Items.NETHER_WART,4));
    a.setItem(4,new ItemStack(Items.BLAZE_POWDER));
    if(i==DOSING)setup(ItemStack.EMPTY);
    List<Integer> ticks=new ArrayList<>();
    boolean match=true;
    for(int batch=0;batch<4;batch++){
      for(int slot=0;slot<2;slot++)a.setItem(slot,PotionUtils.setPotion(new ItemStack(Items.POTION),Potions.WATER));
      BrewingStandBlockEntity.serverTick(w,q,w.getBlockState(q),a);
      if(i==BATCH_GAUGE&&batch==0){
        var msg=hint();
        check(on?msg.contains("1 Awkward")&&msg.contains("2 Awkward")&&msg.contains(duration(400,0)+" ticks"):msg.isEmpty(),"brew preview="+msg);
      }
      int t=0;
      while(a.getItem(3).getCount()==4-batch && t<420){
        BrewingStandBlockEntity.serverTick(w,q,w.getBlockState(q),a);t++;
      }
      ticks.add(t);match&=t==duration(400,batch);
      match&=PotionUtils.getPotion(a.getItem(0))==Potions.AWKWARD;
      boolean water=on&&i==DOSING;
      match&=PotionUtils.getPotion(a.getItem(1))==(water?Potions.WATER:Potions.AWKWARD);
    }
    check(match,"brew ticks="+ticks+", second bottle="+PotionUtils.getPotion(a.getItem(1)).getName(""));
  }
  void timed(){TimedPowers.tick(w,q,w.getBlockState(q),s);}
  void fire(){
    if(i==SMOKE_SIGNAL){
      var dye=new ItemStack(Items.BLUE_DYE);
      setup(dye);time(w.getGameTime()/4*4+4);packets.clear();timed();
      long smoke=packets.stream().filter(a->a instanceof ClientboundLevelParticlesPacket b &&
            b.getParticle() instanceof net.minecraft.core.particles.DustParticleOptions d &&
            d.getColor().z()>d.getColor().x()).count();
      check(smoke==(on?12:0)&&dye.isEmpty()==on,"blue dust packets="+smoke+", dye left="+dye.getCount());
      return;
    }
    var a=(CampfireBlockEntity)w.getBlockEntity(q);
    List<Integer> ticks=new ArrayList<>();
    boolean match=true;
    for(int batch=0;batch<4;batch++){
      a.placeFood(p,new ItemStack(Items.BEEF),600);
      int t=0;
      while(!a.getItems().get(0).isEmpty() && t<620){
        CampfireBlockEntity.cookTick(w,q,w.getBlockState(q),a);t++;
      }
      ticks.add(t);match&=t==duration(600,batch);
    }
    var drops=w.getEntitiesOfClass(ItemEntity.class,new AABB(q).inflate(1),e->e.getItem().is(Items.COOKED_BEEF));
    check(match&&drops.size()==4,"cook ticks="+ticks+", cooked drops="+drops.size());
    if(i==HEARTY_MEAL)eat(drops.get(0).getItem());
  }
  int fill(){return w.getBlockState(q).getValue(ComposterBlock.LEVEL);}
  void feed(Item item){ComposterBlock.insertItem(p,w.getBlockState(q),w,new ItemStack(item),q);}
  void compost(){
    if(i==MULCH){
      feed(Items.CAKE);
      List<Integer> levels=new ArrayList<>();
      for(int t=0;t<3;t++){w.random.setSeed(0);feed(Items.WHEAT_SEEDS);levels.add(fill());}
      check(levels.equals(List.of(1,1,on?2:1)),"levels after failed rolls="+levels);return;
    }
    if(i==TOP_DRESSING){
      var soil=q.west();
      w.setBlock(soil.below(),Blocks.FARMLAND.defaultBlockState(),18);
      w.setBlock(soil,Blocks.WHEAT.defaultBlockState(),18);
      w.setBlock(q,Blocks.COMPOSTER.defaultBlockState().setValue(ComposterBlock.LEVEL,8),18);
      time(w.getGameTime()/10*10+10);timed();
      int age=w.getBlockState(soil).getValue(CropBlock.AGE);
      check((age>0)==on&&fill()==(on?0:8),"crop age="+age+", compost="+fill());return;
    }
    boolean match=true;
    List<Integer> ticks=new ArrayList<>();
    for(int batch=0;batch<4;batch++){
      for(int j=0;j<7;j++)feed(Items.CAKE);
      int t=0;
      while(fill()==7 && t<25){time(w.getGameTime()+1);timed();t++;}
      ticks.add(t);match&=t==duration(20,batch)&&fill()==8;
      ComposterBlock.extractProduce(p,w.getBlockState(q),w,q);
    }
    check(match,"compost ticks="+ticks);
  }
  void cauldron(){
    if(i==CATCHMENT){
      try{
        w.setWeatherParameters(0,12000,true,false);w.setRainLevel(1);
        check(w.isRainingAt(q.above()),"rain at cauldron="+w.isRainingAt(q.above()));
        w.random.setSeed(42);
        int loops=0;
        while(w.getBlockState(q).is(Blocks.CAULDRON)&&loops<700000){timed();loops++;}
        check(w.getBlockState(q).is(Blocks.WATER_CAULDRON)==on,"rain trials="+loops+", state="+w.getBlockState(q));
      }finally{w.setRainLevel(0);w.setWeatherParameters(12000,0,false,false);}
      return;
    }
    if(i==MEASURE){
      w.setBlock(q,Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL,2),18);
      var msg=hint();check(msg.equals(on?"Water 2 bottles":""),"measure="+msg);return;
    }
    w.setBlock(q.below(),Blocks.CAMPFIRE.defaultBlockState(),18);
    w.setBlock(q,Blocks.POWDER_SNOW_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL,3),18);
    for(int t=0;t<399;t++)timed();
    var before=w.getBlockState(q);
    timed();
    var after=w.getBlockState(q);
    check(before.is(Blocks.POWDER_SNOW_CAULDRON)&&after.is(on?Blocks.WATER_CAULDRON:Blocks.POWDER_SNOW_CAULDRON)&&
        after.getValue(LayeredCauldronBlock.LEVEL)==3,"tick 399="+before+", tick 400="+after);
  }
  AbstractContainerMenu m;
  void open(){
    packets.clear();
    p.gameMode.useItemOn(p,w,ItemStack.EMPTY,InteractionHand.MAIN_HAND,hit());
    m=p.containerMenu;
    if(m==p.inventoryMenu)throw new AssertionError("no menu opened");
  }
  void set(int slot,ItemStack item){m.getSlot(slot).set(item);}
  ItemStack get(int slot){return m.getSlot(slot).getItem();}
  void action(int key){WorkshopPowers.action(p,m.containerId,key);}
  void tick(){WorkshopPowers.tick(end());}
  CompoundTag packet(String kind){
    CompoundTag out=new CompoundTag();
    for(var a:packets)if(a instanceof ClientboundCustomPayloadPacket b && b.getIdentifier().getNamespace().equals("luminancy")){
      var data=b.getData();
      try{
        if(data.readVarInt()==19 && data.readUtf().equals(kind))out=data.readNbt();
      }finally{data.release();}
    }
    return out;
  }
  String preview(){
    tick();
    var bench=packet("bench");
    check(bench.getInt("Menu")==m.containerId,"menu packet="+bench.getInt("Menu"));
    return bench.getString("Preview");
  }
  void take(int slot){
    m.clicked(slot,0,ClickType.PICKUP,p);
    if(m.getCarried().isEmpty())throw new AssertionError("empty result");
  }
  int count(Item item){return p.getInventory().countItem(item);}
  void craft(){
    open();set(1,new ItemStack(Items.OAK_LOG,i==BULK_ORDER?3:1));
    if(i==BULK_ORDER){
      action(1);action(2);
      int logs=get(1).getCount(),planks=count(Items.OAK_PLANKS);
      check(logs==(on?1:3)&&planks==(on?8:0),"logs left="+logs+", planks="+planks);return;
    }
    if(i==RESTOCK)p.getInventory().setItem(8,new ItemStack(Items.OAK_LOG,2));
    take(0);
    check(m.getCarried().is(Items.OAK_PLANKS)&&m.getCarried().getCount()==4,"craft="+m.getCarried());
    m.setCarried(ItemStack.EMPTY);
    if(i==RESTOCK){
      check(get(1).is(Items.OAK_LOG)==on&&count(Items.OAK_LOG)==(on?1:2),"grid="+get(1)+", reserve="+count(Items.OAK_LOG));
    }else if(i==SHARED_BENCH){
      w.setBlock(q.west(),Blocks.BARREL.defaultBlockState(),18);
      var barrel=(Container)w.getBlockEntity(q.west());
      barrel.setItem(0,new ItemStack(Items.OAK_LOG,2));action(4);action(4);
      check(get(1).is(Items.OAK_LOG)==on&&barrel.getItem(0).getCount()==(on?1:2),"grid="+get(1)+", barrel="+barrel.getItem(0));
    }else{
      p.closeContainer();open();
      var grid=packet("bench").getList("Pattern",10);
      action(3);
      var after=packet("bench").getList("Pattern",10);
      check((grid.size()==9&&ItemStack.of(grid.getCompound(0)).is(Items.OAK_LOG))==on && after.isEmpty(),
          "saved slots="+grid.size()+", after clear="+after.size());
    }
  }
  ItemStack tool(int dmg){
    var stack=new ItemStack(Items.DIAMOND_PICKAXE);
    stack.setDamageValue(dmg);return stack;
  }
  void anvil(){
    p.setExperienceLevels(40);open();
    var left=tool(1000);
    if(i==REFORGE){
      left.enchant(Enchantments.BLOCK_EFFICIENCY,1);
      set(0,left);set(1,new ItemStack(Items.BOOK));action(1);action(1);
      int books=count(Items.ENCHANTED_BOOK);
      boolean efficiency=p.getInventory().items.stream().anyMatch(a->a.is(Items.ENCHANTED_BOOK)&&EnchantmentHelper.getEnchantments(a).getOrDefault(Enchantments.BLOCK_EFFICIENCY,0)==1);
      check(books==(on?1:0)&&efficiency==on&&get(0).isEnchanted()!=on&&get(1).isEmpty()==on&&p.experienceLevel==(on?30:40),
          "enchanted books="+books+", efficiency="+efficiency+", tool enchanted="+get(0).isEnchanted()+", levels="+p.experienceLevel);return;
    }
    set(0,left);set(1,new ItemStack(Items.DIAMOND,3));
    if(i==PROOFREAD){
      var lines=preview();
      check(lines.contains("Diamond Pickaxe 1561/1561")==on&&lines.contains(" levels")==on,"preview="+lines);
    }else if(i==FINE_REPAIR){
      int cost=((AnvilMenu)m).getCost();
      take(2);
      var tool=m.getCarried();
      check(tool.getDamageValue()==0&&cost==(on?2:3)&&get(1).getCount()==(on?1:0),"damage="+tool.getDamageValue()+", cost="+cost+", diamonds left="+get(1).getCount());
    }else{
      List<Float> chances=new ArrayList<>();
      for(int j=0;j<3;j++){
        var event=new AnvilRepairEvent(p,get(0),get(1),get(2));
        WorkshopPowers.repair(event);chances.add(event.getBreakChance());
      }
      check(chances.get(0)>0&&chances.get(1)>0&&(chances.get(2)==0)==on,"repair break chances="+chances);
    }
  }
  void smith(){
    open();
    if(i==TRIM_LIFTER){
      var armor=new ItemStack(Items.DIAMOND_CHESTPLATE);
      var trim=armor.getOrCreateTagElement("Trim");
      trim.putString("material","minecraft:iron");trim.putString("pattern","minecraft:coast");
      set(1,armor);
      var shears=new ItemStack(Items.SHEARS);p.getInventory().setItem(8,shears);
      action(1);action(1);
      var remains=get(1).getTagElement("Trim")!=null;
      check(get(1).is(Items.DIAMOND_CHESTPLATE)&&remains!=on&&shears.getDamageValue()==(on?1:0),"trim remains="+remains+", shears wear="+shears.getDamageValue());return;
    }
    set(0,new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE));set(1,new ItemStack(Items.DIAMOND_SWORD));
    if(i==PATTERN_GUIDE){
      var lines=preview();check(lines.contains("Netherite Ingot")==on,"preview="+lines);return;
    }
    set(2,new ItemStack(Items.NETHERITE_INGOT));
    for(int j=0;j<3;j++)p.getInventory().setItem(j+4,get(j).copy());
    take(3);
    int filled=0,remaining=0;
    for(int j=0;j<3;j++){
      if(!get(j).isEmpty())filled++;
      if(!p.getInventory().getItem(j+4).isEmpty())remaining++;
    }
    check(m.getCarried().is(Items.NETHERITE_SWORD)&&filled==(on?3:0)&&remaining==(on?0:3),
      "upgrade="+m.getCarried()+", slots filled="+filled+", reserve="+remaining);
  }
  void grind(){
    open();
    if(i==SALVAGE_EDGE){
      set(0,tool(1200));set(1,tool(1200));take(2);
      int damage=m.getCarried().getDamageValue();
      check(damage==(on?605:761),"combined damage="+damage);return;
    }
    var a=tool(0);a.enchant(Enchantments.BLOCK_EFFICIENCY,1);a.enchant(Enchantments.UNBREAKING,2);
    set(0,a);
    if(i==ASSAY){
      var lines=preview();check(lines.contains("Remove Efficiency")==on&&lines.contains("Remove Unbreaking")==on&&lines.contains("XP ")==on,"preview="+lines);
    }else{
      action(1);
      var left=EnchantmentHelper.getEnchantments(get(0));
      check(left.size()==(on?1:2)&&left.containsKey(Enchantments.UNBREAKING)&&(p.totalExperience>0)==on,
        "enchants left="+WorkshopPowers.names(get(0))+", XP="+p.totalExperience);
    }
  }
  void cut(){
    open();var menu=(StonecutterMenu)m;
    if(i==OFFCUT_RECOVERY){
      set(0,new ItemStack(Items.STONE_SLAB,3));action(3);action(3);
      check(get(0).getCount()==(on?1:3)&&count(Items.STONE)==(on?1:0),"slabs left="+get(0).getCount()+", stone="+count(Items.STONE));return;
    }
    set(0,new ItemStack(Items.STONE,3));
    int index=0;
    while(index<menu.getNumRecipes()&&!menu.getRecipes().get(index).getResultItem(w.registryAccess()).is(Items.STONE_SLAB))index++;
    if(index==menu.getNumRecipes())throw new AssertionError("no slab recipe");
    menu.clickMenuButton(p,index);
    if(i==BLUEPRINT){
      tick();p.closeContainer();open();menu=(StonecutterMenu)m;
      set(0,new ItemStack(Items.STONE));tick();
      check(menu.getSelectedRecipeIndex()==(on?index:-1)&&get(1).is(Items.STONE_SLAB)==on,"slab index="+index+", reselected="+menu.getSelectedRecipeIndex()+", output="+get(1));
    }else{
      action(1);action(2);
      check(get(0).getCount()==(on?1:3)&&count(Items.STONE_SLAB)==(on?4:0),"stone left="+get(0).getCount()+", slabs="+count(Items.STONE_SLAB));
    }
  }
  void enchant(){
    p.setExperienceLevels(30);
    w.setBlock(q.east(2),Blocks.BOOKSHELF.defaultBlockState(),18);open();
    if(i==BOOKSHELF_SENSE){
      var x=packet("outline");
      check((x.getLong("Position")==q.east(2).asLong()&&x.getInt("Ticks")==160)==on,"shelf outline="+x);return;
    }
    var en=(EnchantmentMenu)m;
    set(0,tool(0));set(1,new ItemStack(Items.LAPIS_LAZULI,3));
    int offer=0;
    while(offer<3&&en.costs[offer]<=0)offer++;
    if(offer==3)throw new AssertionError("no offers");
    if(i==NEW_LEAF){
      int seed=en.getEnchantmentSeed();action(1);action(1);
      check((seed!=en.getEnchantmentSeed())==on&&get(1).getCount()==(on?0:3)&&p.experienceLevel==(on?27:30),
          "seed changed="+(seed!=en.getEnchantmentSeed())+", lapis="+get(1).getCount()+", levels="+p.experienceLevel);return;
    }
    var lines=preview();
    if(i==READ_AHEAD){
      check(lines.contains("Offer "+(offer+1)+" requires "+en.costs[offer]+", spends "+(offer+1)+" levels and lapis")==on,"preview="+lines);
    }else{
      en.clickMenuButton(p,offer);
      var actual=EnchantmentHelper.getEnchantments(get(0));
      boolean match=!actual.isEmpty();
      for(var pair:actual.entrySet())match&=lines.contains((offer+1)+" "+pair.getKey().getFullname(pair.getValue()).getString());
      check(!actual.isEmpty()&&match==on,"preview="+lines+", purchased="+WorkshopPowers.names(get(0)));
    }
  }
}

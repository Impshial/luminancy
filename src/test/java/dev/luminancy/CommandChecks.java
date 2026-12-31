package dev.luminancy;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.*;
import java.util.stream.Collectors;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.BlockHitResult;
import static dev.luminancy.Imbuement.*;

/** Dedicated Forge integration checks. Use two fresh players in a disposable world only.
 * The caller supplies an operator, a non-op and a clear floor below the target. */
public final class CommandChecks {
  private final ServerPlayer p,other;
  private final ServerLevel level;
  private final BlockPos pos;
  private final CommandDispatcher<CommandSourceStack> dispatcher;

  public CommandChecks(ServerPlayer p,ServerPlayer other,BlockPos pos){
    this.p=p;
    this.other=other;
    this.level=p.serverLevel();
    this.pos=pos;
    dispatcher=p.server.getCommands().getDispatcher();
  }

  private static void check(boolean ok,String message){
    if(!ok)throw new AssertionError(message);
  }
  private ItemStack hand(){return p.getMainHandItem();}
  private void give(ItemStack stack){p.setItemInHand(InteractionHand.MAIN_HAND,stack);}
  private void run(String text)throws Exception{
    check(dispatcher.execute("luminancy "+text,p.createCommandSourceStack())==1,text);
  }
  private void reject(CommandSourceStack source,String text)throws Exception{
    ItemStack before=hand().copy();
    try{
      dispatcher.execute("luminancy "+text,source);
      throw new AssertionError("Accepted "+text);
    }catch(CommandSyntaxException expected){
      check(ItemStack.matches(before,hand()),"modified hand on "+text);
    }
  }
  private void reject(String text)throws Exception{reject(p.createCommandSourceStack(),text);}
  private List<String> tab(String text){
    var input=dispatcher.parse("luminancy "+text,p.createCommandSourceStack());
    return dispatcher.getCompletionSuggestions(input).join().getList().stream().map(s->s.getText()).toList();
  }
  public void runAll()throws Exception{
    var node=dispatcher.getRoot().getChild("luminancy");
    var names=node.getChildren().stream().map(n->n.getName()).collect(Collectors.toSet());
    check(names.equals(Set.of("imbue","unimbue","rank","charge","learn","prepare","cooldown","spectra",
        "fluid","analyze","inspect","reset")),"command tree "+names);
    reject(other.createCommandSourceStack(),"reset knowledge");
    other.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.DIAMOND_SHOVEL));
    reject(other.createCommandSourceStack(),"imbue all");
    check(installedOn(other.getMainHandItem()).isEmpty(),"non-operator Imbuement");
    reject(other.createCommandSourceStack().withPermission(4),"reset knowledge");
    reject(p.server.createCommandSourceStack(),"reset knowledge");
    reject(p.createCommandSourceStack().withPermission(1),"reset knowledge");
    reject("upgrade master");
    give(ItemStack.EMPTY);
    p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Luminancy.LUMINANCE_WAND.get()));
    reject("charge full");
    reject("learn all");
    reject("inspect");
    run("cooldown clear");
    run("reset knowledge");
    p.setGameMode(GameType.SURVIVAL);
    tools();
    catalog();
    operations();
    automation();
    ranks();
    spells();
    check(Lumina.charge(p.getOffhandItem())==0,"modified offhand");
    research();
    tanks();
  }
  private void automation(){
    var q=pos;
    for(var block:List.of(Blocks.BARREL,Blocks.HOPPER)){
      level.setBlock(q,block.defaultBlockState(),18);
      var s=new ItemStack(block);for(var power:choices(s))power.append(s);
      PlacedPowers.put(level,q,s,p.getUUID());
      Container inv=(Container)level.getBlockEntity(q);
      var handler=StoragePowers.handler(level,q,Direction.UP);
      check(handler!=null,"missing Forge inventory");
      if(block==Blocks.BARREL){
        inv.setItem(0,new ItemStack(Items.DIRT,6));
        check(handler.extractItem(0,64,true).getCount()==5 && inv.getItem(0).getCount()==6,"simulated reserve");
        check(handler.extractItem(0,64,false).getCount()==5 && inv.getItem(0).getCount()==1,"reserve");
        check(handler.extractItem(0,1,false).isEmpty(),"last item");
        setDisabled(s,RESERVE_STOCK.bit(family(s)));
        check(handler.extractItem(0,1,false).is(Items.DIRT),"released stock");
      }else{
        var filters=new net.minecraft.nbt.ListTag();
        filters.add(new ItemStack(Items.DIRT).save(new CompoundTag()));
        s.getTag().put(SIEVE.id,filters);
        check(handler.insertItem(0,new ItemStack(Items.APPLE),true).is(Items.APPLE),"simulated sieve");
        check(handler.insertItem(0,new ItemStack(Items.APPLE),false).is(Items.APPLE) && inv.isEmpty(),"sieve");
        check(handler.insertItem(0,new ItemStack(Items.DIRT),false).isEmpty(),"sieve match");
        SIEVE.remove(s);
        check(handler.insertItem(1,new ItemStack(Items.APPLE),false).isEmpty(),"removed sieve");
      }
      inv.clearContent();PlacedPowers.put(level,q,ItemStack.EMPTY,null);level.removeBlock(q,false);
    }
    var lever=Blocks.LEVER.defaultBlockState().setValue(LeverBlock.POWERED,true)
        .setValue(LeverBlock.FACE,net.minecraft.world.level.block.state.properties.AttachFace.FLOOR);
    level.setBlock(q,lever,18);
    var control=new ItemStack(Items.LEVER);for(var power:choices(control))power.append(control);
    CircuitPowers.data(control).putInt("Level",6);PlacedPowers.put(level,q,control,p.getUUID());
    check(lever.getSignal(level,q,Direction.DOWN)==6,"regulator");
    setDisabled(control,REGULATOR.bit(family(control)));
    check(lever.getSignal(level,q,Direction.DOWN)==15,"disabled regulator");
    PlacedPowers.put(level,q,ItemStack.EMPTY,null);level.removeBlock(q,false);
    System.out.println("WAND_PASS Forge barrel reserve, hopper sieve, lever strength, simulation and disabled controls");
  }

  private void operations()throws Exception{
    var q=pos;
    for(var block:List.of(Blocks.FURNACE,Blocks.BLAST_FURNACE,Blocks.SMOKER)){
      for(int mode=0;mode<4;mode++){
        level.setBlock(q,block.defaultBlockState(),18);
        var be=(net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity)level.getBlockEntity(q);
        var s=new ItemStack(block);for(var i:choices(s))i.append(s);
        int disabled=((mode&1)==0?QUICKFIRE.bit(family(s)):0)|((mode&2)==0?MOMENTUM.bit(family(s)):0);
        setDisabled(s,disabled);PlacedPowers.put(level,q,s,p.getUUID());
        be.setItem(0,new ItemStack(block==Blocks.SMOKER?Items.BEEF:Items.RAW_IRON,6));
        be.setItem(1,new ItemStack(Items.COAL,3));
        for(int batch=0;batch<6;batch++){
          int ticks=TimedPowers.duration(block==Blocks.FURNACE?200:100,(mode&1)!=0,(mode&2)!=0&&batch>=3);
          int input=be.getItem(0).getCount();
          for(int t=1;t<=ticks;t++){
            net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity.serverTick(level,q,level.getBlockState(q),be);
            if(be.getItem(0).getCount()!=input-(t==ticks?1:0))
              throw new AssertionError(block+" mode "+mode+" batch "+batch+" tick "+t+" expected "+ticks+" actual "+be.saveWithoutMetadata());
          }
        }
        check(be.getItem(2).getCount()==(block==Blocks.SMOKER?6:7),"bonus "+be.getItem(2));
        if(block==Blocks.SMOKER)check(be.getItem(2).getTag().getBoolean(HEARTY_MEAL.id),"hearty");
        int burn=be.saveWithoutMetadata().getInt("BurnTime");
        net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity.serverTick(level,q,level.getBlockState(q),be);
        check(be.saveWithoutMetadata().getInt("BurnTime")==burn,"banked heat");
        var drops=Block.getDrops(level.getBlockState(q),level,q,be,p,new ItemStack(Items.DIAMOND_PICKAXE));
        check(drops.stream().anyMatch(a->a.is(block.asItem())&&disabledMask(a)==disabled && count(a)==count(s)),"block drop "+drops);
        be.clearContent();PlacedPowers.put(level,q,ItemStack.EMPTY,null);level.removeBlock(q,false);
      }
    }
    level.setBlock(q,Blocks.CAMPFIRE.defaultBlockState(),18);
    var fire=(net.minecraft.world.level.block.entity.CampfireBlockEntity)level.getBlockEntity(q);
    var camp=new ItemStack(Items.CAMPFIRE);QUICKFIRE.append(camp);MOMENTUM.append(camp);PlacedPowers.put(level,q,camp,p.getUUID());
    for(int k=0;k<4;k++){
      int time=k<3?480:300;
      fire.placeFood(p,new ItemStack(Items.BEEF),600);
      for(int i=0;i<time;i++){
        net.minecraft.world.level.block.entity.CampfireBlockEntity.cookTick(level,q,level.getBlockState(q),fire);
        check(fire.getItems().get(0).isEmpty()==(i==time-1),"campfire "+i);
      }
    }
    PlacedPowers.put(level,q,ItemStack.EMPTY,null);level.removeBlock(q,false);
    level.setBlock(q,Blocks.BREWING_STAND.defaultBlockState(),18);
    var stand=(net.minecraft.world.level.block.entity.BrewingStandBlockEntity)level.getBlockEntity(q);
    var brew=new ItemStack(Items.BREWING_STAND);for(var i:choices(brew))i.append(brew);
    Powers.state(brew,DOSING).putInt("Mask",1);PlacedPowers.put(level,q,brew,p.getUUID());
    stand.setItem(3,new ItemStack(Items.NETHER_WART,4));stand.setItem(4,new ItemStack(Items.BLAZE_POWDER));
    for(int k=0;k<4;k++){
      int duration=k<3?320:200;
      for(int slot=0;slot<2;slot++)stand.setItem(slot,net.minecraft.world.item.alchemy.PotionUtils.setPotion(new ItemStack(Items.POTION),net.minecraft.world.item.alchemy.Potions.WATER));
      for(int i=0;i<=duration;i++){
        net.minecraft.world.level.block.entity.BrewingStandBlockEntity.serverTick(level,q,level.getBlockState(q),stand);
        check(stand.getItem(3).getCount()==4-k-(i==duration?1:0),"brew "+i);
      }
      check(net.minecraft.world.item.alchemy.PotionUtils.getPotion(stand.getItem(1))==net.minecraft.world.item.alchemy.Potions.WATER,"dosing");
    }
    stand.clearContent();PlacedPowers.put(level,q,ItemStack.EMPTY,null);level.removeBlock(q,false);
    System.out.println("WAND_PASS Furnace, Blast Furnace, Smoker, Campfire and Brewing Stand timing, heat, rewards and drops");
  }
  private void catalog()throws Exception{
    for(var f:Family.values()){
      var sample=new ItemStack(f.item());
      sample.setCount(sample.getMaxStackSize());
      sample.getOrCreateTag().putString("Test","preserve");
      give(sample.copy());
      check(family(hand())==f,"family "+f);
      for(var i:f.choices){
        run("imbue "+i.path);
        check(i.enabled(hand()) && !tab("imbue ").contains(i.path),"installed "+f+" "+i);
        run("unimbue luminancy:"+i.path);
        check(ItemStack.matches(sample,hand()),"roundtrip "+f+" "+i);
      }
      var first=f.choices.get(0);
      run("imbue "+first.path);
      check(setDisabled(hand(),first.bit(f)),"disable "+f);
      run("imbue all");
      check(count(hand())==f.choices.size() && disabledMask(hand())==first.bit(f),"bulk "+f);
      var copy=ItemStack.of(hand().save(new CompoundTag()));
      check(ItemStack.matches(hand(),copy),"save "+f);
      for(var power:f.choices){
        var disabled=power.bit(f);
        check(setDisabled(copy,disabled),"disable "+power);
        var loaded=ItemStack.of(copy.save(new CompoundTag()));
        for(var candidate:f.choices)check(candidate.enabled(loaded)==(power!=candidate),"enabled "+candidate+" on "+f);
        check(count(loaded)==f.choices.size(),"disabled price count "+f);
        power.remove(loaded);
        check(!power.installed(loaded) && count(loaded)==f.choices.size()-1 && disabledMask(loaded)==0,"removed "+power);
      }
      reject("imbue all");
      run("unimbue all");
      check(ItemStack.matches(sample,hand()),"bulk roundtrip "+f);
    }
    give(ItemStack.EMPTY);
    aim(180,22);
    level.setBlockAndUpdate(pos,Blocks.FURNACE.defaultBlockState());
    reject("imbue vein_mining");
    for(var step:List.of("imbue quickfire","imbue all","unimbue momentum","unimbue all")){
      run(step);
      int wanted=switch(step){case "imbue quickfire"->1;case "imbue all"->5;case "unimbue momentum"->4;default->0;};
      check(count(PlacedPowers.at(level,pos))==wanted,"placed furnace "+step);
    }
    level.removeBlock(pos,false);
    System.out.println("Catalog commands passed for 78 families, 279 pairings and placed furnace");
  }
  private void tools()throws Exception{
    give(new ItemStack(Items.DIAMOND_PICKAXE));
    hand().setDamageValue(24);
    hand().setHoverName(Component.literal("Test pick"));
    hand().enchant(Enchantments.UNBREAKING,2);
    hand().getOrCreateTag().putInt("Extra",17);
    var original=hand().copy();
    check(tab("imbue vein").contains("vein_mining"),"missing suggestion");
    int slot=p.getInventory().selected;
    p.getInventory().selected=(slot+1)%9;
    give(new ItemStack(Items.DIAMOND_SWORD));
    check(!tab("imbue ").contains("vein_mining"),"wrong suggestions");
    reject("imbue vein_mining");
    give(new ItemStack(Items.STICK));
    reject("imbue vein_mining");
    reject("imbue all");
    p.getInventory().selected=slot;
    reject("imbue no_such_power");
    run("imbue luminancy:vein_mining");
    check(VEIN_MINING.enabled(hand()),"new Imbuement disabled");
    var pick=hand().copy();
    level.setBlock(pos,Blocks.COAL_ORE.defaultBlockState(),18);
    level.setBlock(pos.east(),Blocks.COAL_ORE.defaultBlockState(),18);
    check(p.gameMode.destroyBlock(pos) && level.isEmptyBlock(pos.east()),"Vein Mining effect");
    give(pick);
    Imbuement.setDisabled(hand(),VEIN_MINING.bit(family(hand())));
    reject("imbue vein_mining");
    run("imbue auto_smelt");
    check(!VEIN_MINING.enabled(hand()) && AUTO_SMELT.enabled(hand()),"settings overwritten");
    check(tab("unimbue ").containsAll(List.of("vein_mining","all","auto_smelt")),"disabled suggestion");
    run("unimbue vein_mining");
    check(!VEIN_MINING.installed(hand()) && AUTO_SMELT.enabled(hand()) && disabledMask(hand())==0,"remove disabled");
    reject("unimbue vein_mining");
    pick=hand().copy();
    level.setBlock(pos,Blocks.COAL_ORE.defaultBlockState(),18);
    level.setBlock(pos.east(),Blocks.COAL_ORE.defaultBlockState(),18);
    check(p.gameMode.destroyBlock(pos) && !level.isEmptyBlock(pos.east()),"Vein Mining removal");
    level.removeBlock(pos.east(),false);
    give(pick);
    run("inspect");
    run("unimbue all");
    check(ItemStack.matches(original,hand()),"unrelated data changed");
    reject("unimbue all");
    check(tab("imbue ").contains("all"),"bulk Imbuement suggestion");
    run("imbue vein_mining");
    Imbuement.setDisabled(hand(),VEIN_MINING.bit(family(hand())));
    run("imbue all");
    check(installedOn(hand()).containsAll(choices(hand())) && !VEIN_MINING.enabled(hand())
        && AUTO_SMELT.enabled(hand()),"bulk install or disabled flag");
    reject("imbue all");
    run("unimbue all");
    check(ItemStack.matches(original,hand()),"bulk install changed unrelated data");
    run("imbue auto_smelt");
    p.getInventory().setItem(14,hand().copy());
    reject("rank master");
  }
  private void ranks()throws Exception{
    for(var garment:Garment.values()){
      give(new ItemStack(garment.item()));
      hand().getOrCreateTagElement("Cloth").putString(garment.rows.get(0).id,"red");
      if(garment==Garment.HAT)hand().getOrCreateTag().put("OculusLens",
          new ItemStack(Luminancy.OCULUS_LENS.get()).save(new CompoundTag()));
      var original=hand().copy();
      run("rank master");
      check(Rank.of(hand())==Rank.MASTER && (garment!=Garment.HAT||VestmentItem.hasLens(hand())),"garment upgrade");
      run("inspect");
      run("rank novice");
      check(ItemStack.matches(hand(),original),"garment downgrade");
    }
    give(new ItemStack(Ritual.ALTAR.get()));
    run("rank master");
    var base=pos.below();
    var hit=new BlockHitResult(base.getCenter(),Direction.UP,base,false);
    check(p.gameMode.useItemOn(p,level,hand(),InteractionHand.MAIN_HAND,hit).consumesAction(),"place altar");
    var state=level.getBlockState(pos);
    check(Rank.altar(state)==Rank.MASTER,"placed rank");
    var drops=Block.getDrops(state,level,pos,level.getBlockEntity(pos),p,new ItemStack(Items.DIAMOND_PICKAXE));
    check(drops.size()==1 && TestingCommands.altar(drops.get(0))==Rank.MASTER,"dropped rank");
    level.removeBlock(pos,false);
    give(drops.get(0));
    run("rank novice");
    check(hand().is(Ritual.ALTAR.get().asItem()),"recovered altar downgrade");
  }
  public void spellCatalog()throws Exception{
    reject(other.createCommandSourceStack(),"learn all");
    reject(other.createCommandSourceStack(),"prepare the_jericho 1");
    run("reset knowledge");
    var wand=new ItemStack(Luminancy.LUMINANCE_WAND.get());
    int count=0;
    for(var rank:Rank.values()){
      give(rank.apply(wand));count+=10;
      var choices=tab("learn ").stream().filter(s->!s.equals("all")).toList();
      check(choices.size()==count&&new HashSet<>(choices).size()==count,"eligible "+rank+" "+choices);
    }
    reject("prepare the_jericho 1");reject("learn other:the_jericho");
    run("learn all");
    check(tab("prepare ").size()==50&&Spell.prepared(hand()).isEmpty(),"master knowledge");
    run("reset knowledge");
    for(var r:TestingCommands.definitions(p)){
      run("learn "+r.spell().id);
      run("prepare "+r.spell().path+" 1");
      check(Spell.slot(hand(),0)==r.spell(),"individual "+r.spell().id);
    }
    run("prepare luminancy:the_jericho 10");
    reject("prepare the_jericho 11");
    run("learn luminancy:magic/learn_the_jericho");
    Spell.prepare(hand(),0,Spell.SIGHT);Spell.prepare(hand(),4,Spell.MOB_MAGNET);
    check(Spell.slot(hand(),9)==Spell.THE_JERICHO&&Spell.slot(hand(),0)==Spell.SIGHT
        &&Spell.slot(hand(),4)==Spell.MOB_MAGNET,"ID collision");
    for(int i=0;i<10;i++)Spell.prepare(hand(),i,null);
    var order=List.of(Spell.SIGHT,Spell.MOB_MAGNET,Spell.THE_JERICHO,Spell.LAUNCH,Spell.SHIELD,
        Spell.GRAVITY,Spell.SPEED,Spell.METEOR,Spell.ERUPTION,Spell.FIREBALL);
    for(int i=0;i<10;i++)Spell.prepare(hand(),i,order.get(i));
    for(int size:new int[]{0,1,4,5,10}){
      SpellRotation.apply(p,hand(),SpellRotation.Action.NONE,null,x->false);
      for(int i=0;i<size;i++)SpellRotation.apply(p,hand(),SpellRotation.Action.TOGGLE,order.get(i),x->false);
      var saved=ItemStack.of(hand().save(new CompoundTag()));
      check(Spell.prepared(saved).equals(order)&&Spell.active(saved)==null,"save slots");
      for(int i=0;i<=size;i++){
        SpellRotation.apply(p,saved,SpellRotation.Action.NEXT,null,x->false);
        check(Spell.active(saved)==(size==0?null:order.get(i%size)),"forward "+size);
      }
      SpellRotation.apply(p,saved,SpellRotation.Action.PREVIOUS,null,x->false);
      check(Spell.active(saved)==(size==0?null:order.get(size-1)),"reverse "+size);
    }
    SpellRotation.apply(p,hand(),SpellRotation.Action.NEXT,null,x->x==Spell.SIGHT);
    check(Spell.active(hand())==Spell.MOB_MAGNET,"skip cooling");
    SpellRotation.apply(p,hand(),SpellRotation.Action.NEXT,null,x->true);
    check(Spell.active(hand())==Spell.MOB_MAGNET,"no eligible spell");
    run("reset knowledge");
    spells();
    run("reset knowledge");
  }
  private void spells()throws Exception{
    give(new ItemStack(Luminancy.LUMINANCE_WAND.get()));
    check(tab("rank ").equals(Arrays.stream(Rank.values()).map(Rank::id).toList()),"rank order "+tab("rank "));
    reject("rank novice");
    reject("rank bad");
    run("charge full");
    check(Lumina.charge(hand())==300,"novice max");
    reject("charge 101");
    reject("charge -1");
    reject("charge 2.5");
    run("charge empty");
    check(Lumina.charge(hand())==0,"empty");
    run("charge 75");
    check(tab("learn ").containsAll(List.of("all","mage_light"))&&!tab("learn ").contains("meteor"),"learn filter");
    reject("learn meteor");
    reject("learn unknown");
    reject("prepare mage_light 1");
    run("learn mage_light");
    run("learn mage_light");
    check(tab("prepare ").contains("mage_light") && tab("prepare mage_light ").equals(List.of("1","2","3")),"slot suggestions");
    run("learn all");
    check(Spell.prepared(hand()).isEmpty() && !Knowledge.get(p.server).learned(p.getUUID()).contains(Spell.METEOR.id),"learn all bypass");
    reject("prepare mage_light 0");
    reject("prepare mage_light 4");
    run("prepare mage_light 2");
    run("prepare mage_light 1");
    check(Spell.slot(hand(),1)==null && Spell.select(hand(),Spell.MAGE_LIGHT),"duplicate or selection");
    run("rank master");
    check(Lumina.charge(hand())==225 && Spell.active(hand())==Spell.MAGE_LIGHT,"upgrade changed selection or charge");
    run("learn meteor");
    run("learn all");
    run("learn all");
    check(tab("learn ").equals(List.of("all")) && Spell.active(hand())==Spell.MAGE_LIGHT,"master Learn All");
    run("prepare meteor 10");
    run("prepare meteor 2");
    run("prepare bolt 10");
    check(Spell.select(hand(),Spell.METEOR),"active meteor");
    run("charge full");
    check(Lumina.charge(hand())==6000,"master max");
    run("rank novice");
    check(Spell.active(hand())==null && Knowledge.get(p.server).learned(p.getUUID()).contains(Spell.METEOR.id) && Spell.slot(hand(),1)==null &&
        Spell.slot(hand(),0)==Spell.MAGE_LIGHT && Spell.slot(hand(),9)==null && Lumina.charge(hand())==300,"downgrade");
    reject("prepare meteor 1");
    run("rank master");
    check(Spell.slot(hand(),9)==Spell.BOLT && Spell.slot(hand(),1)==Spell.METEOR,"hidden slot lost");
    var timers=Knowledge.section(p.getPersistentData(),Spell.COOLDOWNS);
    long until=level.getGameTime()+600;
    for(var s:Spell.values())timers.putLong(s.id,until);
    timers.putLong("Other",until);
    var second=Knowledge.section(other.getPersistentData(),Spell.COOLDOWNS);
    second.putLong(Spell.BOLT.id,until);
    p.getCooldowns().addCooldown(Items.STICK,50);
    run("inspect");
    var wand=hand();
    give(ItemStack.EMPTY);
    run("cooldown clear");
    check(timers.size()==1 && timers.contains("Other") && second.getLong(Spell.BOLT.id)==until
        && p.getCooldowns().isOnCooldown(Items.STICK),"cooldown scope");
    give(wand);
    check(Spell.select(wand,Spell.MAGE_LIGHT),"active selection");
  }
  private void research()throws Exception{
    var knowledge=Knowledge.get(p.server);
    var id=p.getUUID();
    var key="item/minecraft:stone";
    knowledge.discover(p,key,Map.of(Optics.Color.BLUE,3));
    knowledge.job(id,key).putInt("Ticks",20);
    reject("analyze minecraft:air");
    check(tab("analyze sto").contains("minecraft:stone"),"analysis suggestions");
    run("analyze minecraft:stone");
    run("analyze stone");
    check(knowledge.job(id,key)==null && knowledge.queue(id).isEmpty()
        && knowledge.records(id).getCompound(key).getBoolean("Analyzed"),"queued single analysis");
    run("analyze all");
    int count=SpectraProfiles.analyzable().size();
    check(count>0 && knowledge.records(id).size()==count && knowledge.queue(id).isEmpty(),"bulk analysis");
    run("analyze all");
    knowledge.learn(id,"ALCHEMY","test",new CompoundTag());
    knowledge.discover(p,"pending",Map.of(Optics.Color.RED,2));
    knowledge.job(id,"pending").putInt("Ticks",30);
    var original=hand().copy();
    long revision=knowledge.revision(id);
    run("reset knowledge");
    var data=knowledge.save(new CompoundTag()).getCompound("Players").getCompound(id.toString());
    check(knowledge.revision(id)>revision && data.getCompound("Work").isEmpty() && data.getCompound("Notes").isEmpty()
        && knowledge.queue(id).isEmpty() && knowledge.records(id).isEmpty(),"reset research");
    check(Spell.MAGE_LIGHT.cast(p)==InteractionResult.FAIL && ItemStack.matches(hand(),original)
        && tab("prepare ").isEmpty() && AUTO_SMELT.enabled(p.getInventory().getItem(14)),"stale assignments or inventory");
    knowledge.guild(p,"create",p.getGameProfile().getName());
    knowledge.guild(p,"invite",other.getGameProfile().getName());
    var invitation=knowledge.save(new CompoundTag()).getCompound("Players").getCompound(other.getUUID().toString()).getString("Invitation");
    knowledge.guild(other,"accept",invitation);
    run("analyze stone");
    run("learn mage_light");
    run("reset knowledge");
    check(knowledge.members(id).contains(other.getUUID()) && knowledge.records(id).getCompound(key).getBoolean("Analyzed")
        && knowledge.records(other.getUUID()).getCompound(key).getBoolean("Analyzed")
        && knowledge.learned(id).equals(Set.of(Spell.MAGE_LIGHT.id)) && knowledge.learned(other.getUUID()).equals(Set.of(Spell.MAGE_LIGHT.id))
        && Spell.active(Spell.accessible(p,hand()))==Spell.MAGE_LIGHT,"guild reset");
    run("charge 75");
    p.getInventory().setItem(15,hand().copy());
  }
  private TankCell cell(){return (TankCell)level.getBlockEntity(pos);}
  private void total(long expected){
    var tank=cell();
    check(tank.total()==expected && tank.members().stream().mapToLong(TankCell::amount).sum()==expected,"tank total "+tank.total());
  }
  private void aim(float yaw,float pitch){
    p.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+3.5,yaw,pitch);
    p.setYHeadRot(yaw);
    check(Math.abs(p.getViewYRot(1)-yaw)<0.01,"test player head rotation");
  }
  private void tanks()throws Exception{
    give(ItemStack.EMPTY);
    aim(180,22);
    reject("fluid lava 1");
    for(boolean spectra:new boolean[]{true,false}){
      var group=List.of(pos,pos.east(),pos.above(),pos.east().above());
      var block=spectra?Industry.TANK.get():Luminall.TANK.get();
      String command=spectra?"spectra red ":"fluid lava ";
      level.setBlock(pos,block.defaultBlockState(),18);
      int max=cell().capacity();
      run(command+max);
      total(max);
      reject(command+(max+1));
      run(command+0);
      check(cell().sharedType()==null,"empty tank");
      for(var point:group)if(!point.equals(pos))level.setBlock(point,block.defaultBlockState(),18);
      check(cell().limit()==max*4,"group capacity "+cell().limit());
      check(tab(spectra?"spectra ":"fluid ").contains(spectra?"red":"minecraft:lava"),"type suggestions");
      aim(0,0);
      reject(command+400);
      aim(180,22);
      run(command+30500);
      total(30500);
      run("inspect");
      reject(spectra?"spectra blue 100":"fluid water 100");
      reject(command+(max*4+1));
      reject(command+"-1");
      reject(command+"12.5");
      reject(spectra?"fluid lava 0":"spectra red 0");
      total(30500);
      run(command+(max*4));
      total(max*4);
      run(command+0);
      total(0);
      if(spectra){
        run("spectra luminancy:blue 500");
        total(500);
        for(var point:group)level.removeBlock(point,false);
        level.setBlock(pos.west(3),Industry.TANK.get().defaultBlockState(),18);
        p.moveTo(pos.getX()-2.5,pos.getY(),pos.getZ()+3.5,180,22);
        p.setYHeadRot(180);
        run("spectra red 1742");
        aim(180,22);
      }else{
        run("fluid luminall 444");
        total(444);
        run("fluid luminall 0");
        run("fluid water 5");
        run("fluid water 0");
        run("fluid minecraft:lava 30500");
        give(new ItemStack(Items.LAVA_BUCKET));
        var hit=new BlockHitResult(pos.getCenter(),Direction.SOUTH,pos,false);
        check(p.gameMode.useItemOn(p,level,hand(),InteractionHand.MAIN_HAND,hit).consumesAction(),"normal bucket");
        total(31500);
      }
    }
    p.setGameMode(GameType.CREATIVE);
    give(p.getInventory().getItem(15).copy());
    run("charge 75");
    p.connection.teleport(pos.getX()+.5,pos.getY(),pos.getZ()+3.5,180,22);
  }
}

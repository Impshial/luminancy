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
    ranks();
    spells();
    check(Lumina.charge(p.getOffhandItem())==0,"modified offhand");
    research();
    tanks();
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
    p.getInventory().selected=slot;
    reject("imbue no_such_power");
    run("imbue luminancy:vein_mining");
    check(VEIN_MINING.enabled(hand()),"new Imbuement disabled");
    var pick=hand().copy();
    level.setBlock(pos,Blocks.COAL_ORE.defaultBlockState(),18);
    level.setBlock(pos.east(),Blocks.COAL_ORE.defaultBlockState(),18);
    check(p.gameMode.destroyBlock(pos) && level.isEmptyBlock(pos.east()),"Vein Mining effect");
    give(pick);
    Imbuement.setDisabled(hand(),VEIN_MINING.bit());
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
    check(tab("prepare ").contains("mage_light") && tab("prepare mage_light ").equals(List.of("1","2")),"slot suggestions");
    run("learn all");
    check(Spell.prepared(hand()).isEmpty() && !Spell.METEOR.known(hand()),"learn all bypass");
    reject("prepare mage_light 0");
    reject("prepare mage_light 3");
    run("prepare mage_light 2");
    run("prepare mage_light 1");
    check(Spell.slot(hand(),1)==null && Spell.select(hand(),Spell.MAGE_LIGHT.bit()),"duplicate or selection");
    run("rank master");
    check(Lumina.charge(hand())==225 && Spell.active(hand())==Spell.MAGE_LIGHT,"upgrade changed selection or charge");
    run("learn meteor");
    run("learn all");
    run("learn all");
    check(tab("learn ").equals(List.of("all")) && Spell.active(hand())==Spell.MAGE_LIGHT,"master Learn All");
    run("prepare meteor 8");
    run("prepare meteor 2");
    run("prepare bolt 8");
    check(Spell.select(hand(),Spell.METEOR.bit()),"active meteor");
    run("charge full");
    check(Lumina.charge(hand())==6000,"master max");
    run("rank novice");
    check(Spell.active(hand())==null && Spell.METEOR.known(hand()) && Spell.slot(hand(),1)==null &&
        Spell.slot(hand(),0)==Spell.MAGE_LIGHT && Spell.slot(hand(),7)==null && Lumina.charge(hand())==300,"downgrade");
    reject("prepare meteor 1");
    run("rank master");
    check(Spell.slot(hand(),7)==Spell.BOLT,"hidden slot lost");
    var timers=Knowledge.section(p.getPersistentData(),Spell.COOLDOWNS);
    long until=level.getGameTime()+600;
    for(var s:Spell.values())timers.putLong(s.name(),until);
    timers.putLong("Other",until);
    var second=Knowledge.section(other.getPersistentData(),Spell.COOLDOWNS);
    second.putLong("BOLT",until);
    p.getCooldowns().addCooldown(Items.STICK,50);
    run("inspect");
    var wand=hand();
    give(ItemStack.EMPTY);
    run("cooldown clear");
    check(timers.size()==1 && timers.contains("Other") && second.getLong("BOLT")==until
        && p.getCooldowns().isOnCooldown(Items.STICK),"cooldown scope");
    give(wand);
    check(Spell.select(wand,Spell.MAGE_LIGHT.bit()),"active selection");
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
        && knowledge.learned(id)==Spell.MAGE_LIGHT.bit() && knowledge.learned(other.getUUID())==Spell.MAGE_LIGHT.bit()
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

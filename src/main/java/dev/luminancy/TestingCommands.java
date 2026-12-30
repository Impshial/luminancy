package dev.luminancy;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.*;
import com.mojang.brigadier.suggestion.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraft.commands.*;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import static net.minecraft.commands.Commands.*;

@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID)
public final class TestingCommands {
  private TestingCommands() {}

  private static boolean operator(CommandSourceStack source){
    if(!(source.getEntity() instanceof ServerPlayer p) || !source.hasPermission(2) || !p.hasPermissions(2))return false;
    return p.server.getPlayerList().getOps().get(p.getGameProfile())!=null
        || p.server.isSingleplayerOwner(p.getGameProfile());
  }

  @SubscribeEvent public static void register(RegisterCommandsEvent event){
    var root=literal("luminancy").requires(TestingCommands::operator);
    for(boolean remove:new boolean[]{false,true}){
      root.then(literal(remove?"unimbue":"imbue")
          .then(literal("all").requires(s->s.getEntity() instanceof ServerPlayer p && !options(p,remove).isEmpty())
              .executes(c->imbue(player(c),"all",remove)))
          .then(argument("imbuement",ResourceLocationArgument.id())
              .suggests((c,b)->{
                var choices=new Choices(b);
                var powers=options(player(c),remove);
                if(!powers.isEmpty())choices.add("all",Component.literal(remove?"Remove all":"Add missing Imbuements"));
                for(var i:powers)choices.mod(i.path,i.title());
                return choices.result();
              }).executes(c->imbue(player(c),input(c,"imbuement"),remove))));
    }
    root.then(literal("rank").then(argument("newRank",ResourceLocationArgument.id())
        .suggests((c,b)->{
          var choices=new Choices(b);
          var stack=held(player(c));
          if(altar(stack)==null && !WheelEntry.wand(stack) && garment(stack)==null)return choices.result();
          var order=Arrays.stream(Rank.values()).map(Rank::id).toList();
          for(var r:Rank.values())choices.mod(r.id(),r.label());
          // Brigadier sorts a builder alphabetically by default.
          return choices.result().thenApply(s->new Suggestions(s.getRange(),s.getList().stream()
              .sorted(Comparator.comparingInt(x->order.indexOf(shortName(x.getText())))).toList()));
        }).executes(c->rank(player(c),input(c,"newRank")))));
    root.then(literal("charge").then(argument("amount",ResourceLocationArgument.id())
        .suggests((c,b)->{
          var choices=new Choices(b);
          var stack=held(player(c));
          if(WheelEntry.wand(stack)){
            choices.add("full",Component.literal(Lumina.capacity(stack)+" Lumina"));
            choices.add("empty",Component.literal("0 Lumina"));
            choices.add("0",null);
            choices.add(Integer.toString(Lumina.capacity(stack)),null);
          }
          return choices.result();
        }).executes(c->charge(player(c),input(c,"amount")))));
    root.then(literal("learn").then(argument("spell",ResourceLocationArgument.id())
        .suggests((c,b)->spells(player(c),b,false))
        .executes(c->learn(player(c),input(c,"spell")))));
    root.then(literal("prepare").then(argument("spell",ResourceLocationArgument.id())
        .suggests((c,b)->spells(player(c),b,true))
        .then(argument("slot",IntegerArgumentType.integer(1))
            .suggests((c,b)->{
              var choices=new Choices(b);
              var stack=held(player(c));
              if(WheelEntry.wand(stack))for(int i=1;i<=Rank.of(stack).slots;i++)choices.add(Integer.toString(i),null);
              return choices.result();
            }).executes(c->prepare(player(c),input(c,"spell"),IntegerArgumentType.getInteger(c,"slot"))))));
    root.then(literal("cooldown").then(literal("clear").executes(c->clearCooldowns(player(c)))));
    for(boolean spectra:new boolean[]{false,true}){
      root.then(literal(spectra?"spectra":"fluid").then(argument("type",ResourceLocationArgument.id())
          .suggests((c,b)->CommandTanks.suggest(spectra,b))
          .then(argument("amount",LongArgumentType.longArg(0))
              .executes(c->CommandTanks.assign(player(c),spectra,input(c,"type"),LongArgumentType.getLong(c,"amount"))))));
    }
    root.then(literal("analyze").then(argument("item",ResourceLocationArgument.id())
        .suggests((c,b)->{
          var choices=new Choices(b);
          choices.add("all",Component.literal("All analysis profiles"));
          SpectraProfiles.analyzable().forEach((id,key)->choices.registry(id,key.startsWith("item/")
              ?ForgeRegistries.ITEMS.getValue(id).getDescription():ForgeRegistries.BLOCKS.getValue(id).getName()));
          return choices.result();
        }).executes(c->analyze(player(c),input(c,"item")))));
    root.then(literal("inspect").executes(c->CommandInspection.inspect(player(c))));
    root.then(literal("reset").then(literal("knowledge").executes(c->reset(player(c)))));
    event.getDispatcher().register(root);
  }

  private static ServerPlayer player(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
    var p=c.getSource().getPlayerOrException();
    if(!operator(c.getSource()))throw error("Operator level 2 required.");
    return p;
  }

  // ResourceLocationArgument accepts ':' but defaults bare names to minecraft.
  // Keep the original token so a short name can be resolved without guessing.
  private static String input(CommandContext<CommandSourceStack> c,String name){
    for(var n:c.getNodes())if(name.equals(n.getNode().getName()))return n.getRange().get(c.getInput());
    throw new IllegalArgumentException(name);
  }
  static String shortName(String name){
    return name.startsWith(Luminancy.MOD_ID+":")?name.substring(Luminancy.MOD_ID.length()+1):name;
  }
  static ResourceLocation resolve(String name,Set<ResourceLocation> ids,String kind) throws CommandSyntaxException {
    ResourceLocation match=null;
    for(var id:ids)if(name.equals(id.toString()) || name.equals(id.getPath())){
      if(match!=null)throw error("Ambiguous "+kind+" "+name+". Include the namespace.");
      match=id;
    }
    if(match==null)throw error("Unknown or unsupported "+kind+" "+name+".");
    return match;
  }
  static final class Choices {
    private final SuggestionsBuilder b;
    Choices(SuggestionsBuilder b){this.b=b;}
    void add(String id,Component label){
      if(SharedSuggestionProvider.matchesSubStr(b.getRemainingLowerCase(),id))b.suggest(id,label);
    }
    void mod(String path,Component label){
      add(b.getRemaining().contains(":")?Luminancy.MOD_ID+":"+path:path,label);
    }
    void registry(ResourceLocation id,com.mojang.brigadier.Message label){
      if(SharedSuggestionProvider.matchesSubStr(b.getRemainingLowerCase(),id.toString())
          || SharedSuggestionProvider.matchesSubStr(b.getRemainingLowerCase(),id.getPath()))b.suggest(id.toString(),label);
    }
    CompletableFuture<Suggestions> result(){return b.buildFuture();}
  }

  static CommandSyntaxException error(String reason){return new SimpleCommandExceptionType(Component.literal(reason)).create();}
  static int report(ServerPlayer p,String message){p.sendSystemMessage(Component.literal(message));return 1;}
  static ItemStack held(ServerPlayer p){
    int slot=p.getInventory().selected;
    return slot>=0 && slot<9?p.getInventory().items.get(slot):ItemStack.EMPTY;
  }
  static ItemStack selected(ServerPlayer p)throws CommandSyntaxException{
    var stack=held(p);
    if(stack.isEmpty())throw error("Select an item in your main hand.");
    return stack;
  }
  private static ItemStack wand(ServerPlayer p)throws CommandSyntaxException{
    var stack=selected(p);
    if(!WheelEntry.wand(stack) || stack.getCount()!=1)throw error("Select a Luminance Wand in your main hand.");
    return stack;
  }
  private static int commit(ServerPlayer p,ItemStack next,String message){
    p.getInventory().setItem(p.getInventory().selected,next);
    p.getInventory().setChanged();
    p.inventoryMenu.broadcastChanges();
    if(p.containerMenu!=p.inventoryMenu)p.containerMenu.broadcastChanges();
    return report(p,message);
  }
  private static List<Imbuement> options(ServerPlayer p,boolean remove){
    ItemStack s=held(p);
    if(s.isEmpty()){
      var target=PlacedPowers.target(p);
      if(target==null)return List.of();
      s=target.stack();
    }
    if(!Imbuement.valid(s))return List.of();
    var result=new ArrayList<Imbuement>();
    for(var power:Imbuement.choices(s))if(power.installed(s)==remove)result.add(power);
    return result;
  }
  private static int imbue(ServerPlayer p,String id,boolean remove)throws CommandSyntaxException{
    var held=held(p);
    var target=held.isEmpty()?PlacedPowers.target(p):null;
    if(held.isEmpty() && target==null)throw error("Hold an item or aim at an accessible block within reach.");
    var stack=target==null?held:target.stack();
    var name=stack.getHoverName().getString();
    if(!Imbuement.eligible(stack))throw error(name+" cannot be imbued.");
    if(!Imbuement.valid(stack))throw error("Invalid Imbuement data on "+name+".");
    var power=id.equals("all")?null:Imbuement.find(Luminancy.MOD_ID+":"+shortName(id));
    if(power==null && !id.equals("all"))throw error("Unknown Imbuement "+id+".");
    if(power!=null && !power.applies(stack))throw error(name+" is incompatible with "+power.title().getString()+".");
    var result=stack.copy();
    int changed=0;
    for(var ability:Imbuement.choices(stack)){
      if(power!=null && power!=ability || ability.installed(stack)!=remove)continue;
      if(remove)ability.remove(result);else ability.append(result);
      changed++;
    }
    if(changed==0)throw error(name+(remove?" has no matching Imbuements.":" already has the requested Imbuements."));
    String message=(remove?"Removed ":"Added ")+(power==null?changed+" Imbuements":power.title().getString())
        +(remove?" from ":" to ")+name+". Installed "+Imbuement.count(result)+".";
    if(target==null)return commit(p,result,message);
    PlacedPowers.put(p.serverLevel(),target.pos(),result,p.getUUID());
    return report(p,message);
  }

  static Rank altar(ItemStack stack){
    for(var e:Ritual.ALTARS.entrySet())if(stack.is(e.getValue().get().asItem()))return e.getKey();
    return null;
  }
  static Garment garment(ItemStack stack){
    for(var part:Garment.values())if(stack.is(part.item()))return part;
    return null;
  }
  private static int rank(ServerPlayer p,String id)throws CommandSyntaxException{
    var stack=selected(p);
    Rank next=Arrays.stream(Rank.values()).filter(r->r.id().equals(shortName(id))).findFirst()
        .orElseThrow(()->error("Unknown rank "+id+"."));
    Rank altar=altar(stack);
    if(altar==null && !WheelEntry.wand(stack) && garment(stack)==null)
      throw error("Select a Luminance Wand, Vestment or Imbuement Altar.");
    if(stack.getCount()!=1 && altar==null)throw error("Select one item.");
    var old=altar==null?Rank.of(stack):altar;
    if(next==old)throw error("Already "+old.label().getString()+".");
    String message=stack.getHoverName().getString()+" rank "+old.label().getString()+" -> "+next.label().getString()+".";
    ItemStack result;
    if(altar!=null){
      var data=stack.save(new net.minecraft.nbt.CompoundTag());
      data.putString("id",ForgeRegistries.ITEMS.getKey(Ritual.ALTARS.get(next).get().asItem()).toString());
      result=ItemStack.of(data);
    }else result=next.apply(stack);
    if(WheelEntry.wand(stack)){
      Lumina.clampStored(result);
      Spell.reconcileRank(result,p.level());
      message+=" Slots "+old.slots+" -> "+next.slots+". "+chargeText(result);
      if(Lumina.charge(stack)!=Lumina.charge(result) || Lumina.fraction(stack)!=Lumina.fraction(result))message+=" Charge capped.";
      if(Spell.active(stack)!=null && Spell.active(result)==null)message+=" Active selection cleared.";
    }
    return commit(p,result,message);
  }
  static String chargeText(ItemStack stack){
    String amount=Lumina.formatThirds(Lumina.charge(stack)+Lumina.fraction(stack));
    return amount+" / "+Lumina.capacity(stack)+" Lumina.";
  }
  private static int charge(ServerPlayer p,String id)throws CommandSyntaxException{
    var stack=wand(p);
    int max=Lumina.capacity(stack);
    int amount=switch(id){
      case "full" -> max;
      case "empty" -> 0;
      default -> {
        try{yield Integer.parseInt(id);}catch(NumberFormatException ex){yield -1;}
      }
    };
    if(amount<0 || amount>max)throw error("Use full, empty or a whole number from 0 to "+max+".");
    var result=stack.copy();
    Lumina.setWholeCharge(result,amount);
    return commit(p,result,chargeText(result));
  }

  static List<MagicRecipe> definitions(ServerPlayer p){
    // The first recipe per spell matches Spell.recipe(), including data pack overrides.
    var unique=new LinkedHashMap<Spell,MagicRecipe>();
    for(var r:MagicRecipe.all(p.level(),MagicRecipe.Kind.LEARN))unique.putIfAbsent(r.spell(),r);
    return List.copyOf(unique.values());
  }
  static String spellId(MagicRecipe r){return r.spell().name().toLowerCase(Locale.ROOT);}
  static boolean knows(ServerPlayer p,ItemStack wand,MagicRecipe r){
    return Knowledge.get(p.server).knows(p.getUUID(),r,wand);
  }
  private static CompletableFuture<Suggestions> spells(ServerPlayer p,SuggestionsBuilder b,boolean prepare){
    var choices=new Choices(b);
    var stack=held(p);
    if(WheelEntry.wand(stack)){
      if(!prepare)choices.add("all",Component.literal("All eligible spells"));
      for(var r:definitions(p))if(Rank.of(stack).meets(r.rank()) && knows(p,stack,r)==prepare)
        choices.mod(spellId(r),r.spell().title());
    }
    return choices.result();
  }
  private static MagicRecipe spell(ServerPlayer p,ItemStack wand,String id)throws CommandSyntaxException{
    for(var r:definitions(p))if(spellId(r).equals(shortName(id)) || r.id().toString().equals(id)){
      var rank=Rank.of(wand);
      if(!rank.meets(r.rank()))throw error(r.spell().title().getString()+" requires "+r.rank().label().getString()
          +". This wand is "+rank.label().getString()+". Run /luminancy rank "+r.rank().id()+" first.");
      return r;
    }
    throw error("Unknown spell "+id+".");
  }
  private static int learn(ServerPlayer p,String id)throws CommandSyntaxException{
    var wand=wand(p);
    boolean all=id.equals("all");
    var recipes=all?definitions(p):List.of(spell(p,wand,id));
    var result=wand;
    int known=0,locked=0;
    var additions=new LinkedHashMap<String,net.minecraft.nbt.CompoundTag>();
    var k=Knowledge.get(p.server);
    for(var r:recipes){
      if(!Rank.of(wand).meets(r.rank())){locked++;continue;}
      if(knows(p,wand,r)){known++;continue;}
      result=r.output(result);
      additions.put(r.id().toString(),r.note());
    }
    int learned=additions.size();
    if(learned!=0)k.learn(p.getUUID(),MagicRecipe.Kind.LEARN.name(),additions);
    String summary=all?"Learned "+learned+", already known "+known+", rank-locked "+locked+"."
        :(known==0?"Learned ":"Already known ")+recipes.get(0).spell().title().getString()+".";
    return learned==0?report(p,summary):commit(p,result,summary);
  }
  private static int prepare(ServerPlayer p,String id,int slot)throws CommandSyntaxException{
    var wand=wand(p);
    var r=spell(p,wand,id);
    int count=Rank.of(wand).slots;
    if(slot>count)throw error("Choose a slot from 1 to "+count+".");
    if(!knows(p,wand,r))throw error("Learn "+r.spell().title().getString()+" before preparing it.");
    var result=wand.copy();
    Spell.prepare(result,slot-1,r.spell());
    return commit(p,result,"Prepared "+r.spell().title().getString()+" in slot "+slot+".");
  }
  private static int clearCooldowns(ServerPlayer p){
    var timers=p.getPersistentData().getCompound(Spell.COOLDOWNS);
    int count=0;
    for(var spell:Spell.values())if(timers.getLong(spell.name())>p.level().getGameTime()){
      timers.remove(spell.name());
      count++;
    }
    Spell.syncCooldowns(p);
    return report(p,"Cleared "+count+" active spell cooldowns.");
  }
  private static int analyze(ServerPlayer p,String name)throws CommandSyntaxException{
    var entries=SpectraProfiles.analyzable();
    if(!name.equals("all")){
      var id=resolve(name,entries.keySet(),"analysis profile");
      entries=Map.of(id,entries.get(id));
    }
    int n=Knowledge.get(p.server).analyze(p,entries);
    return report(p,name.equals("all")?"Analyzed "+n+" profiles, "+(entries.size()-n)+" already verified."
        :(n==0?"Already verified ":"Analyzed ")+name+".");
  }
  private static int reset(ServerPlayer p){
    var r=Knowledge.get(p.server).reset(p);
    String counts="Discoveries "+r.scans()+", spells "+r.spells()+", Alchemy entries "+r.alchemy()+".";
    return report(p,"Reset personal research. Pending jobs cleared "+r.jobs()+". "+
        (r.guild().isEmpty()?"Cleared records · ":"Still shared by Guild "+r.guild()+" · ")+counts);
  }
}

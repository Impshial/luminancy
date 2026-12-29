package dev.luminancy.client;

import dev.luminancy.*;
import dev.luminancy.client.GuideBook.Topic;
import java.util.*;
import java.util.stream.Collectors;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.ForgeRegistries;

/** A read-only projection of the current client recipe manager. Built on opening a topic. */
final class GuideDetails {
  final Topic topic;
  final List<String> paragraphs=new ArrayList<>(),costs=new ArrayList<>();
  final ItemStack[] grid=new ItemStack[9];
  final boolean floor;
  String heading="",purpose;
  boolean crafting;
  static String text(String key,Object... args){return I18n.get("luminancy.guide."+key,args);}
  static ItemStack icon(String key){
    var id=key.contains(":")?ResourceLocation.tryParse(key):Luminancy.id(key);
    var item=id==null?null:ForgeRegistries.ITEMS.getValue(id);
    return item==null||item==Items.AIR?new ItemStack(Items.BOOK):item.getDefaultInstance();
  }

  GuideDetails(Topic topic,Level level){
    this.topic=topic;
    floor=topic.id().equals("formed");
    purpose=expand(text(topic.id()+".purpose"));
    paragraphs.add(expand(text(topic.id()+".use")));
    paragraphs.add(expand(text(topic.id()+".more")));
    if(I18n.exists("luminancy.guide."+topic.id()+".cost"))costs.add(expand(text(topic.id()+".cost")));
    if(topic.recipe()!=null){
      var recipe=level.getRecipeManager().byKey(Luminancy.id(topic.recipe())).orElse(null);
      if(recipe==null||!resolve(level,recipe)){
        crafting=false;
        costs.clear();paragraphs.clear();paragraphs.add(text("missing"));
      }
    }
    switch(topic.id()){
      case "learn","cast" -> magic(Spell.MAGE_LIGHT.recipe(level));
      case "brew" -> magic(MagicRecipe.all(level,MagicRecipe.Kind.ALCHEMY).stream().findFirst().orElse(null));
      case "upgrade_wand" -> magic(MagicRecipe.all(level,MagicRecipe.Kind.UPGRADE).stream().findFirst().orElse(null));
    }
  }

  static ItemStack sample(Ingredient ingredient){
    if(ingredient.isEmpty())return ItemStack.EMPTY;
    for(var choice:ingredient.getItems())if(!choice.isEmpty()&&ingredient.test(choice))return choice.copy();
    return ItemStack.EMPTY;
  }
  private boolean resolve(Level level,Recipe<?> recipe){
    var output=recipe.getResultItem(level.registryAccess());
    if(output.isEmpty())return false;
    if(output.getCount()!=1)costs.add(text("makes",output.getCount()));
    if(recipe instanceof AthanorRecipe ath){
      for(var cost:ath.materials()){
        var stack=sample(cost.item());
        if(stack.isEmpty())return false;
        costs.add(cost.count()+" x "+stack.getHoverName().getString());
      }
      payment(ath.luminall(),ath.spectra(),ath.color());
      costs.add(text("time",MagicRecipe.seconds(ath.duration())));
      return true;
    }
    if(recipe instanceof AbstractCookingRecipe cooking){
      var stack=sample(cooking.getIngredients().get(0));
      if(stack.isEmpty())return false;
      costs.add(stack.getHoverName().getString()+"  /  "+text("time",MagicRecipe.seconds(cooking.getCookingTime())));
      level.getRecipeManager().byKey(Luminancy.id("steel_ingot_from_blasting"))
          .filter(BlastingRecipe.class::isInstance).map(BlastingRecipe.class::cast)
          .ifPresent(r->costs.add(Items.BLAST_FURNACE.getDescription().getString()+"  /  "+text("time",MagicRecipe.seconds(r.getCookingTime()))));
      return true;
    }
    if(recipe instanceof ArtisanRecipe artisan){
      payment(artisan.fluid(),artisan.units(),artisan.color());
      recipe=artisan.pattern();
      heading=text("artisan");
    }else heading=text("crafting");
    int width=3;
    if(recipe instanceof ShapedRecipe shaped)width=shaped.getWidth();
    else if(recipe instanceof ShapelessRecipe)costs.add(text("any"));
    else return false;
    var inputs=recipe.getIngredients();
    if(inputs.isEmpty()||width<=0||width>3||inputs.size()>3*width)return false;
    Arrays.fill(grid,ItemStack.EMPTY);
    for(int i=0;i<inputs.size();i++){
      var ingredient=inputs.get(i);
      var stack=sample(ingredient);
      if(!ingredient.isEmpty()&&stack.isEmpty())return false;
      grid[i/width*3+i%width]=stack;
    }
    crafting=Arrays.stream(grid).anyMatch(s->!s.isEmpty());
    return crafting;
  }
  private void payment(int mb,int su,Optics.Color color){
    if(su>0&&color!=null)costs.add(text("costs",mb,su,color.spectrumName().getString()));
    else if(mb>0)costs.add(mb+" mB");
  }
  private void magic(MagicRecipe r){
    if(r==null){
      costs.add(text(topic.id().equals("brew")?"no_alchemy":topic.id().equals("upgrade_wand")?"missing":"no_spell"));
      return;
    }
    if(r.kind()==MagicRecipe.Kind.LEARN){
      paragraphs.add(r.spell().title().getString()+" - "+r.spell().description().getString());
      costs.add(text("cast_time",r.lumina(),MagicRecipe.seconds(r.cooldown())));
      if(topic.id().equals("cast"))return;
    }else if(r.kind()==MagicRecipe.Kind.ALCHEMY)costs.add(r.result().getCount()+" x "+r.result().getHoverName().getString());
    costs.add(r.rank().label().getString()+" / "+r.fluid()+" mB / "+r.timing());
    r.items().forEach((item,count)->costs.add(count+" x "+item.getDescription().getString()));
    r.spectra().forEach((color,count)->costs.add(count+" SU "+color.spectrumName().getString()));
  }
  private static String amount(int n){return String.format(Locale.US,"%,d",n);}
  private static String key(String name){return Component.keybind("key."+name).getString();}
  private String expand(String value){
    var matcher=TOKENS.matcher(value);
    return matcher.replaceAll(m->java.util.regex.Matcher.quoteReplacement(String.valueOf(switch(m.group(1)){
      case "book" -> key("luminancy.librum");
      case "guild" -> key("luminancy.guild");
      case "wheel" -> key("luminancy.imbuement_wheel");
      case "lens" -> key("luminancy.hat_lens");
      case "sneak","use" -> key(m.group(1));
      case "reach" -> Infuser.RESERVOIR_RANGE;
      case "donor" -> LuminaConfig.INFUSE_RANGE.get();
      case "collector" -> amount(LuminaConfig.COLLECTOR_CAPACITY.get());
      case "tank" -> amount(LuminaConfig.TANK_CAPACITY.get());
      case "jar" -> amount(LuminaConfig.RESERVOIR_SU.get());
      case "vial" -> amount(LuminaConfig.VIAL_SU.get());
      case "resonator" -> amount(LuminaConfig.RESONATOR_CAPACITY.get());
      case "receiver" -> amount(LuminaConfig.SPECTRA_CAPACITY.get());
      case "storage" -> amount(SpectraTank.CAPACITY);
      case "cost" -> LumiteShardItem.COST;
      case "total" -> 5*LumiteShardItem.COST;
      case "steel" -> PedestalInfusion.STEEL.costThirds/3;
      case "cloth" -> PedestalInfusion.FABRIC.costThirds/3;
      case "angle" -> OpticDevice.STEP_DEGREES+"\u00b0";
      case "duration" -> MagicRecipe.seconds(BeamState.DURATION);
      case "ritual" -> MagicRecipe.seconds(Ritual.DURATION);
      case "fuel" -> ExtractionCycles.EXTRACTION_COST_MB;
      case "startup" -> ExtractionCycles.INTERFERENCE_STARTUP_COST_MB;
      case "bonus" -> LuminaConfig.GARMENT_PERCENT.get();
      case "garment" -> materials(Garment.valueOf(topic.id().toUpperCase(Locale.ROOT)));
      case "novice" -> Rank.NOVICE.capacity;
      case "slots","ranks" -> Arrays.stream(Rank.values()).map(rank->rank.label().getString()+" "+
          (m.group(1).equals("slots")?rank.slots:amount(rank.capacity))).collect(Collectors.joining(", "));
      case "colors" -> LibrumCatalog.COLORS.stream().map(c->c.spectrumName().getString()+" ("+
          text("color."+c.id())+")").collect(Collectors.joining(", "));
      default -> m.group();
    })));
  }
  private static final java.util.regex.Pattern TOKENS=java.util.regex.Pattern.compile("\\{(\\w+)\\}");
  private static String materials(Garment part){
    return part.count+" x "+part.material().getDescription().getString()+
        (part.gold?", 1 x "+Items.GOLD_INGOT.getDescription().getString():"")+". "+
        part.rows.stream().map(r->r.label().getString()+" "+r.count).collect(Collectors.joining(", "))+".";
  }
}

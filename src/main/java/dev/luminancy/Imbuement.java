package dev.luminancy;

import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.*;
import net.minecraftforge.common.ToolActions;
import static dev.luminancy.Optics.Color;
import static dev.luminancy.Optics.Color.*;

/** Learned by everyone. Only entries on the tool grant effects or affect prices. */
public enum Imbuement {
  MAGNETISM(CYAN,()->Industry.Catalyst.ATTRACTION, new Cost(RED,64), new Cost(BLUE,32)),
  EXCAVATION(BLUE,()->Industry.Catalyst.EXPANSION, new Cost(RED,64), new Cost(BLUE,128)),
  AUTO_SMELT(ORANGE,()->Industry.Catalyst.COMBUSTION, new Cost(ORANGE,128)),
  VEIN_MINING(VIOLET,()->Industry.Catalyst.PROPAGATION, new Cost(CYAN,96), new Cost(BLUE,64), new Cost(VIOLET,160)),
  COMPRESSION(YELLOW,()->Industry.Catalyst.COMPACTION, new Cost(RED,32), new Cost(YELLOW,96), new Cost(BLUE,32)),
  TREE_FELLING(BLUE,()->Industry.Catalyst.EXPANSION, new Cost(RED,64), new Cost(GREEN,32), new Cost(BLUE,128)),
  REPLANTING(GREEN,()->Industry.Catalyst.GROWTH, new Cost(YELLOW,16), new Cost(GREEN,64), new Cost(CYAN,16)),
  BARKCRAFT(VIOLET,()->Industry.Catalyst.SEPARATION, new Cost(RED,16), new Cost(GREEN,16), new Cost(VIOLET,32)),
  PATHFINDING(GREEN,()->Industry.Catalyst.PASSAGE, new Cost(RED,16), new Cost(GREEN,32), new Cost(BLUE,16)),
  SIFTING(VIOLET,()->Industry.Catalyst.SEPARATION, new Cost(RED,64), new Cost(CYAN,32), new Cost(VIOLET,128)),
  CULTIVATION(BLUE,()->Industry.Catalyst.EXPANSION, new Cost(RED,16), new Cost(GREEN,16), new Cost(BLUE,32)),
  HARVEST(RED,()->Industry.Catalyst.SWEEP, new Cost(RED,64), new Cost(GREEN,16), new Cost(BLUE,16)),
  RESOWING(GREEN,()->Industry.Catalyst.GROWTH, new Cost(GREEN,96), new Cost(CYAN,32), new Cost(BLUE,32)),
  POLLINATION(YELLOW,()->Industry.Catalyst.DIFFUSION, new Cost(YELLOW,96), new Cost(GREEN,32), new Cost(BLUE,32)),
  AFTERIMAGE(BLUE,()->Industry.Catalyst.DISPLACEMENT, new Cost(YELLOW,64), new Cost(CYAN,96), new Cost(BLUE,160)),
  SIPHON(GREEN,()->Industry.Catalyst.ABSORPTION, new Cost(GREEN,64), new Cost(CYAN,16), new Cost(VIOLET,16)),
  FROSTBIND(ORANGE,()->Industry.Catalyst.QUENCHING, new Cost(RED,16), new Cost(ORANGE,64), new Cost(CYAN,16)),
  CHAIN_LIGHTNING(YELLOW,()->Industry.Catalyst.CONDUCTION, new Cost(RED,64), new Cost(YELLOW,160), new Cost(CYAN,96)),
  EXECUTION(RED,()->Industry.Catalyst.RUPTURE, new Cost(RED,128), new Cost(CYAN,32), new Cost(VIOLET,64));

  public enum Family {
    PICKAXE(EXCAVATION,AUTO_SMELT,VEIN_MINING,MAGNETISM,COMPRESSION),
    AXE(TREE_FELLING,REPLANTING,AUTO_SMELT,BARKCRAFT,MAGNETISM),
    SHOVEL(EXCAVATION,PATHFINDING,AUTO_SMELT,MAGNETISM,SIFTING),
    HOE(CULTIVATION,HARVEST,RESOWING,POLLINATION,MAGNETISM),
    SWORD(AFTERIMAGE,SIPHON,FROSTBIND,CHAIN_LIGHTNING,EXECUTION);

    public final List<Imbuement> choices;
    Family(Imbuement... choices){this.choices=List.of(choices);}
    public String path(){return name().toLowerCase(Locale.ROOT);}
  }

  public record Cost(Color color,int base) {
    public int units(int installed){return base*(2+Math.min(2,installed))/2;}
  }
  public static final List<Imbuement> LEARNED=List.of(values());
  private static final String KEY="luminancy:imbuements";
  private static final String DISABLED="luminancy:disabled_imbuements";
  private static final List<Imbuement> PICK_WHEEL=List.of(EXCAVATION,AUTO_SMELT,MAGNETISM,COMPRESSION,VEIN_MINING);
  public final String path,id;
  public final Color accent;
  public final List<Cost> costs;
  private final java.util.function.Supplier<Industry.Catalyst> reagent;
  Imbuement(Color accent,java.util.function.Supplier<Industry.Catalyst> reagent,Cost... costs){
    this.reagent=reagent;
    path=name().toLowerCase(Locale.ROOT);
    id="luminancy:"+path; this.accent=accent; this.costs=List.of(costs);
  }
  public Component title(){return Component.translatable("imbuement.luminancy."+path);}
  public Component description(ItemStack stack){
    var family=family(stack);
    if(this==AUTO_SMELT && family==Family.AXE || (this==AUTO_SMELT || this==EXCAVATION) && family==Family.SHOVEL)
      return Component.translatable("imbuement.luminancy."+path+"."+family.path());
    return Component.translatable("imbuement.luminancy."+path+".description");
  }
  public Item catalyst(){return reagent.get().item.get();}
  public Item ingredient(){return reagent.get().ingredient;}
  public static Imbuement find(String id){
    for(var ability:LEARNED)if(ability.id.equals(id))return ability;
    return null;
  }
  public static Family family(ItemStack stack){
    if(stack.isEmpty())return null;
    var item=stack.getItem();
    if(item instanceof PickaxeItem || stack.is(ItemTags.PICKAXES))return Family.PICKAXE;
    if(item instanceof AxeItem || stack.is(ItemTags.AXES))return Family.AXE;
    if(item instanceof ShovelItem || stack.is(ItemTags.SHOVELS))return Family.SHOVEL;
    if(item instanceof HoeItem || stack.is(ItemTags.HOES))return Family.HOE;
    if(item instanceof SwordItem || stack.is(ItemTags.SWORDS))return Family.SWORD;
    if(stack.canPerformAction(ToolActions.PICKAXE_DIG))return Family.PICKAXE;
    if(stack.canPerformAction(ToolActions.AXE_DIG))return Family.AXE;
    if(stack.canPerformAction(ToolActions.SHOVEL_DIG))return Family.SHOVEL;
    if(stack.canPerformAction(ToolActions.HOE_DIG))return Family.HOE;
    if(stack.canPerformAction(ToolActions.SWORD_DIG) || stack.canPerformAction(ToolActions.SWORD_SWEEP))return Family.SWORD;
    return null;
  }
  public static List<Imbuement> choices(ItemStack stack){
    var family=family(stack);
    return family==null?List.of():family.choices;
  }
  public static boolean eligible(ItemStack stack){return family(stack)!=null;}
  public boolean applies(ItemStack stack){return choices(stack).contains(this);}
  private static Tag data(ItemStack stack){return stack.hasTag()?stack.getTag().get(KEY):null;}
  static boolean valid(ItemStack stack){
    var tag=data(stack);
    return stack.getCount()==1 && eligible(stack) && (tag==null || tag instanceof ListTag list
        && (list.isEmpty() || list.getElementType()==Tag.TAG_STRING));
  }
  public boolean installed(ItemStack stack){
    return data(stack) instanceof ListTag list && list.contains(StringTag.valueOf(id)) && applies(stack);
  }
  public boolean enabled(ItemStack stack){
    return installed(stack) && !(stack.getTag().get(DISABLED) instanceof ListTag off && off.contains(StringTag.valueOf(id)));
  }
  public static List<Imbuement> wheel(ItemStack stack){
    if(data(stack)==null || !valid(stack))return List.of();
    return wheelOrder(family(stack),installedOn(stack));
  }
  static List<Imbuement> wheelOrder(Family family,Set<Imbuement> installed){
    var order=family==Family.PICKAXE?PICK_WHEEL:family.choices;
    return order.stream().filter(installed::contains).toList();
  }
  // Network bits use the shared enum order, never the installation or wheel order.
  public int bit(){return 1<<ordinal();}
  public static int installedMask(ItemStack stack){
    int bits=0;
    for(var power:installedOn(stack))bits|=power.bit();
    return bits;
  }
  public static int disabledMask(ItemStack stack){
    int bits=0;
    for(var power:installedOn(stack))if(!power.enabled(stack))bits|=power.bit();
    return bits;
  }
  public static boolean setDisabled(ItemStack stack,int bits){
    if(!valid(stack) || data(stack)==null)return false;
    int installed=installedMask(stack);
    if(installed==0 || (bits & ~installed)!=0)return false;
    var list=new ListTag();
    for(var power:LEARNED)if((bits & power.bit())!=0)list.add(StringTag.valueOf(power.id));
    if(list.isEmpty())stack.removeTagKey(DISABLED);
    else stack.getOrCreateTag().put(DISABLED,list);
    return true;
  }
  public static int count(ItemStack stack){
    return installedOn(stack).size();
  }
  public static Set<Imbuement> installedOn(ItemStack stack){
    Set<Imbuement> result=new LinkedHashSet<>();
    if(data(stack) instanceof ListTag list)for(Tag entry:list){
      var ability=find(entry.getAsString());
      if(ability!=null && ability.applies(stack))result.add(ability);
    }
    return result;
  }
  public static Imbuement lastInstalled(ItemStack stack){
    if(!(data(stack) instanceof ListTag list) || list.isEmpty())return null;
    return find(list.getString(list.size()-1));
  }
  void remove(ItemStack stack){
    if(!installed(stack))return;
    var tag=stack.getTag();
    for(String key:List.of(KEY,DISABLED)){
      if(tag.get(key) instanceof ListTag list){
        list.removeIf(StringTag.valueOf(id)::equals);
        if(list.isEmpty())stack.removeTagKey(key);
      }
    }
  }
  void append(ItemStack stack){
    if(!valid(stack) || !applies(stack) || installed(stack))throw new IllegalArgumentException(id);
    var tag=stack.getOrCreateTag();
    var list=tag.getList(KEY,Tag.TAG_STRING);
    list.add(StringTag.valueOf(id));tag.put(KEY,list);
    // A stale preference for a previously absent ability must not disable a new installation.
    if(tag.get(DISABLED) instanceof ListTag off){
      off.removeIf(StringTag.valueOf(id)::equals);
      if(off.isEmpty())tag.remove(DISABLED);
    }
  }
}

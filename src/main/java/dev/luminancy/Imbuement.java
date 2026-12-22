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
  MAGNETISM("magnetism",CYAN,new Cost(RED,64),new Cost(BLUE,32)),
  EXCAVATION("excavation",BLUE,new Cost(RED,64),new Cost(BLUE,128)),
  AUTO_SMELT("auto_smelt",ORANGE,new Cost(ORANGE,128));

  public record Cost(Color color,int base) {
    public int units(int installed){return base*(2+Math.min(2,installed))/2;}
  }
  public static final List<Imbuement> LEARNED=List.of(values());
  private static final String KEY="luminancy:imbuements";
  public final String path,id;
  public final Color accent;
  public final List<Cost> costs;
  Imbuement(String path,Color accent,Cost... costs){
    this.path=path; id="luminancy:"+path; this.accent=accent; this.costs=List.of(costs);
  }
  public Component title(){return Component.translatable("imbuement.luminancy."+path);}
  public Component description(){return Component.translatable("imbuement.luminancy."+path+".description");}
  public Item catalyst(){return switch(this){
    case MAGNETISM -> Industry.ATTRACTION.get();
    case EXCAVATION -> Industry.EXPANSION.get();
    case AUTO_SMELT -> Industry.COMBUSTION.get();
  };}
  public Item ingredient(){return switch(this){
    case MAGNETISM -> Items.IRON_BLOCK;
    case EXCAVATION -> Items.TNT;
    case AUTO_SMELT -> Items.FIRE_CHARGE;
  };}
  public static Imbuement find(String id){
    for(var ability:LEARNED)if(ability.id.equals(id))return ability;
    return null;
  }
  public static boolean eligible(ItemStack stack){
    return !stack.isEmpty() && (stack.getItem() instanceof PickaxeItem || stack.is(ItemTags.PICKAXES)
        || stack.canPerformAction(ToolActions.PICKAXE_DIG));
  }
  private static Tag data(ItemStack stack){return stack.hasTag()?stack.getTag().get(KEY):null;}
  static boolean valid(ItemStack stack){
    var tag=data(stack);
    return stack.getCount()==1 && eligible(stack) && (tag==null || tag instanceof ListTag list
        && (list.isEmpty() || list.getElementType()==Tag.TAG_STRING));
  }
  public boolean installed(ItemStack stack){
    return data(stack) instanceof ListTag list && list.contains(StringTag.valueOf(id));
  }
  public static int count(ItemStack stack){
    if(!(data(stack) instanceof ListTag list))return 0;
    var ids=new HashSet<String>();
    for(var entry:list){
      var key=entry.getAsString();
      if(key.startsWith("luminancy:") && ResourceLocation.tryParse(key)!=null)ids.add(key);
    }
    return ids.size();
  }
  public static Set<Imbuement> installedOn(ItemStack stack){
    Set<Imbuement> result=new LinkedHashSet<>();
    if(data(stack) instanceof ListTag list)for(Tag entry:list){
      var ability=find(entry.getAsString());
      if(ability!=null)result.add(ability);
    }
    return result;
  }
  public static Imbuement lastInstalled(ItemStack stack){
    if(!(data(stack) instanceof ListTag list) || list.isEmpty())return null;
    return find(list.getString(list.size()-1));
  }
  void append(ItemStack stack){
    var tag=stack.getOrCreateTag();
    var list=tag.getList(KEY,Tag.TAG_STRING);
    list.add(StringTag.valueOf(id));tag.put(KEY,list);
  }
}

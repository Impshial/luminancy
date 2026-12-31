package dev.luminancy;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Only equipment Imbuements use bits. Spell slices carry a catalog entry. */
public record WheelEntry(int bit,Component title,Component description,Optics.Color accent,Spell spell) {
  public static boolean wand(ItemStack stack){return stack.is(Luminancy.LUMINANCE_WAND.get());}
  public static List<WheelEntry> entries(ItemStack stack){
    if(wand(stack))return Spell.prepared(stack).stream().map(s->new WheelEntry(0,s.title(),s.description(),s.color,s)).toList();
    return Imbuement.wheel(stack).stream().map(i->new WheelEntry(i.bit(Imbuement.family(stack)),i.title(),i.description(stack),i.accent,null)).toList();
  }
  public static int installed(ItemStack stack){
    return !wand(stack)&&Imbuement.valid(stack)?Imbuement.installedMask(stack):0;
  }
  public static int disabled(ItemStack stack){return wand(stack)?0:Imbuement.disabledMask(stack);}
  public static boolean change(ItemStack stack,int disabled){
    return !wand(stack)&&Imbuement.setDisabled(stack,disabled);
  }
}

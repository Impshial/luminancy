package dev.luminancy;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** The input and radial layout only know about these entries and their selection mask. */
public record WheelEntry(int bit,Component title,Component description,Optics.Color accent,boolean exclusive) {
  public static boolean wand(ItemStack stack){return stack.is(Luminancy.LUMINANCE_WAND.get());}
  public static List<WheelEntry> entries(ItemStack stack){
    if(wand(stack))return Spell.prepared(stack).stream().map(s->new WheelEntry(s.bit(),s.title(),s.description(),s.color,true)).toList();
    return Imbuement.wheel(stack).stream().map(i->new WheelEntry(i.bit(Imbuement.family(stack)),i.title(),i.description(stack),i.accent,false)).toList();
  }
  public static int installed(ItemStack stack){
    if(!wand(stack))return Imbuement.valid(stack)?Imbuement.installedMask(stack):0;
    int bits=0;for(var s:Spell.prepared(stack))bits|=s.bit();return bits;
  }
  public static int disabled(ItemStack stack){
    if(!wand(stack))return Imbuement.disabledMask(stack);
    var selected=Spell.active(stack);
    return installed(stack)^(selected==null?0:selected.bit());
  }
  public static boolean change(ItemStack stack,int disabled){
    if(!wand(stack))return Imbuement.setDisabled(stack,disabled);
    int mask=installed(stack);
    return (disabled&~mask)==0&&Spell.select(stack,mask^disabled);
  }
}

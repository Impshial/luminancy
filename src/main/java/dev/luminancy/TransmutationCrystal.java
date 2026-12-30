package dev.luminancy;

import java.util.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.RegistryObject;

public final class TransmutationCrystal extends Item {
  public static final int LIFE=256;
  static final Map<Optics.Color,RegistryObject<TransmutationCrystal>> ITEMS=new EnumMap<>(Optics.Color.class);
  private static final String FRACTION="luminancy:wear";
  public final Optics.Color color;

  TransmutationCrystal(Optics.Color color){
    super(new Properties().durability(LIFE).setNoRepair());
    this.color=color;
  }
  public static ItemStack of(Optics.Color color){return new ItemStack(ITEMS.get(color).get());}
  @Override public Component getName(ItemStack stack){
    return Component.translatable("item.luminancy.transmutation_crystal",color.spectrumName());
  }
  @Override public void appendHoverText(ItemStack stack,Level level,List<Component> lines,TooltipFlag flag){
    lines.add(Component.translatable("luminancy.crystal.durability",points(remaining(stack)),LIFE));
  }
  public static String points(int hundredths){
    return java.math.BigDecimal.valueOf(hundredths,2).stripTrailingZeros().toPlainString();
  }
  // Only whole points go to vanilla Damage. Keep the unpaid fraction with this particular crystal.
  public static int remaining(ItemStack stack){
    int fraction=stack.hasTag()?stack.getTag().getInt(FRACTION):0;
    return (LIFE-stack.getDamageValue())*100-fraction;
  }
  public static boolean valid(ItemStack stack){
    if(!(stack.getItem() instanceof TransmutationCrystal)||stack.getCount()!=1)return false;
    var tag=stack.getTag();
    if(tag==null)return true;
    for(String key:tag.getAllKeys()){
      if(!tag.contains(key,net.minecraft.nbt.Tag.TAG_INT))return false;
      int max=switch(key){case "Damage"->LIFE;case FRACTION->100;default->0;};
      if(tag.getInt(key)<0||tag.getInt(key)>=max)return false;
    }
    return true;
  }
  static ItemStack spend(ItemStack stack,int wear){
    if(!valid(stack)||wear<=0||wear>remaining(stack))throw new IllegalArgumentException("Invalid crystal payment");
    int spent=LIFE*100-remaining(stack)+wear;
    if(spent==LIFE*100)return ItemStack.EMPTY;
    var result=stack.copy();
    result.setDamageValue(spent/100);
    if(spent%100==0)result.removeTagKey(FRACTION);
    else result.getOrCreateTag().putInt(FRACTION,spent%100);
    return result;
  }
}

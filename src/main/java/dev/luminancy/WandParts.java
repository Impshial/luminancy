package dev.luminancy;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.RegistryObject;
import dev.luminancy.Optics.Color;

/** Rank is the existing rank tag. The rest of a crystal is just its tint.
 * No wand data is ever copied to a loose part. */
public record WandParts(Rank rank, Color color, int housing, int handle, int cap) {
  private static final String KEY="luminancy:parts";
  public static final String[] BODY={
      "pronged_housing","crown_housing","crescent_housing","halo_housing","claw_housing","spiral_housing","chalice_housing","floating_housing",
      "classic_handle","wrapped_handle","twisted_handle","carved_handle","segmented_handle","natural_handle","runic_handle","metallic_handle",
      "flat_cap","rounded_cap","pointed_cap","ring_cap","weighted_cap","jeweled_cap","crown_cap","banded_cap"};
  private static final List<RegistryObject<Item>> BODY_ITEMS=new ArrayList<>();
  private static final Map<Color,RegistryObject<Crystal>> CRYSTALS=new EnumMap<>(Color.class);

  public static final class Crystal extends Item {
    public final Color color;
    Crystal(Color color){super(new Properties());this.color=color;}
    @Override public Component getName(ItemStack stack){
      return Component.translatable("item.luminancy.wand_crystal",color.spectrumName());
    }
    @Override public void appendHoverText(ItemStack stack,net.minecraft.world.level.Level level,List<Component> lines,
        net.minecraft.world.item.TooltipFlag flag){
      lines.add(Component.translatable("luminancy.crystal.rank",Rank.of(stack).label()));
      lines.add(Component.translatable("luminancy.crystal.component").withStyle(net.minecraft.ChatFormatting.GRAY));
    }
  }

  static void register(){
    for(String part:BODY)BODY_ITEMS.add(Luminancy.ITEMS.register(part,()->new Item(new Item.Properties())));
    for(Color c:Color.values())if(c!=Color.WHITE){
      CRYSTALS.put(c,Luminancy.ITEMS.register(c.id()+"_wand_crystal",()->new Crystal(c)));
      TransmutationCrystal.ITEMS.put(c,Luminancy.ITEMS.register(c.id()+"_transmutation_crystal",()->new TransmutationCrystal(c)));
    }
  }
  public static ItemStack crystal(Rank rank,Color color){
    return color==Color.WHITE?new ItemStack(Luminancy.INFUSED_LUMITE.get()):rank.apply(new ItemStack(CRYSTALS.get(color).get()));
  }
  private static int partIndex(CompoundTag parts,int i){
    String key=parts.getString("Part"+i);
    for(int j=0;j<8;j++)if(BODY[(i-1)*8+j].equals(key))return j;
    return i==2?1:0;
  }
  public static WandParts of(ItemStack wand){
    var tag=wand.getTagElement(KEY);
    if(tag==null)tag=new CompoundTag();
    var rank=Rank.of(wand);
    var color=Color.stored(tag.getString("Color"));
    if(color==null)color=rank==Rank.NOVICE?Color.WHITE:Color.VIOLET;
    return new WandParts(rank,color,partIndex(tag,1),partIndex(tag,2),partIndex(tag,3));
  }
  public int index(int part){
    return switch(part){case 1->housing;case 2->handle;case 3->cap;default->throw new IllegalArgumentException();};
  }
  public ItemStack part(int i){
    return i==0?crystal(rank,color):new ItemStack(BODY_ITEMS.get(8*(i-1)+index(i)).get());
  }
  static int position(ItemStack stack){
    if(stack.isEmpty())return -1;
    if(stack.getItem() instanceof Crystal c)
      return ItemStack.isSameItemSameTags(stack,crystal(Rank.of(stack),c.color))?0:-1;
    if(stack.is(Luminancy.INFUSED_LUMITE.get()))return 0;
    for(int i=0;i<BODY_ITEMS.size();i++)if(stack.is(BODY_ITEMS.get(i).get()))return i/8+1;
    return -1;
  }
  static WandParts assemble(ItemStack[] items){
    for(int i=0;i<4;i++)if(position(items[i])!=i)return null;
    var gem=items[0].getItem() instanceof Crystal c?c:null;
    return new WandParts(gem==null?Rank.NOVICE:Rank.of(items[0]),gem==null?Color.WHITE:gem.color,
        variant(items[1],1),variant(items[2],2),variant(items[3],3));
  }
  private static int variant(ItemStack stack,int slot){
    for(int j=0;j<8;j++)if(stack.is(BODY_ITEMS.get(8*(slot-1)+j).get()))return j;
    throw new IllegalArgumentException("Invalid wand part");
  }
  void write(ItemStack wand){
    var tag=wand.getOrCreateTagElement(KEY);
    tag.putString("Color",color.id());
    for(int i=1;i<4;i++)tag.putString("Part"+i,BODY[(i-1)*8+index(i)]);
  }
  WandParts ranked(Rank target){
    return new WandParts(target,color==Color.WHITE && target!=Rank.NOVICE?Color.VIOLET:color,housing,handle,cap);
  }
  ItemStack fit(ItemStack original){
    ItemStack wand=original.isEmpty()?new ItemStack(Luminancy.LUMINANCE_WAND.get()):original.copyWithCount(1);
    if(Rank.of(wand)!=rank)wand=rank.apply(wand);
    write(wand);
    return wand;
  }
}

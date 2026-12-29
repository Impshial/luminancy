package dev.luminancy;

import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;

public enum Rank {
  NOVICE(2,100), APPRENTICE(3,250), ADEPT(4,500), EXPERT(6,1000), MASTER(8,2000);
  private static final String KEY="luminancy:rank";
  public final int slots,capacity;
  Rank(int slots,int capacity){this.slots=slots;this.capacity=capacity;}
  public String id(){return name().toLowerCase(Locale.ROOT);}
  public Component label(){return Component.translatable("rank.luminancy."+id());}
  public boolean meets(Rank rank){return ordinal()>=rank.ordinal();}
  public Rank next(){return this==MASTER?this:values()[ordinal()+1];}
  public static Rank of(ItemStack stack){
    return stack.hasTag()?fromTag(stack.getTag()):NOVICE;
  }
  static Rank fromTag(net.minecraft.nbt.CompoundTag tag){
    int n=tag.getInt(KEY);
    return n>=0 && n<values().length?values()[n]:NOVICE;
  }
  public ItemStack apply(ItemStack stack){
    var result=stack.copyWithCount(1);
    Lumina.clampStored(result);
    if(this==NOVICE)result.removeTagKey(KEY);else result.getOrCreateTag().putInt(KEY,ordinal());
    return result;
  }
  public static Rank altar(BlockState state){
    for(var e:Ritual.ALTARS.entrySet())if(state.is(e.getValue().get()))return e.getKey();
    return null;
  }
  public static Rank required(Imbuement i){
    return switch(i){
      case BARKCRAFT,PATHFINDING,CULTIVATION -> NOVICE;
      case MAGNETISM,REPLANTING,HARVEST,SIPHON,FROSTBIND -> APPRENTICE;
      case AUTO_SMELT,COMPRESSION,RESOWING,POLLINATION -> ADEPT;
      case TREE_FELLING,EXCAVATION,SIFTING,EXECUTION -> EXPERT;
      case VEIN_MINING,AFTERIMAGE,CHAIN_LIGHTNING -> MASTER;
    };
  }
  public static Garment limiting(Player p){
    Garment low=Garment.HAT;
    for(var part:Garment.values()){
      var piece=p.getItemBySlot(part.slot());
      if(!piece.is(part.item()))return part;
      if(of(piece).ordinal()<of(p.getItemBySlot(low.slot())).ordinal())low=part;
    }
    return low;
  }
  public static Rank outfit(Player p){
    var part=limiting(p);
    var stack=p.getItemBySlot(part.slot());
    return stack.is(part.item())?of(stack):null;
  }
}

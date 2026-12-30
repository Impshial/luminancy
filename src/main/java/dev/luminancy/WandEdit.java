package dev.luminancy;

import java.util.*;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/** Per-viewer escrow. Only replacements exist in these slots. The four installed
 * pictures and preview are projections and never enter a container. */
public final class WandEdit extends SimpleContainer {
  private final StationMenu menu;
  private ItemStack original;

  WandEdit(StationMenu menu){
    super(4);
    this.menu=menu;
    addListener(c->{
      if(isEmpty())original=null;
      else if(original==null)original=menu.wand().copy();
    });
  }
  void reset(){original=null;}
  boolean stale(){return !isEmpty() && original!=null && !ItemStack.matches(original,menu.wand());}
  public ItemStack part(int i){
    if(!getItem(i).isEmpty())return getItem(i);
    return menu.wand().isEmpty()?ItemStack.EMPTY:WandParts.of(menu.wand()).part(i);
  }
  public boolean changed(int i){
    return !getItem(i).isEmpty() && (menu.wand().isEmpty() ||
        !ItemStack.isSameItemSameTags(getItem(i),WandParts.of(menu.wand()).part(i)));
  }
  public Rank rank(){
    var crystal=part(0);
    if(crystal.isEmpty())return null;
    return crystal.getItem() instanceof WandParts.Crystal?Rank.of(crystal):Rank.NOVICE;
  }
  public ItemStack preview(){
    var parts=WandParts.assemble(new ItemStack[]{part(0),part(1),part(2),part(3)});
    return parts==null?ItemStack.EMPTY:parts.fit(menu.wand());
  }
  record Plan(ItemStack result, Map<Integer,ItemStack> deliveries, List<Integer> consumed){}
  Plan plan(Inventory inv){
    var old=menu.wand();
    if(!old.isEmpty() && (!(old.getItem() instanceof LuminanceWandItem) || old.getCount()!=1))return null;
    var used=new ArrayList<Integer>();
    var deliveries=new LinkedHashMap<Integer,ItemStack>();
    for(int i=0;i<4;i++){
      var staged=getItem(i);
      if(staged.isEmpty())continue;
      if(staged.getCount()!=1 || WandParts.position(staged)!=i)return null;
      if(!changed(i))continue;
      used.add(i);
      if(old.isEmpty())continue;
      var back=WandParts.of(old).part(i);
      int empty=-1,slot=-1;
      for(int j=0;j<inv.items.size();j++){
        var s=deliveries.getOrDefault(j,inv.items.get(j));
        if(empty<0 && s.isEmpty())empty=j;
        if(ItemStack.isSameItemSameTags(s,back) && s.getCount()<s.getMaxStackSize()){slot=j;break;}
      }
      if(slot<0)slot=empty;
      if(slot<0)return null;
      var previous=deliveries.getOrDefault(slot,inv.items.get(slot));
      deliveries.put(slot,back.copyWithCount(previous.getCount()+1));
    }
    if(used.isEmpty())return null;
    var result=preview();
    return result.isEmpty()?null:new Plan(result,deliveries,used);
  }
}

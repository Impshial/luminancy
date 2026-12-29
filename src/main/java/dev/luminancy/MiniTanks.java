package dev.luminancy;

import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.world.item.ItemStack;

/** A slot represents a sealed 100 SU cell. Validate all withdrawals before modifying any cell. */
public final class MiniTanks {
  private int revision;
  int revision(){return revision;}
  private final SpectraContents[] cells=new SpectraContents[7];
  public MiniTanks(){Arrays.fill(cells,SpectraContents.EMPTY);}
  public SpectraContents get(int slot){return cells[slot];}
  public int total(Optics.Color c){
    int total=0;
    for(var cell:cells)if(cell.color()==c)total+=cell.units();
    return total;
  }
  public boolean canPay(Map<Optics.Color,Integer> need){
    return need.entrySet().stream().allMatch(e->e.getValue()>0&&total(e.getKey())>=e.getValue());
  }
  boolean pay(Map<Optics.Color,Integer> need){
    if(!canPay(need))return false;
    revision++;
    need.forEach((c,n)->{
      for(int i=0;i<7&&n>0;i++)if(cells[i].color()==c){
        int use=Math.min(n,cells[i].units());
        cells[i]=new SpectraContents(c,cells[i].units()-use);n-=use;
      }
    });
    return true;
  }
  ItemStack transfer(int index,ItemStack stack){
    if(!stack.is(SpectraEquipment.VIAL.get())||index<0||index>=7)return ItemStack.EMPTY;
    var in=SpectraContents.of(stack);var cell=cells[index];var out=stack.copyWithCount(1);
    if(in.units()>0){
      if(!cell.accepts(in.color())||in.units()>100-cell.units()||stack.getCount()!=1)return ItemStack.EMPTY;
      cells[index]=new SpectraContents(in.color(),cell.units()+in.units());SpectraContents.EMPTY.set(out);
    }else{
      if(cell.units()==0||cell.units()>SpectraContents.capacity(stack))return ItemStack.EMPTY;
      cell.set(out);cells[index]=SpectraContents.EMPTY;
    }
    revision++;
    return out;
  }
  void write(CompoundTag tag){
    for(int i=0;i<7;i++){var value=new CompoundTag();cells[i].write(value);tag.put("Cell"+i,value);}
  }
  public void read(CompoundTag tag){
    revision++;
    for(int i=0;i<7;i++)cells[i]=SpectraContents.read(tag.getCompound("Cell"+i));
  }
}

package dev.luminancy;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import dev.luminancy.Optics.Color;

/** Shared quote for the menu, readiness indicators and server reservation. */
public record RitualPlan(Imbuement choice, int installed, Map<Color,Integer> available, List<Integer> debits,
                         int catalyst, String failure) {
  public boolean ready(){return failure==null;}
  public int total(Color color){return available.getOrDefault(color,0);}
  public int indicator(int index,float time){
    if(catalyst==index)return pulse(0xffc030,time);
    if(debits.get(index-9)==0)return 0;
    return debits.get(index-9)<0?pulse(0xff3030,time):0x58f597;
  }
  private static int pulse(int rgb,float time){
    float f=.76f+.24f*(float)Math.sin(time*.17);
    return ((int)((rgb>>16)*f)<<16)|((int)((rgb>>8&255)*f)<<8)|(int)((rgb&255)*f);
  }
  public static RitualEntity mount(Level level, BlockPos center,int i){
    var pos=center.offset(Ritual.OFFSETS.get(i));
    return level.hasChunkAt(pos) && level.getBlockEntity(pos) instanceof RitualEntity be && !be.isRemoved()?be:null;
  }
  static int allocate(Map<Color,Integer> remaining,Color color,int units){
    int debit=Math.min(remaining.getOrDefault(color,0),Math.max(0,units));
    if(debit>0)remaining.put(color,remaining.get(color)-debit);
    return debit;
  }
  static boolean underpaid(Map<Color,Integer> remaining){
    return remaining.values().stream().anyMatch(n->n>0);
  }
  public static RitualPlan quote(RitualEntity altar,Imbuement choice,boolean formed){
    var level=altar.getLevel();var center=altar.getBlockPos().below();
    var stack=altar.stack();
    int installed=Imbuement.count(stack);
    var available=new EnumMap<Color,Integer>(Color.class);
    var remaining=new EnumMap<Color,Integer>(Color.class);
    if(choice!=null)for(var cost:choice.costs)remaining.put(cost.color(),cost.units(installed));
    int catalyst=-1;
    boolean clear=true;
    List<Integer> debits=new ArrayList<>(8);
    Color[] colors=new Color[8];
    for(int i=9;i<17;i++){
      var be=mount(level,center,i);
      int debit=0;
      if(be==null || !be.pylon())formed=false;
      else if(choice!=null){
        var store=be.vessel();
        if(store!=null){
          var contents=store.contents();
          Color color=contents.color();
          if(color!=null && contents.units()<=LuminaConfig.RESERVOIR_SU.get() && remaining.containsKey(color)){
            colors[i-9]=color;
            available.merge(color,contents.units(),(a,b)->(int)Math.min(Integer.MAX_VALUE,(long)a+b));
            debit=allocate(remaining,color,contents.units());
          }
        }else if(catalyst<0 && be.stack().getCount()==1 && be.stack().is(choice.catalyst()))catalyst=i;
        if((debit>0 || catalyst==i) && !be.clear())clear=false;
      }
      debits.add(debit);
    }
    for(int i=0;i<8;i++)if(colors[i]!=null && remaining.get(colors[i])>0)debits.set(i,-1);
    if(!level.getBlockState(center.above(2)).isAir() || !level.getBlockState(center.above(3)).isAir()
        || !level.getBlockState(center.above(4)).isAir())clear=false;
    String failure=!formed?"incomplete":stack.isEmpty()?"empty":!Imbuement.valid(stack)?"target":
        choice==null?"select":!choice.applies(stack)?"target":choice.installed(stack)?"duplicate":!clear?"clearance":
        underpaid(remaining)?"short":catalyst<0?"catalyst":null;
    return new RitualPlan(choice,installed,Map.copyOf(available),List.copyOf(debits),catalyst,failure);
  }
}

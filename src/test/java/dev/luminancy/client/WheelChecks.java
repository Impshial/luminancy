package dev.luminancy.client;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;

public final class WheelChecks {
  private static void check(boolean ok,String reason){
    if(!ok)throw new AssertionError(reason);
  }
  public static void run(){
    var controls=new HashMap<String,String>();
    LuminancyKeys.register(new RegisterKeyMappingsEvent(null){
      @Override public void register(KeyMapping key){
        check(key.getCategory().equals("key.categories.luminancy"),"incorrect key category");
        check(controls.put(key.getName(),key.getDefaultKey().getName())==null,"duplicate "+key.getName());
      }
    });
    check(controls.equals(Map.of("key.luminancy.guild","key.keyboard.g","key.luminancy.imbuement_wheel","key.keyboard.v",
        "key.luminancy.librum","key.keyboard.k","key.luminancy.hat_lens","key.keyboard.i")),
        "incorrect Luminancy key bindings "+controls);
    for(int[] dimensions:new int[][]{{558,314},{320,240},{960,270},{400,600},{1672,941}}){
      var wheel=WheelLayout.fit(dimensions[0],dimensions[1],45);
      double x=wheel.x(),y=wheel.y(),r=wheel.radius();
      check(x>=r && y>=r && x+r<=dimensions[0] && y+r<=dimensions[1]-45+.001,"wheel clears HUD");
      check(!wheel.fitsRow(5,10,x,y+.7*r,.25*r,.04*r),"long spell crosses lower dividers");
      check(!wheel.fitsRow(0,10,x,y-.49*r,.05*r,.06*r),"row overlaps wand");
      check(!wheel.fitsRow(0,10,x,y-.94*r,.09*r,.05*r),"row crosses outer edge");
      for(int i=0;i<10;i++){
        double angle=WheelLayout.TAU*i/10;
        check(wheel.fitsRow(i,10,x+.717*r*Math.sin(angle),y-.717*r*Math.cos(angle),.15*r,.05*r),"short row fits "+i);
      }
      for(int n=1;n<=10;n++){
        for(int i=0;i<n;i++)for(double offset:new double[]{-.499,0,.499}){
          double angle=WheelLayout.TAU*(i+offset)/n;
          for(double dist:new double[]{.442,.7,.999})
            check(wheel.hit(x+Math.sin(angle)*r*dist,y-Math.cos(angle)*r*dist,n)==i,"wheel sector");
        }
        check(wheel.hit(x,y,n)==WheelLayout.NONE && wheel.hit(x+r+1,y,n)==WheelLayout.NONE,"hub and outside");
        for(boolean enable:new boolean[]{true,false}){
          var b=wheel.button(enable);
          check(wheel.hit(x,b.top()+b.height()/2,n)==(enable?WheelLayout.ENABLE:WheelLayout.DISABLE),"bulk action");
        }
      }
    }
    System.out.println("Wheel checks passed for 1-10 sectors across 5 layouts.");
  }
}

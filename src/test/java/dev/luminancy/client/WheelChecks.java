package dev.luminancy.client;

public final class WheelChecks {
  private static void check(boolean ok,String reason){
    if(!ok)throw new AssertionError(reason);
  }
  public static void run(){
    for(int[] dimensions:new int[][]{{558,314},{320,240},{960,270},{400,600},{1672,941}}){
      var wheel=WheelLayout.fit(dimensions[0],dimensions[1],45);
      double x=wheel.x(),y=wheel.y(),r=wheel.radius();
      check(x>=r && y>=r && x+r<=dimensions[0] && y+r<=dimensions[1]-45+.001,"wheel clears HUD");
      for(int n=1;n<=5;n++){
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
    System.out.println("Wheel checks passed for 1-5 sectors across 5 layouts.");
  }
}

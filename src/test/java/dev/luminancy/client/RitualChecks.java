package dev.luminancy.client;

import dev.luminancy.Imbuement;
import dev.luminancy.Optics.Color;
import dev.luminancy.Ritual;
import dev.luminancy.RitualLayout;
import net.minecraft.core.Direction;
import dev.luminancy.RitualAreas;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import static dev.luminancy.client.RitualMotion.*;
import static dev.luminancy.RitualAreas.State.catalystHeight;

public final class RitualChecks {
  private static void check(boolean ok,String message){
    if(!ok)throw new AssertionError(message);
  }
  private static void near(double actual,double expected,String message){
    check(Math.abs(actual-expected)<.00001,message+" "+actual);
  }

  private static void order(Imbuement first,Imbuement second,Imbuement third,int red,int blue,int orange){
    int[] totals=new int[Color.values().length];int installed=0;
    for(var ability:java.util.List.of(first,second,third)){
      for(var cost:ability.costs)totals[cost.color().ordinal()]+=cost.units(installed);
      installed++;
    }
    check(totals[Color.RED.ordinal()]==red && totals[Color.BLUE.ordinal()]==blue
        && totals[Color.ORANGE.ordinal()]==orange && java.util.Arrays.stream(totals).sum()==red+blue+orange,
        "incorrect requirements for "+first+", "+second+", "+third);
  }
  private static void platform(){
    var cells=RitualLayout.CELLS;
    check(cells.size()==98 && new java.util.HashSet<>(cells).size()==98,"98 distinct parts");
    check(RitualLayout.EQUIPMENT.size()==17 && Ritual.COMPLETE==131071,"equipment mask");
    check(RitualLayout.RUNS.stream().map(RitualLayout.Run::length).toList().equals(java.util.List.of(1,3,1)),"three stair runs per side");
    int bricks=0,stairs=0;
    for(int i=0;i<81;i++){
      var off=cells.get(i);
      int x=off.getX(),z=off.getZ();
      check(off.equals(new BlockPos(i%9-4,0,i/9-4)),"floor index "+i);
      var facing=RitualLayout.uphill(off);
      if(RitualAreas.CORNERS.contains(off)){check(facing==null,"solid corner");continue;}
      if(Math.max(Math.abs(x),Math.abs(z))==4 && Math.abs(x*z)!=8){
        var inward=z==-4?Direction.SOUTH:z==4?Direction.NORTH:x==-4?Direction.EAST:Direction.WEST;
        check(facing==inward,"stair at "+off);stairs++;
      }else{
        check(facing==null,"brick at "+off);bricks++;
        if(Math.abs(x)==4 || Math.abs(z)==4)check(cells.indexOf(off.above())>=90,"Pylon support");
      }
    }
    check(bricks==57 && stairs==20,"floor guide");
    check(cells.get(81).equals(BlockPos.ZERO.above()),"Altar");
    for(int i=82;i<90;i++)check(cells.get(i).distManhattan(BlockPos.ZERO.above())<=2,"central foundations");
  }
  public static void run(){
    platform();
    var path=java.util.List.of(Vec3.ZERO,new Vec3(4,1,0),new Vec3(4,4,0),new Vec3(6,4,3));
    var bolt=new ChainBolt(42,37,path);
    var lights=new java.util.HashMap<Object,dev.luminancy.client.light.LightSources.Moving>();
    bolt.lights(42,lights);
    check(lights.size()==3 && lights.values().stream().allMatch(l->l.level()==15 &&
        path.indexOf(l.start())+1==path.indexOf(l.end())),"light follows all three Chain Lightning jumps");
    check(ChainBolt.strength(2)<ChainBolt.strength(3),"lightning return stroke");
    lights.clear();
    bolt.lights(49,lights);
    check(lights.isEmpty() && bolt.expired(49),"no lingering lightning");
    var m=Imbuement.MAGNETISM;var x=Imbuement.EXCAVATION;var s=Imbuement.AUTO_SMELT;
    order(m,x,s,2100,2800,2600);order(m,s,x,2200,2800,2500);
    order(x,m,s,2000,2900,2600);order(x,s,m,2000,3000,2500);
    order(s,m,x,2200,2900,2400);order(s,x,m,2100,3000,2400);
    var pose=new org.joml.Matrix4f().rotateX(.4f).translate(0,1,-4);
    check(!nameFacesAway(pose),"front of rotating Imbuement title");
    pose.rotateY((float)Math.PI);
    check(nameFacesAway(pose),"reverse Imbuement title after a half turn");
    pose.rotateY((float)Math.PI);
    check(!nameFacesAway(pose),"full turn restores Imbuement title");
    var state=new RitualAreas.State(BlockPos.ZERO,true,Ritual.COMPLETE,1000);
    var tool=dev.luminancy.AltarTarget.bounds(BlockPos.ZERO);
    check(tool.clip(new Vec3(.5,1.4,4),new Vec3(.5,1.4,-1)).isPresent(),"pickaxe against open air");
    for(double y:new double[]{.95,2.06})
      check(tool.clip(new Vec3(.5,y,4),new Vec3(.5,y,-1)).isEmpty(),"Altar or floating label");
    check(RitualAreas.CORNERS.size()==4 && new java.util.HashSet<>(RitualAreas.CORNERS).size()==4,"four beams");
    for(var corner:RitualAreas.CORNERS)
      check(Math.abs(corner.getX())==4 && Math.abs(corner.getZ())==4 && corner.getY()==0,"floor corner");
    check(!state.running(999) && state.running(1000) && state.running(1000+Ritual.DURATION-1)
        && !state.running(1000+Ritual.DURATION),"beam lifetime includes descent");
    check(!state.running(999)&&state.running(1000)&&state.running(1239)&&!state.running(1240),"12 second ritual");
    near(state.frame(1000+Ritual.PAYMENT_TICK,0),Ritual.IMPACT_FRAME,"pay on impact");
    near(lift(Ritual.IMPACT_FRAME),1,"impact before descent");
    for(int ring=0;ring<3;ring++){
      check(travel(ring,Ritual.IMPACT_FRAME,Math.PI/2).length()>.04,"spinning at impact");
      check(travel(ring,state.frame(1000+Ritual.PAYMENT_TICK+10,0),Math.PI/2).length()>.015,
          "still spinning after the impact flash");
    }
    near(shake(0,0),0,"no shake before impact");
    near(shake(1,0),0,"shake settles");
    near(shake(.2f,12),0,"no distant shake");
    check(shake(.2f,3)>.1 && shake(.2f,3)<=.16 && shake(.2f,9)<shake(.2f,3),"subtle local impact");
    near(swirlVolume(40),0,"quiet before Spectra rise");
    near(swirlVolume(55),1,"orbit at full volume");
    near(swirlVolume(Ritual.IMPACT_FRAME),0,"swirl stops at impact");
    near(catalystYaw(20,.5f),92.25,"Catalyst spin between ticks");
    near(catalystYaw(79,1),360,"Catalyst spin wrap");
    near(catalystHeight(12,0)-catalystHeight(36,0),.10,"Catalyst bob");
    for(int tick=0;tick<48;tick++){
      var box=RitualAreas.State.catalystBounds(tick,.5f).move(0,1,0);
      check(box.minY>1 && box.maxY<2,"Catalyst clears Pylon and stays inside upper cell");
      check(box.clip(new Vec3(.5,1.47,4),new Vec3(.5,1.47,-1)).isPresent(),"idle Catalyst aim");
      check(box.clip(new Vec3(.5,1.47,4),new Vec3(.5,1.47,1)).isEmpty(),"occluded Catalyst");
      check(box.clip(new Vec3(.5,.8,4),new Vec3(.5,.8,-1)).isEmpty(),"Pylon aim");
    }
    for(int dx:new int[]{-4,-2,2,4})for(int sign:new int[]{-1,1}){
      var lane=new BlockPos(dx,1,sign*(6-Math.abs(dx)));
      var start=catalystPosition(lane,0,1000,0);
      near(start.distanceTo(Vec3.atBottomCenterOf(lane).add(0,catalystHeight(1000,0),0)),0,"launch from hover");
      double last=Double.POSITIVE_INFINITY;
      for(int tick=0;tick<=Ritual.PAYMENT_TICK;tick++){
        var at=catalystPosition(lane,state.frame(1000+tick,0),1000+tick,0);
        double radius=at.subtract(PIVOT).horizontalDistance();
        check(radius<last,"continuous inward Catalyst flight");
        last=radius;
      }
      var hit=catalystPosition(lane,Ritual.IMPACT_FRAME,1000+Ritual.PAYMENT_TICK,0);
      near(hit.distanceTo(PIVOT),ringRadius(0),"arrive on the outer ring");
      near(hit.distanceTo(ringCenterline(0,Ritual.IMPACT_FRAME,azimuth(lane))),0,"meet tilted ring");
      near(hit.distanceTo(catalystImpact(lane)),0,"burst at contact");
      double entry=azimuth(lane);
      var inlet=orbit(entry,0,0).subtract(PIVOT);
      check(inlet.dot(Vec3.atLowerCornerOf(lane).multiply(1,0,1))>0,"mist enters from its own Pylon");
      double sweep=0;
      for(float age=0;age<=ORBIT_LIFETIME;age+=.25f){
        var at=orbit(entry,age,age*3).subtract(PIVOT);
        check(at.length()-.29>ringRadius(0)+RING_RADIUS/16,"entire mist orbit clears every ring");
        var next=orbit(entry,age+.25,age*3).subtract(PIVOT);
        sweep+=Math.atan2(at.x*next.z-at.z*next.x,at.x*next.x+at.z*next.z);
        near(orbitStrength(55,age),0,"no orbit ahead of plume");
        near(orbitStrength(Ritual.IMPACT_FRAME,age),0,"mist fades at impact");
      }
      check(sweep>2*Math.PI,"Spectra circle the entire assembly");
    }
    near(state.frame(1225,0),150,"item descent");
    near(state.frame(1240,0),0,"animation reset");
    check(!new RitualAreas.State(BlockPos.ZERO,false,Ritual.COMPLETE,1000).running(1001),"missing floor");
    check(!new RitualAreas.State(BlockPos.ZERO,true,65535,1000).running(1001),"missing pylon");
    near(TOP,2.75,"pivot height");
    near(cap(5),.25,"half lift");
    near(cap(150),.25,"half descent");
    near(lift(20),.5,"ring lift");
    near(lift(150),.5,"ring descent");
    for(int i=0;i<3;i++){
      float span=ringU(i,1,31,.5f)-ringU(i,0,31,.5f);
      near(span,Math.round(span),"integral texture repeat at ring seam");
      near(Math.abs(ringU(i,0,19,1)-ringU(i,0,20,0)),1,"seamless flow clock wrap");
      check((ringU(i,0,5,0)>0)==(i==1),"middle ring counterflow");
      for(long tick=0;tick<384;tick++){
        float frame=ringFrame(i,tick,.25f);
        check(frame>=0 && frame<64,"Spectra frame range");
        near(frame,ringFrame(i,tick+192,.25f),"Spectra frame loop");
      }
    }
    for(int ring=0;ring<3;ring++){
      double theta=Math.PI/2;
      near(travel(ring,0,theta).length(),0,"idle ring");
      near(travel(ring,70,0).length(),0,"still pivot");
      near(travel(ring,140,theta).length(),0,"no half-turn trail at reset");
      near(travel(ring,160,theta).length(),0,"stopped ring");
      float fast=blurOpacity(travel(ring,70,theta).length());
      check(fast>blurOpacity(travel(ring,34,theta).length()) && fast>blurOpacity(travel(ring,135,theta).length()),
          "blur follows ring speed");
    }
    near(blurOpacity(0),0,"no blur while stationary");
    near(blurOpacity(1),.20,"maximum blur opacity");
    check(strike(.5f)>.9 && strike(2.5f)==0 && strike(3)>.4 && strike(4)==0,"lightning and return stroke");
    for(float t=0;t<=160;t+=.25f){
      if(t<=12||t>=140)near(charge(t),0,"no idle lightning");
      if(t>=30&&t<=125)near(charge(t),1,"active lightning");
      check(cap(t)>=0&&cap(t)<=.5&&lift(t)>=0&&lift(t)<=1,"lift range");
      if(t>=10&&t<=140)near(cap(t),.5,"eight-pixel gap");
      if(t>=30&&t<=140)near(lift(t),1,"raised pivot");
      for(int k=0;k<=8;k++){
        double u=k/8d;
        if(t<=40+15*u||t>=104+15*u)near(flow(t,u),0,"no mist outside traveling envelope");
        if(t>=60&&t<=98)near(flow(t,u),1,"steady mist");
      }
      if(t<=40)near(units(t,60,44,false),60,"initial units");
      if(t>=100)near(units(t,60,44,false),16,"exact debit, no refill");
      near(units(t,16,44,true),16,"no double drain");
      for(int ring=0;ring<3;ring++){
        var point=point(ring,t,Math.PI/2,0);
        near(point.length()*32+2*RING_RADIUS,47.64-6*ring,"thin ring outside diameter");
        if(t<=30||t>=140)near(point.y,0,"level ring");
        if(t>=40&&t<=120){
          var start=new Vec3(-1.5,2.5,4.5);
          var end=PIVOT.add(point);
          near(plume(start,end,0).distanceTo(start),0,"mist at lid");
          near(plume(start,end,1).distanceTo(end),0,"mist at ring");
          var rise=plume(start,end,.1).subtract(start);
          check(rise.y>0 && rise.horizontalDistance()<end.subtract(start).horizontalDistance()*.03,"mist rises before turning");
          near(arc(start,end,0).distanceTo(start),0,"outlet");
          near(arc(start,end,1).distanceTo(end),0,"contact");
          check(arc(start,end,.5).y>Math.max(start.y,end.y),"rising arc");
        }
      }
    }
    near(cap(160),0,"cap reset");
    near(lift(160),0,"rings reset");
    System.out.println("Ritual checks passed: six payment orders, debit, duration, lift, torus geometry, Spectra flow, motion blur, lightning, mist timing, arc contact and reset.");
  }
}

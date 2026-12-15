package dev.luminancy.client.light;

import java.util.*;
import dev.luminancy.OpticalChecks;
import net.minecraft.core.SectionPos;
import net.minecraft.world.phys.Vec3;

public final class LightingChecks {
  private static void require(boolean result,String description){
    if(!result)throw new AssertionError(description);
  }
  private static final int CENTER=(8<<8)|(8<<4)|8;
  private static LightSection[] room(LightSection.Seed... lights){
    var sections=new LightSection[27];Arrays.fill(sections,LightSection.AIR);
    sections[13]=new LightSection(null,List.of(lights));return sections;
  }
  private static LightSection.Seed seed(int x,int rgb){return new LightSection.Seed(x,8,8,15,rgb);}
  public static void main(String[] args){
    OpticalChecks.run();
    int incoming=(144<<16)|112;
    require(LightField.visualLight(incoming,60)==incoming,"Incoming light was reduced");
    require(LightField.visualLight(incoming,224)==((144<<16)|224),"Packed skylight changed");
    require(LightField.visualLight(incoming,600)==((144<<16)|240),"Visual light exceeded the renderer range");
    var empty=room();require(new LightField(0,empty).solve(List.of())==null,"Empty section retained a page");
    var red=seed(6,0xff0000);var blue=seed(10,0x0000ff);
    var mixed=new LightField(0,room(red,blue)).solve(List.of());
    int tint=mixed.tint()[CENTER];require((tint>>16)==(tint&255)&&(tint>>8&255)>(tint&255),"Equal red/blue did not mix to violet");
    var single=new LightField(0,room(blue)).solve(List.of());
    require((single.tint()[CENTER]&255)==0&&!single.same(mixed),"Removing red did not restore blue");
    require(single.moving()[CENTER]==0,"Static light changed brightness");
    var s=LightSources.Moving.point(new Vec3(7.5,8.5,8.5),0xffffff,7.75,15);
    var visible=new LightField(0,room()).solve(List.of(s));
    require(visible.moving()[CENTER]>0&&visible.tint()[CENTER]==0,"White moving light should brighten without color");
    require(visible.moving()[CENTER+7]==0,"Dynamic light escaped its radius");
    var wall=room();
    for(int sy=0;sy<3;sy++)for(int sz=0;sz<3;sz++){
      var walls=new short[4096];for(int y=0;y<16;y++)for(int z=0;z<16;z++)walls[(y<<8)|(z<<4)|8]=15;
      wall[sy*9+sz*3+1]=new LightSection(walls,List.of());
    }
    var dark=new LightField(0,wall).solve(List.of(s));
    require(dark.moving()[CENTER+1]==0&&dark.moving()[CENTER-1]>0,"Sealed wall transmitted light");
    var next=room();next[12]=new LightSection(null,List.of(seed(15,0x8855ff)));
    var boundary=new LightField(SectionPos.asLong(1,0,0),next).solve(List.of());
    require(boundary.tint()[CENTER-8]!=0,"Neighboring section lost the boundary emitter");
    System.out.println("Lighting and optical regression checks passed.");
  }
}

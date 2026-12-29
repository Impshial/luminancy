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
    dev.luminancy.WandChecks.run();
    OpticalChecks.run();
    dev.luminancy.client.OpticVisualChecks.run();
    dev.luminancy.client.ConduitChecks.run();
    dev.luminancy.client.RitualChecks.run();
    dev.luminancy.client.WheelChecks.run();
    dev.luminancy.client.GuideMapChecks.run();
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
    var orange=LightSources.Moving.beam(new Vec3(7.5,8.5,5.5),new Vec3(7.5,8.5,11.5),0xff912d,5.5);
    var lit=new LightField(0,room()).solve(List.of(orange));
    beamHalo(orange,lit);
    int cast=lit.tint()[CENTER],share=cast>>>24;
    require(share==255&&(cast>>16&255)==0&&(cast&255)>(cast>>8&255),"Orange beam cast lost its hue");
    var previousOrange=new LightSources.Moving(orange.start(),orange.end(),0xff5207,orange.range(),15,true);
    var previousCast=new LightField(0,room()).solve(List.of(previousOrange));
    require(lit.moving()[CENTER]==previousCast.moving()[CENTER],"Surface tint changed the beam light level");
    for(int sky:List.of(0,240)){
      float f=LightField.tintFactor(.62f,lit.moving()[CENTER],sky,share);
      for(int shift:List.of(0,8,16)){
        float before=(previousCast.tint()[CENTER]>>shift&255)*f, after=(cast>>shift&255)*f;
        require(Math.abs(after-before*.4f)<.006f,"Spectra color splash at sky light "+sky);
      }
    }
    require(LightField.tintFactor(0,240,0,share)==0&&lit.moving()[CENTER+6]==0,"Tint control or beam range");
    require(new LightField(0,wall).solve(List.of(orange)).tint()[CENTER+1]==0,"Spectra tint crossed a solid wall");
    var next=room();next[12]=new LightSection(null,List.of(seed(15,0x8855ff)));
    var boundary=new LightField(SectionPos.asLong(1,0,0),next).solve(List.of());
    require(boundary.tint()[CENTER-8]!=0,"Neighboring section lost the boundary emitter");
    var held=new LanternVolume();
    for(var location:List.of(new Vec3(-.5,8.5,15.5),new Vec3(15.5,8.5,15.5),new Vec3(15.5,24.5,15.5))){
      var previous=held.cell;
      held.cell=net.minecraft.core.BlockPos.containing(location);
      held.flood((x,y,z)->x==held.cell.getX()+2?15:0);
      held.illuminate(location);
      int x=held.cell.getX(),y=held.cell.getY(),z=held.cell.getZ();
      require(held.sample(x,y,z)==240&&held.sample(x+1,y,z)>200,"Held light did not follow its source");
      require(held.sample(x+3,y,z)==0,"Held light crossed a sealed wall");
      if(previous!=null)require(held.sample(previous.getX(),previous.getY(),previous.getZ())==0,"A previous footprint stayed lit");
      held.illuminate(location.add(0,.4,0));
      require(held.sample(x,y+1,z)>held.sample(x,y-1,z),"Held light did not interpolate vertical movement");
    }
    System.out.println("Lighting and optical regression checks passed.");
  }

  private static void beamHalo(LightSources.Moving orange,LightField.Page expected){
    // A beam-only page must exclude the static emitter already baked into terrain.
    var page=new LightField(0,room(seed(8,0x0000ff)),BeamLighting.HALO,false).solve(List.of(orange));
    for(int i=0;i<4096;i++){
      var cell=new net.minecraft.core.BlockPos(i&15,i>>8,i>>4&15);
      int padded=BeamLighting.cell(cell);
      require(page.tint()[padded]==expected.tint()[i]&&page.moving()[padded]==expected.moving()[i],
          "Render-time beam changed hue or brightness at "+cell);
    }
    var crossing=LightSources.Moving.beam(new Vec3(9,8,8),new Vec3(21,8,8),0xff912d,5.5);
    var west=new LightField(0,room(),2,false).solve(List.of(crossing));
    var east=new LightField(SectionPos.asLong(1,0,0),room(),2,false).solve(List.of(crossing));
    for(int x=14;x<=17;x++){
      int left=(10*20+10)*20+x+2,right=left-16;
      require(west.moving()[left]>0&&west.moving()[left]==east.moving()[right]&&west.tint()[left]==east.tint()[right],
          "Mismatched light at the section seam");
    }
  }
}

package dev.luminancy.client;

import dev.luminancy.BeamState;
import dev.luminancy.BeamTrace;
import dev.luminancy.Optics;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

public final class OpticVisualChecks {
  private static void near(double actual, double expected) {
    if (Math.abs(actual - expected) > 0.002)
      throw new AssertionError("Expected " + expected + ", got " + actual);
  }

  public static void run() {
    reflectedStrands();
    splitStrands();
    sampleAbsorption();
    spectraNames();
    long start=30000;
    if(!OpticalEffects.flashVisible(start,start)||!OpticalEffects.flashVisible(start,start+499)
        ||OpticalEffects.flashVisible(start,start+500)||OpticalEffects.flashVisible(start,start+8000))
      throw new AssertionError("Failed beams must extinguish at 500 ms independently of world ticks");
    var turn = new OpticTurn(315, 0);
    near(turn.angle(0, 0), 315);
    near(turn.angle(0, 2), 317.5);
    near(turn.angle(0, 10), 337.5);
    near(turn.angle(0, 18), 357.5);
    near(turn.angle(0, 20), 360);
    near(turn.angle(360, 21), 360);
    var halfStep = new OpticTurn(0, 0);
    near(halfStep.angle(22.5f, 0), 0);
    near(halfStep.angle(22.5f, 10), 11.25);
    near(halfStep.angle(22.5f, 20), 22.5);

    var reverse = new OpticTurn(0, 0);
    reverse.angle(45, 0);
    float before = reverse.angle(45, 9.99);
    near(reverse.angle(0, 10), 22.5);
    float after = reverse.angle(0, 10.01);
    near(after - 22.5, 22.5 - before);
    near(reverse.angle(0, 30), 0);
    near(reverse.angle(180, 100), 180);

    int empty = OpticClient.chamberTint(0, 4000);
    int half = OpticClient.chamberTint(2000, 4000);
    int full = OpticClient.chamberTint(4000, 4000);
    if (empty != 0xffffffff || full != 0xff8354b3 || half != OpticClient.chamberTint(500, 1000))
      throw new AssertionError("Resonator tint should follow the configured capacity");
    for (int shift : new int[]{0, 8, 16})
      if (((half >> shift) & 255) <= ((full >> shift) & 255) || ((half >> shift) & 255) >= 255)
        throw new AssertionError("Half-full glass should be between the empty and full tints");
  }

  private static void spectraNames() {
    var resource="/assets/luminancy/lang/en_us.json";
    try(var stream=OpticVisualChecks.class.getResourceAsStream(resource);
        var reader=new java.io.InputStreamReader(java.util.Objects.requireNonNull(stream),java.nio.charset.StandardCharsets.UTF_8)){
      var labels=com.google.gson.JsonParser.parseReader(reader).getAsJsonObject();
      var names=List.of("Impetus","Ignis","Lux","Vita","Nexus","Spatium","Essentia");
      for(var color:Optics.Color.values()){
        String lens=labels.get("item.luminancy."+color.id()+"_focal_lens").getAsString();
        if(color==Optics.Color.WHITE){
          if(!lens.equals("White Focal Lens")||labels.has("luminancy.spectra.white"))throw new AssertionError("White source lens");
          continue;
        }
        var name=names.get(color.ordinal()-1);
        if(!labels.get("luminancy.spectra."+color.id()).getAsString().equals(name)||!lens.equals(name+" Focal Lens"))
          throw new AssertionError("Spectrum and lens names for "+color);
      }
    }catch(java.io.IOException ex){throw new AssertionError(ex);}
  }

  private static void sampleAbsorption() {
    BlockPos platform = new BlockPos(3, 63, -2);
    Vec3 sample = Vec3.atBottomCenterOf(platform).add(.19, 1.25, -.08);
    Vec3 mirror = sample.add(-2, 0, -2);
    Vec3 collector = sample.add(2, 0, 2);
    var mix = Map.of(Optics.Color.RED, 2);
    var rays = List.of(new BeamTrace.Segment(mirror.add(0, 0, -3), mirror, Map.of(), true),
        new BeamTrace.Segment(mirror, sample, Map.of()), new BeamTrace.Segment(sample, collector, mix));
    var gain = new BeamState.Gain(Optics.Color.RED, 0, 2, 100);
    var legs = BeamLeg.path(rays, platform, Map.of(BlockPos.containing(collector), gain));
    var incoming = legs.get(1);
    var outgoing = legs.get(2);
    if (legs.get(0).end() != BeamLeg.End.OPEN || incoming.end() != BeamLeg.End.SAMPLE
        || outgoing.end() != BeamLeg.End.COLLECTOR) throw new AssertionError("Incorrect beam termination");
    near(legs.get(0).absorption(legs.get(0).length()), 0);
    near(incoming.absorption(incoming.length() - .65), 0);
    near(incoming.absorption(incoming.length() - .325), .5);
    near(incoming.absorption(incoming.length()), 1);
    near(outgoing.absorption(0), 0);
    near(outgoing.absorption(outgoing.length() - .16), .5);
    near(outgoing.absorption(outgoing.length()), 1);
    var flash = BeamLeg.path(rays, platform, Map.of());
    if (flash.get(1).end() != BeamLeg.End.SAMPLE || flash.get(2).end() != BeamLeg.End.OPEN)
      throw new AssertionError("Interference flash should dissolve only at the sample");
  }

  private static void splitStrands() {
    var red=Optics.Color.RED;var blue=Optics.Color.BLUE;var green=Optics.Color.GREEN;
    var all=Map.of(red,3,blue,2,green,1);var pair=Map.of(blue,2,green,1);
    var a=new Vec3(.5,5.25,.5);var first=a.add(4,0,0);
    var second=first.add(3,0,3);var mirrored=second.add(2,0,0);
    var legs=BeamLeg.path(List.of(new BeamTrace.Segment(a,first,all),
        new BeamTrace.Segment(first,first.add(2,0,-2),Map.of(red,3)),
        new BeamTrace.Segment(first,second,pair),
        new BeamTrace.Segment(second,mirrored,Map.of(blue,2),true),
        new BeamTrace.Segment(mirrored,mirrored.add(0,0,2),Map.of(blue,2)),
        new BeamTrace.Segment(second,second.add(0,0,3),Map.of(green,1))),BlockPos.ZERO,Map.of());
    for(double time:new double[]{0,19.5,97}){
      for(int[] branch:new int[][]{{0,1},{0,2},{2,3},{3,4},{2,5}}){
        var in=legs.get(branch[0]);var out=legs.get(branch[1]);
        for(var color:out.colors()){
          var before=OpticalEffects.Ring.at(OpticalEffects.Strand.at(in,color,time),in.ray().from(),in,in.length(),time);
          var after=OpticalEffects.Ring.at(OpticalEffects.Strand.at(out,color,time),out.ray().from(),out,0,time);
          near(before.center().distanceTo(after.center()),0);
          if(out.splitFrom()==null){
            near(before.radius(),after.radius());
            near(before.side().distanceTo(after.side()),0);
          }else{
            var strand=OpticalEffects.Strand.at(out,color,time);
            double width=out.colors().size()==1?out.ray().radius():.061/Math.sqrt(out.colors().size());
            for(double distance:new double[]{0,.08,.25,.4,.75,1}){
              var ring=OpticalEffects.Ring.at(strand,out.ray().from(),out,distance,time);
              near(width,ring.radius());
              near(1,ring.side().dot(out.side()));
            }
          }
          if(before.radius()<.02||before.center().distanceTo(in.ray().to())<.015)
            throw new AssertionError("Strand collapsed at device: "+color);
        }
      }
    }
  }

  private static void reflectedStrands() {
    var mix = Map.of(Optics.Color.RED, 3, Optics.Color.CYAN, 2);
    var start = new Vec3(.5, 0, .5);
    var mirror = start.add(4, 0, 0);
    var incoming = new BeamTrace.Segment(start, mirror, mix, true);
    for (var turn : List.of(new Vec3(3, 0, 3), new Vec3(-3, 0, 3), new Vec3(0, 0, 3), new Vec3(0, 0, -3), new Vec3(-3, 0, 0))) {
      var outgoing = new BeamTrace.Segment(mirror, mirror.add(turn), mix);
      var legs = BeamLeg.path(new BeamState(null, BlockPos.ZERO, 0, false,
          List.of(incoming, outgoing), BlockPos.ZERO, null, Map.of()));
      var first = legs.get(0);
      var next = legs.get(1);
      near(first.basis(first.length()).distanceTo(next.basis(0)), 0);
      near(first.basis(first.length()).dot(first.side()), 1);
      near(next.basis(0).dot(next.side()), 1);
      near(first.envelope(first.length(), .13), 1);
      near(next.envelope(0, .13), 1);
      near(next.offset(), first.length());
      if (first.seed() != next.seed() || !next.reversed()) throw new AssertionError("Reflection lost strand phase");
    }
  }
}

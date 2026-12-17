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

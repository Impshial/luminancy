package dev.luminancy.client;

import dev.luminancy.Optics;

/** Frame selection for the shared vertical Spectra sheet. */
final class SpectraAnimation {
  static final int FRAMES=64;
  private static final int PERIOD=FRAMES*3;

  static int frame(long ticks,long offset){
    return (Math.floorMod(ticks,PERIOD)+Math.floorMod(offset,PERIOD))%PERIOD/3;
  }

  static int frame(long ticks,long offset,Optics.Color color){
    // Space neighboring colors three sevenths of a loop apart. Offset by
    // ticks so their frame changes are staggered too.
    int phase=color==null||color==Optics.Color.WHITE?0:(color.ordinal()-1)*PERIOD*3/7;
    return frame(ticks,Math.floorMod(offset,PERIOD)+phase);
  }
}

package dev.luminancy.client;

public final class OpticVisualChecks {
  private static void near(double actual, double expected) {
    if (Math.abs(actual - expected) > 0.002)
      throw new AssertionError("Expected " + expected + ", got " + actual);
  }

  public static void run() {
    var turn = new OpticTurn(315, 0);
    near(turn.angle(0, 0), 315);
    near(turn.angle(0, 2), 317.5);
    near(turn.angle(0, 10), 337.5);
    near(turn.angle(0, 18), 357.5);
    near(turn.angle(0, 20), 360);
    near(turn.angle(360, 21), 360);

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
}

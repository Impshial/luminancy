package dev.luminancy;
import java.util.Map;
import static dev.luminancy.Optics.Color.*;

public final class OpticalChecks {
  public static void run(){
    var tied=Map.of(BLUE,2,CYAN,2);
    var auto=BeamRouting.split(tied,null,false);
    check(auto.left().equals(Map.of(CYAN,2))&&auto.right().equals(Map.of(BLUE,2)),"tie order and two-pure split");
    check(BeamRouting.split(tied,BLUE,false).left().equals(Map.of(BLUE,2)),"matching lens");
    var missing=BeamRouting.split(tied,RED,false);check(missing.left().isEmpty()&&missing.right().equals(tied),"missing lens");
    check(BeamRouting.split(tied,RED,true).right().isEmpty(),"capped remainder");
    check(BeamRouting.split(Map.of(GREEN,1),RED,true).left().equals(Map.of(GREEN,1)),"pure-left");
    check(BeamRouting.reflect(4,0)==0&&BeamRouting.reflect(4,1)==1,"mirror half-step");
    check(BeamRouting.reflect(0,0)<0&&BeamRouting.reflect(2,0)<0,"back and grazing incidence");
  }
  private static void check(boolean result,String description){if(!result)throw new AssertionError(description);}
}

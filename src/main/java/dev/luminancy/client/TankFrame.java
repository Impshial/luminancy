package dev.luminancy.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Direction;
import static dev.luminancy.client.ConduitMesh.*;

/** The same cutout cube as the creative tank, with shared edges omitted for merged tanks. */
enum TankFrame {
  BLACK(16), GOLD(32);

  private final List<List<Quad>> shapes;
  TankFrame(int textureSize){
    float rim=16f/textureSize;
    shapes=java.util.stream.IntStream.range(0,64).mapToObj(links->build(links,rim)).toList();
  }

  List<Quad> faces(int connected){return shapes.get(connected);}

  private static List<Quad> build(int links,float rim){
    var quads=new ArrayList<Quad>();
    for(var face:Direction.values()){
      if(has(links,face))continue;
      int x=(face.getAxis().ordinal()+1)%3,y=(x+1)%3;
      boolean left=!has(links,side(x,false)),right=!has(links,side(x,true));
      boolean low=!has(links,side(y,false)),high=!has(links,side(y,true));
      if(left && right && low && high){
        panel(quads,face,0,0,16,16);
        continue;
      }
      // Horizontal strips own the corners. Vertical strips only span the gap.
      if(low)panel(quads,face,0,0,16,rim);
      if(high)panel(quads,face,0,16-rim,16,16);
      if(left)panel(quads,face,0,low?rim:0,rim,high?16-rim:16);
      if(right)panel(quads,face,16-rim,low?rim:0,16,high?16-rim:16);
    }
    return List.copyOf(quads);
  }
  private static void panel(List<Quad> quads,Direction face,float x,float y,float x1,float y1){
    int depth=face.getAxisDirection()==Direction.AxisDirection.POSITIVE?16:0;
    rect(quads,face,depth,x,y,x1,y1,x/16f,y/16f,x1/16f,y1/16f,false,false);
  }
}

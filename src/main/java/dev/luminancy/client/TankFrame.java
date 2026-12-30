package dev.luminancy.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Direction;
import static dev.luminancy.client.ConduitMesh.*;

/** The same cutout cube as the creative tank, with shared edges omitted for merged tanks. */
enum TankFrame {
  BLACK(16), GOLD(32);

  record Corner(Direction x, Direction y, Quad pixel) {}
  private record Shape(List<Quad> faces, List<Corner> corners) {}
  private final List<Shape> shapes;
  TankFrame(int textureSize){
    float rim=16f/textureSize;
    shapes=java.util.stream.IntStream.range(0,64).mapToObj(links->build(links,rim)).toList();
  }

  List<Quad> faces(int connected){return shapes.get(connected).faces();}
  List<Corner> corners(int connected){return shapes.get(connected).corners();}

  private static Shape build(int links,float rim){
    var quads=new ArrayList<Quad>();
    var corners=new ArrayList<Corner>();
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
      // Two omitted strips meet at an inside turn. Only fill their shared
      // texel when the diagonal cell is absent, never inside a 2x2 panel.
      for(int i=0;i<4;i++){
        Direction dx=side(x,(i&1)!=0),dy=side(y,(i&2)!=0);
        if(!has(links,dx)||!has(links,dy))continue;
        float u=(i&1)==0?0:16-rim,v=(i&2)==0?0:16-rim;
        panel(quads,face,u,v,u+rim,v+rim);
        corners.add(new Corner(dx,dy,quads.remove(quads.size()-1)));
      }
    }
    return new Shape(List.copyOf(quads),List.copyOf(corners));
  }
  private static void panel(List<Quad> quads,Direction face,float x,float y,float x1,float y1){
    // The downward-facing panel is visible through the glass. Separate it
    // from the supporting face, below the liquid floor at .035 model pixels.
    // The four vertical walls still extend all the way to the block boundary.
    double depth=face==Direction.DOWN?.025:face.getAxisDirection()==Direction.AxisDirection.POSITIVE?16:0;
    rect(quads,face,depth,x,y,x1,y1,x/16f,y/16f,x1/16f,y1/16f,false,false);
  }
}

package dev.luminancy.client;

import dev.luminancy.Optics;
import java.awt.image.BufferedImage;
import java.io.IOException;
import javax.imageio.ImageIO;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

public final class ConduitChecks {
  private static void check(boolean ok, String msg) {
    if (!ok) throw new AssertionError(msg);
  }

  public static void run() {
    tankFrames();
    for(int tick=0;tick<3*SpectraReservoirRenderer.FRAMES;tick++){
      var seen=new java.util.HashSet<Integer>();
      for(var color:Optics.Color.values())if(color!=Optics.Color.WHITE){
        int frame=SpectraAnimation.frame(tick,0,color);
        check(seen.add(frame),"synchronized Spectra colors");
        check(frame==SpectraAnimation.frame(tick+3L*SpectraReservoirRenderer.FRAMES,0,color),"Spectra animation loop");
      }
    }
    BufferedImage atlas;
    try (var stream = ConduitChecks.class.getResourceAsStream("/assets/luminancy/textures/block/spectra_conduit.png")) {
      atlas = ImageIO.read(stream);
    } catch (IOException e) {
      throw new AssertionError(e);
    }
    int white = 0, black = 0, clear = 0;
    check(atlas.getWidth() == 32 && atlas.getHeight() == 32, "native conduit texture");
    for (int y = 0; y < 32; y++) for (int x = 0; x < 32; x++) {
      int argb = atlas.getRGB(x,y);
      if (argb == 0xffffffff) white++;
      else if (argb == 0xff101010) black++;
      else if ((argb >>> 24) == 0) clear++;
    }
    check(white == 112 && black == 216 && clear == 696, "conduit palette and transparency");
    int cases = 0;
    for (int faces = 0; faces < 64; faces++) {
      for (int pulls = faces; ; pulls = (pulls-1) & faces) {
        var mesh = ConduitMesh.get(faces, pulls);
        check(mesh.glass.size() == 4 * Integer.bitCount(pulls), "glass outside Pull");
        boolean[] occupied = new boolean[3 * 17 * 16 * 16];
        int[] counts = new int[3];
        for (var q : mesh.frame) {
          check(q.tint(0xffffff) == 0xffffff, "non-neutral base");
          for (var color : Optics.Color.values())
            check(q.tint(color.rgb) == (q.stripe() ? color.rgb : 0xffffff), "palette mismatch");
          raster(q, occupied, atlas, counts);
        }
        for (var q : mesh.glass) {
          check(q.b().point().distanceTo(q.a().point()) * q.d().point().distanceTo(q.a().point()) == 10,
              "Pull glass band must be one by ten");
          raster(q, occupied, null, null);
        }
        for (var q : mesh.contents) raster(q, occupied, null, null);
        check(counts[0] > 0 && counts[1] > 0 && counts[2] > 0, "missing rails, stripes or windows");
        if (pulls == 0 && (faces == 3 || faces == 12 || faces == 48))
          check(counts[0] == 176 && counts[1] == 112 && counts[2] == 96, "straight master or hidden end");
        for (var dir : Direction.values()) {
          int axis = dir.getAxis().ordinal(), depth = dir.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 16 : 0;
          boolean pull = (pulls & 1 << dir.ordinal()) != 0;
          for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) {
            int edge = Math.min(Math.min(x, 15-x), Math.min(y, 15-y));
            check(occupied[index(axis, depth, x, y)] == (pull && edge >= 3 && edge < 5), "end obstruction");
          }
        }
        var pipe=PipeMesh.get(faces,pulls);
        checkPipe(pipe, faces, pulls);
        checkRetraction(mesh,faces,3);
        checkRetraction(pipe,faces,4);
        cases++;
        if (pulls == 0) break;
      }
    }
    check(cases == 729, "missing connection states");
    checkPipe(PipeMesh.ITEM, 0, 0);
    System.out.println("Conduit and pipe checks passed: 64 face masks, 729 endpoint layouts, all Spectra assignments.");
  }

  private static void checkRetraction(ConduitMesh mesh,int mask,int radius){
    for(var dir:Direction.values()){
      if(ConduitMesh.has(mask,dir))continue;
      var axis=dir.getAxis();
      int sign=dir.getAxisDirection().getStep();
      for(var q:mesh.contents)for(var v:java.util.List.of(q.a(),q.b(),q.c(),q.d()))
        check((v.point().get(axis)-8)*sign<radius,"contents extend into a gap");
    }
  }

  private static void checkPipe(PipeMesh mesh, int faces, int pulls) {
    var centers = new java.util.HashSet<Vec3>();
    int stripes = 0, curved = 0;
    for (var group : java.util.List.of(mesh.frame, mesh.glass, mesh.contents)) for (var q : group) {
      Vec3 a = q.a().point(), b = q.b().point(), c = q.c().point(), d = q.d().point();
      check(b.subtract(a).cross(d.subtract(a)).dot(q.normal()) > 0, "pipe winding");
      check(Math.abs(q.normal().length()-1) < 1e-6, "invalid pipe normal");
      check(centers.add(a.add(b).add(c).add(d).scale(.25)), "duplicate pipe surface");
      if (q.stripe()) stripes++;
      if (Math.max(Math.max(Math.abs(q.normal().x), Math.abs(q.normal().y)), Math.abs(q.normal().z)) < .999) curved++;
      for (var v : java.util.List.of(a,b,c,d)) {
        check(v.x >= 0 && v.x <= 16 && v.y >= 0 && v.y <= 16 && v.z >= 0 && v.z <= 16, "pipe bounds");
        if (pulls == 0 && group == mesh.frame) {
          // A rounded square lies inside the two-pixel radius around its central four-pixel square.
          int axis = faces == 3 ? 1 : faces == 12 || mesh == PipeMesh.ITEM ? 2 : faces == 48 ? 0 : -1;
          if (axis >= 0) {
            double x = Math.max(0, Math.abs(v.get(Direction.Axis.values()[(axis+1)%3])-8)-2);
            double y = Math.max(0, Math.abs(v.get(Direction.Axis.values()[(axis+2)%3])-8)-2);
            check(x*x+y*y <= 4.00001, "square pipe corner");
          }
        }
      }
    }
    check(stripes > 0 && curved >= 16, "missing pipe stripes or rounds");
    check(mesh.glass.size() == 20*Integer.bitCount(pulls), "broken Pull glass band");
    for (Direction d : Direction.values()) {
      int contacts = 0;
      int depth = d.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 16 : 0;
      for (var q : mesh.frame) {
        if (q.a().point().get(d.getAxis()) == depth && q.b().point().get(d.getAxis()) == depth
            && q.c().point().get(d.getAxis()) == depth && q.d().point().get(d.getAxis()) == depth) {
          check(!q.stripe(), "tinted pipe end ring");
          contacts++;
        }
      }
      boolean fitting = (pulls & 1 << d.ordinal()) != 0;
      boolean itemEnd = mesh == PipeMesh.ITEM && d.getAxis() == Direction.Axis.Z;
      check(contacts == (fitting || itemEnd ? 20 : 0), "hidden pipe end or missing rim");
    }
  }

  private static void tankFrames() {
    tankFrame(TankFrame.BLACK,"tank_frame",16);
    tankFrame(TankFrame.GOLD,"spectra_tank_frame",32);
  }

  private static void tankFrame(TankFrame frame,String texture,int size) {
    BufferedImage tile;
    try (var in = ConduitChecks.class.getResourceAsStream("/assets/luminancy/textures/block/"+texture+".png")) {
      tile = ImageIO.read(in);
      check(tile.getWidth()==size && tile.getHeight()==size,"tank texture size");
      for (int y=0;y<size;y++) for (int x=0;x<size;x++)
        check((tile.getRGB(x,y)>>>24)==(x==0||x==size-1||y==0||y==size-1?255:0),"single texel tank rim");
    } catch (IOException e) { throw new AssertionError(e); }
    check(frame.faces(0).size()==6 && frame.faces(63).isEmpty(),"single and internal tank cubes");
    for (int links=0;links<64;links++) {
      boolean[][] occupied=new boolean[6][size*size];
      for (var q:frame.faces(links)) {
        var n=q.normal();
        var d=Direction.getNearest(n.x,n.y,n.z);
        check(!ConduitMesh.has(links,d),"frame on internal wall");
        double depth=q.a().point().get(d.getAxis());
        check(d==Direction.DOWN?depth>0 && depth<.035:depth==(d.getAxisDirection().getStep()>0?16:0),
            "base intersects support or changes tank bounds");
        var a=q.a().point();
        check(q.b().point().subtract(a).cross(q.d().point().subtract(a)).dot(n)>0,"frame winding");
        int axis=d.getAxis().ordinal();
        for (var v:java.util.List.of(q.a(),q.b(),q.c(),q.d())) {
          check(v.u()*16==v.point().get(Direction.Axis.values()[(axis+1)%3])
              && v.v()*16==v.point().get(Direction.Axis.values()[(axis+2)%3]),"stretched tank frame");
        }
        for(int y=(int)(q.a().v()*size);y<q.c().v()*size;y++)
          for(int x=(int)(q.a().u()*size);x<q.c().u()*size;x++){
            check(!occupied[d.ordinal()][y*size+x],"overlapping tank panels");
            occupied[d.ordinal()][y*size+x]=true;
          }
      }
      for(var d:Direction.values()){
        int u=(d.getAxis().ordinal()+1)%3,v=(u+1)%3;
        for(int y=0;y<size;y++)for(int x=0;x<size;x++){
          boolean edge=(x==0||x==size-1)&&!ConduitMesh.has(links,ConduitMesh.side(u,x>0))
              || (y==0||y==size-1)&&!ConduitMesh.has(links,ConduitMesh.side(v,y>0));
          boolean visible=occupied[d.ordinal()][y*size+x] && (tile.getRGB(x,y)>>>24)!=0;
          check(visible==(edge && !ConduitMesh.has(links,d)),"missing or extra tank edge");
        }
      }
      // With the diagonal present no patch is drawn. With the diagonal
      // missing, there must be exactly one new texel at each inside turn.
      for(var corner:frame.corners(links)){
        var q=corner.pixel();
        var n=q.normal();
        var d=Direction.getNearest(n.x,n.y,n.z);
        check(!ConduitMesh.has(links,d) && ConduitMesh.has(links,corner.x())
            && ConduitMesh.has(links,corner.y()),"invalid tank corner");
        int x=(int)(q.a().u()*size),y=(int)(q.a().v()*size);
        check((q.c().u()-q.a().u())*size==1 && (q.c().v()-q.a().v())*size==1
            && !occupied[d.ordinal()][y*size+x] && (tile.getRGB(x,y)>>>24)==255,"tank corner texel");
        occupied[d.ordinal()][y*size+x]=true;
      }
      for(var d:Direction.values())if(!ConduitMesh.has(links,d)){
        for(int pixel:new int[]{0,size-1,size*(size-1),size*size-1})
          check(occupied[d.ordinal()][pixel],"missing inside corner");
      }
    }
  }

  private static int index(int axis, int depth, int x, int y) {
    return ((axis * 17 + depth) * 16 + x) * 16 + y;
  }

  // Sample each model pixel at its center, before the world light and diffuse shading.
  private static void raster(ConduitMesh.Quad q, boolean[] occupied, BufferedImage atlas, int[] counts) {
    var a = q.a();
    var ab = q.b().point().subtract(a.point());
    var ad = q.d().point().subtract(a.point());
    check(ab.cross(ad).dot(q.normal()) > 0, "wrong winding");
    int axis = Direction.getNearest(q.normal().x, q.normal().y, q.normal().z).getAxis().ordinal();
    int width = (int)ab.length(), height = (int)ad.length();
    for (int j = 0; j < height; j++) for (int i = 0; i < width; i++) {
      double f = (i+.5)/width, g = (j+.5)/height;
      Vec3 p = a.point().add(ab.scale(f)).add(ad.scale(g));
      int key = index(axis, (int)p.get(Direction.Axis.values()[axis]),
          (int)p.get(Direction.Axis.values()[(axis+1)%3]), (int)p.get(Direction.Axis.values()[(axis+2)%3]));
      check(!occupied[key], "coplanar conduit surfaces");
      occupied[key] = true;
      if (atlas == null) continue;
      int u = (int)(a.u()+f*(q.b().u()-a.u())+g*(q.d().u()-a.u()));
      int v = (int)(a.v()+f*(q.b().v()-a.v())+g*(q.d().v()-a.v()));
      int pixel = atlas.getRGB(u, v);
      if (p.get(Direction.Axis.values()[axis]) == 5 || p.get(Direction.Axis.values()[axis]) == 11) {
        double x = p.get(Direction.Axis.values()[(axis+1)%3]), y = p.get(Direction.Axis.values()[(axis+2)%3]);
        if (x >= 7 && x < 9 && y >= 7 && y < 9) check((pixel >>> 24) == 0, "central window blocked");
      }
      check(q.stripe() == (pixel == 0xffffffff), "tint mask does not match white source texels");
      counts[pixel == 0xff101010 ? 0 : q.stripe() ? 1 : 2]++;
    }
  }
}

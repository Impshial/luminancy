package dev.luminancy.client.light;

import it.unimi.dsi.fastutil.ints.IntArrayFIFOQueue;
import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.phys.Vec3;

/** One carrier's flood is reused between frames while its source stays in the same voxel. */
final class LanternVolume {
  static final double RANGE=7.75;
  static final int RADIUS=8, SIDE=2*RADIUS+1;
  private static final int REACH=15, WIDTH=2*REACH+1, PLANE=WIDTH*WIDTH;
  private static final int[] STEP={-PLANE,PLANE,-WIDTH,WIDTH,-1,1};
  private final byte[] reach=new byte[WIDTH*PLANE];
  private final byte[] light=new byte[SIDE*SIDE*SIDE];
  private final IntArrayFIFOQueue queue=new IntArrayFIFOQueue();
  BlockPos cell;
  Vec3 position;
  boolean obstructorsChanged;
  private int level=15, rgb=LightSources.VIOLET;

  boolean style(ItemEmission emission){
    boolean changed=level!=emission.level()||rgb!=emission.rgb();
    if(level!=emission.level())position=null;
    level=emission.level();rgb=emission.rgb();
    return changed;
  }

  boolean move(Vec3 next){
    if(!obstructorsChanged&&next.equals(position))return false;
    var nextCell=BlockPos.containing(next);
    if(obstructorsChanged||!nextCell.equals(cell)){
      cell=nextCell;
      int sx=cell.getX()>>4,sy=cell.getY()>>4,sz=cell.getZ()>>4;
      var sections=new LightSection[27];
      for(int y=-1;y<=1;y++)for(int z=-1;z<=1;z++)for(int x=-1;x<=1;x++)
        sections[(y+1)*9+(z+1)*3+x+1]=ClientLighting.snapshot(SectionPos.asLong(sx+x,sy+y,sz+z));
      flood((x,y,z)->{
        var section=sections[((y>>4)-sy+1)*9+((z>>4)-sz+1)*3+(x>>4)-sx+1];
        return section==null?15:section.barrier==null?0:section.barrier[(y&15)*256+(z&15)*16+(x&15)];
      });
      obstructorsChanged=false;
    }
    illuminate(next);
    return true;
  }

  interface Barrier {int at(int x,int y,int z);}
  void flood(Barrier geometry){
    Arrays.fill(reach,(byte)0);
    int middle=(PLANE+WIDTH+1)*REACH;
    reach[middle]=REACH;queue.enqueue(middle);
    while(!queue.isEmpty()){
      int at=queue.dequeueInt(),level=reach[at];if(level<=1)continue;
      int x=cell.getX()+at%WIDTH-REACH,z=cell.getZ()+at/WIDTH%WIDTH-REACH,y=cell.getY()+at/PLANE-REACH;
      int from=geometry.at(x,y,z);
      for(int d=0;d<6;d++){
        int to=at+STEP[d];if(reach[to]>=level-1||(from&(16<<d))!=0)continue;
        int dest=geometry.at(x+(d==4?-1:d==5?1:0),y+(d==0?-1:d==1?1:0),z+(d==2?-1:d==3?1:0));
        int remaining=level-Math.max(1,dest&15);
        if((dest&(16<<(d^1)))==0&&remaining>reach[to]){reach[to]=(byte)remaining;queue.enqueue(to);}
      }
    }
  }
  void illuminate(Vec3 next){
    position=next;int out=0;
    for(int y=-RADIUS;y<=RADIUS;y++)for(int z=-RADIUS;z<=RADIUS;z++)for(int x=-RADIUS;x<=RADIUS;x++){
      int value=reach[(y+REACH)*PLANE+(z+REACH)*WIDTH+x+REACH];
      double distance=next.distanceToSqr(cell.getX()+x+.5,cell.getY()+y+.5,cell.getZ()+z+.5);
      double f=value==0||distance>=RANGE*RANGE?0:Math.min(1-Math.sqrt(distance)/RANGE,value/(double)REACH);
      light[out++]=(byte)Math.round(16*level*f);
    }
  }
  int sample(int x,int y,int z){
    x+=RADIUS-cell.getX();y+=RADIUS-cell.getY();z+=RADIUS-cell.getZ();
    return x<0||x>=SIDE||y<0||y>=SIDE||z<0||z>=SIDE?0:light[(y*SIDE+z)*SIDE+x]&255;
  }
  // Alpha stores brightness. RGB stores tint premultiplied by that brightness for interpolation.
  int blend(int prior,int x,int y,int z){
    int value=sample(x,y,z);
    if(value==0)return prior;
    int r=Math.max(prior>>16&255,(rgb>>16)*value/255);
    int g=Math.max(prior>>8&255,(rgb>>8&255)*value/255);
    int b=Math.max(prior&255,(rgb&255)*value/255);
    return Math.max(prior>>>24,value)<<24 | r<<16 | g<<8 | b;
  }
}

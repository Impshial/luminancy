package dev.luminancy.client.light;

import dev.luminancy.client.OpticalEffects;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.util.Mth;

/** Render-thread beam light. A section and its sampling border share one occluded light field. */
final class BeamLighting {
  static final int HALO=2, SIDE=16+2*HALO;
  private static final class Section {
    final Map<Object,LightSources.Moving> sources=new HashMap<>();
    LightField.Page page;
    boolean solved;
  }
  private static final Long2ObjectOpenHashMap<Section> sections=new Long2ObjectOpenHashMap<>();
  private static final Map<Object,LightSources.Moving> active=new HashMap<>();
  private static long revision=-1,tick=Long.MIN_VALUE;

  static void reset(){
    sections.clear();active.clear();revision=-1;tick=Long.MIN_VALUE;
  }

  static void frame(ClientLevel world){
    long nextRevision=OpticalEffects.beamRevision(),now=world.getGameTime();
    if(revision==nextRevision&&(active.isEmpty()||tick==now))return;
    var next=new HashMap<Object,LightSources.Moving>();
    OpticalEffects.beamLights(world,next);
    active.forEach((id,source)->{if(!source.equals(next.get(id)))index(id,source,false);});
    next.forEach((id,source)->{if(!source.equals(active.get(id)))index(id,source,true);});
    active.clear();active.putAll(next);revision=nextRevision;tick=now;
  }

  private static void index(Object id,LightSources.Moving source,boolean add){
    var a=source.start();var b=source.end();
    double reach=source.range()+HALO;
    for(int y=Mth.floor(Math.min(a.y,b.y)-reach)>>4;y<=Mth.floor(Math.max(a.y,b.y)+reach)>>4;y++)
      for(int z=Mth.floor(Math.min(a.z,b.z)-reach)>>4;z<=Mth.floor(Math.max(a.z,b.z)+reach)>>4;z++)
        for(int x=Mth.floor(Math.min(a.x,b.x)-reach)>>4;x<=Mth.floor(Math.max(a.x,b.x)+reach)>>4;x++){
          // Exclude distant sections inside the bounding rectangle of a long diagonal.
          if(source.distance(x*16+8,y*16+8,z*16+8)>source.range()+Math.sqrt(3)*(8+HALO))continue;
          long key=SectionPos.asLong(x,y,z);
          if(add){
            var section=sections.computeIfAbsent(key,k->new Section());
            section.sources.put(id,source);section.solved=false;
          }else{
            var section=sections.get(key);
            section.sources.remove(id);section.solved=false;
            if(section.sources.isEmpty())sections.remove(key);
          }
        }
  }

  static void geometryChanged(long key){
    if(sections.isEmpty())return;
    for(int y=-1;y<=1;y++)for(int z=-1;z<=1;z++)for(int x=-1;x<=1;x++){
      var section=sections.get(SectionPos.offset(key,x,y,z));
      if(section!=null)section.solved=false;
    }
  }

  static boolean active(){return !sections.isEmpty();}
  static boolean near(long key){return sections.containsKey(key);}
  static LightField.Page page(long key){
    var section=sections.get(key);if(section==null)return null;
    if(!section.solved){
      section.page=new LightField(key,ClientLighting.neighbors(key),HALO,false)
          .solve(new ArrayList<>(section.sources.values()));
      section.solved=true;
    }
    return section.page;
  }

  static int cell(BlockPos pos){
    return (((pos.getY()&15)+HALO)*SIDE+(pos.getZ()&15)+HALO)*SIDE+(pos.getX()&15)+HALO;
  }
}

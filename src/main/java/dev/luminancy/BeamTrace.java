package dev.luminancy;

import java.util.*;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.*;

public final class BeamTrace {
  public static final double CORE_RADIUS = .128;
  public static final double PURE_SPECTRA_RADIUS = CORE_RADIUS - 1.0 / 32;
  public record Segment(Vec3 from,Vec3 to,Map<Optics.Color,Integer> mix,boolean reflected){
    public Segment(Vec3 from,Vec3 to,Map<Optics.Color,Integer> mix){this(from,to,mix,false);}
    public double radius(){return mix.size()==1?PURE_SPECTRA_RADIUS:CORE_RADIUS;}
  }
  public record Preview(List<Segment> segments,BlockPos samplePlatform){
    static final Preview EMPTY=new Preview(List.of(),null);
  }
  private record Reflection(BlockPos mirror,double heading,long x,long z){}
  final List<Segment> segments=new ArrayList<>();
  final Set<Vec3> contacts=new HashSet<>();
  final Map<BlockPos,BeamState.Gain> gains=new LinkedHashMap<>();
  final Map<BlockPos,BlockState> terrain=new LinkedHashMap<>();
  final Map<BlockPos,BlockEntity> members=new LinkedHashMap<>();
  PlatformSample sample;
  private final Level world;
  private final boolean preview;
  private final Predicate<BlockPos> mayCollect;
  private static final double EPSILON=1e-8;
  private BeamTrace(OpticDevice source,boolean preview,double dir,Predicate<BlockPos> mayCollect){
    this.world=source.getLevel();this.preview=preview;this.mayCollect=mayCollect;
    member(source);var p=source.getBlockPos();
    Vec3 axis=BeamRouting.axis(dir);
    Vec3 start=center(p).add(axis.scale(.45));
    follow(p,start,dir,Map.of(),LuminaConfig.PREVIEW_RANGE.get()-.45*major(axis),0,new HashSet<>());
  }
  public static BeamTrace solve(OpticDevice d,boolean preview){return new BeamTrace(d,preview,d.heading(),p->!ExtractionCycles.locked(d.getLevel(),p));}
  static BeamTrace extraction(OpticDevice d,Predicate<BlockPos> mayCollect){return new BeamTrace(d,false,d.heading(),mayCollect);}
  static Preview preview(OpticDevice d,double heading,Predicate<BlockPos> mayCollect){
    var trace=new BeamTrace(d,true,heading,mayCollect);
    var platform=trace.sample;
    return new Preview(List.copyOf(trace.segments),platform!=null&&platform.stack().isEmpty()?platform.getBlockPos():null);
  }

  private boolean reserve(OpticDevice collector,Map<Optics.Color,Integer> mix){
    if(mix.size()!=1)return false;
    var input=mix.entrySet().iterator().next();
    var color=input.getKey();var contents=collector.contents();var pos=collector.getBlockPos();
    var prior=gains.get(pos);
    if(!contents.accepts(color)||prior!=null&&prior.color()!=color)return false;
    int capacity=SpectraEquipment.collectorCapacity(),reserved=prior==null?0:prior.amount();
    int accepted=Math.min(input.getValue(),capacity-contents.units()-reserved);
    if(accepted<=0||!mayCollect.test(pos))return false;
    gains.put(pos,new BeamState.Gain(color,contents.units(),reserved+accepted,capacity));
    return true;
  }
  private static Vec3 center(BlockPos p){return Vec3.atBottomCenterOf(p).add(0,.25,0);}
  private void member(BlockEntity e){members.put(e.getBlockPos(),e);}
  private LevelChunk loadedChunk(BlockPos pos) {
    return world.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
  }
  /** A level block lookup renews a temporary FULL ticket. An active beam must allow its chunks to unload. */
  boolean intact() {
    for (var member : members.entrySet()) {
      var chunk = loadedChunk(member.getKey());
      if (chunk == null || chunk.getBlockEntity(member.getKey()) != member.getValue()) return false;
    }
    for (var cell : terrain.entrySet()) {
      var chunk = loadedChunk(cell.getKey());
      if (chunk == null || chunk.getBlockState(cell.getKey()) != cell.getValue()) return false;
    }
    return true;
  }
  private void segment(Vec3 a,Vec3 b,Map<Optics.Color,Integer> mix){
    segment(a,b,mix,false);
  }
  private void segment(Vec3 a,Vec3 b,Map<Optics.Color,Integer> mix,boolean reflected){
    if(a.distanceToSqr(b)>EPSILON)segments.add(new Segment(a,b,preview?Map.of():mix,reflected));
  }
  private static double major(Vec3 axis){return Math.max(Math.abs(axis.x),Math.abs(axis.z));}
  private static double boundary(double origin,double delta,int cell){
    if(delta==0)return Double.POSITIVE_INFINITY;
    return ((delta>0?cell+1:cell)-origin)/delta;
  }
  // Only interact with the optical surface if the ray reaches it inside this cell.
  private static Vec3 contact(Vec3 start,Vec3 axis,BlockPos cell,OpticDevice device,double entry,double exit){
    Vec3 middle=center(cell), toCenter=middle.subtract(start);
    double distance=toCenter.dot(axis), radius=.25;
    if(device!=null){
      radius=.375;
      if(device.kind()==Optics.Kind.MIRROR){
        Vec3 normal=BeamRouting.axis(device.heading());
        double incidence=axis.dot(normal);
        if(Math.abs(incidence)>EPSILON)distance=toCenter.dot(normal)/incidence;
        else if(Math.abs(toCenter.dot(normal))>EPSILON)return null;
      }
    }
    if(distance<entry-EPSILON||distance>exit+EPSILON)return null;
    Vec3 point=start.add(axis.scale(distance));
    double offset=point.distanceToSqr(middle);
    if(offset>radius*radius)return null;
    return offset<1e-18?middle:point;
  }
  private void follow(BlockPos p,Vec3 start,double dir,Map<Optics.Color,Integer> mix,double range,int splits,Set<Reflection> reflections){
    if(range<=EPSILON||segments.size()>=255)return;
    Vec3 axis=BeamRouting.axis(dir);
    double limit=range/major(axis);
    Vec3 end=start.add(axis.scale(limit));
    int stepX=(int)Math.signum(axis.x), stepZ=(int)Math.signum(axis.z);
    // Advance through grid boundaries in ray order. At an exact corner only enter the diagonal cell.
    while(true){
      double tx=boundary(start.x,axis.x,p.getX()),tz=boundary(start.z,axis.z,p.getZ());
      double entry=Math.min(tx,tz);
      if(entry>=limit-EPSILON){segment(start,end,mix);return;}
      var next=p.offset(tx<=entry+EPSILON?stepX:0,0,tz<=entry+EPSILON?stepZ:0);
      double exit=Math.min(limit,Math.min(boundary(start.x,axis.x,next.getX()),boundary(start.z,axis.z,next.getZ())));
      p=next;
      var chunk=loadedChunk(next);
      if(chunk==null){segment(start,start.add(axis.scale(entry)),mix);return;}
      var state=chunk.getBlockState(next);terrain.put(next,state);
      if(chunk.getBlockEntity(next) instanceof OpticDevice d){
        Vec3 point=contact(start,axis,next,d,entry,exit);
        if(point==null || d.kind()==Optics.Kind.SPECTRA_COLLECTOR && !reserve(d,mix))continue;
        if(!preview)contacts.add(point);
        member(d);terrain.put(next.below(),chunk.getBlockState(next.below()));
        double remaining=range-start.distanceTo(point)*major(axis);
        double bounce=d.kind()==Optics.Kind.MIRROR?BeamRouting.reflect(dir,d.heading()):-1;
        segment(start,point,mix,bounce>=0);
        switch(d.kind()){
          case MIRROR -> {
            var visit=new Reflection(next,dir,Math.round(point.x*1e6),Math.round(point.z*1e6));
            if(bounce>=0&&reflections.add(visit))follow(next,point,bounce,mix,remaining,splits,reflections);
          }
          case SPLITTER -> {
            if(dir!=d.heading()||splits>=6||mix.isEmpty())return;
            var split=BeamRouting.split(mix,Optics.lens(d.parts.getStackInSlot(0)),d.dampened());
            if(!split.left().isEmpty())follow(next,point,(dir+14)%16,split.left(),remaining,splits+1,new HashSet<>());
            if(!split.right().isEmpty())follow(next,point,(dir+2)%16,split.right(),remaining,splits+1,new HashSet<>());
          }
          default -> {}
        }
        return;
      }else{
        boolean seekingSample=mix.isEmpty()&&sample==null;
        var platform=(seekingSample||preview)&&chunk.getBlockEntity(next.below()) instanceof PlatformSample s?s:null;
        // An overhead feeder can occupy the sample cell. Other obstructions still clip the beam.
        var hit=state.getCollisionShape(world,next).clip(start,end,next);
        Vec3 point=platform==null?null:contact(start,axis,next,null,entry,exit);
        if(point!=null&&(hit==null||platform.fedThrough(state))){
          var profile=seekingSample?platform.spectra():Map.<Optics.Color,Integer>of();
          if(preview&&seekingSample&&platform.stack().isEmpty()){
            var virtual=new EnumMap<Optics.Color,Integer>(Optics.Color.class);
            for(var c:Optics.Color.values())if(c!=Optics.Color.WHITE)virtual.put(c,1);profile=Map.copyOf(virtual);
          }
          if(!profile.isEmpty()){
            if(!preview)contacts.add(point);
            segment(start,point,mix);sample=platform;member(platform);
            follow(next,point,dir,profile,range-start.distanceTo(point)*major(axis),splits,new HashSet<>());
            return;
          }
          if(preview&&!platform.stack().isEmpty()){
            // A displayed item also interrupts the visible guide on an already-routed leg.
            segment(start,point,mix);
            follow(next,point,dir,mix,range-start.distanceTo(point)*major(axis),splits,reflections);
            return;
          }
        }
        if(hit!=null){segment(start,hit.getLocation(),mix);return;}
      }
    }
  }
}

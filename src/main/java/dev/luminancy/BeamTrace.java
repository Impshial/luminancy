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
  public record Segment(Vec3 from,Vec3 to,Map<Optics.Color,Integer> mix){}
  private record Visit(BlockPos at,int heading,Map<Optics.Color,Integer> mix){}
  final List<Segment> segments=new ArrayList<>();
  final Set<Vec3> contacts=new HashSet<>();
  final Map<BlockPos,BeamState.Gain> gains=new LinkedHashMap<>();
  final Map<BlockPos,BlockState> terrain=new LinkedHashMap<>();
  final Map<BlockPos,BlockEntity> members=new LinkedHashMap<>();
  PlatformSample sample;
  private final Level world;
  private final boolean preview;
  private final Predicate<BlockPos> mayCollect;
  private static final int[] X={0,1,1,1,0,-1,-1,-1},Z={-1,-1,0,1,1,1,0,-1};
  private BeamTrace(OpticDevice source,boolean preview,Predicate<BlockPos> mayCollect){
    this.world=source.getLevel();this.preview=preview;this.mayCollect=mayCollect;
    member(source);int dir=source.heading();var p=source.getBlockPos();
    Vec3 start=center(p).add(new Vec3(X[dir],0,Z[dir]).normalize().scale(.45));
    follow(p,start,dir,Map.of(),LuminaConfig.PREVIEW_RANGE.get(),0,new HashSet<>());
  }
  public static BeamTrace solve(OpticDevice d,boolean preview){return new BeamTrace(d,preview,p->!ExtractionCycles.locked(d.getLevel(),p));}
  static BeamTrace extraction(OpticDevice d,Predicate<BlockPos> mayCollect){return new BeamTrace(d,false,mayCollect);}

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
    if(a.distanceToSqr(b)>1e-8)segments.add(new Segment(a,b,preview?Map.of():mix));
  }
  private void follow(BlockPos p,Vec3 start,int dir,Map<Optics.Color,Integer> mix,int range,int splits,Set<Visit> visited){
    while(range-->0&&segments.size()<255){
      var next=p.offset(X[dir],0,Z[dir]);var end=center(next);var prev=center(p);
      var chunk=loadedChunk(next);
      if(chunk==null){segment(start,prev.lerp(end,.5),mix);return;}
      var state=chunk.getBlockState(next);terrain.put(next,state);
      if(chunk.getBlockEntity(next) instanceof OpticDevice d){
        if(d.kind()==Optics.Kind.SPECTRA_COLLECTOR && !reserve(d,mix)){
          p=next;
          continue;
        }
        if(!preview)contacts.add(end);
        member(d);terrain.put(next.below(),chunk.getBlockState(next.below()));
        segment(start,end,mix);if(!visited.add(new Visit(next,dir,mix)))return;
        switch(d.kind()){
          case MIRROR -> {
            dir=BeamRouting.reflect(dir,d.heading()*2);if(dir<0)return;start=end;
          }
          case SPLITTER -> {
            if(dir!=d.heading()||splits>=6||mix.isEmpty())return;
            var split=BeamRouting.split(mix,Optics.lens(d.parts.getStackInSlot(0)),d.dampened());
            if(!split.left().isEmpty())follow(next,end,(dir+7)%8,split.left(),range,splits+1,new HashSet<>(visited));
            if(!split.right().isEmpty())follow(next,end,(dir+1)%8,split.right(),range,splits+1,visited);
            return;
          }
          default -> {return;}
        }
      }else{
        var platform=mix.isEmpty()&&sample==null&&chunk.getBlockEntity(next.below()) instanceof PlatformSample s?s:null;
        // An overhead feeder can occupy the sample cell. Other obstructions still clip the beam.
        var hit=state.getCollisionShape(world,next).clip(prev,end.add(X[dir]*.5,0,Z[dir]*.5),next);
        if(platform!=null){
          var profile=SpectraProfiles.lookup(platform.stack());
          if(preview&&platform.stack().isEmpty()){
            var virtual=new EnumMap<Optics.Color,Integer>(Optics.Color.class);
            for(var c:Optics.Color.values())if(c!=Optics.Color.WHITE)virtual.put(c,1);profile=Map.copyOf(virtual);
          }
          if(!profile.isEmpty()&&(hit==null||platform.fedThrough(state))){
            if(!preview)contacts.add(end);
            segment(start,end,mix);sample=platform;member(platform);mix=profile;start=end;hit=null;
          }
        }
        if(hit!=null){segment(start,hit.getLocation(),mix);return;}
      }
      p=next;
    }
    segment(start,center(p),mix);
  }
}

package dev.luminancy.client;

import java.util.*;
import com.mojang.blaze3d.vertex.*;
import dev.luminancy.*;
import dev.luminancy.client.light.LightSources;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.*;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID,value=Dist.CLIENT)
public final class OpticalEffects {
  private static final Map<UUID,BeamState> cycles=new HashMap<>();
  record Afterglow(BeamState beam,long ended){}
  private static final Map<BlockPos,Afterglow> impacts=new HashMap<>();
  static final int IMPACT_DELAY=4,IMPACT_TICKS=10;
  private static final float BEAM_GAIN=1.44f;
  private static final Map<UUID,SimpleSoundInstance> sounds=new HashMap<>();
  private static final Set<BlockEntity> stores=Collections.newSetFromMap(new WeakHashMap<>());
  public static void track(BlockEntity be){stores.add(be);}
  public static void receive(BeamState s){
    var mc=Minecraft.getInstance();if(mc.level==null)return;
    if(s.segments().isEmpty()){
      s.gains().forEach((p,g)->{if(mc.level.getBlockEntity(p) instanceof OpticDevice d)
        d.setContents(new SpectraContents(g.color(),g.initial()+Math.min(g.amount(),Math.max(0,SpectraEquipment.collectorCapacity()-g.initial()))));});
      var previous=cycles.remove(s.id());
      if(previous!=null)impacts.put(previous.sampleAt(),new Afterglow(previous,mc.level.getGameTime()));
      var sound=sounds.remove(s.id());if(sound!=null)mc.getSoundManager().stop(sound);return;
    }
    if(cycles.putIfAbsent(s.id(),s)!=null)return;
    impacts.remove(s.sampleAt());
    if(s.attack()){
      var sound=new SimpleSoundInstance(SpectraEquipment.BEAM.get(),SoundSource.BLOCKS,.585f,1,RandomSource.create(),s.origin());
      sounds.put(s.id(),sound);mc.getSoundManager().play(sound);
    }
  }
  @SubscribeEvent public static void leave(LevelEvent.Unload e){
    if(e.getLevel() instanceof ClientLevel){var manager=Minecraft.getInstance().getSoundManager();sounds.values().forEach(manager::stop);sounds.clear();cycles.clear();impacts.clear();stores.clear();}
  }
  public static BeamState collecting(BlockPos pos){for(var s:cycles.values())if(s.gains().containsKey(pos))return s;return null;}
  public static BeamState sampleCycle(BlockPos pos) {
    for(var cycle:cycles.values())if(cycle.sampleAt().equals(pos))return cycle;
    return null;
  }
  @SubscribeEvent public static void expire(net.minecraftforge.event.TickEvent.ClientTickEvent e){
    var world=Minecraft.getInstance().level;
    if(e.phase==net.minecraftforge.event.TickEvent.Phase.END&&world!=null)
      impacts.values().removeIf(hit->world.getGameTime()-hit.ended()>=IMPACT_DELAY+IMPACT_TICKS);
  }
  static Afterglow impact(PlatformSample platform){
    // A feeder may have loaded the next sample while the previous one is still dissolving.
    return impacts.get(platform.getBlockPos());
  }
  public static double fraction(BeamState s,long now,float partial){return Mth.clamp((now-s.start()+partial)/BeamState.DURATION,0,1);}
  private record BeamLight(UUID id,int index){}
  public static void lights(ClientLevel w,Map<Object,LightSources.Moving> lights){
    for(var cycle:cycles.values()){
      var sample=Vec3.atBottomCenterOf(cycle.sampleAt()).add(0,1.25,0);
      int pulse=(int)Math.round(7+Math.sin((w.getGameTime()-cycle.start())*.31));
      lights.put(new BeamLight(cycle.id(),-1),LightSources.Moving.point(sample,0xffffff,3,pulse*SampleImpact.SHINE_GAIN));
      int i=0;for(var segment:cycle.segments()){
        double units=0,r=0,g=0,b=0;
        for(var e:segment.mix().entrySet()){int rgb=e.getKey().rgb;double n=e.getValue();units+=n;r+=(rgb>>16)*n;g+=(rgb>>8&255)*n;b+=(rgb&255)*n;}
        int rgb=units==0?0xffffff:((int)(r/units)<<16)|((int)(g/units)<<8)|(int)(b/units);
        var end=net.minecraft.core.BlockPos.containing(segment.to());
        if(w.getBlockEntity(end) instanceof OpticDevice receiver && receiver.kind()==Optics.Kind.SPECTRA_COLLECTOR) {
          var contact=segment.to().subtract(segment.to().subtract(segment.from()).normalize().scale(.18));
          lights.put(new BeamLight(cycle.id(),-2-i),LightSources.Moving.point(contact,rgb,3.75,11*BEAM_GAIN));
        }
        lights.put(new BeamLight(cycle.id(),i++),new LightSources.Moving(segment.from(),segment.to(),rgb,3.25,6*BEAM_GAIN));
      }
    }
    stores.removeIf(e->e.isRemoved()||e.getLevel()!=w);
    for(var e:stores){
      var p=e.getBlockPos();SpectraContents contents;double amount;int cap;
      if(e instanceof OpticDevice d){
        if(d.kind()!=Optics.Kind.SPECTRA_COLLECTOR)continue;
        contents=d.contents();cap=SpectraEquipment.collectorCapacity();amount=contents.units();
        var s=collecting(p);if(s!=null){var gain=s.gains().get(p);contents=new SpectraContents(gain.color(),1);amount=gain.initial()+gain.amount()*fraction(s,w.getGameTime(),0);}
      }else if(e instanceof SpectraReservoirBlockEntity d){contents=d.contents();cap=LuminaConfig.RESERVOIR_SU.get();amount=contents.units();}
      else continue;
      if(contents.color()!=null&&amount>0){int band=Math.min(4,1+(int)(amount/cap*4));
        lights.put(p,LightSources.Moving.point(Vec3.atCenterOf(p),contents.color().rgb,2+band*.5,2+band));}
    }
    RitualView.lights(w,lights);
  }
  @SubscribeEvent public static void render(RenderLevelStageEvent e){
    if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS||cycles.isEmpty())return;
    var mc=Minecraft.getInstance();if(mc.level==null)return;
    var eye=e.getCamera().getPosition();var out=mc.renderBuffers().bufferSource();var pose=e.getPoseStack();
    for(var s:cycles.values())for(var b:s.segments())if(e.getFrustum().isVisible(new AABB(b.from(),b.to()).inflate(.22)))
      draw(b,pose,out,eye,mc.level.getGameTime()-s.start()+e.getPartialTick(),false);
    out.endBatch(RenderType.debugQuads());
  }
  private static final int SIDES = 24;
  private static final double[] COS = new double[SIDES], SIN = new double[SIDES];
  static {
    for (int i=0;i<SIDES;i++) { COS[i]=Math.cos(i*2*Math.PI/SIDES); SIN[i]=Math.sin(i*2*Math.PI/SIDES); }
  }
  public static void draw(BeamTrace.Segment ray, PoseStack pose, MultiBufferSource buffers, Vec3 origin, double time, boolean ghost) {
    Vec3 start=ray.from().subtract(origin), delta=ray.to().subtract(ray.from());
    double length=delta.length();
    if(length<.001)return;
    Vec3 axis=delta.scale(1/length), side=new Vec3(-axis.z,0,axis.x);
    var colors=ray.mix().isEmpty()?List.of(Optics.Color.WHITE):ray.mix().keySet().stream().sorted().toList();
    var out=buffers.getBuffer(RenderType.debugQuads());
    var matrix=pose.last().pose();
    int steps=colors.size()==1?1:Math.max(1,(int)Math.ceil(length*4));
    // Rotate color bands on a common circular shell. All colors share one centerline.
    for(int step=0;step<steps;step++){
      double t0=step/(double)steps,t1=(step+1)/(double)steps;
      Vec3 a=start.add(delta.scale(t0)),b=start.add(delta.scale(t1));
      double twist0=colors.size()==1?0:t0*length*2-time*.13,twist1=colors.size()==1?0:t1*length*2-time*.13;
      for(int i=0;i<SIDES;i++){
        int next=(i+1)%SIDES, rgb=colors.get(i*colors.size()/SIDES).rgb;
        Vec3 p=radial(side,i,twist0),q=radial(side,next,twist0),u=radial(side,i,twist1),v=radial(side,next,twist1);
        // A fixed world-space highlight makes curvature readable head-on and side-on.
        int lit=surface(rgb,(p.y+q.y)*.5);
        if(!ghost){lit=brighten(lit);rgb=brighten(rgb);}
        shell(out,matrix,a,b,p,q,u,v,BeamTrace.CORE_RADIUS,lit,ghost?92:255);
        if(!ghost)shell(out,matrix,a,b,p,q,u,v,.157,rgb,Math.round(29*BEAM_GAIN));
        if(step==0)cap(out,matrix,a,q,p,rgb,ghost?92:255);
        if(step==steps-1)cap(out,matrix,b,u,v,rgb,ghost?92:255);
      }
    }
    if(!ghost)crackle(out,matrix,ray,start,axis,side,length,time,colors);
  }
  private static final double[] ARC_HEIGHT={0,.044,.023,.073,.031,0};
  private static final double[] ARC_TURN={0,.24,-.17,.11,-.19,0};

  private static void crackle(VertexConsumer out,org.joml.Matrix4f matrix,BeamTrace.Segment ray,
                              Vec3 start,Vec3 axis,Vec3 side,double length,double ticks,List<Optics.Color> colors){
    int spans=Mth.clamp((int)Math.ceil(length/3.0),1,3);
    double span=length/spans, width=Math.min(.7,span*.58);
    long seed=31L*ray.from().hashCode()+ray.to().hashCode();
    for(int i=0;i<spans;i++){
      double clock=ticks+Math.floorMod(seed+i*7,17);
      long interval=(long)Math.floor(clock/17);
      double age=clock-interval*17;
      if(age>=4)continue;
      // Keep the shape stable for the lifetime of a spark and independent of the camera.
      long bits=Mth.getSeed((int)seed+i,(int)interval,(int)(seed>>>32));
      double offset=((bits>>>8)&255)/255.0*(span-width);
      double angle=((bits>>>16)&255)*Math.PI/128;
      double pulse=Math.sin(Math.PI*age/4);
      int color=colors.get(Math.floorMod(bits,colors.size())).rgb;
      int tint=net.minecraft.util.FastColor.ARGB32.lerp(.65f,color,0xeef5ff);
      int alpha=(int)(175*BEAM_GAIN*pulse);
      Vec3 base=start.add(axis.scale(i*span+offset));
      Vec3 previous=null,previousEdge=null;
      for(int j=0;j<ARC_HEIGHT.length;j++){
        double bend=angle+ARC_TURN[j],cos=Math.cos(bend),sin=Math.sin(bend);
        double radius=.13+ARC_HEIGHT[j]*(.65+.35*pulse);
        Vec3 point=base.add(axis.scale(width*j/(ARC_HEIGHT.length-1)))
            .add(side.scale(cos*radius)).add(0,sin*radius,0);
        Vec3 edge=side.scale(-sin*.009).add(0,cos*.009,0);
        if(previous!=null){
          vertex(out,matrix,previous.subtract(previousEdge),tint,alpha);
          vertex(out,matrix,point.subtract(edge),tint,alpha);
          vertex(out,matrix,point.add(edge),tint,alpha);
          vertex(out,matrix,previous.add(previousEdge),tint,alpha);
        }
        previous=point;previousEdge=edge;
      }
    }
  }
  static int brighten(int rgb){
    int result=0;
    for(int shift=0;shift<=16;shift+=8)result|=Math.min(255,Math.round((rgb>>shift&255)*BEAM_GAIN))<<shift;
    return result;
  }
  private static int surface(int rgb,double up){
    double shade=.79+.21*(up+1)/2;
    double highlight=.32*Math.pow(Math.max(0,up),5);
    int result=0;
    for(int shift=0;shift<=16;shift+=8){
      double base=(rgb>>shift&255)*shade;
      result|=(int)(base+(255-base)*highlight)<<shift;
    }
    return result;
  }
  private static Vec3 radial(Vec3 side,int i,double phase){
    double c=Math.cos(phase),s=Math.sin(phase);
    return side.scale(COS[i]*c-SIN[i]*s).add(0,SIN[i]*c+COS[i]*s,0);
  }
  private static void shell(VertexConsumer out,org.joml.Matrix4f m,Vec3 a,Vec3 b,Vec3 p,Vec3 q,Vec3 u,Vec3 v,double radius,int rgb,int alpha){
    vertex(out,m,a.add(p.scale(radius)),rgb,alpha);vertex(out,m,b.add(u.scale(radius)),rgb,alpha);
    vertex(out,m,b.add(v.scale(radius)),rgb,alpha);vertex(out,m,a.add(q.scale(radius)),rgb,alpha);
  }
  private static void cap(VertexConsumer out,org.joml.Matrix4f m,Vec3 center,Vec3 a,Vec3 b,int rgb,int alpha){
    vertex(out,m,center,rgb,alpha);vertex(out,m,center.add(a.scale(BeamTrace.CORE_RADIUS)),rgb,alpha);
    vertex(out,m,center.add(b.scale(BeamTrace.CORE_RADIUS)),rgb,alpha);vertex(out,m,center,rgb,alpha);
  }
  private static void vertex(VertexConsumer out,org.joml.Matrix4f m,Vec3 p,int rgb,int alpha){
    out.vertex(m,(float)p.x,(float)p.y,(float)p.z).color(rgb>>16,rgb>>8&255,rgb&255,alpha).endVertex();
  }
}

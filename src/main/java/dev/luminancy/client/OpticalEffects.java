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
  record Afterglow(BeamState beam,long ended){
    double erosion(double time){return Mth.clamp((time-ended-IMPACT_DELAY)/IMPACT_TICKS,0,1);}
  }
  private static final Map<BlockPos,Afterglow> impacts=new HashMap<>();
  static final int IMPACT_DELAY=4,IMPACT_TICKS=10;
  private static final float BEAM_GAIN=1.44f;
  private static final double SAMPLE_LIGHT_GAIN=1.50;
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
      lights.put(new BeamLight(cycle.id(),-1),LightSources.Moving.point(sample,0xffffff,3,pulse*SAMPLE_LIGHT_GAIN));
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
    if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || cycles.isEmpty()&&impacts.isEmpty())return;
    var mc=Minecraft.getInstance();if(mc.level==null)return;
    var eye=e.getCamera().getPosition();var out=mc.renderBuffers().bufferSource();var pose=e.getPoseStack();
    double now=mc.level.getGameTime()+(double)e.getPartialTick();
    for(var cycle:cycles.values())for(var ray:cycle.segments())if(e.getFrustum().isVisible(new AABB(ray.from(),ray.to()).inflate(.27)))
      draw(ray,pose,out,eye,now-cycle.start(),false);
    out.endBatch(SpectraBeamMaterial.TYPE);
    out.endBatch(RenderType.debugQuads());
    // Draw flares after the opaque samples and beams, so their transparent fringes cannot mask either.
    for(var cycle:cycles.values())renderFlare(e,cycle,eye,now,1,out);
    for(var hit:impacts.values())renderFlare(e,hit.beam(),eye,now,1-hit.erosion(now),out);
    out.endBatch(RenderType.debugQuads());
  }
  private static void renderFlare(RenderLevelStageEvent e,BeamState cycle,Vec3 eye,double time,double remaining,MultiBufferSource out){
    if(remaining<=0)return;
    Vec3 center=Vec3.atBottomCenterOf(cycle.sampleAt()).add(0,1.25,0);
    if(e.getFrustum().isVisible(new AABB(center,center).inflate(.8)))
      SampleFlare.render(cycle,center.subtract(eye),time,remaining,e.getPoseStack(),out);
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
    var matrix=pose.last().pose();
    if(ghost){
      var out=buffers.getBuffer(RenderType.debugQuads());
      Vec3 end=start.add(delta);
      for(int i=0;i<SIDES;i++){
        int next=(i+1)%SIDES;
        Vec3 p=side.scale(COS[i]).add(0,SIN[i],0), q=side.scale(COS[next]).add(0,SIN[next],0);
        shell(out,matrix,start,end,p,q,BeamTrace.CORE_RADIUS,surface(0xffffff,(p.y+q.y)*.5),92);
        cap(out,matrix,start,q,p,0xffffff,92);
        cap(out,matrix,end,p,q,0xffffff,92);
      }
      return;
    }
    long seed=31L*ray.from().hashCode()+ray.to().hashCode();
    var material=buffers.getBuffer(SpectraBeamMaterial.TYPE);
    double nearest=start.add(axis.scale(Mth.clamp(-start.dot(axis),0,length))).length();
    boolean single=colors.size()==1;
    int density=single?4:nearest<10?12:nearest<24?8:5;
    int steps=Math.max(3,(int)Math.ceil(length*density));
    for(int i=0;i<colors.size();i++){
      var strand=new Strand(i,colors,seed);
      int frame=SpectraReservoirRenderer.frame((long)Math.floor(time),seed+colors.get(i).ordinal()*23L);
      drawStrand(material,matrix,start,axis,side,length,time,strand,colors.get(i).rgb,frame,steps);
    }
    var sparks=buffers.getBuffer(RenderType.debugQuads());
    crackle(sparks,matrix,seed,start,axis,side,length,time,colors);
  }

  private record Strand(double angle, double motion, double radius, boolean single) {
    Strand(int index,List<Optics.Color> colors,long seed){
      this(index*2*Math.PI/colors.size()+Math.floorMod(seed,997)*.013,
          colors.get(index).ordinal()*4.19+Math.floorMod(seed,431)*.041,
          colors.size()==1?BeamTrace.CORE_RADIUS:.061/Math.sqrt(colors.size()),colors.size()==1);
    }

    Vec3 center(Vec3 start,Vec3 axis,Vec3 side,double distance,double length,double time){
      double edge=Mth.clamp(Math.min(distance,length-distance)/.4,0,1);
      double envelope=edge*edge*(3-2*edge);
      double across,up;
      if(single){
        // A broad, slow coil in a full-width beam. Arrivals still meet the device on center.
        double turn=angle+distance*1.15-time*.061+.2*Math.sin(distance*.82+time*.037+motion);
        across=.052*Math.cos(turn);
        up=.052*Math.sin(turn);
      }else{
        double turn=angle+distance*3.8-time*.23
            +.94*Math.sin(distance*2.1-time*.17+motion)+.48*Math.sin(distance*4.6+time*.13+motion);
        double orbit=.076+.029*Math.sin(distance*3.3+time*.19+motion);
        across=orbit*Math.cos(turn)+.015*Math.sin(distance*5.3-time*.22+motion);
        up=orbit*Math.sin(turn)+.015*Math.sin(distance*4.9+time*.21+motion);
      }
      return start.add(axis.scale(distance)).add(side.scale(across*envelope)).add(0,up*envelope,0);
    }
  }

  private record Ring(Vec3 center,double radius,double u,double sinRoll,double cosRoll){
    static Ring at(Strand strand,Vec3 start,Vec3 axis,Vec3 side,double distance,double length,double time){
      double taper=strand.single?1:Mth.clamp(Math.min(distance,length-distance)/.13,0,1);
      double roll=strand.angle+distance*(strand.single?1.4:3.6)-time*(strand.single?.075:.17);
      double u=distance*(strand.single?.76:1.5)-time*(strand.single?.025:.045);
      return new Ring(strand.center(start,axis,side,distance,length,time),strand.radius*taper,u,Math.sin(roll),Math.cos(roll));
    }
  }

  private static void drawStrand(VertexConsumer out,org.joml.Matrix4f matrix,Vec3 start,Vec3 axis,Vec3 side,
                                 double length,double time,Strand strand,int color,int frame,int steps){
    int faces=strand.single?12:6, stride=SIDES/faces;
    int[] shades=new int[faces];
    for(int i=0;i<faces;i++)shades[i]=brighten(surface(color,(SIN[i*stride]+SIN[(i+1)*stride%SIDES])*.5));
    int glow=brighten(color);
    Ring previous=Ring.at(strand,start,axis,side,0,length,time);
    for(int step=1;step<=steps;step++){
      Ring current=Ring.at(strand,start,axis,side,length*step/steps,length,time);
      for(int face=0;face<faces;face++){
        int i=face*stride, j=i+stride;
        strandFace(out,matrix,previous,current,side,frame,i,j,1,shades[face],255);
        strandFace(out,matrix,previous,current,side,frame,i,j,1.23,glow,Math.round(29*BEAM_GAIN));
        if(strand.single && step==1)endFace(out,matrix,previous,side,frame,i,j,glow);
        if(strand.single && step==steps)endFace(out,matrix,current,side,frame,j,i,glow);
      }
      previous=current;
    }
  }

  private static void strandFace(VertexConsumer out,org.joml.Matrix4f matrix,Ring a,Ring b,Vec3 side,int frame,
                                 int i,int j,double scale,int rgb,int alpha){
    strandVertex(out,matrix,a,side,frame,i,scale,rgb,alpha);strandVertex(out,matrix,b,side,frame,i,scale,rgb,alpha);
    strandVertex(out,matrix,b,side,frame,j,scale,rgb,alpha);strandVertex(out,matrix,a,side,frame,j,scale,rgb,alpha);
  }
  private static void endFace(VertexConsumer out,org.joml.Matrix4f matrix,Ring ring,Vec3 side,int frame,int i,int j,int rgb){
    strandVertex(out,matrix,ring,side,frame,i,0,rgb,255);strandVertex(out,matrix,ring,side,frame,i,1,rgb,255);
    strandVertex(out,matrix,ring,side,frame,j,1,rgb,255);strandVertex(out,matrix,ring,side,frame,j,0,rgb,255);
  }
  private static void strandVertex(VertexConsumer out,org.joml.Matrix4f matrix,Ring ring,Vec3 side,int frame,
                                   int edge,double scale,int rgb,int alpha){
    int i=edge%SIDES;
    double across=ring.radius*scale*COS[i], y=ring.radius*scale*SIN[i];
    // U repeats along the ray. Roll the sample around the tube, staying inside a single 16x16 frame.
    float u=(float)(ring.u+edge/(double)SIDES);
    float v=(float)((frame+.5+.46875*(SIN[i]*ring.cosRoll+COS[i]*ring.sinRoll))/SpectraReservoirRenderer.FRAMES);
    var p=ring.center;
    out.vertex(matrix,(float)(p.x+side.x*across),(float)(p.y+y),(float)(p.z+side.z*across))
        .color(rgb>>16,rgb>>8&255,rgb&255,alpha).uv(u,v)
        .overlayCoords(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
        .normal((float)(side.x*COS[i]),(float)SIN[i],(float)(side.z*COS[i])).endVertex();
  }
  private static final double[] ARC_HEIGHT={0,.044,.023,.073,.031,0};
  private static final double[] ARC_TURN={0,.24,-.17,.11,-.19,0};

  private static void crackle(VertexConsumer out,org.joml.Matrix4f matrix,long seed,
                              Vec3 start,Vec3 axis,Vec3 side,double length,double ticks,List<Optics.Color> colors){
    int spans=Mth.clamp((int)Math.ceil(length/3.0),1,3);
    double span=length/spans, width=Math.min(.7,span*.58);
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
      int index=Math.floorMod(bits,colors.size());
      Strand strand=new Strand(index,colors,seed);
      int color=colors.get(index).rgb;
      int tint=net.minecraft.util.FastColor.ARGB32.lerp(.65f,color,0xeef5ff);
      int alpha=(int)(175*BEAM_GAIN*pulse);
      double along=i*span+offset;
      Vec3 previous=null,previousEdge=null;
      for(int j=0;j<ARC_HEIGHT.length;j++){
        double bend=angle+ARC_TURN[j],cos=Math.cos(bend),sin=Math.sin(bend);
        double distance=along+width*j/(ARC_HEIGHT.length-1);
        Vec3 center=strand.center(start,axis,side,distance,length,ticks);
        double radius=strand.radius+ARC_HEIGHT[j]*(.65+.35*pulse);
        Vec3 point=center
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
  private static void shell(VertexConsumer out,org.joml.Matrix4f m,Vec3 a,Vec3 b,Vec3 p,Vec3 q,double radius,int rgb,int alpha){
    Vec3 first=p.scale(radius), next=q.scale(radius);
    vertex(out,m,a.add(first),rgb,alpha);vertex(out,m,b.add(first),rgb,alpha);
    vertex(out,m,b.add(next),rgb,alpha);vertex(out,m,a.add(next),rgb,alpha);
  }
  private static void cap(VertexConsumer out,org.joml.Matrix4f m,Vec3 center,Vec3 a,Vec3 b,int rgb,int alpha){
    vertex(out,m,center,rgb,alpha);vertex(out,m,center.add(a.scale(BeamTrace.CORE_RADIUS)),rgb,alpha);
    vertex(out,m,center.add(b.scale(BeamTrace.CORE_RADIUS)),rgb,alpha);vertex(out,m,center,rgb,alpha);
  }
  private static void vertex(VertexConsumer out,org.joml.Matrix4f m,Vec3 p,int rgb,int alpha){
    out.vertex(m,(float)p.x,(float)p.y,(float)p.z).color(rgb>>16,rgb>>8&255,rgb&255,alpha).endVertex();
  }
}

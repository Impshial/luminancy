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
import net.minecraft.sounds.SoundEvent;
import net.minecraft.Util;
import net.minecraft.core.particles.DustParticleOptions;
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
  private record Active(BeamState state,List<BeamLeg> path) {}
  private static final Map<UUID,Active> cycles=new HashMap<>();
  private static final Set<OpticDevice> previews=Collections.newSetFromMap(new WeakHashMap<>());
  private static long beamRevision;
  public static long beamRevision(){return beamRevision;}
  record Afterglow(BeamState beam,long ended){
    double erosion(double time){return Mth.clamp((time-ended-IMPACT_DELAY)/IMPACT_TICKS,0,1);}
  }
  private static final Map<BlockPos,Afterglow> impacts=new HashMap<>();
  static final int IMPACT_DELAY=4,IMPACT_TICKS=10;
  private static final int FULL_LIGHT_LEVEL=15;
  private static final double STRAND_MOTION_RATE=.55;
  private static final Map<UUID,SimpleSoundInstance> sounds=new HashMap<>();
  private record Flash(BeamFlash message,List<BeamLeg> path,long started,SimpleSoundInstance opening) {}
  private static final Map<UUID,Flash> flashes=new HashMap<>();
  private static final Set<SimpleSoundInstance> finishing=new HashSet<>();
  static boolean flashVisible(long started,long now){return now-started<500;}
  private static SimpleSoundInstance play(SoundEvent event,BlockPos origin){
    var sound=new SimpleSoundInstance(event,SoundSource.BLOCKS,.585f,1,RandomSource.create(),origin);
    Minecraft.getInstance().getSoundManager().play(sound);
    return sound;
  }
  public static void flash(BeamFlash message){
    var world=Minecraft.getInstance().level;
    if(world==null||!world.dimension().location().equals(message.dimension())||flashes.containsKey(message.id()))return;
    var path=BeamLeg.path(message.segments(),message.sampleAt(),Map.of());
    var opening=play(SpectraEquipment.BEAM.get(),message.origin());
    flashes.put(message.id(),new Flash(message,path,Util.getMillis(),opening));
    beamRevision++;
  }

  @SubscribeEvent public static void frame(net.minecraftforge.event.TickEvent.RenderTickEvent event){
    if(event.phase==net.minecraftforge.event.TickEvent.Phase.START){
      expireFlashes();
    }
  }
  private static void expireFlashes(){
    var mc=Minecraft.getInstance();
    if(mc.level==null||flashes.isEmpty())return;
    long now=Util.getMillis();
    for(var iter=flashes.values().iterator();iter.hasNext();){
      var flash=iter.next();
      if(flashVisible(flash.started,now))continue;
      iter.remove();
      beamRevision++;
      mc.getSoundManager().stop(flash.opening);
      finishing.add(play(SpectraEquipment.SHUTDOWN.get(),flash.message.origin()));
      for(var point:flash.message.sparks()){
        var random=mc.level.random;
        for(int i=0;i<12;i++){
          double dx=random.nextGaussian()*.065,dy=random.nextGaussian()*.065,dz=random.nextGaussian()*.065;
          mc.level.addParticle(DustParticleOptions.REDSTONE,point.x+dx,point.y+dy,point.z+dz,dx,dy,dz);
        }
      }
    }
  }
  private static final Set<BlockEntity> stores=Collections.newSetFromMap(new WeakHashMap<>());
  public static void track(BlockEntity be){
    stores.add(be);
    if(be instanceof OpticDevice device){
      if(device.simulating()&&!device.beams().isEmpty())previews.add(device);
      else previews.remove(device);
    }
  }
  public static void receive(BeamState s){
    var mc=Minecraft.getInstance();if(mc.level==null)return;
    if(s.segments().isEmpty()){
      s.gains().forEach((p,g)->{if(mc.level.getBlockEntity(p) instanceof OpticDevice d)
        d.setContents(new SpectraContents(g.color(),g.initial()+Math.min(g.amount(),Math.max(0,SpectraEquipment.collectorCapacity()-g.initial()))));});
      var previous=cycles.remove(s.id());
      if(previous!=null){
        beamRevision++;
        impacts.put(previous.state.sampleAt(),new Afterglow(previous.state,mc.level.getGameTime()));
      }
      var sound=sounds.remove(s.id());
      if(sound!=null){if(s.completed())finishing.add(sound);else mc.getSoundManager().stop(sound);}
      return;
    }
    if(cycles.containsKey(s.id()))return;
    cycles.put(s.id(),new Active(s,BeamLeg.path(s)));
    beamRevision++;
    impacts.remove(s.sampleAt());
    if(s.attack()){
      sounds.put(s.id(),play(SpectraEquipment.BEAM.get(),s.origin()));
    }
  }
  @SubscribeEvent public static void leave(LevelEvent.Unload e){
    if(e.getLevel() instanceof ClientLevel){
      var manager=Minecraft.getInstance().getSoundManager();
      sounds.values().forEach(manager::stop);
      flashes.values().forEach(f->manager.stop(f.opening));
      finishing.forEach(manager::stop);
      sounds.clear();flashes.clear();finishing.clear();cycles.clear();impacts.clear();stores.clear();previews.clear();
      beamRevision++;
    }
  }
  public static BeamState collecting(BlockPos pos){
    for(var active:cycles.values())if(active.state.gains().containsKey(pos))return active.state;
    return null;
  }
  public record CollectorFill(Optics.Color color,double units,int capacity) {
    public net.minecraft.network.chat.Component label(){return SpectraContents.label(color,(int)units,capacity);}
  }
  public static CollectorFill collectorFill(OpticDevice device,float partial){
    var cycle=collecting(device.getBlockPos());
    if(cycle==null){
      var stored=device.contents();
      return new CollectorFill(stored.color(),stored.units(),SpectraEquipment.collectorCapacity());
    }
    var gain=cycle.gains().get(device.getBlockPos());
    double elapsed=Mth.clamp(device.getLevel().getGameTime()-cycle.start()+(double)partial,0,BeamState.DURATION);
    double units=gain.initial()+elapsed*gain.amount()/BeamState.DURATION;
    return new CollectorFill(gain.color(),units,gain.capacity());
  }
  public static BeamState sampleCycle(BlockPos pos) {
    for(var cycle:cycles.values())if(cycle.state.sampleAt().equals(pos))return cycle.state;
    return null;
  }
  @SubscribeEvent public static void expire(net.minecraftforge.event.TickEvent.ClientTickEvent e){
    var world=Minecraft.getInstance().level;
    if(e.phase==net.minecraftforge.event.TickEvent.Phase.END&&world!=null){
      expireFlashes();
      finishing.removeIf(sound->!Minecraft.getInstance().getSoundManager().isActive(sound));
      impacts.values().removeIf(hit->world.getGameTime()-hit.ended()>=IMPACT_DELAY+IMPACT_TICKS);
    }
  }
  static Afterglow impact(PlatformSample platform){
    // A feeder may have loaded the next sample while the previous one is still dissolving.
    return impacts.get(platform.getBlockPos());
  }
  public static double fraction(BeamState s,long now,float partial){return Mth.clamp((now-s.start()+(double)partial)/BeamState.DURATION,0,1);}
  private record BeamLight(UUID id,int index){}
  public static void beamLights(ClientLevel w,Map<Object,LightSources.Moving> lights){
    for(var active:cycles.values()){
      var cycle=active.state;
      beamLights(lights,cycle.id(),cycle.sampleAt(),w.getGameTime()-cycle.start(),active.path);
    }
    long now=Util.getMillis();
    for(var f:flashes.values())
      beamLights(lights,f.message.id(),f.message.sampleAt(),(now-f.started)/50.,f.path);
  }
  public static void lights(ClientLevel w,Map<Object,LightSources.Moving> lights){
    storeLights(w,lights);
    RitualView.lights(w,lights);
  }
  private static void beamLights(Map<Object,LightSources.Moving> lights,UUID id,BlockPos sampleAt,double age,List<BeamLeg> path){
      var sample=Vec3.atBottomCenterOf(sampleAt).add(0,1.25,0);
      double reach=1.75+.25*Math.round(Math.sin(age*.31));
      lights.put(new BeamLight(id,-1),LightSources.Moving.point(sample,0xffffff,reach,FULL_LIGHT_LEVEL));
      int i=0;for(var leg:path){
        var segment=leg.ray();
        double units=0,r=0,g=0,b=0;
        for(var e:segment.mix().entrySet()){int rgb=beamColor(e.getKey());double n=e.getValue();units+=n;r+=(rgb>>16)*n;g+=(rgb>>8&255)*n;b+=(rgb&255)*n;}
        int rgb=units==0?0xffffff:((int)(r/units)<<16)|((int)(g/units)<<8)|(int)(b/units);
        if(leg.end()==BeamLeg.End.COLLECTOR) {
          var contact=segment.to().subtract(segment.to().subtract(segment.from()).normalize().scale(.18));
          lights.put(new BeamLight(id,-2-i),LightSources.Moving.beam(contact,contact,rgb,3.75));
        }
        lights.put(new BeamLight(id,i++),LightSources.Moving.beam(segment.from(),segment.to(),rgb,units==0?3.25:5.5));
      }
  }
  private static void storeLights(ClientLevel w,Map<Object,LightSources.Moving> lights){
    stores.removeIf(e->e.isRemoved()||e.getLevel()!=w);
    for(var e:stores){
      var p=e.getBlockPos();Optics.Color color;double amount;int cap;
      if(e instanceof OpticDevice d){
        if(d.kind()!=Optics.Kind.SPECTRA_COLLECTOR)continue;
        var fill=collectorFill(d,0);color=fill.color();cap=fill.capacity();amount=fill.units();
      }else if(e instanceof SpectraReservoirBlockEntity d){var contents=d.contents();color=contents.color();cap=LuminaConfig.RESERVOIR_SU.get();amount=contents.units();}
      else continue;
      if(color!=null&&amount>0){int band=LightSources.storageBand(amount,cap);
        lights.put(p,LightSources.Moving.point(Vec3.atCenterOf(p),color.rgb,2+band*.5,2+band));}
    }
  }
  @SubscribeEvent public static void render(RenderLevelStageEvent e){
    if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || cycles.isEmpty()&&impacts.isEmpty()&&flashes.isEmpty()&&previews.isEmpty())return;
    var mc=Minecraft.getInstance();if(mc.level==null)return;
    var eye=e.getCamera().getPosition();var out=mc.renderBuffers().bufferSource();var pose=e.getPoseStack();
    double now=mc.level.getGameTime()+(double)e.getPartialTick();
    long wallTime=Util.getMillis();
    for(var f:flashes.values())
      for(var leg:f.path)if(e.getFrustum().isVisible(new AABB(leg.ray().from(),leg.ray().to()).inflate(.32)))
        draw(leg,pose,out,eye,(wallTime-f.started)/50.);
    for(var cycle:cycles.values())for(var leg:cycle.path)if(e.getFrustum().isVisible(new AABB(leg.ray().from(),leg.ray().to()).inflate(.32)))
      draw(leg,pose,out,eye,now-cycle.state.start());
    out.endBatch(SpectraBeamMaterial.TYPE);
    out.endBatch(RenderType.debugQuads());
    // Samples must already be in the depth buffer when the translucent alignment guides are drawn.
    if(!previews.isEmpty()){
      previews.removeIf(d->d.isRemoved()||d.getLevel()!=mc.level);
      Set<BlockPos> markers=new HashSet<>();
      for(var device:previews){
        var guide=device.previewAt(OpticRenderer.angle(device,now),p->collecting(p)==null);
        var marker=guide.samplePlatform();
        if(marker!=null&&mc.level.getBlockEntity(marker) instanceof PlatformSample sample&&sample.stack().isEmpty())
          markers.add(marker);
        else marker=null;
        for(var ray:guide.segments())
          if(e.getFrustum().isVisible(new AABB(ray.from(),ray.to()).inflate(BeamTrace.CORE_RADIUS)))
            preview(ray,pose,out,eye,now,marker);
      }
      for(var marker:markers)if(e.getFrustum().isVisible(new AABB(marker.above())))
        PreviewSample.drawGhost(marker,eye,now,pose,out);
    }
    out.endBatch(SpectraBeamMaterial.GUIDE);
    // Draw flares after the opaque samples and beams, so their transparent fringes cannot mask either.
    for(var f:flashes.values())if(flashVisible(f.started,wallTime))
      renderFlare(e,f.message.id(),f.message.sampleAt(),eye,(wallTime-f.started)/50.,1,out);
    for(var cycle:cycles.values())renderFlare(e,cycle.state.id(),cycle.state.sampleAt(),eye,now-cycle.state.start(),1,out);
    for(var hit:impacts.values())renderFlare(e,hit.beam().id(),hit.beam().sampleAt(),eye,now-hit.beam().start(),1-hit.erosion(now),out);
    out.endBatch(SpectraBeamMaterial.SAMPLE_GLOW);
  }
  private static void renderFlare(RenderLevelStageEvent e,UUID id,BlockPos sampleAt,Vec3 eye,double age,double remaining,MultiBufferSource out){
    if(remaining<=0)return;
    Vec3 center=Vec3.atBottomCenterOf(sampleAt).add(0,1.25,0);
    if(e.getFrustum().isVisible(new AABB(center,center).inflate(.8)))
      SampleFlare.render(id,center.subtract(eye),age,remaining,e.getPoseStack(),out);
  }
  private static final int SIDES = 24;
  private static final double[] COS = new double[SIDES], SIN = new double[SIDES];
  static {
    for (int i=0;i<SIDES;i++) { COS[i]=Math.cos(i*2*Math.PI/SIDES); SIN[i]=Math.sin(i*2*Math.PI/SIDES); }
  }
  private static void preview(BeamTrace.Segment ray, PoseStack pose, MultiBufferSource buffers, Vec3 origin,double time,BlockPos marker) {
    Vec3 start=ray.from().subtract(origin), delta=ray.to().subtract(ray.from());
    double length=delta.length();
    if(length<.001)return;
    Vec3 axis=delta.scale(1/length), side=new Vec3(-axis.z,0,axis.x);
    var matrix=pose.last().pose();
    var out=buffers.getBuffer(SpectraBeamMaterial.GUIDE);
    Vec3 end=start.add(delta);
    var from=PreviewSample.at(ray.from(),axis,true,time,marker);
    var to=PreviewSample.at(ray.to(),axis,false,time,marker);
    Vec3[] first=new Vec3[SIDES],last=new Vec3[SIDES];
    for(int i=0;i<SIDES;i++){
      Vec3 rim=side.scale(COS[i]*BeamTrace.CORE_RADIUS).add(0,SIN[i]*BeamTrace.CORE_RADIUS,0);
      first[i]=start.add(rim);last[i]=end.add(rim);
      if(from!=null)first[i]=first[i].add(axis.scale(from.cut(rim,length)));
      if(to!=null)last[i]=last[i].subtract(axis.scale(to.cut(rim,length)));
    }
    for(int i=0;i<SIDES;i++){
      int next=(i+1)%SIDES;
      int rgb=surface(0xffffff,(SIN[i]+SIN[next])*.5);
      vertex(out,matrix,first[i],rgb,92);vertex(out,matrix,last[i],rgb,92);
      vertex(out,matrix,last[next],rgb,92);vertex(out,matrix,first[next],rgb,92);
      if(from==null)cap(out,matrix,start,first[next],first[i]);
      if(to==null)cap(out,matrix,end,last[i],last[next]);
    }
  }
  private static void draw(BeamLeg leg,PoseStack pose,MultiBufferSource buffers,Vec3 origin,double time){
    var ray=leg.ray();
    Vec3 start=ray.from().subtract(origin),axis=leg.axis();double length=leg.length();long seed=leg.seed();
    var colors=leg.colors();
    var matrix=pose.last().pose();
    var material=buffers.getBuffer(SpectraBeamMaterial.TYPE);
    double nearest=start.add(axis.scale(Mth.clamp(-start.dot(axis),0,length))).length();
    boolean single=colors.size()==1;
    int density=single?4:nearest<10?12:nearest<24?8:5;
    int steps=Math.max(3,(int)Math.ceil(length*density));
    for(int i=0;i<colors.size();i++){
      var strand=Strand.at(leg,colors.get(i),time);
      int frame=SpectraReservoirRenderer.frame((long)Math.floor(time),seed+colors.get(i).ordinal()*23L);
      drawStrand(material,matrix,start,leg,time,strand,beamColor(colors.get(i)),frame,steps);
    }
    var sparks=buffers.getBuffer(RenderType.debugQuads());
    crackle(sparks,matrix,leg,start,time,colors);
  }

  private static double singleTurn(double angle,double distance,double time,double motion){
    return angle+distance*1.15-time*.061+.2*Math.sin(distance*.82+time*.037+motion);
  }

  // Bend the extraction surface along the ritual path. Edge modulation vanishes at both
  // ends so the center of the final cross-section follows the actual torus contact.
  static void transfer(PoseStack pose,MultiBufferSource buffers,Vec3 from,Vec3 to,Optics.Color color,
                       int lane,float t,float strength){
    if(strength<=0)return;
    var out=buffers.getBuffer(SpectraBeamMaterial.TYPE);
    var matrix=pose.last().pose();
    var delta=to.subtract(from);
    Vec3 side=new Vec3(-delta.z,0,delta.x).normalize();
    double length=delta.length(), time=t*STRAND_MOTION_RATE;
    int rgb=beamColor(color),frame=SpectraReservoirRenderer.frame((long)t,lane+color.ordinal()*23L);
    Ring previous=null;
    for(int k=0;k<=36;k++){
      double u=k/36d, distance=length*u;
      double turn=singleTurn(lane,distance,time,color.ordinal()*4.19);
      double sway=.052*Math.sin(Math.PI*u);
      double roll=lane+distance*1.4-time*.075;
      var point=RitualMotion.arc(from,to,u).add(side.scale(sway*Math.cos(turn))).add(0,sway*Math.sin(turn),0);
      // Orient each cross-section perpendicular to the slope, including the steep rise at the lid.
      var up=side.cross(delta.add(0,6.2*(1-2*u),0)).normalize();
      var ring=new Ring(point,side,.066*strength,distance*.76-t*.025,Math.sin(roll),Math.cos(roll),0,up);
      if(previous!=null)for(int i=0;i<SIDES;i+=3){
        strandFace(out,matrix,previous,ring,frame,i,i+3,1,rgb,255);
        strandFace(out,matrix,previous,ring,frame,i,i+3,1.23,rgb,26);
      }
      previous=ring;
    }
  }

  record Strand(double angle, double motion, double radius, boolean single, Ring entryRing) {
    private static Strand pattern(BeamLeg leg,Optics.Color color,Ring entry){
      var colors=leg.colors();long seed=leg.seed();
      return new Strand(leg.lanes().indexOf(color)*2*Math.PI/leg.lanes().size()+Math.floorMod(seed,997)*.013,
          color.ordinal()*4.19+Math.floorMod(seed,431)*.041,
          colors.size()==1?leg.ray().radius():.061/Math.sqrt(colors.size()),colors.size()==1,entry);
    }
    static Strand at(BeamLeg leg,Optics.Color color,double time){
      var parent=leg.splitFrom();
      if(parent==null)return pattern(leg,color,null);
      // Store the incoming ring relative to the joint, independent of the camera.
      var entry=Ring.at(pattern(parent,color,null),parent.ray().from().subtract(parent.ray().to()),parent,parent.length(),time);
      return pattern(leg,color,entry);
    }

    Vec3 center(Vec3 start,BeamLeg leg,Vec3 side,double local,double time){
      double distance=leg.offset()+local;
      time*=STRAND_MOTION_RATE;
      double edge=leg.ray().mix().isEmpty()?leg.envelope(local,.4):1;
      double envelope=edge*edge*(3-2*edge);
      double across,up;
      if(single){
        // Pure beams use a broader, slower coil than the individual strands in a bundle.
        double turn=singleTurn(angle,distance,time,motion);
        across=.052*Math.cos(turn);
        up=.052*Math.sin(turn);
      }else{
        double turn=angle+distance*3.8-time*.23
            +.94*Math.sin(distance*2.1-time*.17+motion)+.48*Math.sin(distance*4.6+time*.13+motion);
        double orbit=.076+.029*Math.sin(distance*3.3+time*.19+motion);
        across=orbit*Math.cos(turn)+.015*Math.sin(distance*5.3-time*.22+motion);
        up=orbit*Math.sin(turn)+.015*Math.sin(distance*4.9+time*.21+motion);
      }
      return start.add(leg.axis().scale(local)).add(side.scale(across*envelope)).add(0,up*envelope,0);
    }
  }

  record Ring(Vec3 center,Vec3 side,double radius,double u,double sinRoll,double cosRoll,int absorption,Vec3 up) {
    private static final Vec3 VERTICAL=new Vec3(0,1,0);
    Ring(Vec3 center,Vec3 side,double radius,double u,double sinRoll,double cosRoll,int absorption){
      this(center,side,radius,u,sinRoll,cosRoll,absorption,VERTICAL);
    }
    static Ring at(Strand strand,Vec3 start,BeamLeg leg,double local,double time){
      double distance=leg.offset()+local;
      double absorption=leg.absorption(local);
      double taper=leg.end()==BeamLeg.End.SAMPLE?1-.55*absorption*absorption:1;
      double roll=strand.angle+distance*(strand.single?1.4:3.6)-time*STRAND_MOTION_RATE*(strand.single?.075:.17);
      double u=distance*(strand.single?.76:1.5)-time*(strand.single?.025:.045);
      Vec3 side=leg.basis(local);
      double radius=strand.radius*taper,sin=Math.sin(roll),cos=Math.cos(roll);
      Vec3 center=strand.center(start,leg,side,local,time);
      var entry=strand.entryRing;
      double span=Math.min(.8,leg.length()*.8);
      if(entry!=null && local<span){
        // Keep the incoming lane at the joint. Width and ring orientation belong to the output.
        double hold=span*.375;
        double t=Mth.clamp((local-hold)/(span-hold),0,1);
        t=t*t*(3-2*t);
        if(strand.single)center=start.add(leg.axis().scale(local)).add(entry.center).lerp(center,t);
        else center=strand.center(start,leg,entry.side.lerp(side,t),local,time);
        double phase=entry.u-u;
        u+=(phase-Math.floor(phase+.5))*(1-t);
        sin=Mth.lerp(t,entry.sinRoll,sin);
        cos=Mth.lerp(t,entry.cosRoll,cos);
      }
      return new Ring(center,side,radius,u,sin,cos,(int)Math.round(255*absorption));
    }
  }

  private static void drawStrand(VertexConsumer out,org.joml.Matrix4f matrix,Vec3 start,BeamLeg leg,
                                 double time,Strand strand,int color,int frame,int steps){
    int faces=leg.ray().mix().isEmpty()?12:8, stride=SIDES/faces;
    Ring previous=Ring.at(strand,start,leg,0,time);
    for(int step=1;step<=steps;step++){
      Ring current=Ring.at(strand,start,leg,leg.length()*step/steps,time);
      for(int face=0;face<faces;face++){
        int i=face*stride, j=i+stride;
        if(leg.reversed()){int swap=i;i=j;j=swap;}
        strandFace(out,matrix,previous,current,frame,i,j,1,color,255);
        strandFace(out,matrix,previous,current,frame,i,j,1.23,color,26);
        if(strand.single && step==1 && leg.entry()==null)endFace(out,matrix,previous,frame,i,j,color);
        if(strand.single && step==steps && leg.exit()==null && leg.end()==BeamLeg.End.OPEN)endFace(out,matrix,current,frame,j,i,color);
      }
      previous=current;
    }
  }

  private static void strandFace(VertexConsumer out,org.joml.Matrix4f matrix,Ring a,Ring b,int frame,
                                 int i,int j,double scale,int rgb,int alpha){
    strandVertex(out,matrix,a,frame,i,scale,rgb,alpha);strandVertex(out,matrix,b,frame,i,scale,rgb,alpha);
    strandVertex(out,matrix,b,frame,j,scale,rgb,alpha);strandVertex(out,matrix,a,frame,j,scale,rgb,alpha);
  }
  private static void endFace(VertexConsumer out,org.joml.Matrix4f matrix,Ring ring,int frame,int i,int j,int rgb){
    strandVertex(out,matrix,ring,frame,i,0,rgb,255);strandVertex(out,matrix,ring,frame,i,1,rgb,255);
    strandVertex(out,matrix,ring,frame,j,1,rgb,255);strandVertex(out,matrix,ring,frame,j,0,rgb,255);
  }
  private static void strandVertex(VertexConsumer out,org.joml.Matrix4f matrix,Ring ring,int frame,
                                   int edge,double scale,int rgb,int alpha){
    int i=edge%SIDES;
    double across=ring.radius*scale*COS[i], y=ring.radius*scale*SIN[i];
    // U repeats along the ray. Roll the sample around the tube, staying inside a single 16x16 frame.
    float u=(float)(ring.u+edge/(double)SIDES);
    float v=(float)((frame+.5+.46875*(SIN[i]*ring.cosRoll+COS[i]*ring.sinRoll))/SpectraReservoirRenderer.FRAMES);
    var p=ring.center;var side=ring.side;var up=ring.up;
    out.vertex(matrix,(float)(p.x+side.x*across+up.x*y),(float)(p.y+up.y*y),(float)(p.z+side.z*across+up.z*y))
        .color(rgb>>16,rgb>>8&255,rgb&255,alpha).uv(u,v)
        .overlayCoords(ring.absorption,0).uv2(LightTexture.FULL_BRIGHT)
        .normal((float)(side.x*COS[i]+up.x*SIN[i]),(float)(up.y*SIN[i]),(float)(side.z*COS[i]+up.z*SIN[i])).endVertex();
  }
  private static final double[] ARC_HEIGHT={0,.044,.023,.073,.031,0};
  private static final double[] ARC_TURN={0,.24,-.17,.11,-.19,0};

  private static void crackle(VertexConsumer out,org.joml.Matrix4f matrix,BeamLeg leg,
                              Vec3 start,double ticks,List<Optics.Color> colors){
    long seed=leg.seed();double length=leg.length();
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
      Strand strand=Strand.at(leg,colors.get(index),ticks);

      double along=i*span+offset;
      Vec3 previous=null,previousEdge=null;
      for(int j=0;j<ARC_HEIGHT.length;j++){
        double bend=angle+ARC_TURN[j],cos=Math.cos(bend),sin=Math.sin(bend);
        double distance=along+width*j/(ARC_HEIGHT.length-1);
        Ring ring=Ring.at(strand,start,leg,distance,ticks);
        Vec3 side=ring.side;
        Vec3 center=ring.center;
        int alpha=(int)Math.round(255*pulse*(1-leg.absorption(distance)));
        double radius=ring.radius+ARC_HEIGHT[j]*(.65+.35*pulse);
        Vec3 point=center
            .add(side.scale(cos*radius)).add(0,sin*radius,0);
        Vec3 edge=side.scale(-sin*.009).add(0,cos*.009,0);
        if(previous!=null){
          vertex(out,matrix,previous.subtract(previousEdge),0xffffff,alpha);
          vertex(out,matrix,point.subtract(edge),0xffffff,alpha);
          vertex(out,matrix,point.add(edge),0xffffff,alpha);
          vertex(out,matrix,previous.add(previousEdge),0xffffff,alpha);
        }
        previous=point;previousEdge=edge;
      }
    }
  }
  private static int beamColor(Optics.Color color){
    int rgb=color==Optics.Color.RED?0xef180e:color.rgb;
    int r=rgb>>16,g=rgb>>8&255,b=rgb&255;
    int peak=Math.max(r,Math.max(g,b));
    return (r*255/peak)<<16 | (g*255/peak)<<8 | b*255/peak;
  }
  private static int surface(int rgb,double up){
    double shade=.79+.21*(up+1)/2;
    double gain=shade+(1-shade)*.32*Math.pow(Math.max(0,up),5);
    return (int)((rgb>>16)*gain)<<16 | (int)((rgb>>8&255)*gain)<<8 | (int)((rgb&255)*gain);
  }
  private static void cap(VertexConsumer out,org.joml.Matrix4f m,Vec3 center,Vec3 a,Vec3 b){
    vertex(out,m,center,0xffffff,92);vertex(out,m,a,0xffffff,92);
    vertex(out,m,b,0xffffff,92);vertex(out,m,center,0xffffff,92);
  }
  private static void vertex(VertexConsumer out,org.joml.Matrix4f m,Vec3 p,int rgb,int alpha){
    out.vertex(m,(float)p.x,(float)p.y,(float)p.z).color(rgb>>16,rgb>>8&255,rgb&255,alpha).endVertex();
  }
}

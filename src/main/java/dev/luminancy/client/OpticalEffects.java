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
  private static final Map<UUID,SimpleSoundInstance> sounds=new HashMap<>();
  private static final Set<BlockEntity> stores=Collections.newSetFromMap(new WeakHashMap<>());
  public static void track(BlockEntity be){stores.add(be);}
  public static void receive(BeamState s){
    var mc=Minecraft.getInstance();if(mc.level==null)return;
    if(s.segments().isEmpty()){
      s.gains().forEach((p,g)->{if(mc.level.getBlockEntity(p) instanceof OpticDevice d)
        d.setContents(new SpectraContents(g.color(),g.initial()+Math.min(g.amount(),Math.max(0,SpectraEquipment.collectorCapacity()-g.initial()))));});
      cycles.remove(s.id());var sound=sounds.remove(s.id());if(sound!=null)mc.getSoundManager().stop(sound);return;
    }
    if(cycles.putIfAbsent(s.id(),s)!=null)return;
    if(s.attack()){
      var sound=new SimpleSoundInstance(SpectraEquipment.BEAM.get(),SoundSource.BLOCKS,.65f,1,RandomSource.create(),s.origin());
      sounds.put(s.id(),sound);mc.getSoundManager().play(sound);
    }
  }
  @SubscribeEvent public static void leave(LevelEvent.Unload e){
    if(e.getLevel() instanceof ClientLevel){var manager=Minecraft.getInstance().getSoundManager();sounds.values().forEach(manager::stop);sounds.clear();cycles.clear();stores.clear();}
  }
  public static BeamState collecting(BlockPos pos){for(var s:cycles.values())if(s.gains().containsKey(pos))return s;return null;}
  public static net.minecraft.world.item.ItemStack sample(PlatformSample s){
    for(var cycle:cycles.values())if(cycle.sampleAt().equals(s.getBlockPos()))return cycle.sample();
    return s.stack();
  }
  public static double fraction(BeamState s,long now,float partial){return Mth.clamp((now-s.start()+partial)/BeamState.DURATION,0,1);}
  private record BeamLight(UUID id,int index){}
  public static void lights(ClientLevel w,Map<Object,LightSources.Moving> lights){
    for(var cycle:cycles.values()){
      int i=0;for(var segment:cycle.segments()){
        double units=0,r=0,g=0,b=0;
        for(var e:segment.mix().entrySet()){int rgb=e.getKey().rgb;double n=e.getValue();units+=n;r+=(rgb>>16)*n;g+=(rgb>>8&255)*n;b+=(rgb&255)*n;}
        int rgb=units==0?0xffffff:((int)(r/units)<<16)|((int)(g/units)<<8)|(int)(b/units);
        lights.put(new BeamLight(cycle.id(),i++),new LightSources.Moving(segment.from(),segment.to(),rgb,3.25,6));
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
    for(var s:cycles.values())for(var b:s.segments())if(e.getFrustum().isVisible(new AABB(b.from(),b.to()).inflate(.12)))
      draw(b,pose,out,eye,(mc.level.getGameTime()-s.start()+e.getPartialTick())*.13,false);
    out.endBatch(RenderType.debugQuads());
  }
  public static void draw(BeamTrace.Segment ray,PoseStack pose,MultiBufferSource buffers,Vec3 origin,double time,boolean ghost){
    var start=ray.from().subtract(origin);var delta=ray.to().subtract(ray.from());double len=delta.length();if(len<.001)return;
    var axis=delta.scale(1/len);var side=new Vec3(-axis.z,0,axis.x);var up=new Vec3(0,1,0);
    var out=buffers.getBuffer(RenderType.debugQuads());var matrix=pose.last().pose();
    var colors=ray.mix().isEmpty()?List.of(Optics.Color.WHITE):ray.mix().keySet().stream().sorted().toList();
    for(int c=0;c<colors.size();c++){
      int rgb=colors.get(c).rgb;boolean twist=colors.size()>1;int steps=twist?(int)Math.ceil(len*6):1;
      Vec3 last=start;
      for(int i=0;i<=steps;i++){
        double t=i/(double)steps;var center=start.add(delta.scale(t));
        if(twist){double a=t*len*3-time+c*Math.PI*2/colors.size();center=center.add(side.scale(.027*Math.cos(a))).add(0,.027*Math.sin(a),0);}
        if(i>0){tube(out,matrix,last,center,side,up,ghost?.012:twist?.013:.028,rgb,ghost?130:255);
          if(!ghost)tube(out,matrix,last,center,side,up,twist?.026:.047,rgb,40);}
        last=center;
      }
    }
  }
  private static void tube(VertexConsumer out,org.joml.Matrix4f mat,Vec3 start,Vec3 end,Vec3 side,Vec3 up,double width,int rgb,int alpha){
    for(int i=0;i<4;i++){
      Vec3 a=offset(i,side,up,width),b=offset((i+1)%4,side,up,width);
      vertex(out,mat,start.add(a),rgb,alpha);vertex(out,mat,end.add(a),rgb,alpha);
      vertex(out,mat,end.add(b),rgb,alpha);vertex(out,mat,start.add(b),rgb,alpha);
    }
  }
  private static Vec3 offset(int i,Vec3 side,Vec3 up,double w){return (i%2==0?side:up).scale(i<2?w:-w);}
  private static void vertex(VertexConsumer out,org.joml.Matrix4f m,Vec3 p,int rgb,int alpha){
    out.vertex(m,(float)p.x,(float)p.y,(float)p.z).color(rgb>>16,rgb>>8&255,rgb&255,alpha).endVertex();
  }
}

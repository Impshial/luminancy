package dev.luminancy.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.luminancy.*;
import dev.luminancy.client.light.LightSources.Moving;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.*;
import net.minecraft.util.*;
import net.minecraft.world.phys.Vec3;
import static dev.luminancy.client.RitualMotion.*;

/** Add-on display channels, separate from the Imbuement plans and their equipment indices. */
@net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid=Luminancy.MOD_ID,value=net.minecraftforge.api.distmarker.Dist.CLIENT)
public final class BindingEffects {
  public record Mount(long start,int debit,boolean paid){
    float frame(float partial){return time(start,partial);}
  }
  private static final Map<BlockPos,Mount> mounts=new HashMap<>();
  private static final Map<BlockPos,Long> flashes=new HashMap<>(),centers=new HashMap<>();
  @net.minecraftforge.eventbus.api.SubscribeEvent
  public static void camera(net.minecraftforge.client.event.ViewportEvent.ComputeCameraAngles e){
    var mc=Minecraft.getInstance();
    if(mc.level==null||flashes.isEmpty())return;
    float max=0,phase=0;
    for(var flash:flashes.entrySet()){
      float u=(mc.level.getGameTime()-flash.getValue()+(float)e.getPartialTick())/6;
      float power=shake(u,e.getCamera().getPosition().distanceTo(Vec3.atLowerCornerOf(flash.getKey()).add(PIVOT)));
      if(power>max){max=power;phase=u;}
    }
    max*=mc.options.screenEffectScale().get();
    e.setPitch(e.getPitch()+max*(float)Math.sin(phase*14));
    e.setRoll(e.getRoll()+max*.5f*(float)Math.sin(phase*21));
  }
  static Mount mount(BlockPos p){return mounts.get(p);}
  private static float time(long start,float partial){
    return Mth.clamp((Minecraft.getInstance().level.getGameTime()-start+partial)*Ritual.FRAMES/Ritual.DURATION,0,Ritual.FRAMES);
  }
  public static void show(BlockPos center,long start,Map<BlockPos,Integer> debits,boolean paid,boolean impact){
    var old=centers.put(center,start);
    debits.forEach((pos,debit)->mounts.put(pos,new Mount(start,debit,paid)));
    if(impact)flashes.put(center,Minecraft.getInstance().level.getGameTime());
    if(old==null||old!=start)for(boolean wind:new boolean[]{false,true})
      Minecraft.getInstance().getSoundManager().play(new Loop(center,start,wind));
  }
  public static void remove(BlockPos center,Collection<BlockPos> pylons){
    centers.remove(center);flashes.remove(center);pylons.forEach(mounts::remove);
  }
  private static final class Loop extends net.minecraft.client.resources.sounds.AbstractTickableSoundInstance {
    final BlockPos center;final long start;final boolean wind;
    Loop(BlockPos center,long start,boolean wind){
      super(wind?SoundEvents.ELYTRA_FLYING:SoundEvents.BEACON_AMBIENT,SoundSource.BLOCKS,RandomSource.create());
      this.center=center;this.start=start;this.wind=wind;looping=true;tick();
    }
    @Override public boolean canStartSilent(){return true;}
    @Override public void tick(){
      var mc=Minecraft.getInstance();
      if(mc.level==null||!Objects.equals(centers.get(center),start)){stop();return;}
      float t=time(start,0),rise=ease(t/Ritual.FRAMES);
      var at=wind?orbit(0,t-55,0):new Vec3(.5,.5,.5);
      x=center.getX()+at.x;y=center.getY()+at.y;z=center.getZ()+at.z;
      volume=wind?swirlVolume(t)*(.69f+.10f*(float)Math.sin(t*.34)):.12f+.45f*charge(t)+.18f*rise;
      pitch=wind?.87f+.33f*ease((t-40)/80):.76f+.72f*rise;
    }
  }
  static void lights(ClientLevel w,Map<Object,Moving> out){
    centers.forEach((center,start)->{
      var flash=flashes.get(center);
      float t=time(start,0);
      var pivot=Vec3.atLowerCornerOf(center).add(.5,Mth.lerp(lift(t),REST,TOP),.5);
      out.put(center,Moving.point(pivot,0xffffff,flash!=null&&w.getGameTime()-flash<6?15:8,15));
    });
  }
  public static double height(float t){return Mth.lerp(lift(t),REST,TOP);}
  public static void draw(PoseStack pose,MultiBufferSource buffers,BlockPos center,long start,float partial,
                          Map<BlockPos,Optics.Color> colors,List<BlockPos> seats){
    float t=time(start,partial);
    long seed=center.asLong()^start;
    var m=pose.last().pose();
    if(t>=10&&t<160){
      float k=Math.max(.01f,lift(t));
      pose.pushPose();pose.translate(.5,0,.5);pose.scale(k,1,k);pose.translate(-.5,0,-.5);
      RitualRenderer.rings(Minecraft.getInstance().level,partial,pose,buffers,t,false,0xffffff,seed);
      pose.popPose();
    }
    if(t>=40 && t<Ritual.IMPACT_FRAME){
      int i=0;
      for(var e:colors.entrySet()){
        var offset=e.getKey().subtract(center);
        int rgb=e.getValue().rgb;
        RitualEffects.mist(buffers.getBuffer(SpectraBeamMaterial.RITUAL_MIST),m,i,t,rgb,offset);
        RitualLightning.cloud(buffers.getBuffer(SpectraBeamMaterial.SAMPLE_GLOW),m,i++,seed,t,rgb,
            new Vec3(offset.getX()+.5,2+cap(t),offset.getZ()+.5),orbit(azimuth(offset),0,0));
      }
    }
    if(t>=30&&t<Ritual.IMPACT_FRAME){
      var out=buffers.getBuffer(SpectraBeamMaterial.SAMPLE_GLOW);
      for(var seat:seats){
        var pos=Vec3.atLowerCornerOf(seat.subtract(center)).add(.5,SoulCradle.CENTER,.5);
        double radius=.2+.06*ease((t-30)/10);
        for(int i=0;i<24;i++){
          double a=i*Math.PI/12+t*.17,b=a+Math.PI/12;
          RitualEffects.line(out,m,pos.add(radius*Math.cos(a),0,radius*Math.sin(a)),
              pos.add(radius*Math.cos(b),0,radius*Math.sin(b)),.015,0xc698ff,180);
          if(t<40)continue;
          double u=i/24.0;
          RitualEffects.line(out,m,arc(pos,PIVOT,u),arc(pos,PIVOT,u+1./24),.012,0xe8cfff,
              (int)(144+94*Math.sin(t*.65-i*.5)));
        }
      }
    }
    Long hit=flashes.get(center);
    if(hit!=null){
      float u=(Minecraft.getInstance().level.getGameTime()-hit+partial)/6;
      if(u<1){
        RitualLightning.impact(buffers.getBuffer(SpectraBeamMaterial.SAMPLE_GLOW),m,PIVOT,seed,u*4);
        RitualEffects.burst(m,buffers,PIVOT,u);
      }
    }
  }
}

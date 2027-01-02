package dev.luminancy.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.luminancy.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Vector3f;

@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID,value=Dist.CLIENT)
public final class SoulTransfer {
  private static final int TICKS=14;
  private static final Map<Integer,SoulTransfer> active=new HashMap<>();
  private static final DustParticleOptions VIOLET=new DustParticleOptions(new Vector3f(.72f,.16f,1),.85f);
  private final CompoundTag data;
  private final long start;
  private final boolean release;
  private long particles=-1;
  private SoulTransfer(CompoundTag data,long start){
    this.data=data;this.start=start;release=data.getBoolean("Release");
  }
  static boolean releasing(Entity entity){
    var fx=active.get(entity.getId());
    return fx!=null&&fx.release&&entity.level().getGameTime()-fx.start<TICKS;
  }
  static void clear(){active.clear();SoulPreview.clear();}
  static void receive(CompoundTag n){
    var level=Minecraft.getInstance().level;
    if(level!=null)active.put(n.getInt("Entity"),new SoulTransfer(n,level.getGameTime()));
  }
  @SubscribeEvent public static void hideDuringRelease(RenderLivingEvent.Pre<?,?> event){
    var mob=event.getEntity();
    var fx=active.get(mob.getId());
    if(fx!=null&&fx.release&&mob.level().getGameTime()-fx.start<TICKS)event.setCanceled(true);
  }
  private Vec3 source(Minecraft mc,float partial){
    if(data.contains("Seat"))return Vec3.atBottomCenterOf(BlockPos.of(data.getLong("Seat"))).add(0,SoulCradle.CENTER,0);
    if(!(mc.level.getEntity(data.getInt("Player")) instanceof LivingEntity player))return null;
    var look=player.getViewVector(partial);
    var side=Vec3.directionFromRotation(0,player.getViewYRot(partial)+90);
    double sign=data.getBoolean("Offhand")==(player.getMainArm()==HumanoidArm.LEFT)?1:-1;
    if(player==mc.player&&mc.options.getCameraType().isFirstPerson())
      return player.getEyePosition(partial).add(look.scale(.46)).add(side.scale(sign*.23)).add(look.cross(side).scale(.16));
    return player.getEyePosition(partial).add(0,-.64,0).add(look.scale(.33)).add(side.scale(sign*.31));
  }
  static void draw(Minecraft mc,RenderLevelStageEvent event){
    if(active.isEmpty())return;
    long now=mc.level.getGameTime();
    var pose=event.getPoseStack();
    var buffers=mc.renderBuffers().bufferSource();
    var camera=event.getCamera().getPosition();
    float pt=event.getPartialTick();
    var it=active.values().iterator();
    while(it.hasNext()){
      var fx=it.next();var n=fx.data;
      var a=fx.source(mc,pt);
      if(a==null){it.remove();continue;}
      var height=n.getFloat("Height")*.5;
      var target=fx.release?mc.level.getEntity(n.getInt("Entity")):null;
      var b=(target==null?new Vec3(n.getDouble("X"),n.getDouble("Y"),n.getDouble("Z")):target.getPosition(pt)).add(0,height,0);
      float t=(now-fx.start+pt)/TICKS;
      if(t>=1){
        var end=fx.release?b:a;
        if(t<1.5f)mc.level.addParticle(ParticleTypes.FLASH,end.x,end.y,end.z,0,0,0);
        it.remove();continue;
      }
      float f=t*t*(3-2*t);
      float size=fx.release?f:1-f;
      var center=a.lerp(b,size);
      var axis=b.subtract(a).normalize();
      var side=axis.cross(Math.abs(axis.y)>.9?new Vec3(1,0,0):new Vec3(0,1,0)).normalize();
      var up=axis.cross(side);
      if(fx.particles!=now){
        fx.particles=now;
        for(int k=0;k<8;k++){
          double phase=t*17+k*Math.PI/4;
          double radius=.05+.42*size;
          var p=center.add(side.scale(radius*Math.cos(phase))).add(up.scale(radius*Math.sin(phase)));
          mc.level.addParticle(VIOLET,p.x,p.y,p.z,0,0,0);
        }
      }
      pose.pushPose();
      var offset=center.subtract(camera);
      pose.translate(offset.x,offset.y-height*size,offset.z);
      pose.scale(size,size,size);
      SoulPreview.draw(n.getCompound("View"),pose,buffers,LightTexture.FULL_BRIGHT,-n.getFloat("Yaw"),size,false);
      pose.popPose();
      var out=buffers.getBuffer(SpectraBeamMaterial.GUIDE);
      var mat=pose.last().pose();
      for(var normal:List.of(side,up))for(int k=1;k<=2;k++){
        var width=normal.scale(.017*k);
        var from=a.subtract(camera);var to=b.subtract(camera);
        int alpha=(int)((k==1?230:90)*Math.sin(Math.PI*t));
        vertex(out,mat,from.add(width),alpha);vertex(out,mat,to.add(width),alpha);
        vertex(out,mat,to.subtract(width),alpha);vertex(out,mat,from.subtract(width),alpha);
      }
    }
    buffers.endBatch(SpectraBeamMaterial.GUIDE);
  }
  private static void vertex(VertexConsumer out,Matrix4f mat,Vec3 v,int alpha){
    out.vertex(mat,(float)v.x,(float)v.y,(float)v.z).color(187,60,255,alpha).endVertex();
  }
}

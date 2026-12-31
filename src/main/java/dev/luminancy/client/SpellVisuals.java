package dev.luminancy.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.luminancy.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

final class SpellVisuals {
  private record Effect(String name,Vec3 at,int age,long tick){}
  private static final Map<String,Effect> effects=new HashMap<>();
  private static final Map<Integer,Whistle> sounds=new HashMap<>();
  private static final class Whistle extends AbstractTickableSoundInstance {
    final Entity target;
    long until;
    Whistle(Entity target){
      super(SpectraEquipment.WHISTLE.get(),SoundSource.PLAYERS,RandomSource.create());
      this.target=target;looping=true;volume=1.3f;pitch=1;track();
    }
    void track(){x=target.getX();y=target.getY();z=target.getZ();}
    @Override public void tick(){
      if(target.isRemoved()||target.onGround()||target.level().getGameTime()>=until||
          target.level()!=Minecraft.getInstance().level){stop();sounds.remove(target.getId(),this);return;}
      track();
    }
  }
  static void receive(CompoundTag data){
    var mc=Minecraft.getInstance();if(mc.level==null)return;
    int id=data.getInt("entity"),age=data.getInt("age");
    String name=data.getString("effect");
    if(name.equals("whistle")){
      var target=mc.level.getEntity(id);
      if(target==null||age<0){var prior=sounds.remove(id);if(prior!=null)mc.getSoundManager().stop(prior);return;}
      var sound=sounds.get(id);
      if(sound==null){sound=new Whistle(target);sounds.put(id,sound);mc.getSoundManager().play(sound);}
      sound.until=mc.level.getGameTime()+9;return;
    }
    var pos=new Vec3(data.getDouble("x"),data.getDouble("y"),data.getDouble("z"));
    effects.put(name+id,new Effect(name,pos,age,mc.level.getGameTime()));
  }
  static void clear(){effects.clear();sounds.clear();}
  static void draw(Minecraft mc,RenderLevelStageEvent event){
    if(effects.isEmpty())return;
    var stack=event.getPoseStack();
    var buffers=mc.renderBuffers().bufferSource();
    var out=buffers.getBuffer(SpectraBeamMaterial.GUIDE);
    long time=mc.level.getGameTime();
    effects.values().removeIf(f->time-f.tick>4);
    for(var f:effects.values()){
      var v=f.at.subtract(event.getCamera().getPosition());
      double age=f.age+time-f.tick+event.getPartialTick();
      stack.pushPose();stack.translate(v.x,v.y,v.z);
      var mat=stack.last().pose();
      if(f.name.equals("hand")){
        double closing=Math.min(1,Math.max(0,(age-10)/15)),rise=Math.min(1,Math.min(age/12,(40-age)/14));
        sphere(out,mat,0,.04,0,1.62,.024,1.62,0);
        for(int i=0;i<5;i++){
          double a=2*Math.PI*i/5;
          for(int k=0;k<3;k++){
            double r=1.4-(k+1)*closing*.34;
            double h=rise*(k+.55)*.95;
            double x=r*Math.cos(a),z=r*Math.sin(a);
            sphere(out,mat,x,h,z,.34,.68,.34,0);
            sphere(out,mat,x*1.21,h,z*1.21,.066,.67,.066,0xab55ff);
          }
        }
      }else{
        double r=.5*Math.min(1,Math.max(0,(200-age)/12));
        sphere(out,mat,0,0,0,r,r,r,0);
      }
      stack.popPose();
    }
    buffers.endBatch(SpectraBeamMaterial.GUIDE);
  }
  private static void sphere(VertexConsumer out,Matrix4f mat,double x,double y,double z,double w,double h,double d,int rgb){
    int slices=rgb==0&&w<=.5&&w==h?28:12;
    for(int i=0;i<slices;i++)for(int j=0;j<10;j++)for(int k=0;k<4;k++){
      double a=Math.PI*2*(i+(k==1||k==2?1:0))/slices;
      double b=Math.PI*((j+(k>=2?1:0))*.1-.5);
      out.vertex(mat,(float)(x+w*Math.cos(a)*Math.cos(b)),(float)(y+h*Math.sin(b)),(float)(z+d*Math.sin(a)*Math.cos(b)))
          .color(rgb>>16&255,rgb>>8&255,rgb&255,255).endVertex();
    }
  }
}

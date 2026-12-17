package dev.luminancy.client.light;

import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.renderer.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.client.model.pipeline.VertexConsumerWrapper;

/** World-model light sampled once per draw. GUI model renders occur outside this scope. */
public final class ModelLight {
  public static boolean worldPass;
  private record Sample(int tint,int moving,int beamTint){
    float weight(int block,int sky,int color){
      return LightField.tintFactor(ClientLighting.strength,block,sky*ClientLighting.day,color>>>24);
    }
    float channel(int shift,float base,float beam){
      return (1-(tint>>shift&255)*base)*(1-(beamTint>>shift&255)*beam);
    }
  }
  private static boolean hasLight(){
    return BeamLighting.active()||HeldLanterns.active()||!ClientLighting.pages.isEmpty();
  }
  private static Sample sample(BlockPos p){
    long key=net.minecraft.core.SectionPos.asLong(p);
    var page=ClientLighting.pages.get(key);
    var beam=BeamLighting.page(key);
    int i=(p.getY()&15)<<8|(p.getZ()&15)<<4|(p.getX()&15);
    int tint=page==null?0:page.tint()[i],base=page==null?0:page.moving()[i];
    int color=HeldLanterns.lightAt(p),held=color>>>24;
    if(held!=0)tint=(tint&0xff000000)|combine(tint>>16&255,color>>16&255,held)<<16
        |combine(tint>>8&255,color>>8&255,held)<<8|combine(tint&255,color&255,held);
    int cell=BeamLighting.cell(p),beamTint=beam==null?0:beam.tint()[cell];
    int moving=Math.max(Math.max(base,held),beam==null?0:beam.moving()[cell]);
    return moving==0&&tint==0&&beamTint==0?null:new Sample(tint,moving,beamTint);
  }
  private static int combine(int tint,int channel,int held){return tint+(255-tint)*(held-channel)/255;}
  private record Buffers(MultiBufferSource base,Sample sample) implements MultiBufferSource {
    public VertexConsumer getBuffer(RenderType type){
      var out=base.getBuffer(type);
      return type.format().getElements().contains(DefaultVertexFormat.ELEMENT_UV2)?new Lit(out,sample):out;
    }
  }
  public static MultiBufferSource entity(MultiBufferSource buffers,Entity entity,float partial){
    return wrap(buffers,BlockPos.containing(entity.getPosition(partial).add(0,entity.getBbHeight()*.5,0)));
  }
  public static MultiBufferSource block(MultiBufferSource buffers,BlockEntity entity){return wrap(buffers,entity.getBlockPos());}
  private static MultiBufferSource wrap(MultiBufferSource buffers,BlockPos pos){
    if(buffers instanceof Buffers||!worldPass||!hasLight())return buffers;
    var s=sample(pos);return s==null?buffers:new Buffers(buffers,s);
  }
  public static VertexConsumer particle(VertexConsumer out,Particle p){
    if(!worldPass||!hasLight())return out;
    var s=sample(BlockPos.containing(p.getPos()));if(s==null)return out;
    // Particle format is position, UV, color, light. Hold its color until the light value is known.
    return new VertexConsumerWrapper(out){
      int r,g,b,a;
      @Override public VertexConsumer color(int r,int g,int b,int a){this.r=r;this.g=g;this.b=b;this.a=a;return this;}
      @Override public VertexConsumer uv2(int block,int sky){
        boolean full=block==240&&sky==240;int lit=full?block:Math.max(block,s.moving);
        float f=full?0:s.weight(lit,sky,s.tint),beam=full?0:s.weight(lit,sky,s.beamTint);
        parent.color((int)(r*s.channel(16,f,beam)),(int)(g*s.channel(8,f,beam)),(int)(b*s.channel(0,f,beam)),a);return super.uv2(lit,sky);
      }
    };
  }
  private static final class Lit extends LitVertices {
    private final Sample sample;
    Lit(VertexConsumer v,Sample s){super(v);sample=s;}
    @Override public void vertex(float x,float y,float z,float r,float g,float b,float a,float u,float v,int overlay,int light,float nx,float ny,float nz){
      int visual=LightField.visualLight(light,sample.moving),block=visual&255,sky=light>>>16&255;
      boolean full=light==LightTexture.FULL_BRIGHT;
      float f=full?0:sample.weight(block,sky,sample.tint),beam=full?0:sample.weight(block,sky,sample.beamTint);
      parent.vertex(x,y,z,r*sample.channel(16,f,beam),g*sample.channel(8,f,beam),b*sample.channel(0,f,beam),a,u,v,overlay,visual,nx,ny,nz);
    }
    @Override int movingLight(){return sample.moving;}
    @Override void applyColor(int r,int g,int b,int a,int block,int sky){
      boolean full=block==240&&sky==240;
      float f=full?0:sample.weight(block,sky,sample.tint),beam=full?0:sample.weight(block,sky,sample.beamTint);
      parent.color(Math.round(r*sample.channel(16,f,beam)),Math.round(g*sample.channel(8,f,beam)),Math.round(b*sample.channel(0,f,beam)),a);
    }
  }
}

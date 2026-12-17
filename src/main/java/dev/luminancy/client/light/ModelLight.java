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
  private record Sample(int red,int green,int blue,int moving,int spectralShare){
    float weight(int block,int sky){return LightField.tintFactor(ClientLighting.strength,block,sky*ClientLighting.day,spectralShare);}
  }
  private static Sample sample(BlockPos p){
    if(!worldPass)return null;
    var page=ClientLighting.pages.get(net.minecraft.core.SectionPos.asLong(p));
    int i=(p.getY()&15)<<8|(p.getZ()&15)<<4|(p.getX()&15);
    int t=page==null?0:page.tint()[i],b=page==null?0:page.moving()[i],color=HeldLanterns.lightAt(p),held=color>>>24;
    if(held==0)return t==0&&b==0?null:new Sample(t>>16&255,t>>8&255,t&255,b,t>>>24);
    return new Sample(combine(t>>16&255,color>>16&255,held),combine(t>>8&255,color>>8&255,held),
        combine(t&255,color&255,held),Math.max(b,held),t>>>24);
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
    if(buffers instanceof Buffers||!worldPass||ClientLighting.pages.isEmpty()&&!HeldLanterns.active())return buffers;
    var s=sample(pos);return s==null?buffers:new Buffers(buffers,s);
  }
  public static VertexConsumer particle(VertexConsumer out,Particle p){
    if(!worldPass||ClientLighting.pages.isEmpty()&&!HeldLanterns.active())return out;
    var s=sample(BlockPos.containing(p.getPos()));if(s==null)return out;
    // Particle format is position, UV, color, light. Hold its color until the light value is known.
    return new VertexConsumerWrapper(out){
      int r,g,b,a;
      @Override public VertexConsumer color(int r,int g,int b,int a){this.r=r;this.g=g;this.b=b;this.a=a;return this;}
      @Override public VertexConsumer uv2(int block,int sky){
        boolean full=block==240&&sky==240;int lit=full?block:Math.max(block,s.moving);
        float f=full?0:s.weight(lit,sky);
        parent.color((int)(r*(1-s.red*f)),(int)(g*(1-s.green*f)),(int)(b*(1-s.blue*f)),a);return super.uv2(lit,sky);
      }
    };
  }
  private static final class Lit extends LitVertices {
    private final Sample sample;
    Lit(VertexConsumer v,Sample s){super(v);sample=s;}
    @Override public void vertex(float x,float y,float z,float r,float g,float b,float a,float u,float v,int overlay,int light,float nx,float ny,float nz){
      int visual=LightField.visualLight(light,sample.moving),block=visual&255,sky=light>>>16&255;
      float f=light==LightTexture.FULL_BRIGHT?0:sample.weight(block,sky);
      parent.vertex(x,y,z,r*(1-sample.red*f),g*(1-sample.green*f),b*(1-sample.blue*f),a,u,v,overlay,visual,nx,ny,nz);
    }
    @Override int movingLight(){return sample.moving;}
    @Override void applyColor(int r,int g,int b,int a,int block,int sky){
      float f=block==240&&sky==240?0:sample.weight(block,sky);
      parent.color(Math.round(r*(1-sample.red*f)),Math.round(g*(1-sample.green*f)),Math.round(b*(1-sample.blue*f)),a);
    }
  }
}

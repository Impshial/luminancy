package dev.luminancy.client;

import com.mojang.blaze3d.vertex.*;
import dev.luminancy.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;

/** The same scrolling material occupies a bottom-up vessel or a flat-bottomed chamber. */
public final class SpectraReservoirRenderer implements BlockEntityRenderer<SpectraReservoirBlockEntity> {
  static final net.minecraft.resources.ResourceLocation TEXTURE=Luminancy.id("textures/misc/bound_spectra.png");
  static final int FRAMES=SpectraAnimation.FRAMES;
  private static final RenderType ENERGY=RenderType.entityTranslucent(TEXTURE);
  public SpectraReservoirRenderer(BlockEntityRendererProvider.Context c){}
  @Override public void render(SpectraReservoirBlockEntity d,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay){
    if(d.mounted() && !d.initialized())return;
    var level=d.getLevel();
    var pos=d.getBlockPos();
    var contents=d.contents();
    var state=d.mounted()?RitualView.forPylon(pos.below()):null;
    float t=RitualView.mountFrame(state,pos.below(),level.getGameTime(),partial);
    pose.pushPose();
    var binding=BindingEffects.mount(pos.below());
    if(binding!=null)t=binding.frame(partial);
    if(d.mounted())pose.translate(0,RitualMotion.cap(t),0);
    reservoir(pose,buffers,level.getGameTime(),pos.asLong(),contents.color(),
        displayed(d,state,t),LuminaConfig.RESERVOIR_SU.get());
    if(d.mounted()){
      net.minecraft.client.Minecraft.getInstance().getBlockRenderer().renderSingleBlock(
          SpectraEquipment.RESERVOIR.get().defaultBlockState(),pose,buffers,light,overlay,
          net.minecraftforge.client.model.data.ModelData.EMPTY,null);
    }
    pose.popPose();
  }
  private static float displayed(SpectraReservoirBlockEntity d,RitualAreas.State state,float t){
    var binding=BindingEffects.mount(d.getBlockPos().below());
    if(binding!=null)return RitualMotion.units(t,d.contents().units(),binding.debit(),binding.paid());
    return RitualMotion.units(t,d.contents().units(),state==null?0:state.lane(d.getBlockPos().below()),state!=null && state.paid());
  }
  public static net.minecraft.network.chat.Component label(SpectraReservoirBlockEntity d){
    var pos=d.getBlockPos().below();
    var state=d.mounted()?RitualView.forPylon(pos):null;
    float t=RitualView.mountFrame(state,pos,d.getLevel().getGameTime(),net.minecraft.client.Minecraft.getInstance().getFrameTime());
    var binding=BindingEffects.mount(pos);
    if(binding!=null)t=binding.frame(net.minecraft.client.Minecraft.getInstance().getFrameTime());
    return new SpectraContents(d.contents().color(),Math.round(displayed(d,state,t))).label(LuminaConfig.RESERVOIR_SU.get());
  }
  static void reservoir(PoseStack pose,MultiBufferSource buffers,long ticks,long offset,Optics.Color color,float units,int capacity){
    if(color!=null && units>0 && capacity>0)
      renderFill(pose,buffers,ticks,offset,color,Math.min(1,units/capacity),false);
  }
  static void chamber(OpticDevice d,float partial,PoseStack pose,MultiBufferSource buffers){
    var fill=OpticalEffects.collectorFill(d,partial);
    if(fill.color()!=null&&fill.units()>0)renderFill(pose,buffers,d.getLevel().getGameTime(),d.getBlockPos().asLong(),
        fill.color(),(float)Math.min(1,fill.units()/fill.capacity()),true);
  }
  static void renderFill(PoseStack pose,MultiBufferSource buffers,long ticks,long offset,Optics.Color c,float fill,boolean chamber){
    int tint=c.rgb|0xff000000;
    float phase=SpectraAnimation.frame(ticks,offset,c)/(float)FRAMES;
    pose.pushPose();pose.translate(.5,0,.5);pose.scale(1/16f,1/16f,1/16f);
    var out=buffers.getBuffer(ENERGY);
    if(chamber){
      // Reveal the same animated tile on every wall, anchored at the bottom as the level rises.
      band(pose,out,1.96f,1.96f+5.78f*fill,2.38f,2.38f,tint,phase,true,1,1-fill,1);
    }else{
      float top=1+12.8f*fill;
      // Start the slope below the first glass step so the fluid stays inside both shoulders.
      reservoirBand(pose,out,1,Math.min(top,10),5.7f,5.7f,tint,phase,top<=10);
      if(top>10)reservoirBand(pose,out,10,Math.min(12,top),5.7f,5.7f-((Math.min(12,top)-10)*1.02f),tint,phase,top<=12);
      if(top>12)reservoirBand(pose,out,12,top,3.66f,3.66f,tint,phase,true);
    }
    pose.popPose();
  }
  private static void reservoirBand(PoseStack pose,VertexConsumer out,float bottom,float top,float r0,float r1,int rgb,float phase,boolean lid){
    band(pose,out,bottom,top,r0,r1,rgb,phase,lid,.5f,top/16+.12f,bottom/16+.12f);
  }
  private static void band(PoseStack pose,VertexConsumer out,float bottom,float top,float r0,float r1,int rgb,float phase,
                           boolean lid,float uWidth,float vTop,float vBottom){
    int sides=4;double angle=Math.PI/4;float scale=1.41421356f;
    for(int i=0;i<sides;i++){
      double a=angle+i*2*Math.PI/sides,b=a+2*Math.PI/sides;
      float ax=(float)Math.cos(a)*scale,az=(float)Math.sin(a)*scale,bx=(float)Math.cos(b)*scale,bz=(float)Math.sin(b)*scale;
      v(pose,out,ax*r0,bottom,az*r0,0,vBottom,rgb,phase);v(pose,out,ax*r1,top,az*r1,0,vTop,rgb,phase);
      v(pose,out,bx*r1,top,bz*r1,uWidth,vTop,rgb,phase);v(pose,out,bx*r0,bottom,bz*r0,uWidth,vBottom,rgb,phase);
    }
    if(lid){
      v(pose,out,-r1,top,-r1,0,0,rgb,phase);v(pose,out,-r1,top,r1,0,1,rgb,phase);
      v(pose,out,r1,top,r1,1,1,rgb,phase);v(pose,out,r1,top,-r1,1,0,rgb,phase);
    }
  }
  private static void v(PoseStack pose,VertexConsumer v,float x,float y,float z,float u,float w,int rgb,float phase){
    v.vertex(pose.last().pose(),x,y,z).color(rgb>>16&255,rgb>>8&255,rgb&255,rgb>>>24).uv(u,phase+Mth.clamp(w,0,.999f)/FRAMES).overlayCoords(OverlayTexture.NO_OVERLAY)
      .uv2(LightTexture.FULL_BRIGHT).normal(0,1,0).endVertex();
  }
}

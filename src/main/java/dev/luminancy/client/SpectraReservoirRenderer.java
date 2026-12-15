package dev.luminancy.client;

import com.mojang.blaze3d.vertex.*;
import dev.luminancy.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;

/** The same scrolling material occupies a bottom-up vessel or a center-growing crystal. */
public final class SpectraReservoirRenderer implements BlockEntityRenderer<SpectraReservoirBlockEntity> {
  private static final RenderType ENERGY=RenderType.entityTranslucent(Luminancy.id("textures/misc/bound_spectra.png"));
  public SpectraReservoirRenderer(BlockEntityRendererProvider.Context c){}
  @Override public void render(SpectraReservoirBlockEntity d,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay){
    var contents=d.contents();if(contents.units()==0)return;
    float fill=Mth.clamp(contents.units()/(float)LuminaConfig.RESERVOIR_SU.get(),0,1);
    renderFill(pose,buffers,d.getBlockPos(),d.getLevel().getGameTime(),partial,contents.color(),fill,false);
  }
  static void crystal(OpticDevice d,float partial,PoseStack pose,MultiBufferSource buffers){
    var contents=d.contents();double amount=contents.units();int cap=SpectraEquipment.collectorCapacity();var color=contents.color();
    var s=OpticalEffects.collecting(d.getBlockPos());if(s!=null){
      var g=s.gains().get(d.getBlockPos());color=g.color();cap=g.capacity();amount=g.initial()+g.amount()*OpticalEffects.fraction(s,d.getLevel().getGameTime(),partial);
    }
    if(color!=null&&amount>0)renderFill(pose,buffers,d.getBlockPos(),d.getLevel().getGameTime(),partial,color,(float)Math.min(1,amount/cap),true);
  }
  private static void renderFill(PoseStack pose,MultiBufferSource buffers,BlockPos p,long ticks,float partial,Optics.Color c,float fill,boolean crystal){
    int frame=(int)((Math.floorMod(p.asLong(),192)+ticks)/3%64);
    float phase=frame/64f;
    pose.pushPose();pose.translate(.5,crystal?.25:0,.5);pose.scale(1/16f,1/16f,1/16f);
    var out=buffers.getBuffer(ENERGY);
    if(crystal){
      float size=Math.max(.08f,(float)Math.cbrt(fill));
      pose.scale(size,size,size);band(pose,out,-1.69f,0,.78f,1.95f,c.rgb,phase,true);band(pose,out,0,1.69f,1.95f,.78f,c.rgb,phase,true);
    }else{
      float top=1+12.8f*fill;
      band(pose,out,1,Math.min(top,11),5.7f,5.7f,c.rgb,phase,false);
      if(top>11)band(pose,out,11,Math.min(13,top),5.7f,5.7f-((Math.min(13,top)-11)*1.02f),c.rgb,phase,false);
      if(top>13)band(pose,out,13,top,3.66f,3.66f,c.rgb,phase,false);
    }
    pose.popPose();
  }
  private static void band(PoseStack pose,VertexConsumer out,float bottom,float top,float r0,float r1,int rgb,float phase,boolean facet){
    int sides=facet?8:4;double angle=facet?Math.PI/8:Math.PI/4;float scale=facet?1.08f:1.41421356f;
    for(int i=0;i<sides;i++){
      double a=angle+i*2*Math.PI/sides,b=a+2*Math.PI/sides;
      float ax=(float)Math.cos(a)*scale,az=(float)Math.sin(a)*scale,bx=(float)Math.cos(b)*scale,bz=(float)Math.sin(b)*scale;
      v(pose,out,ax*r0,bottom,az*r0,0,bottom/16,rgb,phase);v(pose,out,ax*r1,top,az*r1,0,top/16,rgb,phase);
      v(pose,out,bx*r1,top,bz*r1,.5f,top/16,rgb,phase);v(pose,out,bx*r0,bottom,bz*r0,.5f,bottom/16,rgb,phase);
      v(pose,out,0,top,0,.25f,.5f,rgb,phase);v(pose,out,bx*r1,top,bz*r1,.5f,0,rgb,phase);
      v(pose,out,ax*r1,top,az*r1,0,0,rgb,phase);v(pose,out,0,top,0,.25f,.5f,rgb,phase);
    }
  }
  private static void v(PoseStack pose,VertexConsumer v,float x,float y,float z,float u,float w,int rgb,float phase){
    v.vertex(pose.last().pose(),x,y,z).color(rgb>>16,rgb>>8&255,rgb&255,255).uv(u,phase+Mth.clamp(w+.12f,0,.999f)/64f).overlayCoords(OverlayTexture.NO_OVERLAY)
      .uv2(LightTexture.FULL_BRIGHT).normal(0,1,0).endVertex();
  }
}

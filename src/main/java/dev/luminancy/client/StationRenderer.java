package dev.luminancy.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import dev.luminancy.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;

/** Moving parts in the same south-facing, 16-pixel coordinate system as machine_models.py. */
final class StationRenderer implements BlockEntityRenderer<Station> {
  private static final RenderType PARTS=RenderType.entityCutoutNoCull(
      Luminancy.id("textures/block/workshop/machines/moving.png"));
  private static final int[] GEMS={0xff2525,0xff8320,0xffdc22,0x4df548,0x17e4d2,0x337bff,0xc258ff};
  private static final float TAU=Mth.TWO_PI;
  private static final int COPPER=0,PAGE=1,COVER=2,GOLD=3,PLAIN=4,SWIRL=5;
  private static final int WHITE=0xffffff,FULL=LightTexture.FULL_BRIGHT;

  private record Mesh(PoseStack pose,VertexConsumer out,int light,int overlay) {
    void vertex(Vec3 v,float u,float w,int tile,int rgb,int brightness){
      out.vertex(pose.last().pose(),(float)v.x,(float)v.y,(float)v.z)
          .color(rgb>>16&255,rgb>>8&255,rgb&255,255)
          .uv(((tile%4)*16+.1f+15.8f*u)/64,((tile/4)*16+.1f+15.8f*w)/64)
          .overlayCoords(overlay).uv2(brightness).normal(0,1,0).endVertex();
    }
    void quad(Vec3 a,Vec3 b,Vec3 c,Vec3 d,int tile,int rgb,int brightness){
      vertex(a,0,1,tile,rgb,brightness);vertex(b,1,1,tile,rgb,brightness);
      vertex(c,1,0,tile,rgb,brightness);vertex(d,0,0,tile,rgb,brightness);
    }
    void box(int tile,int rgb,int brightness,double x,double y,double z,double dx,double dy,double dz){
      double l=x-dx/2,r=x+dx/2,b=y-dy/2,t=y+dy/2,n=z-dz/2,f=z+dz/2;
      var a=new Vec3(l,b,n);var u=new Vec3(l,t,n);var e=new Vec3(r,b,n);var v=new Vec3(r,t,n);
      var h=new Vec3(l,b,f);var j=new Vec3(l,t,f);var k=new Vec3(r,b,f);var m=new Vec3(r,t,f);
      quad(j,m,v,u,tile,rgb,brightness);
      quad(a,e,k,h,tile,shade(rgb,.54),brightness);
      quad(h,k,m,j,tile,shade(rgb,.83),brightness);
      quad(e,a,u,v,tile,shade(rgb,.83),brightness);
      quad(k,e,v,m,tile,shade(rgb,.68),brightness);
      quad(a,h,j,u,tile,shade(rgb,.68),brightness);
    }
    void book(){
      pose.pushPose();
      pose.translate(24,19.4,9);pose.mulPose(Axis.XP.rotationDegrees(45));
      for(int sign:new int[]{-1,1}){
        pose.pushPose();pose.mulPose(Axis.ZP.rotationDegrees(sign*6));
        box(COVER,WHITE,light,sign*2.37,.03,-.34,4.73,.32,4.62);
        box(PAGE,WHITE,light,sign*2.23,.365,-.34,4.42,.42,4.25);
        for(int end:new int[]{-1,1})
          box(GOLD,WHITE,light,sign*4.55,.23,end*1.92-.34,.64,.63,.73);
        pose.popPose();
      }
      box(COVER,WHITE,light,0,.02,-.34,.48,.38,4.65);
      pose.popPose();
    }
    private static Vec3 point(double angle,double radius,double depth){
      return new Vec3(Math.cos(angle)*radius,Math.sin(angle)*radius,depth);
    }
    void jewel(int color){
      // Two bevels around a small table facet. Show the cut from either side of the orbit.
      for(int i=0;i<8;i++){
        double a=i*Math.PI/4,b=(i+1)*Math.PI/4;
        var p=point(a,.8,0);var q=point(b,.8,0);
        int rim=shade(color,.76+.22*Math.sin(a)-.09*Math.cos(a));
        for(int sign=-1;sign<=1;sign+=2){
          var s=point(a,.59,sign*.51);var t=point(b,.59,sign*.51);
          quad(p,q,t,s,PLAIN,rim,FULL);
          var f=point(a,.36,sign*.67);var g=point(b,.36,sign*.67);
          quad(s,t,g,f,PLAIN,i==2?0xfff5bc:shade(color,.96+.26*Math.sin(a)),FULL);
          var center=new Vec3(0,0,sign*.67);
          quad(f,g,center,center,PLAIN,brighten(color),FULL);
        }
      }
    }
    void orbit(int band,float time){
      pose.pushPose();
      // Fixed outer hoop bearings. Inclined hoops precess around the vertical axis.
      if(band!=0){
        pose.mulPose(Axis.YP.rotation(time*(band==1?.007f:-.005f)+band));
        pose.mulPose(Axis.XP.rotationDegrees(band==1?48:-63));
      }
      pose.mulPose(Axis.ZP.rotation(time*(.012f+band*.005f)+band*.8f));
      double r=6.41-band*.71;
      for(int i=0;i<36;i++){
        double a=i*Math.PI/18,b=(i+1)*Math.PI/18;
        var p=point(a,r+.14,.14);var q=point(b,r+.14,.14);
        var s=point(a,r-.14,.14);var t=point(b,r-.14,.14);
        var P=point(a,r+.14,-.14);var Q=point(b,r+.14,-.14);
        var S=point(a,r-.14,-.14);var T=point(b,r-.14,-.14);
        quad(p,q,t,s,COPPER,WHITE,light);quad(P,S,T,Q,COPPER,WHITE,light);
        quad(P,Q,q,p,COPPER,0xffddbb,light);quad(s,t,T,S,COPPER,0xab907b,light);
      }
      for(int i=band;i<7;i+=3){
        pose.mulPose(Axis.ZP.rotationDegrees(band==0?120:180));
        pose.pushPose();pose.translate(r,0,0);jewel(GEMS[i]);pose.popPose();
      }
      pose.popPose();
    }
    void orrery(Station s,float time,MultiBufferSource buffers){
      if(s.hasBook()&&s.getLevel().getBlockState(s.getBlockPos().relative(s.getBlockState().getValue(StationBlock.FACING).getCounterClockWise()).above())
          ==s.getBlockState().setValue(StationBlock.RIGHT,true).setValue(StationBlock.TOP,true))book();
      pose.translate(8,24.35,8);
      for(int band=0;band<3;band++)orbit(band,time);
      if(s.sample().isEmpty())return;
      for(int i=0;i<6;i++){
        double a=i*2.4+time*.05,h=Math.sin(time*.096+i*4);
        double size=.09+.08*Math.sin(time*.19+i);
        box(PLAIN,0xbc74ff,FULL,Math.sin(a)*2.74,h*2.16,Math.cos(a)*2.74,size,size*1.5,size);
      }
      pose.mulPose(Axis.YP.rotation(time*.027f));pose.scale(3.18f,3.18f,3.18f);
      var mc=Minecraft.getInstance();
      if(s.sample().startsWith("block/")){
        var id=net.minecraft.resources.ResourceLocation.tryParse(s.sample().substring(6));
        var block=id==null?null:net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(id);
        if(block!=null){pose.translate(-.5,-.5,-.5);mc.getBlockRenderer().renderSingleBlock(block.defaultBlockState(),pose,buffers,light,overlay);}
      }else mc.getItemRenderer().renderStatic(Station.material(s.sample()),ItemDisplayContext.NONE,light,overlay,pose,buffers,s.getLevel(),0);
    }
    void alchemy(Station s,float time){
      pose.translate(8,0,8);
      int total=0;
      for(int i=0;i<7;i++)total+=s.tanks.get(i).units();
      if(total==0)return;
      double y=20.82+1.10*total/700;
      if(s.running()){
        for(int i=0;i<5;i++){
          double a=i*TAU/5+time*.05,h=1.05+.41*Math.sin(time*.51+i*2);
          box(PLAIN,0x9627e9,FULL,.4*Math.cos(a),16.28+h/2,.4*Math.sin(a),.43,h,.43);
        }
        box(PLAIN,0xffbfff,FULL,0,17.1,0,.64,1.64,.64);
      }
      // A common horizontal surface with exact angular shares, even for repeated tank colors.
      double rotation=time*.024,start=0;
      for(var color:LibrumCatalog.COLORS){
        int amount=s.tanks.total(color);
        if(amount==0)continue;
        int rgb=color==Optics.Color.CYAN?0x1eecce:color.rgb;
        double sweep=TAU*amount/total;
        int count=(int)Math.ceil(36d*amount/total);
        for(int i=0;i<count;i++){
          double a=start+sweep*i/count,b=start+sweep*(i+1)/count;
          for(int ring=0;ring<3;ring++){
            double inner=.74*ring,outer=inner+.74;
            poolVertex(a,inner,y,rotation,rgb);
            poolVertex(b,inner,y,rotation,rgb);
            poolVertex(b,outer,y,rotation,rgb);
            poolVertex(a,outer,y,rotation,rgb);
          }
        }
        if(s.running()){
          double u=time*.054+color.ordinal()*.37;
          u-=Math.floor(u);
          double a=rotation+start+sweep*.46,r=1.22+.3*Math.sin(time*.11);
          double size=.38*(1-u)+.08;
          box(PLAIN,brighten(rgb),FULL,Math.cos(a)*r,y+u*3.6,Math.sin(a)*r,size,size,size);
        }
        start+=sweep;
      }
    }
    private void poolVertex(double angle,double radius,double y,double rotation,int rgb){
      // One UV field for the whole mixture, including the shared center and sector seams.
      double a=angle+radius*.32;
      float u=(float)(.5+Math.cos(a)*radius/4.44),v=(float)(.5+Math.sin(a)*radius/4.44);
      vertex(new Vec3(Math.cos(a+rotation)*radius,y,Math.sin(a+rotation)*radius),u,v,SWIRL,rgb,FULL);
    }
  }

  private static int shade(int rgb,double factor){
    return Math.min(255,(int)((rgb>>16&255)*factor))<<16
        | Math.min(255,(int)((rgb>>8&255)*factor))<<8 | Math.min(255,(int)((rgb&255)*factor));
  }
  private static int brighten(int rgb){return ((rgb&0xfefefe)>>1)+0x7f7f7f;}

  private static void wandCrafter(Station s,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay){
    var wand=s.displayedWand();
    if(wand.isEmpty())return;
    long ticks=s.getLevel().getGameTime();
    float transition=Mth.clamp((ticks-s.motionStart()+partial)/7f,0,1);
    float ease=transition*transition*(3-2*transition);
    float lift=s.running()?ease:1-ease;
    pose.translate(8,23.02+lift*1.03,7.42);
    // Freeze the final angle when work pauses and ease back along the shortest arc.
    if(lift>0){
      long end=s.running()?ticks:s.motionStart();
      float angle=Mth.wrapDegrees(((end-s.rollStart())%180+(s.running()?partial:0))*2f);
      pose.mulPose(Axis.XP.rotationDegrees(s.running()?angle:angle*lift));
    }
    // The actual Wand sprite is drawn diagonally, with the head at the upper right.
    pose.mulPose(Axis.ZP.rotationDegrees(-45));
    pose.scale(10.6f,10.6f,10.6f);
    Minecraft.getInstance().getItemRenderer().renderStatic(wand,ItemDisplayContext.NONE,light,overlay,pose,buffers,s.getLevel(),0);
  }

  @Override public void render(Station s,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay){
    var state=s.getBlockState();
    var level=s.getLevel();
    if(level==null||state.getValue(StationBlock.RIGHT)||state.getValue(StationBlock.TOP)
        ||level.getBlockState(s.getBlockPos().above())!=state.setValue(StationBlock.TOP,true))return;
    pose.pushPose();
    pose.scale(.0625f,.0625f,.0625f);
    pose.translate(8,0,8);pose.mulPose(Axis.YP.rotationDegrees(-state.getValue(StationBlock.FACING).toYRot()));pose.translate(-8,0,-8);
    if(s.kind==Magic.Kind.WAND_CRAFTER)wandCrafter(s,partial,pose,buffers,light,overlay);
    else{
      var mesh=new Mesh(pose,buffers.getBuffer(PARTS),light,overlay);
      float time=(level.getGameTime()%628320)+partial;
      if(s.kind==Magic.Kind.ORRERY)mesh.orrery(s,time,buffers);
      else mesh.alchemy(s,time);
    }
    pose.popPose();
  }
}

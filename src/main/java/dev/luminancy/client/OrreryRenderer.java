package dev.luminancy.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.luminancy.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.*;

final class OrreryRenderer implements BlockEntityRenderer<Station> {
  private static final Block[] PLANETS={Blocks.RED_CONCRETE,Blocks.ORANGE_CONCRETE,Blocks.YELLOW_CONCRETE,
      Blocks.EMERALD_BLOCK,Blocks.CYAN_CONCRETE,Blocks.LAPIS_BLOCK,Blocks.AMETHYST_BLOCK};
  private record Model(PoseStack pose,MultiBufferSource buffers,int light,int overlay){
    void box(Block block,double x,double y,double z,float w,float h,float d,boolean bright){
      pose.pushPose();pose.translate(x,y,z);pose.scale(w,h,d);pose.translate(-.5,-.5,-.5);
      Minecraft.getInstance().getBlockRenderer().renderSingleBlock(block.defaultBlockState(),pose,buffers,
          bright?LightTexture.FULL_BRIGHT:light,overlay);pose.popPose();
    }
    void book(){
      pose.pushPose();pose.translate(9.8,8.06,14.4);pose.mulPose(Axis.XP.rotationDegrees(45));
      for(int side:new int[]{-1,1}){
        pose.pushPose();pose.mulPose(Axis.ZP.rotationDegrees(side*8));
        box(Blocks.PURPLE_TERRACOTTA,side*1.72,0,0,3.43f,.33f,4.8f,false);
        for(int edge:new int[]{-1,1})box(Blocks.GOLD_BLOCK,side*3.17,.16,edge*2.1,.72f,.56f,.68f,false);
        box(Blocks.BIRCH_PLANKS,side*1.68,.34,0,3.24f,.46f,4.5f,false);
        box(Blocks.SMOOTH_SANDSTONE,side*1.68,.58,0,3.22f,.12f,4.5f,false);
        for(int i=0;i<5;i++)box(Blocks.BROWN_TERRACOTTA,side*1.62,.655,-1.5+i*.68,2.25f-(i%3)*.4f,.04f,.14f,false);
        pose.popPose();
      }
      box(Blocks.RED_WOOL,.32,.68,1,.34f,.14f,3.5f,false);pose.popPose();
    }
    void ring(int band,float time){
      pose.pushPose();
      pose.mulPose(Axis.YP.rotation(time*(.006f+band*.003f)+band*2.1f));
      pose.mulPose(Axis.XP.rotationDegrees(82-band*30));
      float r=5.94f-band*.65f;
      for(int i=0;i<24;i++){
        pose.mulPose(Axis.YP.rotationDegrees(15));
        box(i%6==0?Blocks.CUT_COPPER:Blocks.COPPER_BLOCK,r,0,0,.31f,.33f,r*.275f,false);
      }
      pose.mulPose(Axis.YP.rotation(time*(.023f+band*.01f)));
      for(int i=band;i<7;i+=3){
        pose.mulPose(Axis.YP.rotationDegrees(band==0?120:180));
        box(PLANETS[i],r,0,0,1.38f,.93f,.93f,true);
        box(PLANETS[i],r,0,0,.94f,1.38f,.94f,true);
        box(PLANETS[i],r,0,0,.92f,.92f,1.38f,true);
        box(Blocks.SEA_LANTERN,r+.15,.15,.705,.3f,.3f,.045f,true);
      }
      pose.popPose();
    }
  }
  @Override public void render(Station s,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay){
    if(s.kind!=Magic.Kind.ORRERY||s.getBlockState().getValue(StationBlock.TOP))return;
    var model=new Model(pose,buffers,light,overlay);
    float time=(s.getLevel().getGameTime()%628320)+partial;
    pose.pushPose();pose.scale(.0625f,.0625f,.0625f);
    pose.translate(8,0,8);pose.mulPose(Axis.YP.rotationDegrees(-s.getBlockState().getValue(StationBlock.FACING).toYRot()));pose.translate(-8,0,-8);
    float fill=5.6f*s.amount()/2000;
    if(fill>0){
      model.box(Blocks.PURPLE_CONCRETE,2.68,2+fill/2,15.73,1.13f,fill,.28f,true);
      model.box(Blocks.AMETHYST_BLOCK,2.68,1.95+fill,15.74,1.14f,.12f,.29f,true);
      model.box(Blocks.MAGENTA_CONCRETE,2.36,2+fill/2,15.89,.18f,fill,.04f,true);
    }
    if(s.hasBook())model.book();
    pose.translate(8,17.1,6.95);
    for(int band=0;band<3;band++)model.ring(band,time);
    if(!s.sample().isEmpty()){
      pose.mulPose(Axis.YP.rotation(.023f*time));pose.scale(4.1f,4.1f,4.1f);
      var mc=Minecraft.getInstance();
      if(s.sample().startsWith("block/")){
        var block=net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(net.minecraft.resources.ResourceLocation.tryParse(s.sample().substring(6)));
        if(block!=null){pose.translate(-.5,-.5,-.5);mc.getBlockRenderer().renderSingleBlock(block.defaultBlockState(),pose,buffers,light,overlay);}
      }else mc.getItemRenderer().renderStatic(Station.material(s.sample()),ItemDisplayContext.FIXED,light,overlay,pose,buffers,s.getLevel(),0);
    }
    pose.popPose();
  }
}

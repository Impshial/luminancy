package dev.luminancy.client;

import com.mojang.blaze3d.vertex.*;
import dev.luminancy.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Shared client entry point for the item, Cradle and external display blocks. */
@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
public final class SoulVesselRenderer extends BlockEntityWithoutLevelRenderer {
  private static final AABB UNIT=new AABB(0,0,0,1,1,1);
  private static final AABB SEAT=new AABB(.5,SoulCradle.CENTER,.5,.5,SoulCradle.CENTER,.5).inflate(SoulCradle.DIAMETER/2);
  private static final RenderType QUARTZ=RenderType.entityCutout(ResourceLocation.tryParse("minecraft:textures/block/quartz_block_side.png"));
  private static final List<Face> SHELL=mesh();
  private static final int PURPLE=0xa455e8;
  private SoulVesselRenderer(){
    super(Minecraft.getInstance().getBlockEntityRenderDispatcher(),Minecraft.getInstance().getEntityModels());
  }
  public static final class Extension implements IClientItemExtensions {
    private SoulVesselRenderer renderer;
    @Override public BlockEntityWithoutLevelRenderer getCustomRenderer(){
      if(renderer==null)renderer=new SoulVesselRenderer();
      return renderer;
    }
  }
  @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers e){
    e.registerBlockEntityRenderer(Luminancy.SOUL_SEAT.get(),ctx->
        (seat,pt,pose,buffers,light,overlay)->render(seat.vessel(),SEAT,pose,buffers,light,overlay));
  }
  @SubscribeEvent public static void reload(RegisterClientReloadListenersEvent e){
    e.registerReloadListener((ResourceManagerReloadListener)manager->SoulPreview.clear());
  }
  @Override public void renderByItem(ItemStack stack,ItemDisplayContext ctx,PoseStack pose,MultiBufferSource buffers,int light,int overlay){
    render(stack,UNIT,pose,buffers,light,overlay);
  }

  /** Bounds use the caller's local coordinates. Does not flush the supplied buffers. */
  public static void render(ItemStack stack,AABB bounds,PoseStack pose,MultiBufferSource buffers,int light,int overlay){
    if(!SoulVessel.isVessel(stack))return;
    var center=bounds.getCenter();
    float size=(float)Math.min(bounds.getXsize(),Math.min(bounds.getYsize(),bounds.getZsize()));
    if(!(size>0))return;
    pose.pushPose();
    try{
      pose.translate(center.x,center.y,center.z);
      pose.scale(size,size,size);
      int color=0xffffff;
      if(SoulVessel.isOccupied(stack)){
        var view=SoulVessel.appearance(stack);
        if(Screen.hasShiftDown()&&SoulPreview.preview(view,pose,buffers,light))return;
        color=tint(view.getString("id"));
      }
      pose.scale(1f/14,1f/14,1f/14);
      var out=buffers.getBuffer(QUARTZ);
      for(var face:SHELL)face.draw(pose.last(),out,color,light,overlay);
    }finally{pose.popPose();}
  }
  static int tint(String id){
    var egg=EntityType.byString(id).map(ForgeSpawnEggItem::fromEntityType).orElse(null);
    return egg==null?PURPLE:egg.getColor(0)&0xffffff;
  }

  // One row of voxels per strip. Skip internal faces and merge runs on the
  // same plane so the inventory and a shelf of vessels share a small mesh.
  private static boolean inside(double x,double y,double z){return x*x+y*y+z*z<=49;}
  private static List<Face> mesh(){
    List<Face> faces=new ArrayList<>();
    for(int axis=0;axis<3;axis++)for(int sign:new int[]{-1,1}){
      int u=(axis+1)%3,v=(axis+2)%3;
      if(sign<0){int tmp=u;u=v;v=tmp;}
      for(int d=-7;d<7;d++)for(int row=-7;row<7;row++){
        int start=-7;
        while(start<7){
          boolean exposed=inside(d+.5,row+.5,start+.5)&&!inside(d+.5+sign,row+.5,start+.5);
          if(!exposed){start++;continue;}
          int end=start+1;
          while(end<7&&inside(d+.5,row+.5,end+.5)&&!inside(d+.5+sign,row+.5,end+.5)
              &&(u!=1||(end!=-1&&end!=1)))end++;
          float[] p=new float[3],n=new float[3];
          p[axis]=d+(sign>0?1:0);p[u]=start;p[v]=row;n[axis]=sign;
          int y=axis==1?d:u==1?start:row;
          faces.add(new Face(p,n,u,v,end-start,y));
          start=end;
        }
      }
    }
    return List.copyOf(faces);
  }
  private record Face(float[] p,float[] n,int u,int v,int length,int y){
    void draw(PoseStack.Pose pose,VertexConsumer out,int rgb,int light,int overlay){
      boolean band=y==-1||y==0;
      float shade=.93f+.07f*n[1]+.009f*y;
      int glint=band?0:Math.max(0,y-3)*9;
      if(band)rgb=0x17151c;
      int r=channel(rgb>>16,shade,glint),g=channel(rgb>>8,shade,glint),b=channel(rgb,shade,glint);
      for(int i=0;i<4;i++){
        int du=i==1||i==2?length:0,dv=i>=2?1:0;
        out.vertex(pose.pose(),p[0]+(u==0?du:v==0?dv:0),p[1]+(u==1?du:v==1?dv:0),p[2]+(u==2?du:v==2?dv:0))
          .color(r,g,b,255).uv((p[u]+du+8)/16,(p[v]+dv+8)/16).overlayCoords(overlay).uv2(light)
          .normal(pose.normal(),n[0],n[1],n[2]).endVertex();
      }
    }
    private static int channel(int value,float shade,int glint){return Math.min(255,(int)((value&255)*shade)+glint);}
  }
}

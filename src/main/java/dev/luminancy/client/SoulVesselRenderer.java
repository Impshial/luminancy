package dev.luminancy.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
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
  private static final RenderType BINDER=RenderType.entityCutout(ResourceLocation.tryParse("luminancy:textures/item/binder_shell.png"));
  private static final int PURPLE=0xa455e8, BLACK=0x100e15, TINT=-1;
  private static final List<Face> SHELL=mesh();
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
        (seat,pt,pose,buffers,light,overlay)->{
          if(seat.vessel().isEmpty()||seat.getLevel()==null)return;
          float angle=((seat.getLevel().getGameTime()%160)+pt)*2.25f;
          render(seat.vessel(),SEAT,pose,buffers,light,overlay,angle);
        });
  }
  @SubscribeEvent public static void reload(RegisterClientReloadListenersEvent e){
    e.registerReloadListener((ResourceManagerReloadListener)manager->SoulPreview.clear());
  }
  @Override public void renderByItem(ItemStack stack,ItemDisplayContext ctx,PoseStack pose,MultiBufferSource buffers,int light,int overlay){
    render(stack,UNIT,pose,buffers,light,overlay);
  }

  /** Bounds use the caller's local coordinates. Does not flush the supplied buffers. */
  public static void render(ItemStack stack,AABB bounds,PoseStack pose,MultiBufferSource buffers,int light,int overlay){
    render(stack,bounds,pose,buffers,light,overlay,0);
  }

  private static void render(ItemStack stack,AABB bounds,PoseStack pose,MultiBufferSource buffers,int light,int overlay,float angle){
    if(!SoulVessel.isVessel(stack))return;
    var center=bounds.getCenter();
    float size=(float)Math.min(bounds.getXsize(),Math.min(bounds.getYsize(),bounds.getZsize()));
    if(!(size>0))return;
    pose.pushPose();
    try{
      pose.translate(center.x,center.y,center.z);
      pose.scale(size,size,size);
      boolean occupied=SoulVessel.isOccupied(stack);
      int color=0xffffff;
      if(occupied){
        var view=SoulVessel.appearance(stack);
        if(Screen.hasShiftDown()&&SoulPreview.preview(view,pose,buffers,light))return;
        color=tint(view.getString("id"));
      }
      // Preview entities already rotate. Only a mounted cube uses this turn.
      if(angle!=0)pose.mulPose(Axis.YP.rotationDegrees(angle));
      pose.scale(.1f,.1f,.1f);
      var out=buffers.getBuffer(BINDER);
      for(var face:SHELL)face.draw(pose.last(),out,occupied,color,light,overlay);
    }finally{pose.popPose();}
  }
  static int tint(String id){
    var egg=EntityType.byString(id).map(ForgeSpawnEggItem::fromEntityType).orElse(null);
    return egg==null?PURPLE:egg.getColor(0)&0xffffff;
  }

  // Eight shell pixels plus one pixel of projection on each side. All
  // display bounds include the caps, so a rack needs no additional offset.
  private static List<Face> mesh(){
    List<Face> faces=new ArrayList<>();
    box(faces,-4,-4,-4,4,4,4,TINT);
    for(int x:new int[]{-4,4})for(int y:new int[]{-4,4})for(int z:new int[]{-4,4})
      box(faces,x-1,y-1,z-1,x+1,y+1,z+1,PURPLE);
    return List.copyOf(faces);
  }

  private static void box(List<Face> faces,int x,int y,int z,int x1,int y1,int z1,int material){
    int[] lo={x,y,z},hi={x1,y1,z1};
    for(int axis=0;axis<3;axis++)for(int sign:new int[]{-1,1}){
      int plane=sign>0?hi[axis]:lo[axis];
      if(material==TINT&&axis!=1){
        // Split the sides on the same two planes instead of overlaying a band.
        faces.add(new Face(axis,sign,plane,-4,-1,lo,hi,TINT));
        faces.add(new Face(axis,sign,plane,-1,1,lo,hi,BLACK));
        faces.add(new Face(axis,sign,plane,1,4,lo,hi,TINT));
      }else faces.add(new Face(axis,sign,plane,y,y1,lo,hi,material));
    }
  }

  private record Face(int axis,int sign,int plane,int bottom,int top,int[] lo,int[] hi,int material){
    void draw(PoseStack.Pose pose,VertexConsumer out,boolean occupied,int tint,int light,int overlay){
      // The three shell axes each have a different mottle. The fourth tile
      // takes the spawn egg color without mixing lavender into it.
      int tile=occupied?3:axis;
      int rgb=material==TINT?tint:material;
      int u=(axis+(sign>0?1:2))%3,v=3-axis-u;
      for(int i=0;i<4;i++){
        int a=coordinate(u,i==1||i==2),b=coordinate(v,i>=2);
        // Solid caps and band sample a single white texel.
        float s=material==TINT?(a+4+(tile%2)*8)/16f:.5f/16;
        float t=material==TINT?(b+4+(tile/2)*8)/16f:.5f/16;
        out.vertex(pose.pose(),axis==0?plane:u==0?a:b,axis==1?plane:u==1?a:b,axis==2?plane:u==2?a:b)
          .color(rgb>>16,(rgb>>8)&255,rgb&255,255).uv(s,t).overlayCoords(overlay).uv2(light)
          .normal(pose.normal(),axis==0?sign:0,axis==1?sign:0,axis==2?sign:0).endVertex();
      }
    }
    private int coordinate(int dimension,boolean upper){
      if(dimension==1)return upper?top:bottom;
      return upper?hi[dimension]:lo[dimension];
    }
  }
}

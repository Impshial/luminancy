package dev.luminancy.client;

import com.mojang.blaze3d.vertex.*;
import dev.luminancy.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID, value=Dist.CLIENT)
public final class OculusView {
  private static final ResourceLocation FRAME = Luminancy.id("textures/gui/oculus.png");
  private static final ResourceLocation GLASS = Luminancy.id("textures/gui/oculus_glass.png");
  private static final ResourceLocation GEMS = Luminancy.id("textures/gui/oculus_gems.png");
  // The aperture in the 256px instrument artwork is centered on (160, 88).
  private static final float PIXEL = .00265f;
  private static final float EYE_DISTANCE = .72f;
  // Size the glass, not the outer frame, in the 70-degree first-person hand projection.
  private static final float GLASS_DIAMETER = 112;
  private static final float VIEW_SCALE = (float) ((2.0 / 3.0) * 2 * EYE_DISTANCE * Math.tan(Math.toRadians(35)) / (GLASS_DIAMETER * PIXEL));
  // Match the seven sockets and the two cuts of each stone in tools/OculusSprites.java.
  private record Socket(Optics.Color color, int x, int y, float u) {
    static Socket at(int i) {
      double angle = i * Math.PI * 2 / LibrumCatalog.COLORS.size();
      return new Socket(LibrumCatalog.COLORS.get(i), (int)Math.round(66*Math.sin(angle)),
          -(int)Math.round(66*Math.cos(angle)), i/8f);
    }
  }
  private static final Socket[] SOCKETS = java.util.stream.IntStream.range(0,LibrumCatalog.COLORS.size())
      .mapToObj(Socket::at).toArray(Socket[]::new);
  private static OculusScan.View view;
  public static void receive(OculusScan.View message) { view = message.raised() ? message : null; }
  @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { view = null; }

  private static boolean raised(LocalPlayer player) {
    return view != null && player != null && player.isUsingItem() && player.getUsedItemHand()==InteractionHand.MAIN_HAND
        && player.getUseItem().is(Luminancy.OCULUS.get());
  }

  @SubscribeEvent public static void crosshair(RenderGuiOverlayEvent.Pre event) {
    var mc=Minecraft.getInstance();
    if(event.getOverlay().id().equals(VanillaGuiOverlay.CROSSHAIR.id()) && mc.options.getCameraType().isFirstPerson()
        && raised(mc.player)) event.setCanceled(true);
  }

  @SubscribeEvent public static void hand(RenderHandEvent event) {
    var mc=Minecraft.getInstance();
    var player=mc.player;
    if(!raised(player))return;
    event.setCanceled(true);
    if(event.getHand()!=InteractionHand.MAIN_HAND)return;
    var buffers=event.getMultiBufferSource();
    var main=player.getMainArm();
    int side=main==HumanoidArm.RIGHT?1:-1, light=event.getPackedLight();
    // Use camera space so walking and the vanilla equip swing cannot move the aperture off the ray.
    PoseStack pose=new PoseStack();
    pose.scale(VIEW_SCALE,VIEW_SCALE,1);
    if(view.target()==null){
      OculusHand.render(pose,buffers,player,main.getOpposite(),-side*.105f,-.15f,-.86f,light);
      pose.pushPose();
      pose.translate(0,0,-.92);
      pose.scale(.23f,.23f,.23f);
      mc.getItemRenderer().renderStatic(player,player.getOffhandItem(),ItemDisplayContext.GUI,false,pose,buffers,
          player.level(),light,OverlayTexture.NO_OVERLAY,player.getId());
      pose.popPose();
      // Submit deferred item layers before the translucent glass writes the nearer depth.
      if (buffers instanceof MultiBufferSource.BufferSource source) source.endBatch();
    }
    OculusHand.render(pose,buffers,player,main,side*.258f,-.208f,-.695f,light);
    pose.translate(0,0,-EYE_DISTANCE);
    pose.scale(PIXEL,-PIXEL,PIXEL);
    layer(buffers, pose, side, light, RenderType.entityTranslucentEmissive(GLASS));
    pose.translate(0,0,.1);
    layer(buffers, pose, side, light, RenderType.entityTranslucent(FRAME));
    pose.translate(0,0,.1);
    // Draw each stone once. The discovery mask chooses the resting or illuminated facet artwork.
    // The unshaded textured pass keeps facet highlights independent of camera pitch.
    var gems=buffers.getBuffer(RenderType.text(GEMS));
    for (var socket:SOCKETS) {
      boolean lit = view.mask()>0 && (view.mask() & (1<<socket.color.ordinal()))!=0;
      float x=-side*socket.x, y=socket.y, u=socket.u, v=lit ? .5f : 0;
      facet(gems,pose,x-8,y-8,u,v);
      facet(gems,pose,x-8,y+8,u,v+.5f);
      facet(gems,pose,x+8,y+8,u+.125f,v+.5f);
      facet(gems,pose,x+8,y-8,u+.125f,v);
    }
    pose.translate(0,0,.1);
    if(view.mask()<0){
      float progress=Mth.clamp((player.level().getGameTime()-view.started()+event.getPartialTick())/OculusScan.DURATION,0,1);
      arc(pose,buffers,80,0,progress*360,2,0xffe0a1);
    }else if(view.mask()==0){
      text(pose,buffers,Component.translatable("luminancy.oculus.empty"),0,-43,.7f,0xe5d6ee);
    }else{
      float halfWidth=GLASS_DIAMETER*.75f*mc.getWindow().getWidth()/Math.max(1,mc.getWindow().getHeight());
      for(var socket:SOCKETS){
        var color=socket.color;
        if((view.mask() & (1<<color.ordinal()))==0)continue;
        var name=color.spectrumName();
        float x=-side*socket.x, y=socket.y*1.14f;
        float start=(float)Math.sqrt(84*84-y*y);
        float width=mc.font.width(name);
        if(Math.abs(socket.y)>50 || halfWidth-start-4 < width*.5f){
          text(pose,buffers,name,x*.61f,socket.y*.65f,.7f,color.rgb);
        }else{
          float scale=Math.min(.7f,(halfWidth-start-4)/width);
          text(pose,buffers,name,Math.copySign(start+width*scale*.5f,x),y,scale,color.rgb);
        }
      }
    }
  }

  private static void facet(VertexConsumer out,PoseStack pose,float x,float y,float u,float v) {
    out.vertex(pose.last().pose(),x,y,0).color(255,255,255,255).uv(u,v).uv2(LightTexture.FULL_BRIGHT).endVertex();
  }

  private static void layer(MultiBufferSource buffers, PoseStack pose, int side, int light, RenderType type) {
    var layer = buffers.getBuffer(type);
    vertex(layer,pose,side*160,-88,0,0,light);
    vertex(layer,pose,side*160,168,0,1,light);
    vertex(layer,pose,-side*96,168,1,1,light);
    vertex(layer,pose,-side*96,-88,1,0,light);
  }
  private static void vertex(VertexConsumer out,PoseStack p,float x,float y,float u,float v,int light) {
    out.vertex(p.last().pose(),x,y,0).color(255,255,255,255).uv(u,v).overlayCoords(OverlayTexture.NO_OVERLAY)
        .uv2(light).normal(p.last().normal(),0,0,1).endVertex();
  }
  private static void arc(PoseStack p,MultiBufferSource buffers,float radius,float start,float end,float width,int rgb){
    var out=buffers.getBuffer(RenderType.textBackground());
    for(float a=start;a<end;a+=5){
      float b=Math.min(end,a+5);
      point(out,p,radius-width/2,a,rgb);point(out,p,radius-width/2,b,rgb);
      point(out,p,radius+width/2,b,rgb);point(out,p,radius+width/2,a,rgb);
    }
  }
  private static void point(VertexConsumer out,PoseStack p,float r,float deg,int rgb){
    double a=Math.toRadians(deg);
    out.vertex(p.last().pose(),(float)(r*Math.sin(a)),(float)(-r*Math.cos(a)),0)
        .color((rgb>>16)&255,(rgb>>8)&255,rgb&255,255).uv2(LightTexture.FULL_BRIGHT).endVertex();
  }
  private static void text(PoseStack pose,MultiBufferSource buffers,Component label,float x,float y,float scale,int rgb){
    var font=Minecraft.getInstance().font;
    pose.pushPose();
    pose.translate(x,y,0);
    pose.scale(scale,scale,1);
    font.drawInBatch(label,-font.width(label)/2f,-font.lineHeight/2f,0xff000000|rgb,true,pose.last().pose(),buffers,
        Font.DisplayMode.NORMAL,0,LightTexture.FULL_BRIGHT);
    pose.popPose();
  }
}

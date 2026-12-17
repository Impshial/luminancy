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
  // The aperture in the 256px instrument artwork is centered on (160, 88).
  private static final float PIXEL = .00265f;
  private static final float EYE_DISTANCE = .72f;
  // The outer rim measures 160 artwork pixels. Frame it at two-thirds of the 70-degree hand view.
  private static final float VIEW_SCALE = (float) ((2.0 / 3.0) * 2 * EYE_DISTANCE * Math.tan(Math.toRadians(35)) / (160 * PIXEL));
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
    }
    OculusHand.render(pose,buffers,player,main,side*.293f,-.29f,-.695f,light);
    pose.translate(0,0,-EYE_DISTANCE);
    pose.scale(PIXEL,-PIXEL,PIXEL);
    var frame=buffers.getBuffer(RenderType.entityTranslucent(FRAME));
    vertex(frame,pose,side*160,-88,0,0,light);
    vertex(frame,pose,side*160,168,0,1,light);
    vertex(frame,pose,-side*96,168,1,1,light);
    vertex(frame,pose,-side*96,-88,1,0,light);
    // The readout sits slightly in front of the glass. Text stays upright for either hand.
    pose.translate(0,0,1.5);
    if(view.mask()<0){
      float progress=Mth.clamp((player.level().getGameTime()-view.started()+event.getPartialTick())/OculusScan.DURATION,0,1);
      arc(pose,buffers,84,0,progress*360,2,0xffe0a1);
    }else if(view.mask()==0){
      text(pose,buffers,Component.translatable("luminancy.oculus.empty"),0,-98,0xe5d6ee);
    }else{
      for(var color:Optics.Color.values()){
        if((view.mask() & (1<<color.ordinal()))==0)continue;
        double angle=(color.ordinal()-1)*45.0;
        // Mirror the seven illuminated markings with the physical frame, skipping the grip.
        double mark=angle>=225?angle+45:angle;
        double r=Math.toRadians(mark);
        float x=(float)(-side*Math.sin(r)), y=(float)-Math.cos(r);
        float degrees=(float)Math.toDegrees(Math.atan2(x,-y));
        arc(pose,buffers,73,degrees-2.5f,degrees+2.5f,9,color.rgb);
        var name=color.spectrumName();
        float offset=mc.font.width(name)*.5f;
        text(pose,buffers,name,x*88+Math.signum(Math.abs(x)<.05?0:x)*offset,y*96,color.rgb);
      }
    }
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
  private static void text(PoseStack pose,MultiBufferSource buffers,Component label,float x,float y,int rgb){
    var font=Minecraft.getInstance().font;
    font.drawInBatch(label,x-font.width(label)/2f,y-font.lineHeight/2f,0xff000000|rgb,true,pose.last().pose(),buffers,
        Font.DisplayMode.NORMAL,0,LightTexture.FULL_BRIGHT);
  }
}

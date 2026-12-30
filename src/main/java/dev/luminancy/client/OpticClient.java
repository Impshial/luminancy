package dev.luminancy.client;

import dev.luminancy.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID,value=Dist.CLIENT)
public final class OpticClient {
  private static OpticDevice last;
  private static double accumulated;
  static int chamberTint(int amount, int capacity) {
    float fill = net.minecraft.util.Mth.clamp(amount / (float)capacity, 0, 1);
    return net.minecraft.util.FastColor.ARGB32.lerp(fill, 0xffffffff, 0xff8354b3);
  }
  private static OpticDevice target() {
    var mc=Minecraft.getInstance();
    if(mc.screen!=null || mc.player==null || !mc.player.isShiftKeyDown() || mc.player.isSpectator()
        || !(mc.hitResult instanceof BlockHitResult h) || h.getType()!=HitResult.Type.BLOCK
        || !mc.player.canReach(h.getBlockPos(),0)
        || LuminaHooks.get().packingTool(mc.player.getMainHandItem()) || LuminaHooks.get().packingTool(mc.player.getOffhandItem()))return null;
    return mc.level.getBlockEntity(h.getBlockPos()) instanceof OpticDevice d?d:null;
  }
  @SubscribeEvent(priority=EventPriority.HIGHEST)
  public static void scroll(InputEvent.MouseScrollingEvent e) {
    var d=target();if(d!=last){last=d;accumulated=0;} if(d==null)return;
    e.setCanceled(true);double delta=e.getScrollDelta();
    if(Math.signum(delta)!=Math.signum(accumulated))accumulated=0;
    accumulated+=delta;int steps=(int)accumulated;accumulated-=steps;
    int position=Math.round(d.degrees()/OpticDevice.STEP_DEGREES);
    int available=steps>0?OpticDevice.ROTATION_STEPS-position:position;
    for(int i=0;i<Math.min(Math.abs(steps),available);i++) LuminaNetwork.rotate(d.getBlockPos(),Integer.signum(steps));
  }
  @SubscribeEvent public static void hud(RenderGuiOverlayEvent.Post e) {
    if(!e.getOverlay().id().equals(net.minecraftforge.client.gui.overlay.VanillaGuiOverlay.CROSSHAIR.id()))return;
    var d=target();if(d!=last){last=d;accumulated=0;}if(d==null)return;
    var g=e.getGuiGraphics(); int w=Math.min(190,g.guiWidth()-4),x=(g.guiWidth()-w)/2,y=g.guiHeight()/2+10;
    g.fill(x,y,x+w,y+16,0xff4d2e68);g.fill(x+1,y+1,x+w-1,y+15,0xffc392e9);
    g.fill(x+2,y+2,x+w-2,y+14,0xff221729);
    for(int i=0;i<=OpticDevice.ROTATION_STEPS;i++){
      int at=x+11+Math.round((w-22)*i/(float)OpticDevice.ROTATION_STEPS);
      g.fill(at,y+(i%2==0?5:8),at+2,y+12,0xffe7c5fa);
    }
    var font=Minecraft.getInstance().font;String s=d.angleText();
    int width=font.width(s)+4,at=x+11+Math.round((w-22)*d.degrees()/360f);
    int left=Math.max(x+2,Math.min(x+w-width-2,at-width/2));
    g.fill(left,y+2,left+width,y+14,0xff8149a9);g.drawString(font,s,left+2,y+4,0xffffffff,false);
  }
  @Mod.EventBusSubscriber(modid=Luminancy.MOD_ID,bus=Mod.EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
  public static final class Registration {
    @SubscribeEvent public static void geometry(ModelEvent.RegisterGeometryLoaders e) {
      e.register("platform", PlatformModel.LOADER);
    }
    @SubscribeEvent public static void shaders(RegisterShadersEvent e) throws java.io.IOException {
      SpectraBeamMaterial.register(e);
      WandCooldown.register(e);
    }
    @SubscribeEvent public static void setup(FMLClientSetupEvent e){e.enqueueWork(()->{
      MenuScreens.register(Optics.MENU.get(),OpticScreen::new);
      net.minecraft.client.renderer.item.ItemProperties.register(Optics.DEVICES.get(Optics.Kind.SPLITTER).get().asItem(),
          Luminancy.id("lens"),(stack,w,p,i)->OpticMountItem.packedLens(stack)/8f);
      var resonator=Optics.DEVICES.get(Optics.Kind.RESONATOR).get().asItem();
      net.minecraft.client.renderer.item.ItemProperties.register(resonator,Luminancy.id("white_lens"),(stack,w,p,i)->OpticMountItem.packedLens(stack)==8?1:0);
      net.minecraft.client.renderer.item.ItemProperties.register(resonator,Luminancy.id("fuel"),(stack,w,p,i)->{
        var n=net.minecraft.world.item.BlockItem.getBlockEntityData(stack);
        return n!=null && n.getCompound("Tank").getInt("Amount")>0 ? 1 : 0;
      });
      net.minecraft.client.renderer.item.ItemProperties.register(SpectraEquipment.VIAL.get(),Luminancy.id("filled"),(s,w,p,i)->SpectraContents.of(s).units()>0?1:0);
    });}
    @SubscribeEvent public static void colors(RegisterColorHandlersEvent.Item e){
      e.register((stack, layer) -> {
        var data = net.minecraft.world.item.BlockItem.getBlockEntityData(stack);
        return data == null || layer != 0 ? 0xffffffff
            : chamberTint(data.getCompound("Tank").getInt("Amount"), LuminaConfig.RESONATOR_CAPACITY.get());
      }, Optics.DEVICES.get(Optics.Kind.RESONATOR).get().asItem());
      e.register((s,layer)->{var color=SpectraContents.of(s).color();return layer==1&&color!=null?color.rgb:0xffffff;},SpectraEquipment.VIAL.get());
    }
    @SubscribeEvent public static void reload(RegisterClientReloadListenersEvent e){
      e.registerReloadListener((net.minecraft.server.packs.resources.ResourceManagerReloadListener)m->{SampleImpact.clear();dev.luminancy.client.light.ClientLighting.rendererReset();});
    }
    @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers e){e.registerBlockEntityRenderer(Optics.ENTITY.get(),OpticRenderer::new);e.registerBlockEntityRenderer(SpectraEquipment.SAMPLE.get(),PlatformSampleRenderer::new);e.registerBlockEntityRenderer(SpectraEquipment.STORAGE.get(),SpectraReservoirRenderer::new);}
    @SubscribeEvent public static void models(ModelEvent.RegisterAdditional e) {
      e.register(Luminancy.id("block/reservoir"));
      for(var k:Optics.Kind.values()) e.register(Luminancy.id("block/"+k.id()));
      for(String variant:new String[]{"empty","empty_filled","lens","lens_filled"}) e.register(Luminancy.id("block/resonator_"+variant));
      for(var c:Optics.Color.values()) if(c!=Optics.Color.WHITE) for(String base:new String[]{"splitter"})
        e.register(Luminancy.id("block/"+base+"_"+c.id()));
    }
  }
}

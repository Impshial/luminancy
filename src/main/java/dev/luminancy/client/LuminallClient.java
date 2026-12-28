package dev.luminancy.client;

import dev.luminancy.*;
import java.util.function.Consumer;
import net.minecraft.client.renderer.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(
    modid = Luminancy.MOD_ID,
    bus = Mod.EventBusSubscriber.Bus.MOD,
    value = Dist.CLIENT)
public final class LuminallClient {
  public static void fluid(Consumer<IClientFluidTypeExtensions> consumer) {
    // Vanilla animated still/flow textures retain Minecraft's pixel scale and animation.
    consumer.accept(
        new IClientFluidTypeExtensions() {
          public ResourceLocation getStillTexture() {
            return new ResourceLocation("minecraft:block/water_still");
          }

          public ResourceLocation getFlowingTexture() {
            return new ResourceLocation("minecraft:block/water_flow");
          }

          public int getTintColor() {
            return Luminall.COLOR;
          }
        });
  }

  @SubscribeEvent
  public static void setup(FMLClientSetupEvent event) {
    event.enqueueWork(
        () -> {
          net.minecraft.client.gui.screens.MenuScreens.register(Industry.MENU.get(),AthanorScreen::new);
          net.minecraft.client.gui.screens.MenuScreens.register(Industry.ALTAR_MENU.get(),AltarScreen::new);
          net.minecraft.client.gui.screens.MenuScreens.register(Industry.ARTISAN_MENU.get(),ArtisanScreen::new);
          ItemBlockRenderTypes.setRenderLayer(Luminancy.LANTERN.get(), RenderType.cutout());
          ItemBlockRenderTypes.setRenderLayer(Luminall.SOURCE.get(), RenderType.translucent());
          ItemBlockRenderTypes.setRenderLayer(Luminall.FLOWING.get(), RenderType.translucent());
        });
  }

  @SubscribeEvent
  public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
    event.registerBlockEntityRenderer(Industry.STORAGE.get(),c->IndustryRenderer::tank);
    event.registerBlockEntityRenderer(Industry.LINE.get(),c->IndustryRenderer::line);
    event.registerBlockEntityRenderer(Industry.FURNACE.get(),c->IndustryRenderer::hearth);
    event.registerEntityRenderer(dev.luminancy.Afterimage.TYPE.get(),AfterimageRenderer::new);
    event.registerEntityRenderer(Luminancy.LUMINA_ORB.get(), LuminaOrbRenderer::new);
    event.registerBlockEntityRenderer(Luminancy.INFUSER_BE.get(), InfuserRenderer::new);
    event.registerBlockEntityRenderer(Luminall.TANK_BE.get(), LuminallTankRenderer::new);
    event.registerBlockEntityRenderer(Luminall.COLLECTOR_BE.get(), LuminallTankRenderer::new);
  }

  @SubscribeEvent
  public static void blockColors(RegisterColorHandlersEvent.Block event) {
    event.register(
        (state, level, pos, tint) ->
            switch (state.getValue(FluidSpill.KIND)) {
              case 0 -> Luminall.COLOR;
              case 1 -> 0xff3f76e4;
              default -> -1;
            },
        Luminall.SPILL.get());
  }

  @SubscribeEvent
  public static void colors(RegisterColorHandlersEvent.Item event) {
    // Only the Luminancy stacks are tinted. Resource packs still supply the iron sprite.
    event.register((stack, layer) -> layer == 0 ? 0xff969ba0 : -1, Industry.STEEL.get());
    event.register((stack, layer) -> layer == 0 ? 0xffbf88f5 : -1, Industry.INFUSED_STEEL.get());
    event.register((stack, tint) -> tint == 0 ? Luminall.COLOR : -1, Luminall.BOTTLE.get(), Luminall.CREATIVE_TANK_ITEM.get());
    event.register(
        new net.minecraftforge.client.model.DynamicFluidContainerModel.Colors(),
        Luminall.BUCKET.get());
  }
}

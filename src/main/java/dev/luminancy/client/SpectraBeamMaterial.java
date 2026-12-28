package dev.luminancy.client;

import com.google.common.collect.ImmutableMap;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.luminancy.Luminancy;
import java.io.IOException;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraftforge.client.event.RegisterShadersEvent;

abstract class SpectraBeamMaterial extends RenderType {
  private static ShaderInstance shader,ringShader,mistShader;
  // UV1 carries animation coordinates. Leave UV2 out so dynamic lighting never edits them.
  private static final VertexFormat RING_FORMAT=new VertexFormat(ImmutableMap.of(
      "Position",DefaultVertexFormat.ELEMENT_POSITION,"Color",DefaultVertexFormat.ELEMENT_COLOR,
      "UV0",DefaultVertexFormat.ELEMENT_UV0,"UV1",DefaultVertexFormat.ELEMENT_UV1));
  static final RenderType RITUAL_RING = create("luminancy_ritual_ring", RING_FORMAT,
      VertexFormat.Mode.QUADS, 196608, false, false, CompositeState.builder()
          .setShaderState(new ShaderStateShard(() -> ringShader))
          .setTextureState(new TextureStateShard(SpectraReservoirRenderer.TEXTURE, false, false))
          .createCompositeState(false));
  static final RenderType RITUAL_MIST = create("luminancy_ritual_mist", DefaultVertexFormat.POSITION_COLOR_TEX,
      VertexFormat.Mode.QUADS, 16384, false, true, CompositeState.builder()
          .setShaderState(new ShaderStateShard(() -> mistShader))
          .setDepthTestState(LEQUAL_DEPTH_TEST)
          .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
          .setWriteMaskState(COLOR_WRITE)
          .setCullState(NO_CULL)
          .createCompositeState(false));
  // The indicator is opaque. Write depth so later solid Pylon batches cannot cover it.
  static final RenderType PYLON_BAND = create("luminancy_pylon_band", DefaultVertexFormat.POSITION_COLOR,
      VertexFormat.Mode.QUADS, 512, false, false, CompositeState.builder()
          .setShaderState(POSITION_COLOR_SHADER)
          .setCullState(NO_CULL)
          .createCompositeState(false));
  static final RenderType GUIDE = create("luminancy_alignment_guide", DefaultVertexFormat.POSITION_COLOR,
      VertexFormat.Mode.QUADS, 8192, false, true, CompositeState.builder()
          .setShaderState(POSITION_COLOR_SHADER)
          .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
          .setDepthTestState(LEQUAL_DEPTH_TEST)
          .setWriteMaskState(COLOR_WRITE)
          .setCullState(NO_CULL)
          .createCompositeState(false));
  static final RenderType SAMPLE_GLOW = create("luminancy_sample_glow", DefaultVertexFormat.POSITION_COLOR,
      VertexFormat.Mode.QUADS, 8192, false, false, CompositeState.builder()
          .setShaderState(POSITION_COLOR_SHADER)
          .setTransparencyState(LIGHTNING_TRANSPARENCY)
          .setWriteMaskState(COLOR_WRITE)
          .setCullState(NO_CULL)
          .createCompositeState(false));
  static final RenderType TYPE = create("luminancy_spectra_beam", DefaultVertexFormat.NEW_ENTITY,
      VertexFormat.Mode.QUADS, 131072, false, true, CompositeState.builder()
          .setShaderState(new ShaderStateShard(() -> shader))
          .setTextureState(new TextureStateShard(SpectraReservoirRenderer.TEXTURE, false, false))
          .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
          .createCompositeState(false));

  private SpectraBeamMaterial(String name, VertexFormat format, VertexFormat.Mode mode, int size,
                             boolean affectsCrumbling, boolean sort, Runnable setup, Runnable clear) {
    super(name, format, mode, size, affectsCrumbling, sort, setup, clear);
  }

  static void register(RegisterShadersEvent event) throws IOException {
    event.registerShader(new ShaderInstance(event.getResourceProvider(), Luminancy.id("ritual_ring"),
        RING_FORMAT), loaded -> ringShader = loaded);
    event.registerShader(new ShaderInstance(event.getResourceProvider(), Luminancy.id("ritual_mist"),
        DefaultVertexFormat.POSITION_COLOR_TEX), loaded -> mistShader = loaded);
    event.registerShader(new ShaderInstance(event.getResourceProvider(), Luminancy.id("spectra_beam"),
        DefaultVertexFormat.NEW_ENTITY), loaded -> shader = loaded);
  }
}

package dev.luminancy.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.luminancy.Luminancy;
import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.RegisterShadersEvent;
import org.joml.Matrix4f;

/** Desaturate only the unrecovered portion of the resolved HUD item. */
abstract class WandCooldown extends RenderType {
  private static ShaderInstance shader;
  private static final RenderType TYPE = create("luminancy_wand_cooldown", DefaultVertexFormat.NEW_ENTITY,
      VertexFormat.Mode.QUADS, 16384, false, false, CompositeState.builder()
          .setShaderState(new ShaderStateShard(() -> shader))
          .setTextureState(new TextureStateShard(InventoryMenu.BLOCK_ATLAS, false, false))
          .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
          .createCompositeState(false));

  private WandCooldown(String name, VertexFormat format, VertexFormat.Mode mode, int size,
                       boolean crumbling, boolean sort, Runnable setup, Runnable clear) {
    super(name, format, mode, size, crumbling, sort, setup, clear);
  }

  static void register(RegisterShadersEvent event) throws IOException {
    event.registerShader(new ShaderInstance(event.getResourceProvider(), Luminancy.id("wand_cooldown"),
        DefaultVertexFormat.NEW_ENTITY), loaded -> shader = loaded);
  }

  // The visible wand spans about 102 GUI units. Project onto its axis before
  // rotating the diagonal item sprite, so the boundary always travels cap to tip.
  static void sweep(Matrix4f center, boolean mirrored, float progress) {
    float dx = mirrored ? -center.m00() : center.m00();
    float dy = mirrored ? -center.m01() : center.m01();
    float edge = center.m30() * dx + center.m31() * dy + (progress - .5f) * 104;
    shader.safeGetUniform("Sweep").set(dx, dy, edge);
  }

  static void draw(GuiGraphics gui, ItemStack wand) {
    var mc = Minecraft.getInstance();
    var renderer = mc.getItemRenderer();
    var model = renderer.getModel(wand, mc.level, mc.player, 0);
    var pose = gui.pose();
    pose.translate(0, 0, 150);
    pose.scale(16, -16, 16);
    model = model.applyTransform(ItemDisplayContext.GUI, pose, false);
    pose.translate(-.5, -.5, -.5);
    renderer.renderModelLists(model, wand, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
        pose, gui.bufferSource().getBuffer(TYPE));
    gui.flush();
  }
}

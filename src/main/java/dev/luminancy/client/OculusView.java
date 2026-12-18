package dev.luminancy.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.*;
import dev.luminancy.*;
import java.util.WeakHashMap;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID, value=Dist.CLIENT)
public final class OculusView {
  private static final ResourceLocation FRAME = Luminancy.id("textures/gui/oculus.png");
  private static final ResourceLocation GLASS = Luminancy.id("textures/gui/oculus_glass.png");
  // In lens coordinates the glass is 112 units across, two thirds of the view height.
  private static final float VIEW_HEIGHT = 168;
  private static final int RAISE_TICKS = 5;
  private static final int SEGMENTS = 64;
  private static final float[] CIRCLE_X = new float[SEGMENTS], CIRCLE_Y = new float[SEGMENTS];
  static {
    for (int i=0;i<SEGMENTS;i++) {
      double angle = i*2*Math.PI/SEGMENTS;
      CIRCLE_X[i] = (float)Math.cos(angle);
      CIRCLE_Y[i] = -(float)Math.sin(angle);
    }
  }
  private record Window(Optics.Color color, int x, int y) {
    static Window at(int i) {
      double angle = i*2*Math.PI/LibrumCatalog.COLORS.size();
      return new Window(LibrumCatalog.COLORS.get(i), -(int)Math.round(66*Math.sin(angle)),
          -(int)Math.round(66*Math.cos(angle)));
    }
    boolean lit(int mask) { return mask>0 && (mask & (1<<color.ordinal()))!=0; }
  }
  private static final Window[] WINDOWS = java.util.stream.IntStream.range(0,LibrumCatalog.COLORS.size())
      .mapToObj(Window::at).toArray(Window[]::new);
  private static float previous, lift;
  private static boolean fromHat, keyHeld;
  private static final KeyMapping TOGGLE = new KeyMapping("key.luminancy.hat_lens", KeyConflictContext.IN_GAME,
      InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_I, "key.categories.luminancy");
  private static final WeakHashMap<LivingEntity, Hinge> hinges = new WeakHashMap<>();
  private record Hinge(boolean down, float start, float position) {
    float at(float now) {
      return Mth.clamp(position + (down ? 1 : -1) * (now - start) / RAISE_TICKS, 0, 1);
    }
  }

  public static void hatPose(int id, boolean down) {
    var mc = Minecraft.getInstance();
    if (mc.level == null || !(mc.level.getEntity(id) instanceof LivingEntity wearer)) return;
    float now = wearer.tickCount + mc.getFrameTime();
    var old = hinges.get(wearer);
    hinges.put(wearer, new Hinge(down, now, old == null ? 0 : old.at(now)));
  }

  static float hingeAngle(LivingEntity wearer) {
    var hinge = hinges.get(wearer);
    if (hinge == null) return 0;
    float t = hinge.at(wearer.tickCount + Minecraft.getInstance().getFrameTime());
    return 3.53f * t*t*(3-2*t);
  }

  private static boolean deployed(LocalPlayer player) {
    var hinge = hinges.get(player);
    return hinge != null && hinge.down && VestmentItem.hasLens(player.getItemBySlot(EquipmentSlot.HEAD));
  }

  private static OculusScan.View view;

  @Mod.EventBusSubscriber(modid=Luminancy.MOD_ID, value=Dist.CLIENT, bus=Mod.EventBusSubscriber.Bus.MOD)
  public static final class Overlay {
    @SubscribeEvent public static void setup(net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent event) {
      event.enqueueWork(() -> net.minecraft.client.renderer.item.ItemProperties.register(Luminancy.HAT.get(),
          Luminancy.id("oculus_lens"), (stack,level,wearer,seed) -> VestmentItem.hasLens(stack) ? 1 : 0));
    }
    @SubscribeEvent public static void keys(RegisterKeyMappingsEvent event) { event.register(TOGGLE); }
    @SubscribeEvent public static void register(RegisterGuiOverlaysEvent event) {
      event.registerBelow(VanillaGuiOverlay.HOTBAR.id(), "oculus", OculusView::render);
    }
  }

  public static void receive(OculusScan.View message) { view = message.raised() ? message : null; }

  private static void reset() {
    previous = lift = 0;
    fromHat = false;
    view = null;
  }

  @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { hinges.clear(); reset(); }
  @SubscribeEvent public static void unload(net.minecraftforge.event.level.LevelEvent.Unload event) {
    if (event.getLevel().isClientSide()) { hinges.clear(); reset(); }
  }

  private static boolean using(LocalPlayer player) {
    return player != null && player.isAlive() && player.isUsingItem()
        && player.getUsedItemHand() == InteractionHand.MAIN_HAND && player.getUseItem().is(Luminancy.OCULUS.get());
  }

  @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event) {
    if (event.phase != TickEvent.Phase.END) return;
    var mc = Minecraft.getInstance();
    var player = mc.player;
    while (TOGGLE.consumeClick()) {
      if (!keyHeld && player != null && mc.screen == null && mc.getOverlay() == null && !using(player)
          && VestmentItem.hasLens(player.getItemBySlot(EquipmentSlot.HEAD))) LuminaNetwork.toggleLens();
      keyHeld = true;
    }
    if (!TOGGLE.isDown()) keyHeld = false;
    if (player == null || !player.isAlive()) {
      reset();
      return;
    }
    if (mc.isPaused()) return;
    boolean handheld = using(player);
    boolean hat = !handheld && deployed(player);
    boolean raising = handheld || hat;
    // Finish the exit on the same edge even after the server clears the scan.
    if (raising && fromHat != hat) {
      lift = 0;
      fromHat = hat;
    }
    previous = lift;
    if (!raising) view = null;
    lift = Mth.clamp(lift + (raising ? 1 : -1), 0, RAISE_TICKS);
  }

  private static boolean visible(Minecraft mc) {
    return mc.options.getCameraType().isFirstPerson() && (using(mc.player) || previous > 0 || lift > 0);
  }

  @SubscribeEvent public static void crosshair(RenderGuiOverlayEvent.Pre event) {
    if (event.getOverlay().id().equals(VanillaGuiOverlay.CROSSHAIR.id()) && visible(Minecraft.getInstance()))
      event.setCanceled(true);
  }

  @SubscribeEvent public static void hand(RenderHandEvent event) {
    if (visible(Minecraft.getInstance())) event.setCanceled(true);
  }

  private static void render(ForgeGui gui, GuiGraphics g, float partialTick, int width, int height) {
    var mc = Minecraft.getInstance();
    if (!visible(mc) || mc.options.hideGui || mc.player == null || mc.level == null) return;
    float t = Mth.lerp(partialTick, previous, lift) / RAISE_TICKS;
    if (t <= 0) return;
    float eased = t*t*(3-2*t);
    float scale = Math.min(height / VIEW_HEIGHT, width / VIEW_HEIGHT);
    int side = mc.player.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
    var scan = using(mc.player) || deployed(mc.player) ? view : null;
    var pose = g.pose();
    pose.pushPose();
    try {
      float offset = (1-eased)*(height*.5f + 82*scale);
      pose.translate(width*.5f, height*.5f + (fromHat ? -offset : offset), 0);
      pose.scale(scale, scale, 1);
      if (scan != null && scan.target() == null && !mc.player.getOffhandItem().isEmpty()) {
        // Draw the real sample behind the glass, without the player's offhand or stack count.
        pose.pushPose();
        pose.translate(-24, -24, -200);
        pose.scale(3, 3, 1);
        g.renderItem(mc.player.getOffhandItem(), 0, 0);
        pose.popPose();
      }
      g.flush();
      RenderSystem.disableDepthTest();
      RenderSystem.enableBlend();
      RenderSystem.defaultBlendFunc();
      RenderSystem.setShaderColor(1,1,1,1);
      g.blit(GLASS,-80,-80,160,160,0,0,1024,1024,1024,1024);
      g.blit(FRAME,-80,-80,160,160,0,0,1024,1024,1024,1024);
      int mask = scan == null ? -1 : scan.mask();
      spectra(g, side, mask, mc.level.getGameTime());
      for (var window:WINDOWS)
        if (window.lit(mask)) label(g, window.color, side*window.x, window.y, width/(2*scale));
      if (scan != null) subjectName(g, mc, scan);
      if (scan != null && mask < 0) {
        float progress = (mc.level.getGameTime()-scan.started()+partialTick)/OculusScan.DURATION;
        progress(g, Mth.clamp(progress,0,1));
      } else if (mask == 0) {
        text(g,Component.translatable("luminancy.oculus.empty"),0,-43,.7f,0xe5d6ee);
      }
    } finally {
      pose.popPose();
      RenderSystem.enableDepthTest();
      RenderSystem.disableBlend();
    }
  }

  private static void subjectName(GuiGraphics g, Minecraft mc, OculusScan.View scan) {
    Component name;
    var pos = scan.target();
    if (pos == null) {
      var stack = mc.player.getOffhandItem();
      if (stack.isEmpty()) return;
      name = stack.getHoverName();
    } else {
      var state = mc.level.getBlockState(pos);
      if (state.isAir()) return;
      name = state.hasBlockEntity() && mc.level.getBlockEntity(pos) instanceof net.minecraft.world.Nameable named
          && named.hasCustomName() ? named.getCustomName() : state.getBlock().getName();
    }
    // Leave the uppermost row for the red Spectra or the empty result.
    int width = mc.font.width(name);
    if (width <= 150) {
      text(g, name, 0, -32, Math.min(.7f, 78f / Math.max(1, width)), 0xffffff);
      return;
    }
    // Wrap long anvil names between the top Spectra label and the displayed sample.
    var lines = mc.font.split(name, 150);
    if (lines.size() > 2) lines = mc.font.split(name, 190);
    float size = .5f;
    for (var line : lines) size = Math.min(size, 76f / Math.max(1, mc.font.width(line)));
    g.pose().pushPose();
    g.pose().translate(0, -32, 0);
    g.pose().scale(size, size, 1);
    for (int i=0;i<Math.min(2,lines.size());i++) {
      var line = lines.get(i);
      g.drawString(mc.font, line, -mc.font.width(line)/2, (i-1)*(mc.font.lineHeight+1), 0xffffff, true);
    }
    g.pose().popPose();
  }

  // One textured draw for all seven round windows. Use the collector's animation clock and atlas.
  private static void spectra(GuiGraphics g, int side, int mask, long time) {
    RenderSystem.setShader(GameRenderer::getPositionColorTexShader);
    RenderSystem.setShaderTexture(0, SpectraReservoirRenderer.TEXTURE);
    var vertices = Tesselator.getInstance().getBuilder();
    vertices.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR_TEX);
    var matrix = g.pose().last().pose();
    for (var window:WINDOWS) {
      int frame = SpectraReservoirRenderer.frame(time, window.color.ordinal()*23L);
      int rgb = window.color.rgb;
      if (!window.lit(mask)) rgb = (rgb & 0xfcfcfc) >> 2;
      for (int i=0;i<SEGMENTS;i++) {
        int next = (i+1)%SEGMENTS;
        sample(vertices,matrix,side*window.x,window.y,0,0,rgb,frame);
        sample(vertices,matrix,side*window.x,window.y,CIRCLE_X[i],CIRCLE_Y[i],rgb,frame);
        sample(vertices,matrix,side*window.x,window.y,CIRCLE_X[next],CIRCLE_Y[next],rgb,frame);
      }
    }
    BufferUploader.drawWithShader(vertices.end());
    if (mask==0) return;
    // Add a stable floor in the window color. Keep the moving texture visible through it.
    RenderSystem.enableBlend();
    RenderSystem.defaultBlendFunc();
    RenderSystem.setShader(GameRenderer::getPositionColorShader);
    vertices.begin(VertexFormat.Mode.TRIANGLES,DefaultVertexFormat.POSITION_COLOR);
    for (var window:WINDOWS) if (window.lit(mask)) {
      int rgb=window.color.rgb;
      for (int i=0;i<SEGMENTS;i++) {
        int next=(i+1)%SEGMENTS;
        glow(vertices,matrix,side*window.x,window.y,rgb);
        glow(vertices,matrix,side*window.x+8*CIRCLE_X[i],window.y+8*CIRCLE_Y[i],rgb);
        glow(vertices,matrix,side*window.x+8*CIRCLE_X[next],window.y+8*CIRCLE_Y[next],rgb);
      }
    }
    BufferUploader.drawWithShader(vertices.end());
  }

  private static void glow(VertexConsumer v, org.joml.Matrix4f m,float x,float y,int rgb) {
    v.vertex(m,x,y,.01f).color(rgb>>16,(rgb>>8)&255,rgb&255,145).endVertex();
  }

  private static void sample(VertexConsumer out, org.joml.Matrix4f matrix, int x, int y,
                             float dx, float dy, int rgb, int frame) {
    out.vertex(matrix,x+8*dx,y+8*dy,0).color(rgb>>16,(rgb>>8)&255,rgb&255,255)
        .uv(.5f+.499f*dx,(frame+.5f+.499f*dy)/SpectraReservoirRenderer.FRAMES).endVertex();
  }

  private static void label(GuiGraphics g, Optics.Color color, int x, int y, float halfWidth) {
    var name = color.spectrumName();
    float width = Minecraft.getInstance().font.width(name);
    float outerY = y*1.14f;
    float start = (float)Math.sqrt(84*84-outerY*outerY);
    if (Math.abs(y)>50 || halfWidth-start-4 < width*.5f) {
      text(g,name,x*.61f,y*.65f,.7f,color.rgb);
    } else {
      float scale = Math.min(.7f,(halfWidth-start-4)/width);
      text(g,name,Math.copySign(start+width*scale*.5f,x),outerY,scale,color.rgb);
    }
  }

  private static void text(GuiGraphics g, Component label, float x, float y, float scale, int rgb) {
    var font = Minecraft.getInstance().font;
    g.pose().pushPose();
    g.pose().translate(x,y,0);
    g.pose().scale(scale,scale,1);
    g.drawString(font,label,-font.width(label)/2,-font.lineHeight/2,0xff000000|rgb,true);
    g.pose().popPose();
  }

  private static void progress(GuiGraphics g, float progress) {
    if (progress <= 0) return;
    var matrix = g.pose().last().pose();
    RenderSystem.setShader(GameRenderer::getPositionColorShader);
    var vertices = Tesselator.getInstance().getBuilder();
    vertices.begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
    int steps = (int)Math.ceil(160*progress);
    for (int i=0;i<=steps;i++) {
      double angle = 2*Math.PI*progress*i/steps;
      float x = (float)Math.sin(angle), y = -(float)Math.cos(angle);
      vertices.vertex(matrix,x*81,y*81,0).color(255,224,161,255).endVertex();
      vertices.vertex(matrix,x*79,y*79,0).color(255,224,161,255).endVertex();
    }
    BufferUploader.drawWithShader(vertices.end());
  }
}

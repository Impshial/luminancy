package dev.luminancy.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import dev.luminancy.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Luminancy.MOD_ID, value = Dist.CLIENT)
public final class LuminaHud {
  private static final ResourceLocation GAUGE = Luminancy.id("textures/gui/wand_gauge.png");
  private static final int LENGTH = 112, WIDTH = 24, CHANNEL = 72, INSET = 8;
  private static ItemStack pulsing = ItemStack.EMPTY;
  private static int visibleSlot = -1;
  private static long pulseStart;

  // Vanilla has already applied the inventory update. The packet is only a visual cue.
  public static void pulse(int slot) {
    var mc = Minecraft.getInstance();
    if (mc.player == null || mc.level == null || mc.options.hideGui || visibleSlot != slot
        || mc.player.getInventory().selected != slot) return;
    pulsing = Lumina.selected(mc.player);
    pulseStart = mc.level.getGameTime();
  }

  @SubscribeEvent
  public static void logout(net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingOut event) {
    visibleSlot = -1;
    pulsing = ItemStack.EMPTY;
  }

  public static void pickup(int orbId, int playerId) {
    var mc = net.minecraft.client.Minecraft.getInstance();
    if (mc.level == null) return;
    var orb = mc.level.getEntity(orbId);
    var player = mc.level.getEntity(playerId);
    if (orb instanceof dev.luminancy.LuminaOrb && player instanceof net.minecraft.world.entity.player.Player)
      mc.particleEngine.add(new net.minecraft.client.particle.ItemPickupParticle(
          mc.getEntityRenderDispatcher(), mc.renderBuffers(), mc.level, orb, player));
  }

  @SubscribeEvent
  public static void hud(RenderGuiEvent.Post event) {
    Minecraft mc = Minecraft.getInstance();
    var player = mc.player;
    ItemStack wand = player == null || mc.options.hideGui ? ItemStack.EMPTY : Lumina.selected(player);
    if (wand.isEmpty()) {
      visibleSlot = -1;
      pulsing = ItemStack.EMPTY;
      return;
    }
    if (wand != pulsing || visibleSlot != player.getInventory().selected) pulsing = ItemStack.EMPTY;
    visibleSlot = player.getInventory().selected;
    double thirds = Lumina.charge(wand) + Lumina.fraction(wand);
    String text = Lumina.formatThirds(thirds) + " / " + Lumina.capacity(wand);
    boolean right = LightingConfig.WAND_POSITION.get() == LightingConfig.Position.BOTTOM_RIGHT;
    boolean vertical = LightingConfig.WAND_ORIENTATION.get() == LightingConfig.Orientation.VERTICAL;
    GuiGraphics g = event.getGuiGraphics();
    int w = g.guiWidth(), h = g.guiHeight();
    int label = mc.font.width(text);
    int span = vertical ? WIDTH + 5 + label + 4 : LENGTH;
    // Reserve both offhand positions. In narrow windows move above the survival bars.
    int clearance = w / 2 - 125 - span;
    int inset = clearance < 3 ? INSET : Math.min(INSET, clearance);
    int bottom = h - INSET;
    if (clearance < 3) bottom = h - (w / 2 >= span + inset + 96 ? 30 : 63);
    int x = right ? w - inset : inset;
    var pose = g.pose();
    pose.pushPose();
    if (vertical) {
      pose.translate(right ? x - WIDTH : x, bottom, 0);
      pose.mulPose(Axis.ZP.rotationDegrees(-90));
    } else {
      pose.translate(x, bottom - WIDTH, 0);
      if (right) pose.scale(-1, 1, 1);
    }
    RenderSystem.enableBlend();
    RenderSystem.disableCull();
    g.blit(GAUGE, 0, 0, 0, 0, LENGTH, WIDTH, LENGTH, 54);
    float fill = (float) (thirds / (3*Lumina.capacity(wand)));
    if (fill > 0) {
      pose.pushPose();
      pose.translate(11, 9, 0);
      pose.scale(fill, 1, 1);
      g.blit(GAUGE, 0, 0, 0, WIDTH, CHANNEL, 6, LENGTH, 54);
      pose.popPose();
    }
    if (pulsing == wand) {
      float age = mc.level.getGameTime() - pulseStart + event.getPartialTick();
      if (age < 0 || age >= 9) pulsing = ItemStack.EMPTY;
      else {
        float alpha = .55f * (1 - age / 9);
        g.setColor(1, 1, 1, alpha);
        g.blit(GAUGE, 0, 0, 0, 30, LENGTH, WIDTH, LENGTH, 54);
        g.setColor(1, 1, 1, 1);
      }
    }
    RenderSystem.enableCull();
    RenderSystem.disableBlend();
    pose.popPose();

    int tx = vertical ? (right ? x - WIDTH - 5 - label : x + WIDTH + 5)
        : x + (right ? -47 : 47) - label / 2;
    int ty = vertical ? bottom - 14 : bottom - WIDTH - 11;
    g.fill(tx - 3, ty - 2, tx + label + 3, ty + mc.font.lineHeight + 2, 0x990d0714);
    g.drawString(mc.font, text, tx, ty, 0xffffffff, true);
  }
}

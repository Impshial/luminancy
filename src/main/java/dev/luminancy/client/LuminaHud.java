package dev.luminancy.client;

import com.mojang.math.Axis;
import dev.luminancy.*;
import java.util.EnumMap;
import net.minecraft.nbt.CompoundTag;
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
  private static final int LENGTH = 112, WIDTH = 39, CHANNEL = 72, INSET = 8;
  private static ItemStack pulsing = ItemStack.EMPTY;
  private static int visibleSlot = -1;
  private static long pulseStart;
  private record Timer(long end, long duration) {}
  private static final EnumMap<Spell, Timer> cooldowns = new EnumMap<>(Spell.class);

  static void syncCooldowns(CompoundTag snapshot) {
    cooldowns.clear();
    for (var spell : Spell.values()) {
      var timer = snapshot.getLongArray(spell.id);
      if (timer.length == 2 && timer[1] > 0) cooldowns.put(spell, new Timer(timer[0], timer[1]));
    }
  }

  static int remaining(Spell s,long tick){
    var timer=cooldowns.get(s);
    return timer==null?0:(int)Math.max(0,timer.end()-tick);
  }

  static float ready(Spell spell, long tick, float partialTick) {
    var timer = cooldowns.get(spell);
    if (timer == null) return 1;
    long remaining = timer.end() - tick;
    if (remaining <= 0) {
      cooldowns.remove(spell);
      return 1;
    }
    return net.minecraft.util.Mth.clamp(1 - (remaining - partialTick) / timer.duration(), 0f, 1f);
  }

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
    cooldowns.clear();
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
    boolean right = LightingConfig.WAND_POSITION.get() == LightingConfig.Position.BOTTOM_RIGHT;
    boolean vertical = LightingConfig.WAND_ORIENTATION.get() == LightingConfig.Orientation.VERTICAL;
    GuiGraphics g = event.getGuiGraphics();
    int w = g.guiWidth(), h = g.guiHeight();
    int span = vertical ? WIDTH : LENGTH;
    // Reserve both offhand positions. In narrow windows move above the survival bars.
    int clearance = w / 2 - 125 - span;
    int inset = clearance < 3 ? INSET : Math.min(INSET, clearance);
    int bottom = h - INSET;
    if (clearance < 3) bottom = h - (w / 2 >= span + inset + 96 ? 30 : 63);
    int x = right ? w - inset : inset;
    var pose = g.pose();
    pose.pushPose();
    if(vertical){
      pose.translate(right?x-WIDTH:x,bottom,0);
      pose.mulPose(Axis.ZP.rotationDegrees(-90));
    }else pose.translate(right?x-LENGTH:x,bottom-WIDTH,0);
    var spell=Spell.active(Spell.accessible(player,wand));
    float progress=ready(spell,mc.level.getGameTime(),event.getPartialTick());
    pose.pushPose();
    pose.translate(56,15,0);
    boolean mirrored = !vertical && right;
    if (progress < 1) WandCooldown.sweep(pose.last().pose(), mirrored, progress);
    pose.mulPose(Axis.ZP.rotationDegrees(mirrored ? 225 : 45));
    pose.scale(5,5,1);
    if (progress < 1) WandCooldown.draw(g, wand);
    else g.renderItem(wand,-8,-8);
    pose.popPose();
    pose.translate(0,11,0);
    float fill=(float)(thirds/(3*Lumina.capacity(wand)));
    g.fill(19,21,93,28,0xee140b21);
    g.fill(20,22,92,27,0xff402651);
    if(fill>0){
      pose.pushPose();pose.translate(20,22,0);pose.scale(fill,5f/6,1);
      g.blit(GAUGE,0,0,0,24,CHANNEL,6,112,54);
      pose.popPose();
    }
    if(pulsing==wand){
      float age=mc.level.getGameTime()-pulseStart+event.getPartialTick();
      if(age<0||age>=9)pulsing=ItemStack.EMPTY;
      else g.fill(20,22,20+Math.round(CHANNEL*fill),27,((int)(155*(1-age/9))<<24)|0xffffff);
    }
    pose.popPose();
    // Keep the name upright above the complete graphic, including vertical wands.
    if(spell!=null){
      var title=spell.title();
      int width=mc.font.width(title);
      float scale=Math.min(1,(LENGTH-4f)/Math.max(1,width));
      int margin=(int)Math.ceil(width*scale/2)+3;
      int center=net.minecraft.util.Mth.clamp(x+(right?-1:1)*span/2,margin,w-margin);
      int top=bottom-(vertical?LENGTH:WIDTH);
      pose.pushPose();
      pose.translate(center,top-2-Math.ceil(mc.font.lineHeight*scale),0);
      pose.scale(scale,scale,1);
      g.drawCenteredString(mc.font,title,0,0,0xfff0db);
      pose.popPose();
    }
  }
}

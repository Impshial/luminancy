package dev.luminancy.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.luminancy.Luminancy;
import dev.luminancy.client.LibrumLayout.Rect;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** Drawing in book coordinates. Each label and sprite has a fixed outer bound. */
final class LibrumArt {
  static final int INK = 0x211624;
  static final int GOLD = 0xfffcdb82;
  static final int RULE = 0x885d3e23;
  private static final ResourceLocation BOOK = texture("librum");
  private static final ResourceLocation CARD = texture("librum_card");
  private static final ResourceLocation SEALED = texture("librum_sealed");
  private static final ResourceLocation SYMBOLS = texture("librum_symbols");
  private final Font font;
  private final GuiGraphics g;
  private final float pixels;
  // The framebuffer scale includes both the GUI scale and the book pose. Snap once,
  // including the centered origin, so each font texel covers a whole number of pixels.
  float textScale(float size) { return Math.max(1,Math.round(size*pixels))/pixels; }
  float snap(float value) { return Math.round(value*pixels)/pixels; }

  LibrumArt(Font font, GuiGraphics graphics) {
    this.font = font;
    g = graphics;
    pixels=(float)net.minecraft.client.Minecraft.getInstance().getWindow().getGuiScale()*g.pose().last().pose().m00();
  }

  private static ResourceLocation texture(String name) { return Luminancy.id("textures/gui/" + name + ".png"); }
  static Component label(String key, Object... args) { return Component.translatable("luminancy.librum." + key, args); }

  void book(LibrumLayout layout) {
    RenderSystem.enableBlend();
    g.blit(BOOK, 14, 6, layout.width()-28, layout.height()-12, 0, 0, 598, 338, 598, 338);
    RenderSystem.disableBlend();
  }

  void fill(Rect rect, int color) { g.fill(rect.x(), rect.y(), rect.right(), rect.bottom(), color); }

  void button(Rect rect, int accent, boolean hover) {
    int x = rect.x(), y = rect.y(), r = rect.right(), b = rect.bottom();
    g.fill(x, y+2, r, b-2, 0xff211625);
    g.fill(x+2, y, r-2, b, 0xff211625);
    g.fill(x+1, y+1, r-1, b-1, accent);
    g.fill(x+3, y+3, r-3, b-3, 0xff524654);
    g.fillGradient(x+4, y+4, r-4, b-5, hover ? 0xffffffff : 0xffe8e6e5, accent == 0xff9842de ? 0xffd7a8ed : 0xffb9b8b9);
    g.fill(x+4, y+4, r-4, y+5, 0xfffefefe);
  }

  void item(ItemStack stack, int cx, int cy, int size) {
    g.pose().pushPose();
    g.pose().translate(cx-size/2f, cy-size/2f, 0);
    g.pose().scale(size/16f, size/16f, 1);
    g.renderItem(stack, 0, 0);
    g.pose().popPose();
  }

  void text(Component value, int x, int cy, int maxWidth, float size, int color, boolean centered) {
    int width=Math.max(1,font.width(value));
    float scale=Math.min(textScale(size),Math.max(1,(int)(maxWidth*pixels/width))/pixels);
    if(width*scale>maxWidth) {
      var shortText=font.substrByWidth(value,Math.max(1,(int)(maxWidth/scale)-font.width("...")));
      var clipped=Component.empty();
      shortText.visit((style,part)->{clipped.append(Component.literal(part).setStyle(style));return java.util.Optional.empty();},
          net.minecraft.network.chat.Style.EMPTY);
      value=clipped.append("...");
    }
    float left = centered ? x - font.width(value)*scale/2 : x;
    g.pose().pushPose();
    g.pose().translate(snap(left), snap(cy - scale*4), 0);
    g.pose().scale(scale, scale, 1);
    g.drawString(font, value, 0, 0, color, false);
    g.pose().popPose();
  }

  void symbol(int u, int v, int w, int h, int x, int y, int width, int height) {
    RenderSystem.enableBlend();
    g.blit(SYMBOLS, x, y, width, height, u, v, w, h, 128, 128);
    RenderSystem.disableBlend();
  }

  void gem(int cx, int cy, int size, int rgb) {
    int x = cx-size/2, y = cy-size/2;
    g.setColor((rgb >> 16 & 255)/255f, (rgb >> 8 & 255)/255f, (rgb & 255)/255f, 1);
    symbol(0,0,16,16,x,y,size,size);
    g.setColor(1,1,1,1);
    symbol(16,0,16,16,x,y,size,size);
  }

  void arrow(Rect box, boolean forward, boolean enabled, boolean hover) {
    if (enabled && hover) fill(box, GOLD);
    g.pose().pushPose();
    g.pose().translate(box.cx(), box.cy(), 0);
    // A half-turn preserves the front face of the textured quad.
    if (forward) g.pose().scale(-1,-1,1);
    if (!enabled) g.setColor(1,1,1,.35f);
    symbol(64,0,16,16,-8,-9,17,19);
    g.setColor(1,1,1,1);
    g.pose().popPose();
  }

  void card(Rect rect, ResearchPreview.Entry entry, int slot) {
    boolean readable = slot < entry.readable().size();
    g.blit(readable ? CARD : SEALED, rect.x(), rect.y(), rect.w(), rect.h(), 0, 0, 158, 85, 158, 85);
    if (!readable) {
      int size = Math.min(rect.w()*31/100, rect.h()*62/100);
      symbol(((slot+1)%3)*32,16,32,32,rect.x()+rect.w()*22/100-size/2,rect.cy()-size/2,size,size);
      for (int i=0; i<3; i++) {
        int cy = rect.y() + rect.h()*(i+1)/4;
        symbol(0,48+slot*16+i*5,41,5,rect.x()+rect.w()*44/100,cy-size/10,rect.w()*46/100,size/5);
      }
      return;
    }
    var card = entry.readable().get(slot);
    int w = rect.w(), h = rect.h(), x = rect.x(), y = rect.y();
    int iconSize = Math.min(w/9,h/5);
    int titleY = y + h*17/100;
    symbol(32+16*slot,0,16,16,x+w/5-iconSize/2,titleY-iconSize/2,iconSize,iconSize);
    text(label(card.name()).copy().withStyle(net.minecraft.ChatFormatting.BOLD),x+w*61/100,titleY,w*61/100,1.42f,INK,true);
    for (int percent : new int[]{30,69}) {
      int line = y+h*percent/100;
      g.fill(x+9,line,rect.right()-9,line+1,0xff74542b);
    }
    int count = card.costs().size();
    int column = (w-18)/count;
    for (int i=0; i<count; i++) {
      var cost = card.costs().get(i);
      int cx = rect.cx()+(2*i+1-count)*column/2;
      gem(cx,y+h*43/100,Math.min(iconSize,h/6),cost.rgb());
      text(label("cost",cost.units()),cx,y+h*60/100,column-2,1.15f,INK,true);
    }
    int cy = y+h*81/100;
    var catalyst = card.catalyst().getDefaultInstance();
    var name = catalyst.getHoverName();
    var prefix = label("catalyst");
    int size = Math.min(17, h/6);
    int chars = font.width(prefix)+font.width(name);
    float scale = Math.min(1.12f,(w-size-26f)/chars);
    int start = rect.cx()-Math.round(chars*scale+size+7)/2;
    text(prefix,start,cy,w,scale,INK,false);
    int iconX = start+Math.round(font.width(prefix)*scale)+4;
    item(catalyst,iconX+size/2,cy,size);
    text(name,iconX+size+3,cy,w,scale,INK,false);
  }
}

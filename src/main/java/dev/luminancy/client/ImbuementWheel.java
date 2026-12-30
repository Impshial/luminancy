package dev.luminancy.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.luminancy.*;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;
import static dev.luminancy.client.WheelLayout.*;

@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID,value=Dist.CLIENT)
public final class ImbuementWheel extends Screen {
  private static long nextSession;
  private final long session=++nextSession;
  private final int slot;
  private final int installed;
  private final ItemStack preview;
  private final List<WheelEntry> entries;
  private final InputConstants.Key binding;
  private final WheelFace face=new WheelFace();
  private WheelLayout layout;
  private Label[] labels;
  private int disabled;

  private ImbuementWheel(int slot,ItemStack held,List<WheelEntry> entries){
    super(Component.translatable(LuminancyKeys.WHEEL.getName()));
    this.slot=slot;
    this.entries=entries;
    binding=LuminancyKeys.WHEEL.getKey();
    preview=held.copy();
    installed=WheelEntry.installed(held);
    disabled=WheelEntry.disabled(held);
  }
  @SubscribeEvent public static void itemName(RenderGuiOverlayEvent.Pre event){
    if(event.getOverlay().id().equals(VanillaGuiOverlay.ITEM_NAME.id()) &&
        Minecraft.getInstance().screen instanceof ImbuementWheel)event.setCanceled(true);
  }
  @SubscribeEvent public static void key(InputEvent.Key event){
    if(event.getAction()==GLFW.GLFW_PRESS)open(InputConstants.getKey(event.getKey(),event.getScanCode()));
  }
  @SubscribeEvent public static void mouse(InputEvent.MouseButton.Pre event){
    if(event.getAction()==GLFW.GLFW_PRESS && open(InputConstants.Type.MOUSE.getOrCreate(event.getButton())))
      event.setCanceled(true);
  }
  private static boolean open(InputConstants.Key key){
    var mc=Minecraft.getInstance();
    if(mc.screen!=null || mc.getOverlay()!=null || mc.player==null || mc.level==null || !mc.isWindowActive()
        || !mc.player.isAlive() || mc.player.isSpectator() || LuminancyKeys.WHEEL.isUnbound()
        || !LuminancyKeys.WHEEL.isActiveAndMatches(key))return false;
    var stack=PlacedClient.target(mc);
    var entries=WheelEntry.entries(stack);
    if(entries.isEmpty()&&!WheelEntry.wand(stack))return false;
    var screen=new ImbuementWheel(mc.player.getInventory().selected,stack,entries);
    mc.setScreen(screen);
    if(mc.screen!=screen){screen.face.close();return false;}
    LuminaNetwork.openWheel(screen.session,screen.slot,stack);
    return true;
  }
  public static void dismiss(long id){
    if(Minecraft.getInstance().screen instanceof ImbuementWheel screen && screen.session==id)screen.onClose();
  }
  @Override protected void init(){
    int hud=minecraft.gameMode!=null && minecraft.gameMode.hasExperience()?45:27;
    layout=WheelLayout.fit(width,height,hud);
    labels=new Label[entries.size()];
    for(int i=0;i<labels.length;i++)labels[i]=fitLabel(i);
  }
  @Override public boolean isPauseScreen(){return false;}
  @Override public void removed(){
    face.close();
    if(minecraft.getConnection()!=null && minecraft.getConnection().getConnection().isConnected())
      LuminaNetwork.setWheel(session,-1);
  }
  private boolean current(){
    var p=minecraft.player;
    if(p==null || minecraft.level==null || !p.isAlive() || p.isSpectator() || !minecraft.isWindowActive()
        || p.getInventory().selected!=slot || minecraft.getOverlay()!=null)return false;
    var held=PlacedClient.target(minecraft);
    // Inventory sync may replace the client stack after each accepted change.
    return held.is(preview.getItem()) && held.getCount()==preview.getCount() && WheelEntry.installed(held)==installed;
  }
  @Override public void tick(){if(!current())onClose();}
  @Override public boolean keyReleased(int key,int scan,int mods){
    // IN_GAME is inactive inside a screen. Compare the key captured on the original press.
    if(binding.equals(InputConstants.getKey(key,scan)))onClose();
    return true;
  }
  @Override public boolean mouseReleased(double mx,double my,int button){
    if(binding.equals(InputConstants.Type.MOUSE.getOrCreate(button)))onClose();
    return true;
  }
  @Override public boolean mouseClicked(double mx,double my,int button){
    if(!current()){onClose();return true;}
    if(button!=GLFW.GLFW_MOUSE_BUTTON_LEFT)return true;
    int hit=layout.hit(mx,my,entries.size());
    if(entries.isEmpty()||hit==NONE||hit<0&&entries.get(0).exclusive())return true;
    int desired=entries.get(0).exclusive()?((disabled&entries.get(hit).bit())==0?installed:installed^entries.get(hit).bit()):hit==ENABLE?0:hit==DISABLE?installed:disabled^entries.get(hit).bit();
    if(desired!=disabled && WheelEntry.change(preview,desired)){
      disabled=desired;
      LuminaNetwork.setWheel(session,desired);
    }
    return true;
  }

  private static Component text(String id){return Component.translatable("gui.luminancy.wheel."+id);}
  private float scale(double intended,double limit){
    double gui=minecraft.getWindow().getGuiScale();
    return (float)Math.min(limit,Math.max(1,Math.min(Math.round(intended*gui),Math.floor(limit*gui)))/gui);
  }
  private void centered(GuiGraphics g,FormattedCharSequence line,double x,double y,float scale,int color){
    double gui=minecraft.getWindow().getGuiScale();
    g.pose().pushPose();
    g.pose().translate(Math.round((x-font.width(line)*scale*.5)*gui)/gui,Math.round((y-4*scale)*gui)/gui,0);
    g.pose().scale(scale,scale,1);
    g.drawString(font,line,0,0,color);
    g.pose().popPose();
  }
  private record Label(List<FormattedCharSequence> lines,double x,double y,float size,float statusSize){
    double lineY(int k){return y+5.5*((2*k+1-lines.size())*size-statusSize);}
    double statusY(){return y+5.5*lines.size()*size;}
  }
  private Label fitLabel(int i){
    var ability=entries.get(i);
    double angle=TAU*i/entries.size(),r=layout.radius();
    double x=layout.x()+Math.sin(angle)*.717*r,y=layout.y()-Math.cos(angle)*.717*r;
    var name=ability.title();
    int longest=1;
    for(String word:name.getString().split("\\s+"))longest=Math.max(longest,font.width(word));
    var options=List.of(List.of(name.getVisualOrderText()),font.split(name,longest+1));
    int statusWidth=Math.max(font.width(text(ability.exclusive()?"active":"on")),
        font.width(text(ability.exclusive()?"prepared":"off")));
    // Prefer whole physical pixels. Only use subpixel scaling on very small windows.
    double gui=minecraft.getWindow().getGuiScale();
    double pixels=Math.max(1,Math.round(r*gui/105));
    for(;pixels>=.4;pixels=pixels>1?pixels-1:pixels*.9){
      float size=(float)(pixels/gui);
      float status=(float)((pixels>1?Math.round(pixels*.75):pixels)/gui);
      for(var lines:options){
        // Nudge the group into the wider part of a diagonal slice before shrinking it.
        for(int step=0;step<=5;step++){
          for(int dir=0;dir<(step==0?1:8);dir++){
            double cx=x+Math.cos(dir*TAU/8)*step*.02*r;
            double cy=y+Math.sin(dir*TAU/8)*step*.02*r;
            var label=new Label(lines,cx,cy,size,status);
            if(fits(i,label,statusWidth))return label;
          }
        }
      }
    }
    float minimum=(float)(.4/gui);
    return new Label(options.get(1),x,y,minimum,minimum);
  }
  private boolean fits(int index,Label label,int statusWidth){
    for(int k=0;k<label.lines.size();k++){
      double halfWidth=(font.width(label.lines.get(k))+2)*label.size*.5;
      if(!layout.fitsRow(index,entries.size(),label.x,label.lineY(k),halfWidth,5*label.size))return false;
    }
    return layout.fitsRow(index,entries.size(),label.x,label.statusY(),(statusWidth+2)*label.statusSize*.5,5*label.statusSize);
  }
  private void label(GuiGraphics g,int i){
    var ability=entries.get(i);
    var label=labels[i];
    boolean on=(disabled&ability.bit())==0;
    for(int k=0;k<label.lines.size();k++)
      centered(g,label.lines.get(k),label.x,label.lineY(k),label.size,0xffffff);
    var state=text(ability.exclusive()?(on?"active":"prepared"):on?"on":"off");
    centered(g,state.getVisualOrderText(),label.x,label.statusY(),label.statusSize,on?ability.accent().rgb:0xaaaaaa);
  }
  private void caption(GuiGraphics g,int index){
    boolean above=layout.captionAbove();
    double gap=layout.x()-layout.radius();
    double max=above?width-28:Math.min(gap-22,layout.radius()*1.28);
    float size=scale(Math.max(.84,layout.radius()/125),Math.max(1,layout.radius()/100));
    var description=entries.get(index).description();
    if(entries.get(index).exclusive()){
      for(var spell:Spell.prepared(preview))if(spell.bit()==entries.get(index).bit()){
        var r=spell.recipe(minecraft.level);
        if(r!=null)description=description.copy().append("\n").append(MagicClient.text("cast_cost",r.lumina())).append(" · ").append(MagicClient.text("cooldown",MagicRecipe.seconds(r.cooldown())));
      }
    }
    var lines=font.split(description,Math.max(1,(int)(max/size)));
    if(above && (lines.size()*10*size+9)>layout.y()-layout.radius()){
      size=(float)Math.min(size,(layout.y()-layout.radius()-9)/(lines.size()*10));
      lines=font.split(description,Math.max(1,(int)(max/size)));
    }
    int w=(int)Math.ceil(lines.stream().mapToInt(font::width).max().orElse(0)*size)+12;
    int h=(int)Math.ceil(lines.size()*10*size)+8;
    int cx=above?width/2:(int)(Math.sin(TAU*index/entries.size())<0?gap/2:width-gap/2);
    int cy=above?(int)((layout.y()-layout.radius())/2):(int)layout.y();
    g.fill(cx-w/2-1,cy-h/2-1,cx+w/2+1,cy+h/2+1,0xffad6739);
    g.fill(cx-w/2,cy-h/2,cx+w/2,cy+h/2,0xfa22140e);
    for(int i=0;i<lines.size();i++)
      centered(g,lines.get(i),cx,cy+(i-(lines.size()-1)*.5)*10*size,size,0xffebd4);
  }
  @Override public void render(GuiGraphics g,int mx,int my,float partial){
    int hover=layout.hit(mx,my,entries.size());
    face.draw(g,layout,entries,disabled,hover);
    if(entries.isEmpty()){
      var empty=text("empty").getVisualOrderText();
      centered(g,empty,layout.x(),layout.y(),scale(1,layout.radius()*1.5/font.width(empty)),0xffebd4);
      return;
    }
    for(int i=0;i<entries.size();i++)label(g,i);
    if(!entries.get(0).exclusive())for(boolean enable:new boolean[]{true,false}){
      var button=layout.button(enable);
      var line=text(enable?"enable_all":"disable_all").getVisualOrderText();
      float size=scale(layout.radius()/142,Math.min(button.height()/11,(button.width()-5)/font.width(line)));
      centered(g,line,layout.x(),button.top()+button.height()*.5,size,0xffffff);
    }
    if(hover>=0)caption(g,hover);
    double gui=minecraft.getWindow().getGuiScale();
    double diameter=Imbuement.family(preview)==Imbuement.Family.PICKAXE?.47:.43;
    double side=Math.round(layout.radius()*diameter*gui/16)*16/gui;
    g.pose().pushPose();
    g.pose().translate(Math.round((layout.x()-side/2)*gui)/gui,Math.round((layout.y()-(entries.get(0).exclusive()?0:.16)*layout.radius()-side/2)*gui)/gui,0);
    g.pose().scale((float)(side/16),(float)(side/16),1);
    g.renderItem(minecraft.player,preview,0,0,0);
    g.pose().popPose();
  }
}

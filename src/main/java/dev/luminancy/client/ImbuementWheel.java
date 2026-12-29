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
    var stack=Spell.accessible(mc.player,mc.player.getMainHandItem());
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
    var held=Spell.accessible(p,p.getMainHandItem());
    // Inventory sync may replace the client stack after each accepted change.
    return held.is(preview.getItem()) && held.getCount()==1 && WheelEntry.installed(held)==installed;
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
  private void label(GuiGraphics g,int i){
    var ability=entries.get(i);
    double angle=TAU*i/entries.size(),r=layout.radius();
    double x=layout.x()+Math.sin(angle)*.717*r,y=layout.y()-Math.cos(angle)*.675*r;
    boolean on=(disabled&ability.bit())==0;
    double max=r*(Math.abs(Math.sin(angle))>.82?.502:.67);
    var name=ability.title();
    float stateSize=scale(r/96,r/84),size=stateSize;
    if(font.width(name)*size>max && font.width(name)*size<=1.34*max)
      size=scale(size,max/font.width(name));
    var lines=font.split(name,Math.max(1,(int)(max/size)));
    if(lines.size()>2){
      size=(float)Math.min(size,max*1.45/font.width(name));
      lines=font.split(name,Math.max(1,(int)(max/size)));
    }
    double pitch=Math.min(12*stateSize,r*.128);
    double top=y-lines.size()*pitch*.5;
    for(int k=0;k<lines.size();k++)centered(g,lines.get(k),x,top+k*pitch,size,0xffffff);
    centered(g,text(ability.exclusive()?(on?"active":"prepared"):on?"on":"off").getVisualOrderText(),x,top+lines.size()*pitch,stateSize,on?ability.accent().rgb:0xaaaaaa);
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

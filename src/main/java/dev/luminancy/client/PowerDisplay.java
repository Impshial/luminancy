package dev.luminancy.client;

import dev.luminancy.*;
import dev.luminancy.client.light.LightSources;
import java.util.*;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.phys.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import static dev.luminancy.Imbuement.*;

@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID,value=Dist.CLIENT)
public final class PowerDisplay {
  private static final Map<BlockPos,Long> light=new HashMap<>(),outline=new HashMap<>();
  private static long echoEnd;
  private static BlockState floating;
  private static CompoundTag bench=new CompoundTag();
  @SubscribeEvent public static void key(ScreenEvent.KeyPressed.Pre e){
    if(!(e.getScreen() instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?> gui)
        || !net.minecraft.client.gui.screens.Screen.hasAltDown() || bench.isEmpty() || gui.getMenu().containerId!=bench.getInt("Menu"))return;
    int key=e.getKeyCode()-org.lwjgl.glfw.GLFW.GLFW_KEY_0;
    if(key>=1 && key<=9){LuminaNetwork.bench(gui.getMenu().containerId,key);e.setCanceled(true);}
  }
  @SubscribeEvent public static void bench(ScreenEvent.Render.Post e){
    if(!(e.getScreen() instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?> gui)
        || bench.isEmpty() || gui.getMenu().containerId!=bench.getInt("Menu"))return;
    var m=gui.getMenu();var mc=Minecraft.getInstance();var g=e.getGuiGraphics();
    var pattern=bench.getList("Pattern",10);
    if(m instanceof net.minecraft.world.inventory.CraftingMenu && pattern.size()==9)for(int i=0;i<9;i++){
      var slot=m.getSlot(i+1);if(slot.hasItem())continue;
      var ghost=net.minecraft.world.item.ItemStack.of(pattern.getCompound(i));if(ghost.isEmpty())continue;
      int x=gui.getGuiLeft()+slot.x,y=gui.getGuiTop()+slot.y;
      g.renderItem(ghost,x,y);
      g.fill(x,y,x+16,y+16,180,0xaac6c6c6);
    }
    int right=gui.getGuiLeft()+gui.getXSize()+4;
    int width=gui.width-right-3;
    String preview=bench.getString("Preview");
    if(preview.isBlank())return;
    g.pose().pushPose();
    float scale=Math.min(1,Math.max(.55f,width/140f));
    g.pose().translate(right,Math.max(2,gui.getGuiTop()-4),0);
    g.pose().scale(scale,scale,1);
    var lines=mc.font.split(net.minecraft.network.chat.Component.literal(preview),(int)(width/scale)-6);
    int y=3;
    for(var line:lines){
      if(y*scale>gui.height-gui.getGuiTop()-10)break;
      g.fill(0,y-2,(int)(width/scale),y+9,0xcb15111d);g.drawString(mc.font,line,3,y,0xfff1dd);y+=11;
    }
    g.pose().popPose();
  }
  @SubscribeEvent public static void closing(ScreenEvent.Closing e){
    if(e.getScreen() instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>)bench=new CompoundTag();
  }
  private static float echoAngle;
  private static boolean jump,left,right;
  private static int lastKey,lastTick;
  public static boolean receive(String kind,CompoundTag n){
    var mc=Minecraft.getInstance();
    if(mc.level==null)return false;
    if(kind.equals("sanctuary")){SanctuaryShell.receive(n);return true;}
    if(kind.equals("float_block")){
      floating=n.contains("State")?Block.stateById(n.getInt("State")):null;
      return true;
    }
    if(kind.equals("boat_powers")){
      if(mc.level.getEntity(n.getInt("Entity")) instanceof net.minecraft.world.entity.vehicle.Boat boat)
        StoragePowers.rowing(boat,n);
      return true;
    }
    if(kind.equals("inlay")){InlayDisplay.sync(n);return true;}
    if(kind.equals("bench")){bench=n;return true;}
    if(kind.equals("echo_direction")){
      echoEnd=mc.level.getGameTime()+20;echoAngle=n.getFloat("Angle");return true;
    }
    if(!kind.equals("guide_light") && !kind.equals("outline"))return false;
    (kind.equals("outline")?outline:light).put(BlockPos.of(n.getLong("Position")),mc.level.getGameTime()+n.getInt("Ticks"));
    return true;
  }
  @SubscribeEvent public static void clear(LevelEvent.Unload e){
    if(e.getLevel().isClientSide()){SanctuaryShell.clear();light.clear();outline.clear();floating=null;echoEnd=0;lastKey=0;terrain=null;shaded=null;InlayDisplay.entities.clear();bench=new CompoundTag();}
  }
  public static void lights(ClientLevel w,Map<Object,LightSources.Moving> out){
    light.values().removeIf(end->end<w.getGameTime());
    light.keySet().forEach(b->out.put(b,LightSources.Moving.point(b.getCenter(),0xffeeac,7,14)));
    var p=Minecraft.getInstance().player;
    if(p!=null && LAMPLIGHTER.enabled(p.getItemBySlot(EquipmentSlot.HEAD)) && p.pick(5,1,false) instanceof BlockHitResult hit
        && hit.getType()==HitResult.Type.BLOCK)out.put("lamp",LightSources.Moving.point(hit.getLocation(),0xffeda0,4,12));
  }
  @SubscribeEvent public static void empty(net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickEmpty e){
    if(e.getEntity().isShiftKeyDown() && e.getEntity().getMainHandItem().isEmpty())LuminaNetwork.motion(2);
  }
  // Work on a render copy. The server map, map frames and unexplored pixels are unchanged.
  private static MapItemSavedData terrain,shaded;
  private static long shadeTick;
  private static int mapStyle;
  public static MapItemSavedData contour(int id,MapItemSavedData original,boolean framed){
    var mc=Minecraft.getInstance();
    if(framed || mc.player==null || mc.level==null || original.dimension!=mc.level.dimension())return original;
    for(var hand:mc.player.getHandSlots()){
      if(!hand.is(Items.FILLED_MAP) || (!CONTOUR.enabled(hand) && !LANDMARKS.enabled(hand)) || !Objects.equals(id,MapItem.getMapId(hand)))continue;
      long tick=mc.level.getGameTime();
      int style=Objects.hash(CONTOUR.enabled(hand),LANDMARKS.enabled(hand),hand.getTag().get(LANDMARKS.id));
      if(terrain==original && mapStyle==style && tick-shadeTick<10)return shaded;
      terrain=original;shaded=original.locked();shadeTick=tick;mapStyle=style;
      ExplorerPowers.pins(shaded,hand);
      if(!CONTOUR.enabled(hand))return shaded;
      int step=1<<original.scale;
      for(int i=0;i<shaded.colors.length;i++){
        int color=shaded.colors[i]&252;
        if(color==0)continue;
        int x=original.centerX+((i&127)-64)*step,z=original.centerZ+((i>>7)-64)*step;
        var chunk=mc.level.getChunkSource().getChunkNow(x>>4,z>>4);
        if(chunk==null)continue;
        int height=chunk.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE,x&15,z&15);
        shaded.colors[i]=(byte)(color|Math.floorMod(Math.floorDiv(height,8),3));
      }
      return shaded;
    }
    return original;
  }
  // Invoked from the client lightmap calculation with the current RGB sample.
  public static void brighten(org.joml.Vector3f rgb){
    var player=Minecraft.getInstance().player;
    if(player!=null && player.isScoping() && NIGHTGLASS.enabled(player.getUseItem()))
      rgb.lerp(new org.joml.Vector3f(1,.98f,.87f),.24f);
  }
  @SubscribeEvent public static void fog(ViewportEvent.ComputeFogColor e){
    var p=Minecraft.getInstance().player;
    if(p!=null && p.isScoping() && NIGHTGLASS.enabled(p.getUseItem())){
      e.setRed(Math.min(1,e.getRed()+.12f));e.setGreen(Math.min(1,e.getGreen()+.12f));e.setBlue(Math.min(1,e.getBlue()+.12f));
    }
  }
  @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e){
    var mc=Minecraft.getInstance();var p=mc.player;
    if(e.phase!=TickEvent.Phase.END || mc.screen!=null || p==null)return;
    if(p.tickCount%4==0)for(var q:light.keySet())if(q.closerToCenterThan(p.position(),128))
      mc.level.addParticle(net.minecraft.core.particles.ParticleTypes.END_ROD,q.getX()+.5,q.getY()+.5,q.getZ()+.5,0,.02,0);
    var o=mc.options;
    if(!jump && o.keyJump.isDown() && !p.onGround() && AIR_STEP.enabled(p.getItemBySlot(EquipmentSlot.FEET)))LuminaNetwork.motion(0);
    int sign=(!left && o.keyLeft.isDown())?1:(!right && o.keyRight.isDown())?-1:0;
    if(sign!=0 && SIDESTEP.enabled(p.getItemBySlot(EquipmentSlot.LEGS))){
      if(sign==lastKey && p.tickCount-lastTick<=6)LuminaNetwork.motion(sign);
      lastTick=p.tickCount;lastKey=sign;
    }
    jump=o.keyJump.isDown();left=o.keyLeft.isDown();right=o.keyRight.isDown();
  }
  @SubscribeEvent public static void edge(RenderGuiEvent.Post e){
    var mc=Minecraft.getInstance();
    if(mc.player==null || mc.level.getGameTime()>=echoEnd)return;
    double angle=Math.toRadians(echoAngle-mc.player.getYRot());
    int w=mc.getWindow().getGuiScaledWidth()/2,h=mc.getWindow().getGuiScaledHeight()/2;
    int x=w+(int)((w-10)*Math.sin(angle)),y=h-(int)((h-12)*Math.cos(angle));
    e.getGuiGraphics().fill(x-3,y-3,x+3,y+3,0xee31ddee);
  }
  private static boolean carrying(Minecraft mc){
    var p=mc.player;
    return floating!=null && p!=null && p.isAlive() && !p.isSpectator() && !mc.options.hideGui
        && Spell.active(Spell.accessible(p,p.getMainHandItem()))==Spell.FLOAT;
  }
  @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.HIGHEST)
  public static void highlight(RenderHighlightEvent.Block e){
    if(carrying(Minecraft.getInstance()))e.setCanceled(true);
  }
  static BlockPos floatDestination(Minecraft mc,float partial){
    if(!carrying(mc))return null;
    var target=SpellEffects.floatTarget(mc.player,partial,floating);
    return target==null?null:target.getBlockPos();
  }
  @SubscribeEvent public static void draw(RenderLevelStageEvent e){
    var mc=Minecraft.getInstance();
    if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || mc.level==null)return;
    SanctuaryShell.draw(mc,e);
    outline.values().removeIf(end->end<mc.level.getGameTime());
    var destination=floatDestination(mc,e.getPartialTick());
    if(outline.isEmpty() && destination==null)return;
    var pose=e.getPoseStack();var v=e.getCamera().getPosition();
    var buf=mc.renderBuffers().bufferSource();
    pose.pushPose();pose.translate(-v.x,-v.y,-v.z);
    if(destination!=null)LevelRenderer.renderLineBox(pose,buf.getBuffer(RenderType.lines()),new AABB(destination).inflate(.003),.8f,.65f,1,1);
    for(var q:outline.keySet())LevelRenderer.renderLineBox(pose,buf.getBuffer(RenderType.lines()),new AABB(q).inflate(.004),.3f,1,1,1);
    buf.endBatch(RenderType.lines());pose.popPose();
  }
}

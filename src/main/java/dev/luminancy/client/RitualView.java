package dev.luminancy.client;

import com.mojang.blaze3d.vertex.*;
import dev.luminancy.*;
import dev.luminancy.client.light.LightSources.Moving;
import net.minecraft.world.phys.Vec3;
import static dev.luminancy.client.RitualMotion.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.event.level.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID,value=Dist.CLIENT)
public final class RitualView {
  private static final Map<BlockPos,Preview> previews=new HashMap<>();
  private static final class Preview {
    RitualAreas.State state;
    long showUntil;
    boolean burst;
    RitualPlan quote;
    long sampled=-1;
    Hum hum;
    final long[] flash=new long[Ritual.OFFSETS.size()];
    Preview(RitualAreas.State s,long now) { state=s; showUntil=now+100; }
  }
  public static void receive(RitualAreas.State state) {
    var level=Minecraft.getInstance().level;
    if(level==null) return;
    if(state.installed()<0) { previews.remove(state.center()); return; }
    long now=level.getGameTime();
    var preview=previews.computeIfAbsent(state.center(),c->new Preview(state,now));
    if(state.floor() && !preview.state.floor() || !state.formed() && preview.state.formed()) preview.showUntil=now+100;
    int added=state.installed() & ~preview.state.installed();
    for(int i=0;i<preview.flash.length;i++) if((added & 1<<i)!=0) preview.flash[i]=now+12;
    if(preview.state.start()!=state.start() || !preview.burst)
      preview.burst=!state.paid() && state.start()>=0 && now-state.start()<120;
    preview.sampled=-1;
    preview.state=state;
  }
  static boolean showBurst(BlockPos floor){
    var p=previews.get(floor);return p!=null&&p.burst&&p.state.paid();
  }
  public static RitualAreas.State at(BlockPos floor) {
    var preview=previews.get(floor); return preview==null ? null : preview.state;
  }
  public static RitualAreas.State forPylon(BlockPos pos) {
    for(int i=9;i<Ritual.OFFSETS.size();i++) {
      var s=at(pos.subtract(Ritual.OFFSETS.get(i))); if(s!=null && s.formed()) return s;
    }
    return null;
  }
  @SubscribeEvent public static void leave(LevelEvent.Unload e) { if(e.getLevel() instanceof ClientLevel) previews.clear(); }
  @SubscribeEvent public static void unload(ChunkEvent.Unload e) {
    if(e.getLevel() instanceof ClientLevel) previews.keySet().removeIf(p->new ChunkPos(p).equals(e.getChunk().getPos()));
  }
  static RitualPlan quote(RitualAreas.State state){
    if(state==null || !state.formed() || state.start()>=0)return null;
    var p=previews.get(state.center());var w=Minecraft.getInstance().level;
    if(p==null || w==null)return null;
    if(p.sampled!=w.getGameTime()){
      p.sampled=w.getGameTime();
      var be=RitualPlan.mount(w,state.center(),0);
      p.quote=be==null || be.selected()==null?null:RitualPlan.quote(be,be.selected(),true);
    }
    return p.quote;
  }
  private static final class Hum extends net.minecraft.client.resources.sounds.AbstractTickableSoundInstance {
    final Preview area;
    Hum(Preview area){
      super(net.minecraft.sounds.SoundEvents.BEACON_AMBIENT,net.minecraft.sounds.SoundSource.BLOCKS,RandomSource.create());
      this.area=area;
      var c=area.state.center();x=c.getX()+.5;y=c.getY()+1.5;z=c.getZ()+.5;
      volume=.12f;pitch=.76f;looping=true;
    }
    @Override public void tick(){
      if(previews.get(area.state.center())!=area || area.hum!=this)stop();
    }
  }
  @SubscribeEvent public static void ambient(net.minecraftforge.event.TickEvent.ClientTickEvent e){
    var mc=Minecraft.getInstance();
    if(e.phase!=net.minecraftforge.event.TickEvent.Phase.END || mc.player==null || mc.isPaused())return;
    for(var p:previews.values()){
      var plan=p.state.center().closerToCenterThan(mc.player.position(),16)?quote(p.state):null;
      if(plan==null || !plan.ready())p.hum=null;
      else if(p.hum==null || !mc.getSoundManager().isActive(p.hum))mc.getSoundManager().play(p.hum=new Hum(p));
    }
  }
  private record Emitter(BlockPos floor,int index){}
  static void lights(ClientLevel w,Map<Object,Moving> out){
    for(var preview:previews.values()){
      var s=preview.state;
      if(!s.running(w.getGameTime()))continue;
      float t=w.getGameTime()-s.start();
      var floor=s.center();var origin=Vec3.atLowerCornerOf(floor.above());
      var pivot=origin.add(.5,REST+(TOP-REST)*lift(t),.5);
      for(int i=0;i<3;i++){
        var span=point(i,t,Math.PI/2,0);
        out.put(new Emitter(floor,i),new Moving(pivot.subtract(span),pivot.add(span),0xffffff,3,5+4*charge(t)));
      }
      if(t>=120&&t<125&&s.paid()&&preview.burst)
        out.put(new Emitter(floor,3),Moving.point(pivot,0xffffff,3,15*(125-t)/5));
      float gap=cap(t);
      if(gap<.001f)continue;
      for(int i=9;i<Ritual.OFFSETS.size();i++){
        var pos=floor.offset(Ritual.OFFSETS.get(i));
        if(!w.hasChunkAt(pos)||!(w.getBlockEntity(pos) instanceof RitualEntity be)||s.lane(pos)==0)continue;
        var at=Vec3.atBottomCenterOf(pos).add(0,.75,0);
        out.put(new Emitter(floor,i),new Moving(at,at.add(0,gap,0),0xffffff,2.5,8*gap));
        if(!be.reservoir() || t<40 || t>=120)continue;
        var color=SpectraContents.of(be.stack()).color();
        if(color==null)continue;
        var from=origin.add(source(i,t));var to=origin.add(contact(i,t));
        // A few short segments follow the mist front and tail, including the vertical rise.
        for(int k=0;k<4;k++){
          float strength=flow(t,(k+.5)*.25);
          if(strength>0)out.put(new Emitter(floor,i*4+k),
              new Moving(plume(from,to,k*.25),plume(from,to,(k+1)*.25),color.rgb,4.5,13*strength,true));
        }
      }
    }
  }
  private static boolean builds(ItemStack s) {
    return s.is(Ritual.ALTAR.get().asItem()) || s.is(Ritual.PYLON.get().asItem())
        || s.is(Ritual.FOUNDATION.get().asItem()) || s.is(Luminancy.LUMINANCE_WAND.get());
  }
  @SubscribeEvent public static void render(RenderLevelStageEvent event) {
    var mc=Minecraft.getInstance();
    if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || mc.level==null || mc.player==null || previews.isEmpty()) return;
    var now=mc.level.getGameTime();
    var eye=event.getCamera().getPosition();
    boolean holding=builds(mc.player.getMainHandItem()) || builds(mc.player.getOffhandItem());
    var pose=event.getPoseStack();
    var buffers=mc.renderBuffers().bufferSource();
    var type=RenderType.debugQuads();
    for(var entry:previews.values()) {
      var s=entry.state; var c=s.center();
      if(!s.floor() || s.formed() || !c.closerToCenterThan(eye,48) || !event.getFrustum().isVisible(new AABB(c).inflate(4,2,4))) continue;
      if(holding) entry.showUntil=Math.max(entry.showUntil,now+14);
      float fade=Math.min(1f,Math.max(0,(entry.showUntil-now-event.getPartialTick())/14f));
      for(int i=0;i<Ritual.OFFSETS.size();i++) {
        boolean installed=(s.installed() & 1<<i)!=0, green=installed && entry.flash[i]>now;
        if(installed && !green || !green && fade<=0) continue;
        var p=c.offset(Ritual.OFFSETS.get(i));
        boolean red=!installed && !mc.level.getBlockState(p).canBeReplaced();
        pose.pushPose();
        pose.translate(p.getX()-eye.x-.003,p.getY()-eye.y-.003,p.getZ()-eye.z-.003);
        pose.scale(1.006f,1.006f,1.006f);
        var state=Ritual.required(i).defaultBlockState();
        var model=mc.getBlockRenderer().getBlockModel(state);
        var out=buffers.getBuffer(type);
        // Use the same baked model faces as the placed block, tinted as a construction silhouette.
        var random=RandomSource.create(42);
        for(int face=0;face<=6;face++) {
          Direction dir=face==6 ? null : Direction.from3DDataValue(face);
          for(var quad:model.getQuads(state,dir,random)) {
            var vertices=quad.getVertices();
            int stride=vertices.length/4;
            for(int v=0;v<4;v++) {
              int j=v*stride;
              out.vertex(pose.last().pose(),Float.intBitsToFloat(vertices[j]),Float.intBitsToFloat(vertices[j+1]),Float.intBitsToFloat(vertices[j+2]))
                  .color(green ? .12f : 1f,red ? .12f : 1f,(red || green) ? .16f : 1f,green ? .42f : .3f*fade).endVertex();
            }
          }
        }
        pose.popPose();
      }
    }
    buffers.endBatch(type);
  }
}

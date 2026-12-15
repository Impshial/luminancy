package dev.luminancy.client;

import com.mojang.blaze3d.vertex.*;
import dev.luminancy.*;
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
    preview.state=state;
  }
  public static RitualAreas.State at(BlockPos floor) {
    var preview=previews.get(floor); return preview==null ? null : preview.state;
  }
  static RitualAreas.State forPylon(BlockPos pos) {
    for(int i=9;i<Ritual.OFFSETS.size();i++) {
      var s=at(pos.subtract(Ritual.OFFSETS.get(i))); if(s!=null && s.formed()) return s;
    }
    return null;
  }
  @SubscribeEvent public static void leave(LevelEvent.Unload e) { if(e.getLevel() instanceof ClientLevel) previews.clear(); }
  @SubscribeEvent public static void unload(ChunkEvent.Unload e) {
    if(e.getLevel() instanceof ClientLevel) previews.keySet().removeIf(p->new ChunkPos(p).equals(e.getChunk().getPos()));
  }
  private record Emitter(BlockPos floor,int index){}
  static void lights(ClientLevel w,Map<Object,dev.luminancy.client.light.LightSources.Moving> out){
    for(var preview:previews.values()){
      var s=preview.state;if(!s.running(w.getGameTime()))continue;
      float t=w.getGameTime()-s.start();var floor=s.center();float lift=RitualRenderer.lift(t);
      var pivot=net.minecraft.world.phys.Vec3.atBottomCenterOf(floor.above()).add(0,(9.04+(44-9.04)*lift)/16,0);
      for(int i=0;i<3;i++){
        double tilt=Math.toRadians(RitualRenderer.angle(i,t));double axis=i*Math.PI/3, radius=(23-3*i)/16.0;
        var dir=new net.minecraft.world.phys.Vec3(Math.sin(axis)*Math.cos(tilt),Math.sin(tilt),Math.cos(axis)*Math.cos(tilt)).scale(radius);
        out.put(new Emitter(floor,i),new dev.luminancy.client.light.LightSources.Moving(pivot.subtract(dir),pivot.add(dir),0xf9f3ff,3,5));
      }
      float gap=RitualRenderer.cap(t);if(gap>.02f)for(int i=9;i<Ritual.OFFSETS.size();i++){
        var at=net.minecraft.world.phys.Vec3.atBottomCenterOf(floor.offset(Ritual.OFFSETS.get(i))).add(0,1,0);
        out.put(new Emitter(floor,i),new dev.luminancy.client.light.LightSources.Moving(at,at.add(0,gap,0),0xfff8ff,2.5,4));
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

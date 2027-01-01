package dev.luminancy.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import org.joml.Vector3f;
import dev.luminancy.*;
import dev.luminancy.client.light.LightSources.Moving;
import net.minecraft.world.phys.Vec3;
import static dev.luminancy.client.RitualMotion.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraftforge.client.model.pipeline.VertexConsumerWrapper;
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
  @SubscribeEvent public static void takeAltarItem(InputEvent.InteractionKeyMappingTriggered event){
    var mc=Minecraft.getInstance();
    if(!event.isUseItem() || event.getHand()!=net.minecraft.world.InteractionHand.MAIN_HAND
        || mc.player==null || mc.screen!=null || mc.gameMode==null)return;
    var altar=AltarTarget.find(mc.player);
    if(altar==null)return;
    var state=at(altar.getBlockPos().below());
    if(state!=null && state.running(mc.level.getGameTime()))return;
    event.setCanceled(true);
    event.setSwingHand(true);
    LuminaNetwork.takeAltarItem(altar);
  }
  private static final Map<BlockPos,Preview> previews=new HashMap<>();
  private static final class Preview {
    RitualAreas.State state;
    long showUntil;
    Burst burst;
    RitualPlan quote;
    long sampled=-1;
    Hum hum;
    Swirl swirl;
    long formation=-100;
    final long[] flash=new long[RitualLayout.CELLS.size()];
    Preview(RitualAreas.State s,long now) { state=s; showUntil=now+100; }
  }
  public static void receive(ResourceLocation dimension,RitualAreas.State state,boolean pulse) {
    var level=Minecraft.getInstance().level;
    if(level==null || !level.dimension().location().equals(dimension))return;
    if(state.installed()<0) { previews.remove(state.center()); return; }
    long now=level.getGameTime();
    var preview=previews.computeIfAbsent(state.center(),c->new Preview(state,now));
    var before=preview.state;
    if(state.floor()!=before.floor() || state.formed()!=before.formed())preview.showUntil=now+100;
    if(!state.formed())preview.formation=-100;
    for(int i=0;i<preview.flash.length;i++){
      if(state.formed() || state.unresolved(i) || !state.floor() && i>=RitualLayout.BASE)preview.flash[i]=0;
      else if(before.unresolved(i))preview.flash[i]=now+12;
    }
    if(pulse && state.formed()){
      preview.formation=now;
      var c=state.center();
      var dust=new DustParticleOptions(new Vector3f(.72f,.18f,1),1.35f);
      for(int i=0;i<72;i++){
        double angle=i*Math.PI/36,dx=Math.sin(angle),dz=Math.cos(angle);
        level.addParticle(dust,c.getX()+.5+dx,c.getY()+1+level.random.nextDouble(),c.getZ()+.5+dz,
            dx*.45,.25,dz*.45);
      }
    }
    if(state.paid() && !preview.state.paid() && preview.state.start()==state.start()){
      int lane=state.lanes().indexOf(-1);
      if(lane>=0)preview.burst=new Burst(now,catalystImpact(Ritual.OFFSETS.get(lane+9)));
    }
    preview.sampled=-1;
    preview.state=state;
  }
  // Only clients that saw the flight play the impact.
  record Burst(long start,Vec3 center){
    float progress(long now,float partial){return (now-start+partial)/6f;}
  }
  static Burst burst(BlockPos floor,long now){
    var p=previews.get(floor);
    if(p==null || p.burst==null || now-p.burst.start()>=6)return null;
    return p.burst;
  }
  @SubscribeEvent public static void impactShake(ViewportEvent.ComputeCameraAngles event){
    var mc=Minecraft.getInstance();
    if(mc.level==null || previews.isEmpty())return;
    long now=mc.level.getGameTime();
    float strongest=0,phase=0;
    for(var floor:previews.keySet()){
      var flash=burst(floor,now);
      if(flash==null)continue;
      var at=Vec3.atLowerCornerOf(floor.above()).add(flash.center());
      float u=flash.progress(now,(float)event.getPartialTick());
      float amount=shake(u,event.getCamera().getPosition().distanceTo(at));
      if(amount>strongest){strongest=amount;phase=u;}
    }
    if(strongest==0)return;
    strongest*=mc.options.screenEffectScale().get();
    event.setPitch(event.getPitch()+strongest*(float)Math.sin(phase*14));
    event.setRoll(event.getRoll()+strongest*.5f*(float)Math.sin(phase*21));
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
      var level=Minecraft.getInstance().level;
      if(level==null || previews.get(area.state.center())!=area || area.hum!=this){stop();return;}
      float t=area.state.frame(level.getGameTime(),0);
      float rise=ease(t/Ritual.FRAMES);
      volume=.12f+.45f*charge(t)+.18f*rise;
      pitch=.76f+.72f*rise;
    }
  }
  // One moving wind source covers the entire cloud, regardless of the Reservoir count.
  private static final class Swirl extends net.minecraft.client.resources.sounds.AbstractTickableSoundInstance {
    final Preview area;
    Swirl(Preview area,float t){
      super(net.minecraft.sounds.SoundEvents.ELYTRA_FLYING,net.minecraft.sounds.SoundSource.BLOCKS,RandomSource.create());
      this.area=area;
      looping=true;
      move(t);
    }
    private void move(float t){
      var center=area.state.center();
      var at=orbit(0,t-55,0);
      x=center.getX()+at.x;y=center.getY()+1+at.y;z=center.getZ()+at.z;
      volume=swirlVolume(t)*(.69f+.10f*(float)Math.sin(t*.34));
      pitch=.87f+.33f*ease((t-40)/80);
    }
    @Override public void tick(){
      var level=Minecraft.getInstance().level;
      if(level==null || area.swirl!=this || previews.get(area.state.center())!=area){stop();return;}
      float t=area.state.frame(level.getGameTime(),0);
      if(swirlVolume(t)<=0 || area.state.paid()){stop();return;}
      move(t);
    }
  }
  @SubscribeEvent public static void ambient(net.minecraftforge.event.TickEvent.ClientTickEvent e){
    var mc=Minecraft.getInstance();
    if(e.phase!=net.minecraftforge.event.TickEvent.Phase.END || mc.player==null || mc.isPaused())return;
    for(var p:previews.values()){
      boolean nearby=p.state.center().closerToCenterThan(mc.player.position(),16);
      float t=p.state.frame(mc.level.getGameTime(),0);
      if(!nearby || p.state.paid() || swirlVolume(t)<=0)p.swirl=null;
      else if(p.swirl==null)mc.getSoundManager().play(p.swirl=new Swirl(p,t));
      var plan=nearby?quote(p.state):null;
      if(!nearby || (!p.state.running(mc.level.getGameTime()) && (plan==null || !plan.ready())))p.hum=null;
      else if(p.hum==null || !mc.getSoundManager().isActive(p.hum))mc.getSoundManager().play(p.hum=new Hum(p));
    }
  }
  private record Emitter(BlockPos floor,int index){}
  static void lights(ClientLevel w,Map<Object,Moving> out){
    for(var preview:previews.values()){
      var s=preview.state;
      long now=w.getGameTime();
      var floor=s.center();
      var flash=burst(floor,now);
      if(flash==null && !s.running(now))continue;
      var origin=Vec3.atLowerCornerOf(floor.above());
      if(flash!=null)out.put(new Emitter(floor,3),Moving.point(origin.add(flash.center()).add(0,.6,0),
          0xffffff,14-8*flash.progress(now,0),15));
      if(!s.running(now))continue;
      float t=s.frame(now,0);
      var pivot=origin.add(.5,REST+(TOP-REST)*lift(t),.5);
      for(int i=0;i<3;i++){
        var span=point(i,t,Math.PI/2,0);
        out.put(new Emitter(floor,i),new Moving(pivot.subtract(span),pivot.add(span),0xffffff,8,15));
      }
      float gap=cap(t);
      if(gap<.001f)continue;
      for(int i=9;i<Ritual.OFFSETS.size();i++){
        var pos=floor.offset(Ritual.OFFSETS.get(i));
        if(!w.hasChunkAt(pos)||!(w.getBlockEntity(pos) instanceof RitualEntity be)||s.lane(pos)==0)continue;
        var at=Vec3.atBottomCenterOf(pos).add(0,.75,0);
        out.put(new Emitter(floor,i),new Moving(at,at.add(0,gap,0),0xffffff,5,15));
        if(s.lane(pos)<0){
          var color=Industry.catalyst(be.stack());
          if(color!=null)out.put(new Emitter(floor,4),Moving.point(origin.add(catalystPosition(Ritual.OFFSETS.get(i),t,now,0)),color.rgb,5,15));
          continue;
        }
        if(!be.reservoir() || t<40 || t>=Ritual.IMPACT_FRAME)continue;
        var color=be.vessel().contents().color();
        if(color==null)continue;
        var from=origin.add(source(i,t));var to=origin.add(orbitEntry(i));
        // A few short segments follow the mist front and tail, including the vertical rise.
        for(int k=0;k<4;k++){
          float strength=flow(t,(k+.5)*.25);
          if(strength>0)out.put(new Emitter(floor,i*4+k),
              new Moving(plume(from,to,k*.25),plume(from,to,(k+1)*.25),color.rgb,6*strength,15,true));
        }
        // Follow the leading mist until it has wrapped around the Altar.
        float age=Math.min(36,Math.max(0,t-59));
        float strength=orbitStrength(t,age);
        if(strength>0){
          var p=origin.add(orbit(azimuth(Ritual.OFFSETS.get(i)),age,0));
          out.put(new Emitter(floor,100+i),new Moving(p,p,color.rgb,5*strength,15,true));
        }
      }
    }
  }
  /** Draw the guide at the same projected size as the real model. Scaling around the eye
   * separates every face, including stair treads and risers on the block's middle planes. */
  public static void guideBlock(PoseStack pose,VertexConsumer out,Vec3 eye,BlockPos pos,
                                net.minecraft.world.level.block.state.BlockState state,boolean green,boolean red,float fade){
    pose.pushPose();
    float depthScale=.9995f;
    pose.scale(depthScale,depthScale,depthScale);
    pose.translate(pos.getX()-eye.x,pos.getY()-eye.y,pos.getZ()-eye.z);
    var model=Minecraft.getInstance().getBlockRenderer().getBlockModel(state);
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

  private static boolean builds(ItemStack s) {
    return s.is(Ritual.PLATFORM.get().asItem()) || s.is(Ritual.STAIRS.get().asItem()) || s.is(Ritual.CORNERSTONE.get().asItem())
        || Ritual.ALTARS.values().stream().anyMatch(a->s.is(a.get().asItem())) || s.is(Ritual.PYLON.get().asItem())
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
      if(!RitualLayout.loaded(mc.level,c))continue;
      boolean visible=c.closerToCenterThan(eye,48) && event.getFrustum().isVisible(new AABB(c).inflate(5,2,5));
      if(visible && s.formed()){
        pose.pushPose();
        pose.translate(c.getX()+.5-eye.x,c.getY()+1-eye.y,c.getZ()+.5-eye.z);
        perimeter(pose,buffers.getBuffer(type),(now-entry.formation+event.getPartialTick())/19f);
        pose.popPose();
      }
      if(s.running(now)){
        // The Altar's own render box can leave the frustum while the columns are visible.
        var beam=RenderType.beaconBeam(BeaconRenderer.BEAM_LOCATION,true);
        // Use the vanilla translucent pass for both layers. With the vanilla 1/8 halo
        // the core contributes 3/7, giving 1/8 + (7/8 * 3/7) = 1/2 combined opacity.
        var translucent=new VertexConsumerWrapper(buffers.getBuffer(beam)){
          @Override public VertexConsumer color(int r,int g,int b,int a){
            return super.color(r,g,b,a==255?109:a);
          }
        };
        for(var offset:RitualAreas.CORNERS){
          var corner=c.offset(offset).above();
          pose.pushPose();
          pose.translate(corner.getX()-eye.x,corner.getY()-eye.y,corner.getZ()-eye.z);
          BeaconRenderer.renderBeaconBeam(pose,layer->translucent,BeaconRenderer.BEAM_LOCATION,
              event.getPartialTick(),1f,now,0,BeaconRenderer.MAX_RENDER_Y,PURPLE,.2f,.25f);
          pose.popPose();
        }
        buffers.endBatch(beam);
        continue;
      }
      if(!visible || s.formed())continue;
      if(holding)entry.showUntil=Math.max(entry.showUntil,now+14);
      float fade=Math.min(1f,Math.max(0,(entry.showUntil-now-event.getPartialTick())/14f));
      for(int i=0;i<entry.flash.length;i++){
        boolean green=entry.flash[i]>now,red=s.wrong().get(i);
        if(!green && (fade<=0 || !s.unresolved(i)))continue;
        var p=c.offset(RitualLayout.CELLS.get(i));
        // Mark the entire obstruction, even if it completely encloses a stair or foundation.
        var state=red?Blocks.STONE.defaultBlockState():green?mc.level.getBlockState(p):RitualLayout.expected(i);
        guideBlock(pose,buffers.getBuffer(type),eye,p,state,green,red,fade);
      }
    }
    buffers.endBatch(type);
    // Mist is color-only. Wait for block entities, items and terrain to finish writing
    // depth so distant geometry cannot overwrite it and nearer objects still occlude it.
    for(var entry:previews.values()){
      var state=entry.state;
      float t=state.frame(now,event.getPartialTick());
      if(t<40 || t>=Ritual.IMPACT_FRAME)continue;
      var altar=state.center().above();
      if(!event.getFrustum().isVisible(new AABB(altar).inflate(5,5,5)))continue;
      pose.pushPose();
      pose.translate(altar.getX()-eye.x,altar.getY()-eye.y,altar.getZ()-eye.z);
      RitualEffects.spectra(mc.level,t,pose.last().pose(),buffers,state);
      pose.popPose();
    }
  }
  private static void perimeter(PoseStack pose,VertexConsumer out,float t){
    for(int side=0;side<4;side++){
      for(var run:RitualLayout.RUNS)
        strip(pose,out,run.center(),.004f,-3.62f,run.length()*.5f,.028f,0xffdda0ff);
      pose.mulPose(Axis.YP.rotationDegrees(90));
    }
    if(t<0 || t>=1)return;
    float radius=.55f+4.5f*t;
    int white=((int)(255*(1-t))<<24)|0xffffff;
    for(int i=0;i<80;i++){
      strip(pose,out,0,.10f+.35f*t,radius,radius*.040f,.027f,white);
      pose.mulPose(Axis.YP.rotationDegrees(4.5f));
    }
  }
  private static void strip(PoseStack pose,VertexConsumer out,float x,float y,float z,float w,float h,int color){
    var m=pose.last().pose();
    out.vertex(m,x-w,y,z+h).color(color).endVertex();
    out.vertex(m,x+w,y,z+h).color(color).endVertex();
    out.vertex(m,x+w,y,z-h).color(color).endVertex();
    out.vertex(m,x-w,y,z-h).color(color).endVertex();
  }
  private static final float[] PURPLE={.72f,.30f,1f};

  public static float mountFrame(RitualAreas.State state,BlockPos pos,long now,float partial){
    return state==null || state.lane(pos)==0?0:state.frame(now,partial);
  }
}

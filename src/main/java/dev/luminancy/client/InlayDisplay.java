package dev.luminancy.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import dev.luminancy.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.*;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Draw the same small inlays on equipment and block faces. The base renderer still
 * handles trim, dye, foil and animation. Use the block atlas so F3+T replaces the masks. */
@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID,value=Dist.CLIENT)
public final class InlayDisplay {
  record Mark(ItemStack stack,String label){}
  static final Map<UUID,Mark> entities=new HashMap<>();
  static void sync(net.minecraft.nbt.CompoundTag data){
    entities.put(data.getUUID("Entity"),new Mark(ItemStack.of(data),data.getString("Label")));
  }
  @SubscribeEvent public static void leave(net.minecraftforge.event.entity.EntityLeaveLevelEvent event){
    if(event.getLevel().isClientSide())entities.remove(event.getEntity().getUUID());
  }
  @SubscribeEvent public static void callsign(RenderNameTagEvent event){
    if(entities.isEmpty())return;
    var a=event.getEntity();var p=Minecraft.getInstance().player;var mark=entities.get(a.getUUID());
    if(mark!=null && p!=null && p.distanceToSqr(a)<=256 && Imbuement.CALLSIGN.enabled(mark.stack)
        && mark.label.equals(a.getName().getString()) && !a.isInvisibleTo(p))
      event.setResult(net.minecraftforge.eventbus.api.Event.Result.ALLOW);
  }
  private static void face(PoseStack pose,MultiBufferSource out,int light,ItemStack item){
    var family=Imbuement.family(item);
    if(family==null)return;
    var atlas=Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS);
    for(var power:family.choices){
      if(!power.enabled(item))continue;
      var sprite=atlas.apply(ImbuedToolModel.mask(family,power));
      var vc=out.getBuffer(RenderType.entityCutout(InventoryMenu.BLOCK_ATLAS));
      var m=pose.last();
      for(int k=0;k<4;k++){
        int x=(k==1||k==2)?1:0,y=k<2?0:1;
        vc.vertex(m.pose(),x,y,.0025f).color(255,255,255,255)
          .uv(x==0?sprite.getU0():sprite.getU1(),y==0?sprite.getV1():sprite.getV0())
          .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(m.normal(),0,0,1).endVertex();
      }
    }
  }
  private static void box(PoseStack pose,MultiBufferSource out,int light,ItemStack s,AABB bounds){
    pose.pushPose();
    var center=bounds.getCenter();
    pose.translate(center.x,center.y,center.z);
    for(var dir:Direction.values()){
      pose.pushPose();
      var axis=dir.getAxis();
      if(axis==Direction.Axis.Y)pose.mulPose(Axis.XP.rotationDegrees(-90*dir.getStepY()));
      else pose.mulPose(Axis.YP.rotationDegrees(-dir.toYRot()));
      float width=(float)(axis==Direction.Axis.X?bounds.getZsize():bounds.getXsize());
      float height=(float)(axis==Direction.Axis.Y?bounds.getZsize():bounds.getYsize());
      pose.translate(-width*.5,-height*.5,axis.choose(bounds.getXsize(),bounds.getYsize(),bounds.getZsize())*.5);
      pose.scale(width,height,1);face(pose,out,light,s);pose.popPose();
    }
    pose.popPose();
  }
  public static void item(ItemStack s,PoseStack pose,MultiBufferSource out,int light,BakedModel model){
    if(!s.hasTag() || !s.getTag().contains("luminancy:imbuements") || !(s.getItem() instanceof BlockItem item)
        || !model.isGui3d())return;
    var state=item.getBlock().defaultBlockState();
    if(!Imbuement.eligible(s) || !net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(item).getNamespace().equals("minecraft"))return;
    var shape=state.getShape(EmptyBlockGetter.INSTANCE,net.minecraft.core.BlockPos.ZERO);
    if(!shape.isEmpty())box(pose,out,light,s,shape.bounds());
  }
  @SubscribeEvent public static void render(RenderLevelStageEvent event){
    if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES)return;
    var mc=Minecraft.getInstance();var w=mc.level;
    if(w==null || PlacedClient.blocks.isEmpty() && entities.isEmpty())return;
    var pose=event.getPoseStack();var camera=event.getCamera().getPosition();
    var buffer=mc.renderBuffers().bufferSource();
    for(var entry:PlacedClient.blocks.entrySet()){
      var p=entry.getKey();
      if(!p.closerToCenterThan(camera,32) || !w.hasChunkAt(p) || !event.getFrustum().isVisible(new AABB(p)))continue;
      var state=w.getBlockState(p);var shape=state.getShape(w,p);
      if(shape.isEmpty())continue;
      pose.pushPose();pose.translate(p.getX()-camera.x,p.getY()-camera.y,p.getZ()-camera.z);
      box(pose,buffer,LevelRenderer.getLightColor(w,p.above()),entry.getValue(),shape.bounds());
      pose.popPose();
    }
    if(!entities.isEmpty())for(var e:w.entitiesForRendering()){
      var mark=entities.get(e.getUUID());
      if(mark==null || e.distanceToSqr(camera)>1024 || !event.getFrustum().isVisible(e.getBoundingBox()))continue;
      boolean boat=e instanceof net.minecraft.world.entity.vehicle.Boat;
      boolean cart=e instanceof net.minecraft.world.entity.vehicle.AbstractMinecart;
      boolean arrow=e instanceof net.minecraft.world.entity.projectile.AbstractArrow;
      if(!(boat||cart||arrow))continue;
      var v=e.getPosition(event.getPartialTick()).subtract(camera);
      pose.pushPose();pose.translate(v.x,v.y,v.z);
      pose.mulPose(Axis.YP.rotationDegrees(-e.getViewYRot(event.getPartialTick())));
      if(arrow)pose.mulPose(Axis.XP.rotationDegrees(-e.getViewXRot(event.getPartialTick())));
      var hull=boat?new AABB(-.55,.04,-.86,.55,.40,.86):cart?new AABB(-.49,.03,-.625,.49,.53,.625)
          :new AABB(-.032,-.032,-.4,.032,.032,.4);
      box(pose,buffer,LevelRenderer.getLightColor(w,e.blockPosition()),mark.stack,hull);pose.popPose();
    }
    buffer.endBatch(RenderType.entityCutout(InventoryMenu.BLOCK_ATLAS));
  }

  @Mod.EventBusSubscriber(modid=Luminancy.MOD_ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
  public static final class Gear extends RenderLayer<AbstractClientPlayer,PlayerModel<AbstractClientPlayer>> {
    Gear(PlayerRenderer renderer){super(renderer);}
    @SubscribeEvent public static void layers(EntityRenderersEvent.AddLayers event){
      for(var skin:event.getSkins())if(event.getSkin(skin) instanceof PlayerRenderer renderer)renderer.addLayer(new Gear(renderer));
    }
    @Override public void render(PoseStack pose,MultiBufferSource out,int light,AbstractClientPlayer player,
        float swing,float amount,float tick,float age,float yaw,float pitch){
      if(player.isInvisible())return;
      var model=getParentModel();
      plate(pose,out,light,player.getItemBySlot(EquipmentSlot.HEAD),model.head,10,10,-9,5.04f);
      var torso=player.getItemBySlot(EquipmentSlot.CHEST);
      if(torso.getItem() instanceof ArmorItem)plate(pose,out,light,torso,model.body,10,14,-1,3.04f);
      else if(torso.is(Items.ELYTRA))plate(pose,out,light,torso,model.body,10,14,0,-3.5f);
      for(var part:List.of(model.leftLeg,model.rightLeg)){
        plate(pose,out,light,player.getItemBySlot(EquipmentSlot.LEGS),part,5,7,0,2.54f);
        plate(pose,out,light,player.getItemBySlot(EquipmentSlot.FEET),part,6,5,8,3.04f);
      }
    }
    private void plate(PoseStack pose,MultiBufferSource out,int light,ItemStack s,ModelPart part,int width,int height,int top,float depth){
      if(!s.hasTag() || !s.getTag().contains("luminancy:imbuements") || !part.visible)return;
      pose.pushPose();part.translateAndRotate(pose);
      pose.translate(0,(top+height)/16f,-depth/16);
      pose.mulPose(Axis.XP.rotationDegrees(180));
      if(depth<0)pose.mulPose(Axis.YP.rotationDegrees(180));
      pose.translate(-width/32f,0,0);pose.scale(width/16f,height/16f,1);
      face(pose,out,light,s);pose.popPose();
    }
  }
}

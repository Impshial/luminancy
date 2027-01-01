package dev.luminancy.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import dev.luminancy.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.client.resources.model.Material;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID,bus=Mod.EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class CompanionRenderer extends MobRenderer<SpellCompanion,PlayerModel<SpellCompanion>> {
  @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e){
    e.registerEntityRenderer(SpellCompanion.TYPE.get(),CompanionRenderer::new);
    e.registerEntityRenderer(StoneFigure.TYPE.get(),StatueRenderer::new);
  }
  private final ModelPart chest,left,right;
  private final MimicJaw jaw=new MimicJaw();
  private static final ResourceLocation INK=Luminancy.id("textures/entity/legion.png");
  private static final ResourceLocation EMBER=Luminancy.id("textures/entity/firestarter.png");
  CompanionRenderer(EntityRendererProvider.Context ctx){
    super(ctx,new PlayerModel<>(ctx.bakeLayer(ModelLayers.PLAYER),false),.44f);
    chest=ctx.bakeLayer(ModelLayers.CHEST);
    left=ctx.bakeLayer(ModelLayers.DOUBLE_CHEST_LEFT);right=ctx.bakeLayer(ModelLayers.DOUBLE_CHEST_RIGHT);
  }
  @Override public ResourceLocation getTextureLocation(SpellCompanion e){return e.spell()==Spell.LEGION?INK:EMBER;}
  @Override protected boolean shouldShowName(SpellCompanion e){return false;}
  private void chest(ModelPart part,Material material,PoseStack pose,MultiBufferSource b,int light,boolean open){
    var consumer=material.buffer(b,RenderType::entityCutout);
    for(var id:new String[]{"bottom","lid","lock"}){
      var p=part.getChild(id);
      p.xRot=(!id.equals("bottom")&&open)?-1.47f:0;
      p.render(pose,consumer,light,OverlayTexture.NO_OVERLAY);
    }
  }
  static void box(Block block,float x,float y,float z,float w,float h,float d,PoseStack pose,MultiBufferSource b,int light){
    pose.pushPose();pose.translate(x,y,z);pose.scale(w,h,d);
    Minecraft.getInstance().getBlockRenderer().renderSingleBlock(block.defaultBlockState(),pose,b,light,OverlayTexture.NO_OVERLAY);
    pose.popPose();
  }
  @Override public void render(SpellCompanion e,float yaw,float partial,PoseStack pose,MultiBufferSource b,int light){
    if(e.spell()!=Spell.LUGGAGE&&e.spell()!=Spell.MIMIC){super.render(e,yaw,partial,pose,b,light);return;}
    pose.pushPose();
    // The vanilla chest latch points along +Z, the Mimic face along -Z.
    pose.mulPose(Axis.YP.rotationDegrees((e.spell()==Spell.LUGGAGE?0:180)-yaw));
    float t=(e.tickCount+partial)*.93f;
    if(e.spell()==Spell.LUGGAGE){
      float motion=Math.min(1,e.walkAnimation.speed()*3);
      pose.mulPose(Axis.ZP.rotationDegrees((float)Math.sin(t)*5*motion));
      int pairs=e.wide()?10:5;
      for(int i=0;i<pairs;i++)for(int s=0;s<2;s++){
        float phase=(float)Math.sin(t+i*2+s*Math.PI)*motion;
        box(Blocks.OAK_PLANKS,(i-pairs*.5f)*.175f,.06f*phase,(s==0?-.35f:.24f)+phase*.08f,.108f,.26f,.12f,pose,b,light);
      }
      pose.translate(e.wide()?-1:-.5,.17,-.5);
      if(e.wide()){
        // Vanilla names the halves as seen from the front. The right mesh
        // extends to x=16 and the left begins at x=0, sharing one latch.
        chest(right,Sheets.CHEST_LOCATION_RIGHT,pose,b,light,e.opened());pose.translate(1,0,0);
        chest(left,Sheets.CHEST_LOCATION_LEFT,pose,b,light,e.opened());
      }else chest(chest,Sheets.CHEST_LOCATION,pose,b,light,e.opened());
    }else{
      float squash=e.onGround()?1.04f:.94f;
      pose.scale(squash,1/(squash*squash),squash);pose.translate(-.5,0,-.5);
      float bite=e.getAttackAnim(partial);
      float angle=bite>0?.04f+.4f*Math.abs(2*bite-1)
          :(e.onGround()?.22f:.45f)+.045f*(float)Math.sin((e.tickCount+partial)*.18);
      jaw.render(e,angle,pose,b,light);
      // The eyes move with the upper jaw.
      MimicJaw.hinge(pose,angle);
      for(int i=-1;i<=1;i+=2){
        pose.pushPose();pose.translate(.5+i*.216,.696,0);pose.mulPose(Axis.ZP.rotationDegrees(21*i));
        box(Blocks.BLACK_CONCRETE,-.145f,-.09f,-.04f,.29f,.18f,.05f,pose,b,light);
        box(Blocks.REDSTONE_BLOCK,-.083f,-.053f,-.05f,.166f,.106f,.03f,pose,b,LightTexture.FULL_BRIGHT);
        pose.popPose();
      }
    }
    pose.popPose();
  }
}

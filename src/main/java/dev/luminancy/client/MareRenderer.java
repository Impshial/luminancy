package dev.luminancy.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import dev.luminancy.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import net.minecraft.client.model.HorseModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.layers.*;
import net.minecraft.world.entity.animal.horse.Horse;

final class MareRenderer extends AbstractHorseRenderer<Horse,HorseModel<Horse>> {
  private static final ResourceLocation COAT=Luminancy.id("textures/entity/nethermare.png");
  private static final ResourceLocation FIRE=Luminancy.id("textures/entity/nethermare_fire.png");
  MareRenderer(EntityRendererProvider.Context ctx){
    super(ctx,new HorseModel<>(ctx.bakeLayer(ModelLayers.HORSE)),1.1f);
    addLayer(new RenderLayer<Horse,HorseModel<Horse>>(this){
      @Override public void render(PoseStack p,MultiBufferSource out,int light,Horse h,float limb,float amount,float partial,float age,float yaw,float pitch){
        if(h.isInvisible())return;
        float pulse=.88f+.12f*Mth.sin(age*.52f);
        getParentModel().renderToBuffer(p,out.getBuffer(RenderType.eyes(FIRE)),LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY,1,pulse,pulse,1);
      }
    });
    addLayer(new HorseArmorLayer(this,ctx.getModelSet()));
  }
  @Override public ResourceLocation getTextureLocation(Horse h){return COAT;}
}

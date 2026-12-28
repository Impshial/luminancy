package dev.luminancy.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.luminancy.Afterimage;
import net.minecraft.client.model.*;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.layers.*;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.ResourceLocation;

/** Only the client borrows the owner's skin and equipment. The mob owns no loot. */
public final class AfterimageRenderer extends MobRenderer<Afterimage,PlayerModel<Afterimage>> {
  private final PlayerModel<Afterimage> regular,slim;
  public AfterimageRenderer(EntityRendererProvider.Context context){
    super(context,new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER),false),.5f);
    regular=model;
    slim=new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER_SLIM),true);
    addLayer(new HumanoidArmorLayer<>(this,new HumanoidArmorModel<>(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
        new HumanoidArmorModel<>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)),context.getModelManager()));
    addLayer(new ItemInHandLayer<>(this,context.getItemInHandRenderer()));
  }
  @Override public ResourceLocation getTextureLocation(Afterimage entity){
    return entity.level().getEntity(entity.ownerId()) instanceof AbstractClientPlayer p?p.getSkinTextureLocation():
        DefaultPlayerSkin.getDefaultSkin(entity.getUUID());
  }
  @Override public void render(Afterimage entity,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
    model=entity.level().getEntity(entity.ownerId()) instanceof AbstractClientPlayer p && "slim".equals(p.getModelName())?slim:regular;
    super.render(entity,yaw,partial,pose,buffers,light);
  }
}

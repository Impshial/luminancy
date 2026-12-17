package dev.luminancy.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.EnumSet;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelPart;

/** Only the last four skin pixels of a Minecraft arm belong to the raised hand. */
final class OculusHand {
  private static final OculusHand RIGHT = new OculusHand(false, 4), RIGHT_SLIM = new OculusHand(false, 3);
  private static final OculusHand LEFT = new OculusHand(true, 4), LEFT_SLIM = new OculusHand(true, 3);
  private final ModelPart skin, glove;

  private OculusHand(boolean left, int width) {
    skin = palm(left ? 32 : 40, left ? 48 : 16, width, 0);
    glove = palm(left ? 48 : 40, left ? 48 : 32, width, .25f);
  }

  private static ModelPart palm(int u, int v, int width, float inflate) {
    // Side faces start eight rows farther down the arm. The end faces have their own UVs.
    float x = -width / 2f;
    var sides = new ModelPart.Cube(u, v + 8, x, -2, -2, width, 4, 4, inflate, inflate, inflate,
        false, 64, 64, EnumSet.of(Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST));
    var ends = new ModelPart.Cube(u, v, x, -2, -2, width, 4, 4, inflate, inflate, inflate,
        false, 64, 64, EnumSet.of(Direction.UP, Direction.DOWN));
    return new ModelPart(java.util.List.of(sides, ends), java.util.Map.of());
  }

  static void render(PoseStack pose, MultiBufferSource buffers, LocalPlayer player, HumanoidArm arm,
                     float x, float y, float z, int light) {
    if (player.isInvisible()) return;
    boolean left = arm == HumanoidArm.LEFT;
    boolean slim = player.getModelName().equals("slim");
    OculusHand hand = left ? (slim ? LEFT_SLIM : LEFT) : (slim ? RIGHT_SLIM : RIGHT);
    var texture = player.getSkinTextureLocation();
    pose.pushPose();
    pose.translate(x, y, z);
    pose.mulPose(Axis.ZP.rotationDegrees(left ? -30 : 30));
    pose.mulPose(Axis.XP.rotationDegrees(-48));
    pose.scale(.48f, .48f, .48f);
    hand.skin.render(pose, buffers.getBuffer(RenderType.entitySolid(texture)), light, OverlayTexture.NO_OVERLAY);
    if (player.isModelPartShown(left ? PlayerModelPart.LEFT_SLEEVE : PlayerModelPart.RIGHT_SLEEVE))
      hand.glove.render(pose, buffers.getBuffer(RenderType.entityTranslucent(texture)), light, OverlayTexture.NO_OVERLAY);
    pose.popPose();
  }
}

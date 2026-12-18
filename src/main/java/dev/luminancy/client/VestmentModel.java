package dev.luminancy.client;

import dev.luminancy.VestmentItem;
import java.util.EnumMap;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.ForgeHooksClient;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

/** One mesh per equipped piece. All coordinates are in player model pixels. */
public final class VestmentModel extends HumanoidModel<LivingEntity> {
  private static final EnumMap<EquipmentSlot,VestmentModel> MODELS = new EnumMap<>(EquipmentSlot.class);
  private static VestmentModel slimRobes;
  public static final IClientItemExtensions EXTENSION = new IClientItemExtensions() {
    @Override public Model getGenericArmorModel(LivingEntity wearer, ItemStack stack, EquipmentSlot slot,
                                                 HumanoidModel<?> original) {
      boolean slim = slot == EquipmentSlot.CHEST && wearer instanceof AbstractClientPlayer p && "slim".equals(p.getModelName());
      if (slim && slimRobes == null) slimRobes = new VestmentModel(slot, true);
      var model = slim ? slimRobes : MODELS.computeIfAbsent(slot, s -> new VestmentModel(s, false));
      ForgeHooksClient.copyModelProperties(original, model);
      // The vanilla chest slot mask hides the legs. Each robe tail needs its own leg transform.
      model.setAllVisible(true);
      if (slot == EquipmentSlot.HEAD) {
        var hinge = model.head.getChild("hinge");
        hinge.visible = VestmentItem.hasLens(stack);
        hinge.xRot = OculusView.hingeAngle(wearer);
      }
      return model;
    }
  };

  private VestmentModel(EquipmentSlot slot, boolean slim) { super(bake(slot, slim)); }

  // 64 x 32 swatches in vestments.png, in row order.
  private enum Cloth { GREEN, SHADE, HEM, PURPLE, PLUM, GOLD, BRASS, LEATHER, STRAP, SOLE, SHIRT, TROUSERS, GLASS, GLINT, VIOLET }
  private static final class Piece {
    final CubeListBuilder cubes = CubeListBuilder.create();
    void box(Cloth material, float x, float y, float z, float w, float h, float d) {
      int i = material.ordinal();
      cubes.texOffs(i%4*64, i/4*32).addBox(x,y,z,w,h,d);
    }
    void buckle(float x, float y, float z, float size) {
      float r = size/2, t = size*.29f;
      box(Cloth.GOLD, x-r,y-r,z, size,t,.32f);
      box(Cloth.GOLD, x-r,y+r-t,z, size,t,.32f);
      box(Cloth.GOLD, x-r,y-r+t,z, t,size-2*t,.32f);
      box(Cloth.GOLD, x+r-t,y-r+t,z, t,size-2*t,.32f);
    }
    PartDefinition attach(PartDefinition root, String name) {
      return root.addOrReplaceChild(name, cubes, PartPose.ZERO);
    }
  }

  private static ModelPart bake(EquipmentSlot slot, boolean slim) {
    var mesh = new MeshDefinition();
    var root = mesh.getRoot();
    new Piece().attach(root,"hat");
    if (slot == EquipmentSlot.HEAD) hat(root);
    else new Piece().attach(root,"head");
    var body = new Piece();
    if (slot == EquipmentSlot.CHEST) coat(body);
    if (slot == EquipmentSlot.LEGS) belt(body);
    body.attach(root,"body");
    for (int side : new int[]{-1,1}) {
      String name = side < 0 ? "right" : "left";
      var arm = new Piece();
      var leg = new Piece();
      if (slot == EquipmentSlot.CHEST) {
        sleeve(arm,side,slim);
        tail(leg,side);
      } else if (slot == EquipmentSlot.LEGS) {
        leg.box(Cloth.TROUSERS,-2.3f,0,-2.3f,4.6f,12,4.6f);
        leg.box(Cloth.SHIRT,-side*1.71f-.19f,0,-2.32f,.38f,6.65f,.18f);
      } else if (slot == EquipmentSlot.FEET) boot(leg,side);
      arm.attach(root,name+"_arm");
      leg.attach(root,name+"_leg");
    }
    return LayerDefinition.create(mesh,256,128).bakeRoot();
  }

  private static void hat(PartDefinition root) {
    var hat = new Piece();
    hat.box(Cloth.GREEN,-7.2f,-7.2f,-6.5f,14.4f,.72f,13);
    hat.box(Cloth.PURPLE,-4.7f,-9,-4.7f,9.4f,1.8f,9.4f);
    hat.buckle(1.25f,-8.1f,-5,1.95f);
    hat.box(Cloth.GREEN,-4.35f,-10.4f,-4.25f,8.7f,1.4f,8.5f);
    hat.box(Cloth.GREEN,-3.4f,-12.1f,-3.45f,7.5f,1.7f,6.9f);
    hat.box(Cloth.HEM,-1.5f,-13.8f,-2.55f,5.8f,1.7f,5.1f);
    hat.box(Cloth.GREEN,1.15f,-14.55f,-1.7f,4.7f,1.55f,3.4f);
    hat.box(Cloth.SHADE,4.75f,-13,-1.35f,1.7f,1.5f,2.7f);
    // Empty socket stays on the brim. Only the mounted frame and glass pivot.
    hat.box(Cloth.BRASS,-2.8f,-7.55f,-6.85f,1.25f,1.1f,.8f);
    hat.box(Cloth.GOLD,-2.55f,-7.35f,-6.96f,.75f,.7f,.2f);
    var head = hat.attach(root,"head");
    var lens = new Piece();
    lens.box(Cloth.BRASS,-.34f,-2.2f,-.22f,.68f,2.2f,.44f);
    lens.box(Cloth.GOLD,-.91f,-4.62f,-.35f,1.82f,.43f,.7f);
    lens.box(Cloth.GOLD,-.91f,-2.06f,-.35f,1.82f,.43f,.7f);
    for (int side : new int[]{-1,1}) {
      lens.box(Cloth.GOLD,side*1.28f-.215f,-4.04f,-.35f,.43f,1.82f,.7f);
      for (int row : new int[]{-1,1})
        lens.box(Cloth.GOLD,side*1.02f-.24f,-3.125f+row*1.02f-.24f,-.34f,.48f,.48f,.68f);
    }
    lens.box(Cloth.GLASS,-1.08f,-4.2f,-.26f,2.16f,2.15f,.52f);
    lens.box(Cloth.GLINT,-.72f,-3.9f,-.29f,.7f,.45f,.58f);
    lens.box(Cloth.VIOLET,-.68f,-2.55f,-.285f,1.36f,.43f,.57f);
    head.addOrReplaceChild("hinge",lens.cubes,PartPose.offset(-2.17f,-7,-6.66f));
  }

  private static void coat(Piece body) {
    body.box(Cloth.SHIRT,-4.3f,-.15f,-2.32f,8.6f,12.22f,4.64f);
    body.box(Cloth.GREEN,-4.52f,-.22f,1.78f,9.04f,12.4f,.86f);
    body.box(Cloth.PURPLE,-4.6f,-1.25f,2.35f,9.2f,1.85f,.65f);
    for (int side : new int[]{-1,1}) {
      body.box(Cloth.GREEN,side<0?-4.5f:2,-.25f,-2.58f,2.5f,12.35f,4.85f);
      body.box(Cloth.PURPLE,side<0?-4.68f:2.72f,-1.28f,-2.97f,1.96f,1.72f,5.65f);
      body.box(Cloth.PLUM,side<0?-2.78f:1.92f,-.24f,-2.83f,.86f,1.56f,.68f);
      body.box(Cloth.GOLD,side<0?-2.37f:1.99f,9.95f,-2.69f,.38f,2.15f,.45f);
    }
    for (float y : new float[]{2.15f,4.45f}) body.box(Cloth.GOLD,-1.56f,y,-2.66f,.76f,.76f,.41f);
    for (int i=0;i<10;i++) body.box(Cloth.STRAP,3.11f-i*.77f,.32f+i*.885f,-2.91f,1.49f,.89f,.66f);
  }

  private static void sleeve(Piece arm, int side, boolean slim) {
    float w = slim ? 3 : 4, x = side<0 ? 1-w : -1;
    arm.box(Cloth.GREEN,x-.34f,-1.94f,-2.36f,w+.68f,9.26f,4.72f);
    arm.box(Cloth.PURPLE,x-.48f,-2.45f,-2.51f,w+.96f,3.08f,5.02f);
    arm.box(Cloth.GOLD,x-.46f,.63f,-2.49f,w+.92f,.65f,4.98f);
    arm.box(Cloth.GOLD,x-.41f,5.46f,-2.43f,w+.82f,.71f,4.86f);
    arm.box(Cloth.LEATHER,x-.42f,7.16f,-2.44f,w+.84f,1.26f,4.88f);
  }

  private static void tail(Piece leg, int side) {
    // Two flared panels with a visible lining at each cutaway.
    leg.box(Cloth.PURPLE,side<0?-2.64f:.18f,-.2f,-2.56f,2.46f,6.36f,5.12f);
    leg.box(Cloth.GREEN,side<0?-2.76f:-1.86f,-.22f,2.33f,4.62f,6.05f,.52f);
    leg.box(Cloth.GREEN,side<0?-2.8f:1.85f,-.2f,-2.72f,.95f,5.99f,5.48f);
    for (int step=0;step<2;step++) {
      float inner = .07f + step*.86f;
      leg.box(Cloth.GREEN,side<0?-2.75f:inner,step*2.9f,-2.76f,2.75f-inner,2.9f,.44f);
      leg.box(Cloth.GOLD,side<0?-inner-.42f:inner,step*2.9f,-2.84f,.42f,2.9f,.41f);
    }
    leg.box(Cloth.GOLD,side<0?-2.83f:.91f,5.8f,-2.79f,1.92f,.62f,5.64f);
    leg.box(Cloth.GOLD,side<0?-.91f:-1.86f,5.8f,2.34f,2.77f,.62f,.51f);
  }

  private static void belt(Piece body) {
    body.box(Cloth.TROUSERS,-4.31f,10.52f,-2.37f,8.62f,1.53f,4.74f);
    body.box(Cloth.LEATHER,-4.65f,8.92f,-2.99f,9.3f,1.75f,5.98f);
    body.buckle(0,9.78f,-3.29f,1.9f);
    body.box(Cloth.LEATHER,2,9.07f,-3.86f,3.04f,3.36f,1.52f);
    body.box(Cloth.STRAP,1.91f,9.07f,-4.06f,3.19f,1.4f,.84f);
    body.box(Cloth.GOLD,3.15f,10.08f,-4.29f,.72f,.78f,.32f);
  }

  private static void boot(Piece leg, int side) {
    leg.box(Cloth.LEATHER,-2.4f,6.82f,-2.44f,4.8f,4.74f,4.88f);
    leg.box(Cloth.STRAP,-2.53f,6.61f,-2.59f,5.06f,1.54f,5.18f);
    leg.buckle(0,9.14f,-2.73f,1.62f);
    leg.box(Cloth.LEATHER,-2.45f,10.17f,-2.91f,4.9f,1.31f,5.41f);
    leg.box(Cloth.SOLE,-2.49f,11.48f,-2.98f,4.98f,.76f,5.49f);
    // Shade the facing edges so the two boots remain distinct in a standing pose.
    float seam = -side*1.78f-.12f;
    leg.box(Cloth.LEATHER,seam,6.61f,-2.61f,.24f,1.54f,.16f);
    leg.box(Cloth.SOLE,seam,8.15f,-2.46f,.24f,2.02f,.17f);
    leg.box(Cloth.SOLE,seam,10.17f,-2.93f,.24f,1.31f,.18f);
  }
}

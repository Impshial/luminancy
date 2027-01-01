package dev.luminancy.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import dev.luminancy.SpellCompanion;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.model.data.ModelData;

/** Hinged cut through the disguise, including the block's side overlays and biome tints. */
final class MimicJaw {
  private static final float CUT=6/16f;
  private static final ResourceLocation IVORY=ResourceLocation.tryParse("minecraft:textures/block/bone_block_side.png");
  private final ModelPart teeth=teeth();
  private static ModelPart teeth(){
    var mesh=new MeshDefinition();
    var row=CubeListBuilder.create();
    for(int i=0;i<7;i++){
      float x=1+i*2;
      float length=i==0||i==5?2.4f:1.65f;
      row.texOffs(0,0).addBox(x,0,.55f,1,length*.66f,1);
      row.texOffs(4,0).addBox(x+.25f,length*.66f,.8f,.5f,length*.34f,.5f);
    }
    mesh.getRoot().addOrReplaceChild("teeth",row,PartPose.ZERO);
    return LayerDefinition.create(mesh,16,16).bakeRoot();
  }
  private final Map<BlockState,Shell> shells=new IdentityHashMap<>();
  private record Shell(BakedModel model,List<BakedQuad> top,List<BakedQuad> bottom){
    Shell(BakedModel model,BlockState state){
      this(model,new ArrayList<>(),new ArrayList<>());
      for(int i=0;i<=6;i++){
        var face=i==6?null:Direction.from3DDataValue(i);
        for(var quad:model.getQuads(state,face,RandomSource.create(1),ModelData.EMPTY,null)){
          QuadClip.clip(quad,CUT,true,bottom);
          QuadClip.clip(quad,CUT,false,top);
        }
      }
    }
  }
  static void hinge(PoseStack pose,float angle){
    pose.translate(0,CUT,1);
    pose.mulPose(Axis.XP.rotation(angle));
    pose.translate(0,-CUT,-1);
  }
  void render(SpellCompanion e,float angle,PoseStack pose,MultiBufferSource buffers,int light){
    var mc=Minecraft.getInstance();
    var state=e.skin();
    var model=mc.getBlockRenderer().getBlockModel(state);
    var shell=shells.get(state);
    if(shell==null||shell.model!=model){
      shell=new Shell(model,state);
      shells.put(state,shell);
    }
    var out=buffers.getBuffer(RenderType.entityCutout(InventoryMenu.BLOCK_ATLAS));
    draw(e,shell.bottom,pose,out,light);
    pose.pushPose();
    hinge(pose,angle);
    draw(e,shell.top,pose,out,light);
    pose.popPose();

    // Close the back of the cavity. Its forward edge is recessed behind the teeth.
    float front=.34f, z=1-(1-front)*(float)Math.cos(angle), y=CUT+(1-front)*(float)Math.sin(angle);
    var lining=mc.getBlockRenderer().getBlockModel(Blocks.RED_NETHER_BRICKS.defaultBlockState()).getParticleIcon();
    var inside=buffers.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS));
    float[][] throat={{.01f,CUT,front},{.99f,CUT,front},{.99f,y,z},{.01f,y,z}};
    for(int i=0;i<4;i++){
      var v=throat[i];
      inside.vertex(pose.last().pose(),v[0],v[1],v[2]).color(82,50,50,255)
          .uv(i==0||i==3?lining.getU0():lining.getU1(),i<2?lining.getV1():lining.getV0())
          .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(pose.last().normal(),0,0,-1).endVertex();
    }
    for(int side:new int[]{-1,1}){
      pose.pushPose();
      if(side==1)hinge(pose,angle);
      pose.translate(0,CUT,0);
      // Both rows face into the mouth, offset by half a tooth spacing.
      if(side==1){pose.translate(1,0,0);pose.mulPose(Axis.ZP.rotationDegrees(180));}
      CompanionRenderer.box(Blocks.RED_NETHER_BRICKS,.001f,-.04f,.001f,.998f,.04f,.998f,pose,buffers,light);
      teeth.render(pose,buffers.getBuffer(RenderType.entityCutout(IVORY)),light,OverlayTexture.NO_OVERLAY);
      pose.popPose();
    }
  }
  private void draw(SpellCompanion e,List<BakedQuad> faces,PoseStack pose,VertexConsumer out,int light){
    var colors=Minecraft.getInstance().getBlockColors();
    for(var face:faces){
      int tint=face.isTinted()?colors.getColor(e.skin(),e.level(),e.blockPosition(),face.getTintIndex()):-1;
      out.putBulkData(pose.last(),face,(tint>>16&255)/255f,(tint>>8&255)/255f,(tint&255)/255f,light,OverlayTexture.NO_OVERLAY);
    }
  }
}

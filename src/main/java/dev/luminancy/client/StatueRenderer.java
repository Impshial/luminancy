package dev.luminancy.client;

import com.mojang.blaze3d.vertex.*;
import dev.luminancy.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID,value=Dist.CLIENT)
public final class StatueRenderer extends EntityRenderer<StoneFigure> {
  private static final ResourceLocation STONE=ResourceLocation.tryParse("minecraft:textures/block/stone.png");
  private final java.util.Map<StoneFigure,Mob> models=new java.util.WeakHashMap<>();
  StatueRenderer(EntityRendererProvider.Context ctx){super(ctx);}
  @SubscribeEvent public static void mine(TickEvent.ClientTickEvent event){
    if(event.phase!=TickEvent.Phase.END)return;
    var mc=Minecraft.getInstance();
    if(mc.player!=null&&mc.gameMode!=null&&mc.screen==null&&mc.options.keyAttack.isDown()&&mc.crosshairPickEntity instanceof StoneFigure figure
        &&mc.player.tickCount%4==0&&!mc.player.isCreative()){
      mc.gameMode.attack(mc.player,figure);mc.player.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
    }
  }
  @Override public ResourceLocation getTextureLocation(StoneFigure e){return STONE;}
  private Mob model(StoneFigure e){
    var n=e.model().copy();
    if(!(EntityType.loadEntityRecursive(n,e.level(),a->a) instanceof Mob m))return null;
    m.moveTo(e.getX(),e.getY(),e.getZ(),e.getYRot(),m.getXRot());
    m.setCustomName(null);m.setInvisible(false);m.setGlowingTag(false);m.clearFire();m.setSilent(true);
    m.setPose(Pose.valueOf(n.getString("Pose")));
    m.yBodyRot=m.yBodyRotO=n.getFloat("Body");m.yHeadRot=m.yHeadRotO=n.getFloat("Head");
    m.xRotO=m.getXRot();m.tickCount=n.getInt("Time");
    m.attackAnim=m.oAttackAnim=n.getFloat("Swing");m.walkAnimation.update(n.getFloat("Stride"),1);
    return m;
  }
  @Override public void render(StoneFigure e,float yaw,float pt,PoseStack pose,MultiBufferSource buffers,int light){
    boolean fallback=true;
    var isolated=new PoseStack();
    isolated.last().pose().set(pose.last().pose());isolated.last().normal().set(pose.last().normal());
    try{
      var m=models.computeIfAbsent(e,this::model);
      if(m!=null){
        var renderer=entityRenderDispatcher.getRenderer(m);

        float fraction=Math.min(1,(e.level().getGameTime()-e.model().getLong("Cast")+pt)/18f);
        if(fraction<1)renderer.render(m,yaw,0,isolated,buffers,light);
        var space=new org.joml.Matrix4f(pose.last().pose()).invert();
        var type=fraction<1?RenderType.entityTranslucent(STONE):RenderType.entitySolid(STONE);
        var sink=new StoneVertices(buffers.getBuffer(type),space,fraction,e.getBbHeight(),light);
        renderer.render(m,yaw,0,isolated,r->sink,light);
        fallback=sink.count==0;
        if(e.progress()>0){
          int stage=Math.min(9,(int)(e.progress()*10));
          var texture=ResourceLocation.tryParse("minecraft:textures/block/destroy_stage_"+stage+".png");
          var cracks=new StoneVertices(buffers.getBuffer(RenderType.entityCutoutNoCull(texture)),space,1,e.getBbHeight(),light);
          renderer.render(m,yaw,0,isolated,r->cracks,light);
        }
      }
    }catch(RuntimeException unsupported){models.remove(e);}
    if(fallback){
      pose.pushPose();pose.translate(-e.getBbWidth()/2,0,-e.getBbWidth()/2);pose.scale(e.getBbWidth(),e.getBbHeight(),e.getBbWidth());
      Minecraft.getInstance().getBlockRenderer().renderSingleBlock(Blocks.STONE.defaultBlockState(),pose,buffers,light,OverlayTexture.NO_OVERLAY);
      pose.popPose();
    }
  }
  /** Retain the renderer's pose, normals and equipment geometry, including modded layers. */
  private static final class StoneVertices implements VertexConsumer {
    final VertexConsumer out;
    final org.joml.Matrix4f space;
    final org.joml.Vector3f local=new org.joml.Vector3f(),normal=new org.joml.Vector3f();
    final float fraction,height;
    final int light;
    int count;double x,y,z;
    StoneVertices(VertexConsumer out,org.joml.Matrix4f space,float fraction,float height,int light){
      this.out=out;this.space=space;this.fraction=fraction;this.height=height;this.light=light;
    }
    public VertexConsumer vertex(double x,double y,double z){this.x=x;this.y=y;this.z=z;return this;}
    public VertexConsumer color(int r,int g,int b,int a){return this;}
    public VertexConsumer uv(float u,float v){return this;}
    public VertexConsumer overlayCoords(int u,int v){return this;}
    public VertexConsumer uv2(int u,int v){return this;}
    public VertexConsumer normal(float a,float b,float c){
      // Project in figure space to keep the texture fixed while the camera moves.
      space.transformPosition(local.set((float)x,(float)y,(float)z));
      space.transformDirection(normal.set(a,b,c));
      float u=Math.abs(normal.x)>Math.abs(normal.z)?local.z:local.x;
      float v=Math.abs(normal.y)>.6?local.z:-local.y;
      int alpha=fraction>=1?255:net.minecraft.util.Mth.clamp((int)((fraction*1.5f-local.y/height)*700),0,255);
      out.vertex(x,y,z).color(255,255,255,alpha)
          .uv(u,v).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(a,b,c);
      return this;
    }
    public void endVertex(){out.endVertex();count++;}
    public void defaultColor(int r,int g,int b,int a){}
    public void unsetDefaultColor(){}
  }
}

package dev.luminancy.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.model.pipeline.VertexConsumerWrapper;

/** Display-only creatures. Never added to the level, never ticked. */
final class SoulPreview {
  private static final Map<CompoundTag,Optional<Model>> cache=new LinkedHashMap<>(32,.75f,true){
    @Override protected boolean removeEldestEntry(Map.Entry<CompoundTag,Optional<Model>> e){return size()>96;}
  };
  private static boolean drawing;
  static void clear(){cache.clear();}
  private record Model(Mob mob,float center,float size){}

  static boolean preview(CompoundTag view,PoseStack pose,MultiBufferSource buffers,int light){
    var mc=Minecraft.getInstance();
    if(mc.level==null)return false;
    return draw(view,pose,buffers,light,(mc.level.getGameTime()+mc.getFrameTime())*1.4f,1,true);
  }
  static boolean draw(CompoundTag view,PoseStack origin,MultiBufferSource buffers,int light,float angle,float alpha,boolean fit){
    if(drawing)return false;
    drawing=true;
    try{
      var entry=cache.get(view);
      if(entry==null){
        entry=Optional.ofNullable(create(view));
        cache.put(view.copy(),entry);
      }
      if(entry.isEmpty())return false;
      var model=entry.get();
      var pose=new PoseStack();
      pose.last().pose().set(origin.last().pose());
      pose.last().normal().set(origin.last().normal());
      if(fit){
        float s=.98f/model.size;
        pose.scale(s,s,s);
        pose.translate(0,-model.center,0);
      }
      pose.mulPose(Axis.YP.rotationDegrees(angle));
      var renderer=Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(model.mob);
      if(alpha<1){
        var texture=renderer.getTextureLocation(model.mob);
        var translucent=RenderType.entityTranslucent(texture);
        var cutout=RenderType.entityCutoutNoCull(texture);
        var solid=RenderType.entitySolid(texture);
        MultiBufferSource target=buffers;
        buffers=type->new VertexConsumerWrapper(target.getBuffer(type==cutout||type==solid?translucent:type)){
          @Override public VertexConsumer color(int r,int g,int b,int a){return super.color(r,g,b,Math.round(a*alpha));}
        };
      }
      renderer.render(model.mob,0,0,pose,buffers,light);
      return true;
    }catch(RuntimeException unavailable){
      cache.put(view.copy(),Optional.empty());
      return false;
    }finally{drawing=false;}
  }

  private static Model create(CompoundTag view){
    var mc=Minecraft.getInstance();
    if(mc.level==null||!(EntityType.create(view.copy(),mc.level).orElse(null) instanceof Mob mob))return null;
    if(mob instanceof TamableAnimal pet&&view.getBoolean("Tamed"))pet.setTame(true);
    for(var slot:EquipmentSlot.values()){
      if(view.contains(slot.getName()))mob.setItemSlot(slot,ItemStack.of(view.getCompound(slot.getName())));
    }
    mob.setCustomName(null);mob.setInvisible(false);mob.setSilent(true);
    mob.yBodyRotO=mob.yBodyRot=mob.yHeadRotO=mob.yHeadRot=0;
    // Measure actual rendered vertices, including hats, equipped items and
    // variant-specific scaling. Use a swept radius so rotation always fits.
    var extents=new Extents();
    mc.getEntityRenderDispatcher().getRenderer(mob).render(mob,0,0,new PoseStack(),type->extents,LightTexture.FULL_BRIGHT);
    double size=Math.max(extents.top-extents.bottom,2*Math.sqrt(extents.radiusSquared));
    if(!Double.isFinite(size)||size<.001)return null;
    return new Model(mob,(float)((extents.top+extents.bottom)*.5),(float)size);
  }
  private static final class Extents extends DefaultedVertexConsumer {
    double top=Double.NEGATIVE_INFINITY,bottom=Double.POSITIVE_INFINITY,radiusSquared;
    @Override public VertexConsumer vertex(double x,double y,double z){
      top=Math.max(y,top);bottom=Math.min(y,bottom);radiusSquared=Math.max(radiusSquared,x*x+z*z);
      return this;
    }
    @Override public VertexConsumer color(int r,int g,int b,int a){return this;}
    @Override public VertexConsumer uv(float u,float v){return this;}
    @Override public VertexConsumer overlayCoords(int u,int v){return this;}
    @Override public VertexConsumer uv2(int u,int v){return this;}
    @Override public VertexConsumer normal(float x,float y,float z){return this;}
    @Override public void endVertex(){}
  }
}

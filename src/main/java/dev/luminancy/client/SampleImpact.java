package dev.luminancy.client;

import com.mojang.blaze3d.vertex.*;
import dev.luminancy.BeamState;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Sample the baked appearance once. Erosion and the outline then share the same opaque texels. */
final class SampleImpact {
  static final double SHINE_GAIN=1.50;
  private record Patch(BakedQuad quad, Vec3 center, double threshold) {}
  private static final Map<BakedModel,List<Patch>> cache=new IdentityHashMap<>();
  static void clear(){cache.clear();}
  static boolean render(ItemStack stack,BeamState cycle,double time,double progress,PoseStack pose,MultiBufferSource buffers,int light){
    var mc=Minecraft.getInstance();
    var model=mc.getItemRenderer().getModel(stack,mc.level,null,0);
    if(model.isCustomRenderer())return false;
    if(cache.size()>64)clear();
    var cells=cache.computeIfAbsent(model,SampleImpact::bake);
    if(cells.isEmpty())return false;
    pose.pushPose();
    model.applyTransform(ItemDisplayContext.FIXED,pose,false);
    pose.translate(-.5,-.5,-.5);
    if(progress>0){
      var out=buffers.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS));
      for(var cell:cells)if(cell.threshold>=progress){
        var q=cell.quad;int tint=q.isTinted()?mc.getItemColors().getColor(stack,q.getTintIndex()):0xffffff;
        out.putBulkData(pose.last(),q,(tint>>16&255)/255f,(tint>>8&255)/255f,(tint&255)/255f,light,OverlayTexture.NO_OVERLAY);
      }
    }
    var orientation=new org.joml.Matrix4f(pose.last().pose()).invert();
    Vec3 right=unit(orientation.transformDirection(new Vector3f(1,0,0)));
    Vec3 up=unit(orientation.transformDirection(new Vector3f(0,1,0)));
    var out=buffers.getBuffer(RenderType.debugQuads());
    double phase=cycle.id().getLeastSignificantBits()%809;
    double pulse=.5+.5*Math.sin(time*.30+.37*Math.sin(time*.079+phase)+phase);
    for(int i=0;i<12;i++){
      double angle=i*Math.PI/6+.085*Math.sin(phase+i*33.7);
      Vec3 dir=right.scale(Math.cos(angle)).add(up.scale(Math.sin(angle)));
      Vec3 tangent=right.scale(-Math.sin(angle)).add(up.scale(Math.cos(angle)));
      Vec3 anchor=null;double max=-Double.MAX_VALUE,min=Double.MAX_VALUE;
      for(var cell:cells)if(cell.threshold>=progress){
        double d=dir.dot(cell.center);
        if(d>max){max=d;anchor=cell.center;}
        if(d<min)min=d;
      }
      if(anchor==null)continue;
      double size=Math.min(.16,(max-min)*.17)*(1-progress);
      double extent=size*(.28+.42*pulse+.28*Math.sin(i*7.3+phase+time*(.14+.012*i)));
      double width=2*size*(.12+.12*pulse)*SHINE_GAIN;
      // Double the outer radius from the sample center, keeping each ray rooted at the silhouette.
      double reach=(max-min)*.5*(1-progress)+2*Math.max(.012,extent);
      Vec3 root=anchor.subtract(dir.scale(.012)), tip=root.add(dir.scale(reach));
      point(out,pose,root.add(tangent.scale(width)),240);point(out,pose,tip,10);
      point(out,pose,root.subtract(tangent.scale(width)),240);point(out,pose,root,255);
    }
    pose.popPose();
    return progress>0;
  }
  private static Vec3 unit(Vector3f v){return new Vec3(v.x,v.y,v.z).normalize();}
  private static void point(VertexConsumer out,PoseStack pose,Vec3 v,int alpha){
    out.vertex(pose.last().pose(),(float)v.x,(float)v.y,(float)v.z).color(255,255,255,alpha).endVertex();
  }
  private static List<Patch> bake(BakedModel model){
    var cells=new ArrayList<Patch>();
    for(int d=0;d<=6;d++)for(var quad:model.getQuads(null,d==6?null:Direction.from3DDataValue(d),RandomSource.create(42))){
      var raw=quad.getVertices();int stride=raw.length/4;
      int rows=steps(raw,stride,3),cols=steps(raw,stride,1);
      for(int y=0;y<rows;y++)for(int x=0;x<cols;x++){
        float x0=(float)x/cols,x1=(x+1f)/cols,y0=(float)y/rows,y1=(y+1f)/rows;
        var sprite=quad.getSprite();float midX=(x0+x1)/2,midY=(y0+y1)/2;
        var texture=sprite.contents();
        int u=texel(interp(raw,stride,4,midX,midY),sprite.getU0(),sprite.getU1(),texture.width());
        int v=texel(interp(raw,stride,5,midX,midY),sprite.getV0(),sprite.getV1(),texture.height());
        if(texture.isTransparent(0,u,v))continue;
        int[] data=raw.clone();
        for(int i=0;i<4;i++)for(int component:new int[]{0,1,2,4,5})
          data[i*stride+component]=Float.floatToRawIntBits(interp(raw,stride,component,i==1||i==2?x1:x0,i>=2?y1:y0));
        var center=new Vec3(interp(raw,stride,0,midX,midY),interp(raw,stride,1,midX,midY),interp(raw,stride,2,midX,midY));
        long key=net.minecraft.core.BlockPos.asLong((int)Math.floor(center.x*16),(int)Math.floor(center.y*16),(int)Math.floor(center.z*16));
        cells.add(new Patch(new BakedQuad(data,quad.getTintIndex(),quad.getDirection(),sprite,quad.isShade()),center,new Random(key*0x9e3779b97f4a7c15L).nextDouble()));
      }
      if(cells.size()>=8192)return List.copyOf(cells);
    }
    return List.copyOf(cells);
  }
  private static int steps(int[] raw,int stride,int corner){
    double length=0;
    for(int i=0;i<3;i++){double delta=Float.intBitsToFloat(raw[stride*corner+i])-Float.intBitsToFloat(raw[i]);length+=delta*delta;}
    return Math.max(1,Math.min(16,(int)Math.ceil(Math.sqrt(length)*16)));
  }
  private static float interp(int[] data,int stride,int k,float x,float y){
    float a=Float.intBitsToFloat(data[k]),b=Float.intBitsToFloat(data[stride+k]);
    float c=Float.intBitsToFloat(data[stride*2+k]),d=Float.intBitsToFloat(data[stride*3+k]);
    return (a+(b-a)*x)*(1-y)+(d+(c-d)*x)*y;
  }
  private static int texel(float uv,float first,float last,int count){return Math.max(0,Math.min(count-1,(int)((uv-first)*count/(last-first))));}
}

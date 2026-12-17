package dev.luminancy.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.luminancy.PlatformSample;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Intersect each edge of the alignment guide with the oriented, bobbing sample in model space. */
final class PreviewSample {
  private static final Map<BakedModel,AABB> bounds=new WeakHashMap<>();
  private final Matrix4f inverse;
  private final AABB box;
  private final Vec3 offset,direction;
  private final double fallback;

  private PreviewSample(Matrix4f inverse,AABB box,Vec3 offset,Vec3 axis,boolean outgoing){
    this.inverse=inverse;this.box=box;this.offset=offset;
    direction=new Vec3(inverse.transformDirection(axis.toVector3f())).scale(outgoing?1:-1);
    fallback=distance(Vec3.ZERO,0);
  }

  static PreviewSample at(Vec3 endpoint,Vec3 axis,boolean outgoing,double time){
    var mc=Minecraft.getInstance();
    var pos=BlockPos.containing(endpoint).below();
    if(!(mc.level.getBlockEntity(pos) instanceof PlatformSample platform)||platform.stack().isEmpty())return null;
    var stack=platform.stack();
    var pose=new PoseStack();
    PlatformSampleRenderer.orient(pose,stack,time);
    var item=mc.getItemRenderer().getModel(stack,mc.level,null,0);
    var model=item.applyTransform(ItemDisplayContext.FIXED,pose,false);
    pose.translate(-.5,-.5,-.5);
    var inverse=new Matrix4f(pose.last().pose()).invert();
    if(!inverse.isFinite())return null;
    var center=Vec3.atBottomCenterOf(pos).add(0,1.25,0);
    AABB box=null;
    for(var part:model.getRenderPasses(stack,false)){
      var partBounds=bounds.computeIfAbsent(part,PreviewSample::bounds);
      box=box==null?partBounds:box.minmax(partBounds);
    }
    return box==null?null:new PreviewSample(inverse,box,endpoint.subtract(center),axis,outgoing);
  }

  private static AABB bounds(BakedModel model){
    AABB box=null;
    var random=RandomSource.create();
    for(int face=0;face<=6;face++){
      random.setSeed(42);
      for(var quad:model.getQuads(null,face==6?null:Direction.from3DDataValue(face),random)){
        int[] data=quad.getVertices();
        for(int i=0;i<data.length;i+=data.length/4){
          var p=new Vec3(Float.intBitsToFloat(data[i]),Float.intBitsToFloat(data[i+1]),Float.intBitsToFloat(data[i+2]));
          box=box==null?new AABB(p,p):box.minmax(new AABB(p,p));
        }
      }
    }
    return box==null?new AABB(0,0,0,1,1,1):box;
  }

  double cut(Vec3 rim,double length){
    return Math.min(length,distance(rim,fallback));
  }
  private double distance(Vec3 rim,double miss){
    Vec3 origin=new Vec3(inverse.transformPosition(offset.add(rim).toVector3f()));
    Vec3 span=direction.scale(2);
    var hit=box.clip(origin.add(span),origin.subtract(span));
    return hit.isEmpty()?miss:Math.max(0,hit.get().subtract(origin).dot(direction)/direction.lengthSqr());
  }
}

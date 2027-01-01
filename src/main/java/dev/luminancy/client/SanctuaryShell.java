package dev.luminancy.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.luminancy.SpellEffects;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

final class SanctuaryShell {
  private static final double RADIUS=SpellEffects.SANCTUARY_RADIUS;
  private static final int SIDES=48, ROWS=24;
  private static final Vec3[][] points=new Vec3[ROWS+1][SIDES];
  private static final Map<UUID,Field> fields=new HashMap<>();
  private record Field(Vec3 center,long end){}

  static {
    for(int y=0;y<=ROWS;y++){
      double latitude=Math.PI*(y/(double)ROWS-.5);
      double ring=Math.cos(latitude);
      for(int i=0;i<SIDES;i++){
        double angle=2*Math.PI*i/SIDES;
        points[y][i]=new Vec3(ring*Math.cos(angle),Math.sin(latitude),ring*Math.sin(angle));
      }
    }
  }

  static void clear(){fields.clear();SpellVisuals.clear();SoulTransfer.clear();}

  static void receive(CompoundTag n){
    var owner=n.getUUID("Owner");
    if(!n.contains("End"))fields.remove(owner);
    else fields.put(owner,new Field(new Vec3(n.getDouble("X"),n.getDouble("Y"),n.getDouble("Z")),n.getLong("End")));
  }

  static void draw(Minecraft mc,RenderLevelStageEvent event){
    SpellVisuals.draw(mc,event);
    SoulTransfer.draw(mc,event);
    if(fields.isEmpty())return;
    double now=mc.level.getGameTime()+event.getPartialTick();
    fields.values().removeIf(field->now>=field.end);
    var camera=event.getCamera().getPosition();
    var buffers=mc.renderBuffers().bufferSource();
    var stack=event.getPoseStack();
    // The guide pass blends both sides, tests against terrain and leaves depth intact.
    var material=SpectraBeamMaterial.GUIDE;
    for(var field:fields.values()){
      var center=field.center;
      if(!event.getFrustum().isVisible(new AABB(center,center).inflate(RADIUS)))continue;
      var offset=center.subtract(camera);
      stack.pushPose();
      stack.translate(offset.x,offset.y,offset.z);
      var matrix=stack.last().pose();
      var out=buffers.getBuffer(material);
      double fade=Math.min(1,(field.end-now)/8);
      for(int y=0;y<ROWS;y++)for(int i=0;i<SIDES;i++){
        int j=(i+1)%SIDES;
        vertex(out,matrix,offset,points[y][i],fade);
        vertex(out,matrix,offset,points[y][j],fade);
        vertex(out,matrix,offset,points[y+1][j],fade);
        vertex(out,matrix,offset,points[y+1][i],fade);
      }
      stack.popPose();
    }
    buffers.endBatch(material);
  }

  private static void vertex(VertexConsumer out,Matrix4f matrix,Vec3 offset,Vec3 normal,double fade){
    double x=normal.x*RADIUS,y=normal.y*RADIUS,z=normal.z*RADIUS;
    double dx=offset.x+x,dy=offset.y+y,dz=offset.z+z;
    double length=Math.sqrt(dx*dx+dy*dy+dz*dz);
    // Lift the silhouette while keeping the view from the center translucent.
    double rim=1-Math.min(1,Math.abs(normal.x*dx+normal.y*dy+normal.z*dz)/Math.max(length,.001));
    rim*=rim;
    out.vertex(matrix,(float)x,(float)y,(float)z)
        .color(148+(int)(56*rim),66+(int)(72*rim),255,(int)((42+74*rim)*fade)).endVertex();
  }
}

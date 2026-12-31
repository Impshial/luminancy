package dev.luminancy.client;

import dev.luminancy.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.world.phys.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderHighlightEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Render the actual pipe and the targeted arm, without outlining Wrench hit padding. */
@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID,value=Dist.CLIENT)
public final class JointOutline {
  @SubscribeEvent public static void highlight(RenderHighlightEvent.Block event){
    var mc=Minecraft.getInstance();
    var p=mc.player;
    var hit=event.getTarget();
    var pos=hit.getBlockPos();
    if(p==null || !(p.level().getBlockEntity(pos) instanceof Line line) || !line.preview(p))return;
    event.setCanceled(true);
    var offset=Vec3.atLowerCornerOf(pos).subtract(event.getCamera().getPosition());
    var stack=event.getPoseStack();
    var lines=event.getMultiBufferSource().getBuffer(RenderType.lines());
    stack.pushPose();
    stack.translate(offset.x,offset.y,offset.z);
    var pose=stack.last();
    line.getBlockState().getCollisionShape(p.level(),pos).forAllEdges((x,y,z,u,v,w)->{
      var n=new Vec3(u-x,v-y,w-z).normalize().toVector3f();
      lines.vertex(pose.pose(),(float)x,(float)y,(float)z).color(0,0,0,102).normal(pose.normal(),n.x,n.y,n.z).endVertex();
      lines.vertex(pose.pose(),(float)u,(float)v,(float)w).color(0,0,0,102).normal(pose.normal(),n.x,n.y,n.z).endVertex();
    });
    var d=line.target(hit.getLocation(),hit.getDirection());
    if(line.retracted(d))LevelRenderer.renderLineBox(stack,lines,line.missingArm(d,false),1f,1f,1f,.55f);
    stack.popPose();
  }
}

package dev.luminancy.client;

import dev.luminancy.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.world.phys.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderHighlightEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Preview a retracted connection only when pointing at its real exposed face. */
@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID,value=Dist.CLIENT)
public final class JointOutline {
  @SubscribeEvent public static void highlight(RenderHighlightEvent.Block event){
    var mc=Minecraft.getInstance();
    var p=mc.player;
    var hit=event.getTarget();
    if(p==null || p.isSpectator() || p.isShiftKeyDown() || !p.isHolding(LuminanceWandItem::wrench)
        || !(p.level().getBlockEntity(hit.getBlockPos()) instanceof Line line))return;
    var d=line.target(hit.getLocation(),hit.getDirection());
    if(!line.retracted(d))return;
    double r=(line.spectra?3:4)/16d;
    var center=hit.getBlockPos().getCenter().subtract(event.getCamera().getPosition());
    var normal=Vec3.atLowerCornerOf(d.getNormal());
    var arm=new AABB(center.add(normal.scale(r)),center.add(normal.scale(.5)))
        .inflate(normal.x==0?r:0,normal.y==0?r:0,normal.z==0?r:0);
    LevelRenderer.renderLineBox(event.getPoseStack(),event.getMultiBufferSource().getBuffer(RenderType.lines()),arm,1f,1f,1f,.45f);
  }
}

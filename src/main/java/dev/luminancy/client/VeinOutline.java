package dev.luminancy.client;

import dev.luminancy.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderHighlightEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID,value=Dist.CLIENT)
public final class VeinOutline {
  private abstract static class Hidden extends RenderType {
    private Hidden(){super("hidden_vein",com.mojang.blaze3d.vertex.DefaultVertexFormat.POSITION_COLOR_NORMAL,
        com.mojang.blaze3d.vertex.VertexFormat.Mode.LINES,256,false,false,()->{},()->{});}
    static final RenderType EDGES=create("luminancy_hidden_vein",com.mojang.blaze3d.vertex.DefaultVertexFormat.POSITION_COLOR_NORMAL,
        com.mojang.blaze3d.vertex.VertexFormat.Mode.LINES,1024,false,false,CompositeState.builder()
            .setShaderState(RENDERTYPE_LINES_SHADER).setDepthTestState(new DepthTestStateShard(">",org.lwjgl.opengl.GL11.GL_GREATER))
            .setTransparencyState(TRANSLUCENT_TRANSPARENCY).setWriteMaskState(COLOR_WRITE)
            .setCullState(NO_CULL).setLayeringState(VIEW_OFFSET_Z_LAYERING).createCompositeState(false));
  }
  @SubscribeEvent public static void outline(RenderHighlightEvent.Block event){
    var mc=Minecraft.getInstance();
    if(mc.player==null || mc.level==null || mc.player.isShiftKeyDown() || mc.player.isSpectator())return;
    var stack=mc.player.getMainHandItem();
    if(!Imbuement.VEIN_MINING.enabled(stack))return;
    var pos=event.getTarget().getBlockPos();
    var state=mc.level.getBlockState(pos);
    if(!stack.isCorrectToolForDrops(state))return;
    var vein=ToolTargets.vein(mc.level,pos,state);
    if(vein.isEmpty())return;
    var eye=event.getCamera().getPosition();
    var hidden=event.getMultiBufferSource().getBuffer(Hidden.EDGES);
    for(var block:vein)LevelRenderer.renderLineBox(event.getPoseStack(),hidden,
        new AABB(block).inflate(.002).move(-eye.x,-eye.y,-eye.z),1,1,1,.28f);
    var lines=event.getMultiBufferSource().getBuffer(RenderType.lines());
    for(var block:vein)LevelRenderer.renderLineBox(event.getPoseStack(),lines,
        new AABB(block).inflate(.002).move(-eye.x,-eye.y,-eye.z),1,1,1,1);
    event.setCanceled(true);
  }
}

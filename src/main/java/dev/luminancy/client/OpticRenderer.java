package dev.luminancy.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import dev.luminancy.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

public final class OpticRenderer implements BlockEntityRenderer<OpticDevice> {
  public OpticRenderer(BlockEntityRendererProvider.Context context) {}
  @Override public void render(OpticDevice d,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay) {
    var mc=Minecraft.getInstance();
    var model=mc.getModelManager().getModel(Luminancy.id("block/"+d.model()));
    pose.pushPose();pose.translate(.5,0,.5);pose.mulPose(Axis.YP.rotationDegrees(-d.degrees()));pose.translate(-.5,0,-.5);
    var renderer=mc.getBlockRenderer().getModelRenderer();
    if(d.kind()==Optics.Kind.RESONATOR){
      // The composite draws its solid housing before the translucent chamber, as it does in item form.
      for(var part:model.getRenderPasses(ItemStack.EMPTY,false))
        for(var layer:part.getRenderTypes(ItemStack.EMPTY,false))
          renderer.renderModel(pose.last(),buffers.getBuffer(layer),d.getBlockState(),part,1,1,1,light,overlay);
    }else{
      renderer.renderModel(pose.last(),buffers.getBuffer(RenderType.entityTranslucent(InventoryMenu.BLOCK_ATLAS)),
          d.getBlockState(),model,1,1,1,light,overlay);
    }
    pose.popPose();
    for(var beam:d.beams())OpticalEffects.draw(beam,pose,buffers,Vec3.atLowerCornerOf(d.getBlockPos()),0,true);
    if(d.kind()==Optics.Kind.SPECTRA_COLLECTOR)SpectraReservoirRenderer.chamber(d,partial,pose,buffers);
  }
  @Override public int getViewDistance(){return 160;}
}

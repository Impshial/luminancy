package dev.luminancy.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import dev.luminancy.*;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

public final class OpticRenderer implements BlockEntityRenderer<OpticDevice> {
  private final WeakHashMap<OpticDevice, OpticTurn> turns = new WeakHashMap<>();

  public OpticRenderer(BlockEntityRendererProvider.Context context) {}
  @Override public void render(OpticDevice d,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay) {
    var mc=Minecraft.getInstance();
    var model=mc.getModelManager().getModel(Luminancy.id("block/"+d.model()));
    double now = d.getLevel().getGameTime() + (double)partial;
    float angle = turns.computeIfAbsent(d, key -> new OpticTurn(key.degrees(), now)).angle(d.degrees(), now);
    pose.pushPose();pose.translate(.5,0,.5);pose.mulPose(Axis.YP.rotationDegrees(-angle));pose.translate(-.5,0,-.5);
    var renderer=mc.getBlockRenderer().getModelRenderer();
    if(d.kind()==Optics.Kind.RESONATOR || d.kind()==Optics.Kind.SPLITTER){
      int glass = d.kind()==Optics.Kind.RESONATOR ? OpticClient.chamberTint(d.tank.getFluidAmount(), d.tank.getCapacity()) : 0xffffffff;
      // The composite draws the housing and fitted lens before the glass, as in item form.
      for(var part:model.getRenderPasses(ItemStack.EMPTY,false))
        for(var layer:part.getRenderTypes(ItemStack.EMPTY,false))
          renderer.renderModel(pose.last(),buffers.getBuffer(layer),d.getBlockState(),part,
              (glass >> 16 & 255) / 255f, (glass >> 8 & 255) / 255f, (glass & 255) / 255f, light,overlay);
    }else{
      renderer.renderModel(pose.last(),buffers.getBuffer(RenderType.entityTranslucent(InventoryMenu.BLOCK_ATLAS)),
          d.getBlockState(),model,1,1,1,light,overlay);
      if(d.kind()==Optics.Kind.SPECTRA_COLLECTOR)SpectraReservoirRenderer.chamber(d,partial,pose,buffers);
    }
    pose.popPose();
    for(var beam:d.beams())OpticalEffects.preview(beam,pose,buffers,Vec3.atLowerCornerOf(d.getBlockPos()));
  }
  @Override public int getViewDistance(){return 160;}
}

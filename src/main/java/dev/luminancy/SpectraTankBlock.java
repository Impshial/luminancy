package dev.luminancy;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;

public final class SpectraTankBlock extends BaseEntityBlock {
  // The block ID fixes both the supply and its color. Items and saves need no creative flag.
  final SpectraContents supply;
  SpectraTankBlock(){this(null);}
  SpectraTankBlock(Optics.Color color){
    super(properties(color));
    if(color!=null)registerDefaultState(defaultBlockState().setValue(StorageLight.SPECTRA,color.ordinal()));
    supply=color==null?SpectraContents.EMPTY:new SpectraContents(color,SpectraTank.CAPACITY);
  }
  private static Properties properties(Optics.Color color){
    var p=Properties.copy(Blocks.GLASS).strength(2).noOcclusion().lightLevel(StorageLight::emission).requiresCorrectToolForDrops().pushReaction(PushReaction.BLOCK);
    return color==null?p:p.noLootTable();
  }
  boolean creative(){return supply.color()!=null;}
  @Override protected void createBlockStateDefinition(net.minecraft.world.level.block.state.StateDefinition.Builder<Block,BlockState> builder){
    builder.add(StorageLight.SPECTRA);
  }
  @Override public SpectraTank newBlockEntity(BlockPos p,BlockState state){return new SpectraTank(p,state);}
  // Creative tanks never merge. Their frame is just a baked cutout cube.
  @Override public RenderShape getRenderShape(BlockState s){
    return creative()?RenderShape.MODEL:RenderShape.ENTITYBLOCK_ANIMATED;
  }
  @Override public boolean skipRendering(BlockState s,BlockState adjacent,Direction side){
    return creative() && adjacent.getBlock() instanceof SpectraTankBlock tank && tank.creative()
        || super.skipRendering(s,adjacent,side);
  }
  @Override public InteractionResult use(BlockState s,Level level,BlockPos pos,Player player,InteractionHand hand,BlockHitResult hit){
    var held=player.getItemInHand(hand);
    if(held.is(SpectraEquipment.VIAL.get())||held.is(SpectraEquipment.CONTAINER.get()))
      return SpectraReservoirBlock.transferTank(level,pos,player,hand);
    if(!held.isEmpty() && !held.is(Luminancy.LUMINANCE_WAND.get()))return InteractionResult.PASS;
    if(!level.isClientSide && level.getBlockEntity(pos) instanceof SpectraTank t)player.displayClientMessage(t.inspection(),true);
    return InteractionResult.sidedSuccess(level.isClientSide);
  }
}

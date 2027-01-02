package dev.luminancy;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.WebBlock;

public final class NetherWeb extends WebBlock {
  NetherWeb(){super(Properties.copy(Blocks.COBWEB).lightLevel(s->4));}
  @Override public void entityInside(net.minecraft.world.level.block.state.BlockState state,Level l,BlockPos p,Entity e){
    if(!(e instanceof Spider))super.entityInside(state,l,p,e);
  }
  @Override public boolean isFlammable(net.minecraft.world.level.block.state.BlockState state,BlockGetter level,BlockPos p,Direction face){return false;}
  static final class Patches extends net.minecraft.world.level.levelgen.feature.Feature<net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration> {
    Patches(){super(net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration.CODEC);}
    @Override public boolean place(net.minecraft.world.level.levelgen.feature.FeaturePlaceContext<net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration> context){
      var world=context.level();var random=context.random();
      for(int i=0;i<14;i++){
        var p=context.origin().atY(14+random.nextInt(100));
        if(!world.isEmptyBlock(p))continue;
        for(var face:Direction.values()){
          var s=world.getBlockState(p.relative(face));
          if(s.is(Blocks.NETHERRACK)||s.is(Blocks.BASALT)||s.is(Blocks.BLACKSTONE)||s.is(Blocks.SOUL_SOIL)||s.is(Blocks.SOUL_SAND)){
            world.setBlock(p,Wildlife.WEB.get().defaultBlockState(),2);return true;
          }
        }
      }
      return false;
    }
  }
}

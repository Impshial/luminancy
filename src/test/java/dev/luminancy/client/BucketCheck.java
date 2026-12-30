package dev.luminancy.client;

import dev.luminancy.Fixture;
import dev.luminancy.Imbuement;
import dev.luminancy.Imbuement.Family;
import dev.luminancy.Luminall;
import dev.luminancy.LuminallTankBlockEntity;
import dev.luminancy.PlacedPowers;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.fluids.FluidStack;

public final class BucketCheck {
  public static void check(Minecraft mc,Path report)throws Exception {
    Files.writeString(report,"family\tid\tmode\tstatus\tevidence\n");
    var p=mc.player;
    var w=mc.level;
    var oldHand=p.getMainHandItem();
    boolean shift=p.input.shiftKeyDown;
    var origin=p.blockPosition().above(2);
    var q=Direction.Plane.HORIZONTAL.stream().map(d->origin.relative(d,2))
        .filter(a->w.hasChunkAt(a)&&w.isEmptyBlock(a)&&w.isEmptyBlock(a.below())&&w.isEmptyBlock(a.above()))
        .findFirst().orElseThrow(()->new AssertionError("No empty client fixture position"));
    var old=w.getBlockState(q);
    var floor=w.getBlockState(q.below());
    var above=w.getBlockState(q.above());
    try {
      w.setBlock(q.below(),Blocks.STONE.defaultBlockState(),18);
      for(var power:List.of(Imbuement.DECANT,Imbuement.TEMPERING))for(int mode=0;mode<3;mode++){
        String prefix="BUCKET\t"+power.path+"\t"+List.of("off","single","all").get(mode)+"\t";
        String row;
        try{row="PASS\t"+scenario(mc,q,power,mode);}
        catch(Throwable e){e.printStackTrace();row="FAIL\t"+e;}
        Files.writeString(report,prefix+row+"\n",StandardOpenOption.APPEND);
      }
    }finally{
      p.input.shiftKeyDown=shift;
      p.setItemInHand(InteractionHand.MAIN_HAND,oldHand);
      w.setBlock(q,old,18);
      w.setBlock(q.above(),above,18);
      w.setBlock(q.below(),floor,18);
    }
  }

  private static String scenario(Minecraft mc,BlockPos q,Imbuement power,int mode) {
    var w=mc.level;
    var empty=Fixture.item(Family.BUCKET,power,mode);
    var water=new ItemStack(Items.WATER_BUCKET);
    PlacedPowers.copy(empty,water);
    boolean enabled=mode!=0;
    if(power==Imbuement.DECANT){
      w.setBlock(q,Luminall.TANK.get().defaultBlockState(),18);
      if(!(w.getBlockEntity(q) instanceof LuminallTankBlockEntity tank))throw new AssertionError("Missing client tank");
      tank.tank.setFluid(new FluidStack(Fluids.WATER,2000));
      var luminall=new ItemStack(Luminall.BUCKET.get());
      PlacedPowers.copy(empty,luminall);
      String results="sneaking empty="+click(mc,q,empty,true,enabled)
          +" water="+click(mc,q,water,true,enabled)
          +" incompatible Luminall="+click(mc,q,luminall,true,enabled)
          +" standing="+click(mc,q,empty,false,false);
      if(tank.amount()!=2000||!tank.tank.getFluid().getFluid().isSame(Fluids.WATER))
        throw new AssertionError("Client mutated tank contents");
      return results+" client tank=2000 mB water";
    }
    var fire=Blocks.CAMPFIRE.defaultBlockState().setValue(BlockStateProperties.LIT,true);
    var candles=Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES,4).setValue(BlockStateProperties.LIT,true);
    w.setBlock(q,fire,18);
    String results="campfire="+click(mc,q,water,false,enabled);
    w.setBlock(q,candles,18);
    results+=" candles="+click(mc,q,water,false,enabled);
    w.setBlock(q,candles.setValue(BlockStateProperties.LIT,false),18);
    return results+" unlit="+click(mc,q,water,false,false);
  }

  private static String click(Minecraft mc,BlockPos q,ItemStack held,boolean sneak,boolean expected) {
    var p=mc.player;
    var w=mc.level;
    p.input.shiftKeyDown=sneak;
    p.setItemInHand(InteractionHand.MAIN_HAND,held);
    var before=held.copy();
    var state=w.getBlockState(q);
    var hit=new BlockHitResult(q.getCenter().add(0,.5,0),Direction.UP,q,false);
    var e=ForgeHooks.onRightClickBlock(p,InteractionHand.MAIN_HAND,q,hit);
    if(e.isCanceled()!=expected || expected&&!e.getCancellationResult().consumesAction())
      throw new AssertionError(state+" "+before+" sneak="+p.isShiftKeyDown()+" expected consume="+expected
          +" canceled="+e.isCanceled()+" result="+e.getCancellationResult());
    if(!ItemStack.matches(before,p.getMainHandItem())||w.getBlockState(q)!=state||!w.isEmptyBlock(q.above()))
      throw new AssertionError("Client changed bucket, target, or neighboring block: "+state);
    return e.isCanceled()?e.getCancellationResult().toString():"PASS";
  }
}

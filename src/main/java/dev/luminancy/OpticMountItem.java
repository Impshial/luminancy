package dev.luminancy;

import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;

public final class OpticMountItem extends BlockItem {
  OpticMountItem(Block block){super(block,new Properties());}
  public static int packedLens(ItemStack stack){
    var tag=BlockItem.getBlockEntityData(stack);if(tag==null)return 0;
    var slots=tag.getCompound("Parts").getList("Items",net.minecraft.nbt.Tag.TAG_COMPOUND);
    for(int i=0;i<slots.size();i++){
      var slot=slots.getCompound(i);if(slot.getInt("Slot")!=0)continue;
      var color=Optics.lens(ItemStack.of(slot));return color==null?0:color.ordinal();
    }
    return 0;
  }
  @Override public int getMaxStackSize(ItemStack stack){
    var n=BlockItem.getBlockEntityData(stack);
    return n!=null&&n.getInt("Units")>0?1:super.getMaxStackSize(stack);
  }
  @Override public InteractionResult useOn(UseOnContext c){
    var w=c.getLevel();var p=c.getClickedPos();
    if(!w.getBlockState(p).is(Optics.PLATFORM.get()))return super.useOn(c);
    if(!PlatformSample.top(p,new BlockHitResult(c.getClickLocation(),c.getClickedFace(),p,false))
        ||!w.isEmptyBlock(p.above())||w.getBlockEntity(p) instanceof PlatformSample s&&!s.stack().isEmpty()
        ||ExtractionCycles.locked(w,p))return InteractionResult.FAIL;
    if(c.getPlayer() instanceof ServerPlayer sp&&(!sp.canReach(p,0)||!sp.mayBuild()||!w.mayInteract(sp,p.above())
        ||!LuminaHooks.get().canProcess(sp.serverLevel(),p,sp.getUUID())))return InteractionResult.FAIL;
    return place(BlockPlaceContext.at(new BlockPlaceContext(c),p.above(),Direction.UP));
  }
}

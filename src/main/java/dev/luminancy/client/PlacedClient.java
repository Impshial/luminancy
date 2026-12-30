package dev.luminancy.client;

import dev.luminancy.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.level.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID,value=Dist.CLIENT)
public final class PlacedClient {
  static final Map<BlockPos,ItemStack> blocks=new HashMap<>();
  static void sync(CompoundTag data){
    var pos=BlockPos.of(data.getLong("Position"));
    var s=ItemStack.of(data.getCompound("Item"));
    if(s.isEmpty())blocks.remove(pos);else blocks.put(pos,s);
  }
  public static ItemStack at(BlockPos p){return blocks.getOrDefault(p,ItemStack.EMPTY);}
  static ItemStack target(Minecraft mc){
    var player=mc.player;
    if(player.getMainHandItem().isEmpty() && mc.hitResult instanceof BlockHitResult h && h.getType()==HitResult.Type.BLOCK)
      return at(PlacedPowers.base(h.getBlockPos(),mc.level.getBlockState(h.getBlockPos())));
    return Spell.accessible(player,player.getMainHandItem());
  }
  @SubscribeEvent public static void unload(ChunkEvent.Unload e){
    if(e.getLevel().isClientSide())blocks.keySet().removeIf(p->ChunkPos.asLong(p)==e.getChunk().getPos().toLong());
  }
  @SubscribeEvent public static void leave(LevelEvent.Unload e){if(e.getLevel().isClientSide())blocks.clear();}
}

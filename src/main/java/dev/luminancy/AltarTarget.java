package dev.luminancy;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Ray target for the rotating pickaxe. No change to the Altar's collision or outline. */
public final class AltarTarget {
  public static final float HEIGHT=1.4f;
  private AltarTarget(){}

  public static AABB bounds(BlockPos pos){
    return AABB.ofSize(Vec3.atBottomCenterOf(pos).add(0,HEIGHT,0),.82,.78,.82);
  }

  public static RitualEntity find(Player player){
    if(!player.isAlive() || player.isSpectator() || !player.getMainHandItem().isEmpty()
        || player.containerMenu!=player.inventoryMenu || RitualBlock.deferToOffhand(player))return null;
    var level=player.level();
    var from=player.getEyePosition();
    var end=player.pick(player.getBlockReach(),1,false).getLocation();
    // Stop at the first ordinary block or nearer pickable entity, even when the base is behind the ray.
    var entity=ProjectileUtil.getEntityHitResult(player,from,end,new AABB(from,end).inflate(1),
        e->!e.isSpectator() && e.isPickable(),from.distanceToSqr(end));
    var to=entity==null?end:entity.getLocation();
    return BlockGetter.traverseBlocks(from,to,level,(world,cell)->{
      var pos=cell.below();
      if(!world.hasChunkAt(pos) || !world.getBlockState(pos).is(Ritual.ALTAR.get())
          || !(world.getBlockEntity(pos) instanceof RitualEntity altar) || !Imbuement.valid(altar.stack()))return null;
      var box=bounds(pos);
      return box.contains(from) || box.clip(from,to).isPresent()?altar:null;
    },world->null);
  }

  static boolean take(ServerPlayer player,ResourceLocation dimension,BlockPos pos,long revision){
    var level=player.serverLevel();
    if(!level.dimension().location().equals(dimension) || !level.hasChunkAt(pos))return false;
    var target=find(player);
    if(target==null || !target.getBlockPos().equals(pos) || target.revision()!=revision
        || target.locked() || !RitualAreas.mayUse(player,pos))return false;
    target.retrieve(player,InteractionHand.MAIN_HAND);
    return true;
  }
}

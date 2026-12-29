package dev.luminancy;

import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.*;
import net.minecraftforge.registries.RegistryObject;

/** The moving and resting orb use one persistent light-emitting block. */
public final class MageLight extends BlockEntity {
  public static final RegistryObject<BlockEntityType<MageLight>> TYPE = Luminancy.BES.register(
      "mage_light",()->BlockEntityType.Builder.of(MageLight::new,SpellTerrain.LIGHT.get()).build(null));
  static void register() {}
  static final int DURATION=16;
  private Vec3 start, end;
  private long launched;
  private boolean flying;
  private java.util.UUID owner;

  public MageLight(BlockPos pos,BlockState state) {
    super(TYPE.get(),pos,state);
    start=end=pos.getCenter();
  }

  static final class Source extends SpellTerrain implements EntityBlock {
    Source(){super(Blocks.AIR,0);}
    @Override public RenderShape getRenderShape(BlockState state){return RenderShape.ENTITYBLOCK_ANIMATED;}
    @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState state){return new MageLight(pos,state);}
    @Override public void tick(BlockState state,ServerLevel level,BlockPos pos,RandomSource rng){
      if(level.getBlockEntity(pos) instanceof MageLight orb && orb.flying)orb.step(level);
    }
    @Override public VoxelShape getShape(BlockState state,BlockGetter world,BlockPos pos,CollisionContext context){
      if(world.getBlockEntity(pos) instanceof MageLight orb && orb.level!=null){
        var offset=orb.position(orb.level.getGameTime()).subtract(pos.getCenter());
        return super.getShape(state,world,pos,context).move(offset.x,offset.y,offset.z);
      }
      return super.getShape(state,world,pos,context);
    }
  }

  static boolean launch(ServerPlayer player){
    var level=player.serverLevel();
    Vec3 eye=player.getEyePosition(), dir=player.getLookAngle();
    Vec3 first=eye.add(dir.scale(.45)), last=eye.add(dir.scale(3.75));
    BlockPos pos=BlockPos.containing(first);
    if(!level.isEmptyBlock(pos) || !SpellTerrain.put(player,pos,SpellTerrain.LIGHT.get().defaultBlockState(),Direction.UP))
      return false;
    MageLight orb=(MageLight)level.getBlockEntity(pos);
    orb.start=first;orb.end=last;orb.launched=level.getGameTime();
    orb.owner=player.getUUID();orb.flying=true;
    orb.update(level);
    return true;
  }

  public Vec3 position(double tick){
    if(!flying)return end;
    double left=1-Math.max(0,Math.min(1,(tick-launched)/DURATION));
    return start.lerp(end,1-left*left);
  }

  private void step(ServerLevel world){
    long now=world.getGameTime();
    Vec3 point=position(now);
    BlockPos dest=BlockPos.containing(point);
    MageLight orb=this;
    if(!dest.equals(worldPosition)){
      var player=world.getPlayerByUUID(owner);
      // Never advance through unloaded space or overwrite even a replaceable block.
      if(!(player instanceof ServerPlayer caster) || now-launched>DURATION ||
          !world.hasChunkAt(dest) || !world.isEmptyBlock(dest) ||
          !SpellTerrain.put(caster,dest,getBlockState(),Direction.UP)){
        end=position(Math.min(now-1,launched+DURATION-1));
        if(!worldPosition.equals(BlockPos.containing(end)))end=worldPosition.getCenter();
        flying=false;update(world);return;
      }
      orb=(MageLight)world.getBlockEntity(dest);
      orb.start=start;orb.end=end;orb.launched=launched;orb.owner=owner;
      world.removeBlock(worldPosition,false);
    }
    orb.flying=now-launched<DURATION;
    if(orb!=this || !flying)orb.update(world);
    else world.scheduleTick(worldPosition,getBlockState().getBlock(),1);
  }

  private void update(ServerLevel world){
    setChanged();
    world.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),3);
    if(flying)world.scheduleTick(worldPosition,getBlockState().getBlock(),1);
  }

  @Override protected void saveAdditional(CompoundTag tag){
    super.saveAdditional(tag);
    tag.putDouble("X",end.x);tag.putDouble("Y",end.y);tag.putDouble("Z",end.z);
    if(flying){
      tag.putUUID("Caster",owner);tag.putLong("Launched",launched);
      tag.putDouble("FromX",start.x);tag.putDouble("FromY",start.y);tag.putDouble("FromZ",start.z);
    }
  }
  @Override public void load(CompoundTag tag){
    super.load(tag);
    end=tag.contains("X")?new Vec3(tag.getDouble("X"),tag.getDouble("Y"),tag.getDouble("Z")):worldPosition.getCenter();
    flying=tag.hasUUID("Caster");
    if(flying){
      owner=tag.getUUID("Caster");launched=tag.getLong("Launched");
      start=new Vec3(tag.getDouble("FromX"),tag.getDouble("FromY"),tag.getDouble("FromZ"));
    }
  }
  @Override public CompoundTag getUpdateTag(){return saveWithoutMetadata();}
  @Override public ClientboundBlockEntityDataPacket getUpdatePacket(){return ClientboundBlockEntityDataPacket.create(this);}
  @Override public AABB getRenderBoundingBox(){return new AABB(worldPosition).inflate(1);}
}

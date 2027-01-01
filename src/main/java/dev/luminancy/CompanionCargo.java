package dev.luminancy;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.tags.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.ForgeHooks;

/** The companion is the persistent owner from pickup until all cells are restored.
 * Its menu references this same inventory. An obstructed landing is retried, never dropped. */
final class CompanionCargo {
  static final TagKey<Block> EXCLUDED=TagKey.create(Registries.BLOCK,Luminancy.id("mimic_excluded"));
  private final SpellCompanion body;
  private final List<BlockPos> source=new ArrayList<>();
  private final List<BlockState> states=new ArrayList<>();
  private final List<CompoundTag> metadata=new ArrayList<>();
  private final Set<Player> viewers=new HashSet<>();
  private SimpleContainer inventory;
  private Component name;
  private boolean done;
  CompanionCargo(SpellCompanion body){this.body=body;}
  static boolean inert(ServerLevel l,BlockPos p,BlockState s){
    Class<?> type=s.getBlock().getClass();
    // Grass spreads on random ticks, but is still a supported solid disguise.
    boolean grass=s.is(Blocks.GRASS_BLOCK);
    return (grass||type==Block.class||type==RotatedPillarBlock.class||type==HayBlock.class)
        &&!s.hasBlockEntity()&&!s.is(EXCLUDED)&&!s.isSignalSource()&&!s.hasAnalogOutputSignal()
        &&(grass||!s.isRandomlyTicking())&&s.getFluidState().isEmpty()&&s.isCollisionShapeFullBlock(l,p)
        &&s.getMenuProvider(l,p)==null&&s.getDestroySpeed(l,p)>=0&&!s.is(Blocks.BEACON)
        &&!s.is(Blocks.REDSTONE_BLOCK)&&!s.is(Blocks.LODESTONE)&&!s.is(Blocks.SPONGE)&&!s.is(Blocks.WET_SPONGE)
        &&!s.is(Blocks.MAGMA_BLOCK)&&!s.is(Blocks.CRAFTING_TABLE)&&!s.is(Blocks.END_PORTAL_FRAME);
  }
  boolean capture(ServerPlayer p,boolean chest){
    var l=p.serverLevel();
    if(!(p.pick(6,1,false) instanceof BlockHitResult hit)||hit.getType()!=HitResult.Type.BLOCK)return false;
    BlockPos q=hit.getBlockPos();
    var s=l.getBlockState(q);
    if(chest){
      if(!s.is(Blocks.CHEST)||s.getValue(ChestBlock.WATERLOGGED))return false;
      if(s.getValue(ChestBlock.TYPE)==ChestType.SINGLE)source.add(q);
      else{
        var other=q.relative(ChestBlock.getConnectedDirection(s));
        if(!l.hasChunkAt(other))return false;
        var second=l.getBlockState(other);
        if(!second.is(Blocks.CHEST)||second.getValue(ChestBlock.WATERLOGGED)
            ||second.getValue(ChestBlock.FACING)!=s.getValue(ChestBlock.FACING)
            ||second.getValue(ChestBlock.TYPE)==ChestType.SINGLE||second.getValue(ChestBlock.TYPE)==s.getValue(ChestBlock.TYPE))return false;
        source.add(s.getValue(ChestBlock.TYPE)==ChestType.RIGHT?q:other);
        source.add(s.getValue(ChestBlock.TYPE)==ChestType.RIGHT?other:q);
      }
    }else if(inert(l,q,s))source.add(q);else return false;
    for(var pos:source){
      var state=l.getBlockState(pos);
      if(!SpellTerrain.allowed(p,pos)||ForgeHooks.onBlockBreakEvent(l,p.gameMode.getGameModeForPlayer(),p,pos)<0)return false;
      if(chest&&(!(l.getBlockEntity(pos) instanceof ChestBlockEntity be)||!be.canOpen(p)
          ||ChestBlockEntity.getOpenCount(l,pos)>0||ChestBlock.isChestBlockedAt(l,pos)))return false;
      states.add(state);
    }
    for(var pos:source)if(l.getBlockEntity(pos) instanceof ChestBlockEntity be){
      be.unpackLootTable(p);metadata.add(be.saveWithFullMetadata());
    }
    init();
    var origin=Vec3.atBottomCenterOf(source.get(0));
    body.setPos(origin.lerp(Vec3.atBottomCenterOf(source.get(source.size()-1)),.5));
    if(!l.addFreshEntity(body))return false;
    for(int i=0;i<source.size();i++){
      var pos=source.get(i);
      if(l.getBlockEntity(pos) instanceof ChestBlockEntity be)be.clearContent();
      if(!l.setBlock(pos,Blocks.AIR.defaultBlockState(),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE)){
        restoreAt(l,source);body.discard();return false;
      }
    }
    for(var pos:source)l.updateNeighborsAt(pos,Blocks.AIR);
    return true;
  }
  private void init(){
    body.skin(states.get(0));
    if(metadata.isEmpty())return;
    inventory=new SimpleContainer(metadata.size()*27){
      @Override public boolean stillValid(Player p){return body.isAlive()&&!done&&body.distanceToSqr(p)<64;}
      @Override public void startOpen(Player p){viewers.add(p);body.opened(true);}
      @Override public void stopOpen(Player p){viewers.remove(p);body.opened(!viewers.isEmpty());}
    };
    name=Component.translatable(metadata.size()==1?"container.chest":"container.chestDouble");
    for(int i=0;i<metadata.size();i++){
      var be=copy(i);
      if(be.hasCustomName())name=be.getDisplayName();
      for(int k=0;k<27;k++)inventory.setItem(i*27+k,be.getItem(k));
      metadata.get(i).remove("Items");
    }
  }
  private ChestBlockEntity copy(int index){
    var be=new ChestBlockEntity(source.get(index),states.get(index));
    be.load(metadata.get(index));return be;
  }
  boolean open(){return !viewers.isEmpty();}
  void show(Player p){
    if(done||inventory==null)return;
    for(int i=0;i<metadata.size();i++)if(!copy(i).canOpen(p))return;
    p.openMenu(new SimpleMenuProvider((id,inv,user)->metadata.size()==1?ChestMenu.threeRows(id,inv,inventory)
        :ChestMenu.sixRows(id,inv,inventory),name));
  }
  private CompoundTag contents(int index){
    var n=metadata.get(index).copy();
    var stacks=NonNullList.withSize(27,ItemStack.EMPTY);
    for(int i=0;i<27;i++)stacks.set(i,inventory.getItem(index*27+i));
    ContainerHelper.saveAllItems(n,stacks);return n;
  }
  CompoundTag save(){
    var tag=new CompoundTag();
    for(int i=0;i<states.size();i++){
      tag.put("Block"+i,NbtUtils.writeBlockState(states.get(i)));
      tag.putLong("Source"+i,source.get(i).asLong());
      if(inventory!=null)tag.put("Data"+i,contents(i));
    }
    return tag;
  }
  void read(CompoundTag tag){
    for(int i=0;i<2&&tag.contains("Block"+i);i++){
      states.add(NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(),tag.getCompound("Block"+i)));
      source.add(BlockPos.of(tag.getLong("Source"+i)));
      if(tag.contains("Data"+i))metadata.add(tag.getCompound("Data"+i));
    }
    init();
  }
  private List<BlockPos> footprint(BlockPos anchor){
    return source.size()==1?List.of(anchor):List.of(anchor,anchor.offset(source.get(1).subtract(source.get(0))));
  }
  private boolean legal(ServerLevel l,BlockPos q,ServerPlayer owner){
    var pair=footprint(q);
    for(int i=0;i<pair.size();i++){
      var pos=pair.get(i);
      if(!l.hasChunkAt(pos)||l.isOutsideBuildHeight(pos)||!l.getWorldBorder().isWithinBounds(pos)
          ||!l.isEmptyBlock(pos)||!states.get(i).canSurvive(l,pos)
          ||!l.getEntities(body,new AABB(pos).deflate(.001),e->e instanceof net.minecraft.world.entity.LivingEntity).isEmpty())return false;
      if(owner!=null&&owner.level()==l&&!SpellTerrain.allowed(owner,pos))return false;
      if(inventory!=null){
        if(!l.getBlockState(pos.below()).isFaceSturdy(l,pos.below(),Direction.UP))return false;
        for(var d:Direction.Plane.HORIZONTAL)if(l.getBlockState(pos.relative(d)).is(Blocks.CHEST))return false;
      }
    }
    return true;
  }
  boolean restore(ServerLevel l,ServerPlayer player){
    if(done)return true;
    for(var v:List.copyOf(viewers))v.closeContainer();
    // The double companion stands on the seam. Find the first half from its
    // center so all four facings return to the same cells when it hasn't moved.
    var anchor=body.position();
    if(source.size()==2)anchor=anchor.subtract(Vec3.atLowerCornerOf(source.get(1).subtract(source.get(0))).scale(.5));
    for(var q:BlockPos.withinManhattan(BlockPos.containing(anchor),5,4,5)){
      var pos=q.immutable();
      if(legal(l,pos,player)&&restoreAt(l,footprint(pos)))return true;
    }
    return false;
  }
  private boolean restoreAt(ServerLevel l,List<BlockPos> positions){
    int flags=Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE;
    for(int i=0;i<states.size();i++){
      var pos=positions.get(i);
      if(l.getBlockState(pos)!=states.get(i)&&!l.setBlock(pos,states.get(i),flags)){
        for(int n=0;n<i;n++)l.setBlock(positions.get(n),Blocks.AIR.defaultBlockState(),flags);
        return false;
      }
    }
    for(int i=0;i<metadata.size();i++){
      var be=l.getBlockEntity(positions.get(i));be.load(contents(i));be.setChanged();
    }
    done=true;
    for(var pos:positions)l.updateNeighborsAt(pos,l.getBlockState(pos).getBlock());
    var s=states.get(0).getSoundType();
    l.playSound(null,positions.get(0),s.getPlaceSound(),SoundSource.BLOCKS,.8f,s.getPitch());
    return true;
  }
}

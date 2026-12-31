package dev.luminancy;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.*;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.registries.RegistryObject;

/** Only spell-owned blocks restore themselves. Scheduled ticks survive unloads and restarts. */
class SpellTerrain extends Block {
  static final RegistryObject<Block> LIGHT=Luminancy.BLOCKS.register("mage_light",MageLight.Source::new);
  static final RegistryObject<Block> BRIDGE=register("conjured_bridge",Blocks.AIR,1200);
  static final RegistryObject<Block> ICE=register("frost_path",Blocks.WATER,80);
  static final RegistryObject<Block> CRUST=register("lava_path",Blocks.LAVA,80);
  static void register(){MageLight.register();}
  private static RegistryObject<Block> register(String id,Block restore,int lifetime){
    return Luminancy.BLOCKS.register(id,()->new SpellTerrain(restore,lifetime));
  }
  private final Block restore;
  private final int lifetime;
  SpellTerrain(Block restore,int lifetime){
    super(settings(lifetime));this.restore=restore;this.lifetime=lifetime;
  }
  private static Properties settings(int lifetime){
    var props=Properties.of().noOcclusion().noLootTable().pushReaction(PushReaction.BLOCK);
    return lifetime==0?props.noCollission().lightLevel(s->15).instabreak():props.strength(-1,3600000);
  }
  @Override public VoxelShape getShape(BlockState s,BlockGetter l,BlockPos pos,CollisionContext ctx){
    return lifetime==0?box(5,5,5,11,11,11):Shapes.block();
  }
  @Override public void onPlace(BlockState s,Level l,BlockPos p,BlockState before,boolean moving){
    if(!l.isClientSide&&lifetime>0&&!before.is(this))l.scheduleTick(p,this,lifetime);
  }
  @Override public void tick(BlockState s,ServerLevel l,BlockPos p,RandomSource random){
    if(!l.getBlockState(p).is(this)||lifetime==0)return;
    if(restore!=Blocks.AIR&&!l.getEntitiesOfClass(net.minecraft.world.entity.player.Player.class,new AABB(p).inflate(0,1,0)).isEmpty()){
      l.scheduleTick(p,this,20);return;
    }
    l.setBlockAndUpdate(p,restore.defaultBlockState());
  }
  static boolean allowed(ServerPlayer p,BlockPos pos){
    var l=p.serverLevel();
    return p.mayBuild()&&l.hasChunkAt(pos)&&!l.isOutsideBuildHeight(pos)&&l.getWorldBorder().isWithinBounds(pos)
        &&l.mayInteract(p,pos)&&p.mayUseItemAt(pos,Direction.UP,p.getMainHandItem());
  }
  static boolean put(ServerPlayer p,BlockPos pos,BlockState next,Direction face){
    var l=p.serverLevel();
    if(!allowed(p,pos)||!next.canSurvive(l,pos)||!l.isUnobstructed(next,pos,CollisionContext.empty()))return false;
    var before=BlockSnapshot.create(l.dimension(),l,pos);
    if(!l.setBlock(pos,next,2))return false;
    if(ForgeEventFactory.onBlockPlace(p,before,face)){before.restore(true,false);return false;}
    l.updateNeighborsAt(pos,next.getBlock());return true;
  }
  static boolean canBreak(ServerPlayer p,BlockPos pos){
    var l=p.serverLevel();var state=l.getBlockState(pos);
    return allowed(p,pos)&&(!state.hasBlockEntity()||state.is(LIGHT.get()))&&state.getDestroySpeed(l,pos)>=0&&
        ForgeHooks.onBlockBreakEvent(l,p.gameMode.getGameModeForPlayer(),p,pos)>=0;
  }
  static void frost(ServerPlayer p){
    var l=p.serverLevel();var feet=p.blockPosition().below();
    for(var pos:BlockPos.betweenClosed(feet.offset(-2,0,-2),feet.offset(2,0,2))){
      if(!l.isEmptyBlock(pos.above()))continue;
      var state=l.getBlockState(pos);
      if(!state.getFluidState().isSource())continue;
      if(state.is(Blocks.WATER)||state.is(Blocks.LAVA))
        put(p,pos.immutable(),(state.is(Blocks.WATER)?ICE:CRUST).get().defaultBlockState(),Direction.UP);
    }
  }
  static boolean bridge(ServerPlayer p,BlockPos center,Direction forward){
    var side=forward.getClockWise();var l=p.serverLevel();
    for(int i=-1;i<=1;i++)if(!l.isEmptyBlock(center.relative(side,i))||!allowed(p,center.relative(side,i)))return false;
    var placed=new ArrayList<BlockPos>();
    for(int i=-1;i<=1;i++){
      var q=center.relative(side,i);
      if(!put(p,q,BRIDGE.get().defaultBlockState(),Direction.UP)){
        for(var pos:placed)if(l.getBlockState(pos).is(BRIDGE.get()))l.removeBlock(pos,false);
        return false;
      }
      placed.add(q);
    }
    return true;
  }
  static boolean cast(ServerPlayer p,Spell spell){
    var l=p.serverLevel();
    if(spell==Spell.CONJURE_BRIDGE){
      var forward=p.getDirection();var start=p.blockPosition().below().relative(forward);
      if(!bridge(p,start,forward))return false;
      return SpellEffects.begin(p,spell,start.getCenter());
    }
    int reach=switch(spell){case KINDLE->8;case MAGE_LIGHT->12;case SHATTER->16;case FLOURISH,GENESIS->24;default->5;};
    var hit=(BlockHitResult)p.pick(reach,1,false);
    if(hit.getType()!=HitResult.Type.BLOCK)return spell==Spell.MAGE_LIGHT && MageLight.launch(p);
    var pos=hit.getBlockPos();var state=l.getBlockState(pos);var face=hit.getDirection();var dest=pos.relative(face);
    if(!allowed(p,pos))return false;
    switch(spell){
      case CREATE,MAGE_LIGHT -> {
        if(spell==Spell.MAGE_LIGHT&&state.is(LIGHT.get()))return canBreak(p,pos)&&l.removeBlock(pos,false);
        return l.isEmptyBlock(dest)&&put(p,dest,(spell==Spell.CREATE?Blocks.STONE:LIGHT.get()).defaultBlockState(),face);
      }
      case KINDLE -> {
        if(CampfireBlock.canLight(state)||CandleBlock.canLight(state)||CandleCakeBlock.canLight(state))
          return put(p,pos,state.setValue(BlockStateProperties.LIT,true),face);
        return BaseFireBlock.canBePlacedAt(l,dest,p.getDirection())&&put(p,dest,BaseFireBlock.getState(l,dest),face);
      }
      case SHATTER -> {
        if(state.getDestroySpeed(l,pos)<0||!state.getFluidState().isEmpty())return false;
        return p.gameMode.destroyBlock(pos);
      }
      case FLOAT -> {
        if(state.getBlock() instanceof SpellTerrain||!state.isCollisionShapeFullBlock(l,pos)||!state.getFluidState().isEmpty()
            ||state.getPistonPushReaction()!=PushReaction.NORMAL||state.getBlock().asItem()==Items.AIR||!canBreak(p,pos))return false;
        return SpellEffects.pickup(p,pos,state);
      }
      case FLOURISH -> {
        boolean grew=false;
        for(var cursor:BlockPos.betweenClosed(pos.offset(-2,-1,-2),pos.offset(2,1,2))){
          var q=cursor.immutable();var plant=l.getBlockState(q);
          if((plant.getBlock() instanceof BushBlock||plant.getBlock() instanceof StemBlock)
              &&plant.getBlock() instanceof BonemealableBlock crop&&allowed(p,q)&&crop.isValidBonemealTarget(l,q,plant,false)){
            crop.performBonemeal(l,l.random,q,plant);l.levelEvent(1505,q,0);grew=true;
          }
        }
        return grew;
      }
      case GENESIS -> {return genesis(p,pos);}
      default -> {return false;}
    }
  }
  private static boolean genesis(ServerPlayer p,BlockPos center){
    var l=p.serverLevel();boolean changed=false;
    var sites=new it.unimi.dsi.fastutil.objects.ObjectArrayList<BlockPos>();
    var ground=Set.of(Blocks.DIRT,Blocks.COARSE_DIRT,Blocks.SAND,Blocks.RED_SAND,Blocks.GRAVEL,Blocks.ROOTED_DIRT,Blocks.GRASS_BLOCK);
    for(int dx=-7;dx<=7;dx++)for(int dz=-7;dz<=7;dz++){
      for(int dy=2;dy>=-2;dy--){
        var q=center.offset(dx,dy,dz);var s=l.getBlockState(q);
        if(!ground.contains(s.getBlock())||!l.isEmptyBlock(q.above())||!allowed(p,q)||!l.canSeeSky(q.above()))continue;
        if(!s.is(Blocks.GRASS_BLOCK)){
          if(!canBreak(p,q)||!put(p,q,Blocks.GRASS_BLOCK.defaultBlockState(),Direction.UP))break;
          changed=true;
        }
        sites.add(q.above());
        break;
      }
    }
    net.minecraft.Util.shuffle(sites,l.random);
    int trees=1+l.random.nextInt(2);
    for(var at:sites){
      // Keep the two-block canopy within the 15x15 target and the trunk clear of players.
      if(trees>0 && Math.abs(at.getX()-center.getX())<=5 && Math.abs(at.getZ()-center.getZ())<=5
          && l.noCollision(new AABB(at).expandTowards(0,3,0)) && tree(p,at)){
        trees--;
        changed=true;
      }else if(l.isEmptyBlock(at) && l.random.nextFloat()<.37)
        changed|=put(p,at,(switch(l.random.nextInt(4)){case 0->Blocks.POPPY;case 1->Blocks.DANDELION;default->Blocks.GRASS;}).defaultBlockState(),Direction.UP);
    }
    return changed;
  }
  private static boolean tree(ServerPlayer p,BlockPos pos){
    var l=p.serverLevel();var tree=new LinkedHashMap<BlockPos,BlockState>();
    for(int y=0;y<4;y++)tree.put(pos.above(y),Blocks.OAK_LOG.defaultBlockState());
    for(int y=2;y<=4;y++){
      int r=y==4?1:2;
      for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++)if(Math.abs(x)+Math.abs(z)<=r+1)
        tree.putIfAbsent(pos.offset(x,y,z),Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE,Math.max(1,Math.abs(x)+Math.abs(z)+y-2)));
    }
    for(var q:tree.keySet())if(!allowed(p,q)||!l.isEmptyBlock(q))return false;
    var done=new ArrayList<BlockPos>();
    for(var e:tree.entrySet()){
      if(!l.isEmptyBlock(e.getKey())||!put(p,e.getKey(),e.getValue(),Direction.UP)){
        for(var q:done)if(l.getBlockState(q).is(tree.get(q).getBlock()))l.removeBlock(q,false);
        return false;
      }
      done.add(e.getKey());
    }
    return true;
  }
}

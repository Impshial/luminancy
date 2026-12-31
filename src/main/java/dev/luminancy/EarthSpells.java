package dev.luminancy;

import net.minecraft.core.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.particles.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.material.*;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.*;
import net.minecraftforge.registries.RegistryObject;

final class EarthSpells extends TimedSpell {
  static final RegistryObject<Block> GAP=Luminancy.BLOCKS.register("fault_gap",Gap::new);
  static final RegistryObject<Block> POOL=Luminancy.BLOCKS.register("eruption_pool",Pool::new);
  static final RegistryObject<BlockEntityType<Memory>> MEMORY=Luminancy.BES.register("fault_gap",
      ()->BlockEntityType.Builder.of(Memory::new,GAP.get()).build(null));
  static void register(){}
  static class Temporary extends Block implements LiquidBlockContainer {
    // Flowing fluids otherwise treat a block without collision as an open cell.
    @Override public boolean canPlaceLiquid(BlockGetter l,BlockPos q,BlockState s,Fluid f){return false;}
    @Override public boolean placeLiquid(LevelAccessor l,BlockPos q,BlockState s,FluidState f){return false;}
    Temporary(int light){super(Properties.of().strength(-1,3600000).noCollission().noOcclusion().noLootTable()
        .pushReaction(PushReaction.BLOCK).lightLevel(s->light));}
    @Override public VoxelShape getShape(BlockState s,BlockGetter w,BlockPos p,CollisionContext c){return Shapes.empty();}
    @Override public RenderShape getRenderShape(BlockState state){return RenderShape.INVISIBLE;}
    @Override public ItemStack getCloneItemStack(BlockGetter w,BlockPos pos,BlockState state){return ItemStack.EMPTY;}
    @Override public void onPlace(BlockState s,Level l,BlockPos p,BlockState old,boolean moving){
      if(!l.isClientSide)l.scheduleTick(p,this,this instanceof Gap?300:100);
    }
  }
  static final class Pool extends Temporary {
    Pool(){super(15);}
    @Override public RenderShape getRenderShape(BlockState state){return RenderShape.MODEL;}
    @Override public void entityInside(BlockState s,Level l,BlockPos p,Entity e){
      if(!l.isClientSide&&e instanceof LivingEntity&&e.getY()<p.getY()+.23)e.hurt(l.damageSources().lava(),4);
    }
    @Override public void tick(BlockState s,ServerLevel l,BlockPos p,RandomSource r){l.removeBlock(p,false);}
  }
  static final class Memory extends BlockEntity {
    BlockState saved=Blocks.AIR.defaultBlockState();
    Memory(BlockPos p,BlockState s){super(MEMORY.get(),p,s);}
    @Override public void load(CompoundTag n){
      super.load(n);
      saved=NbtUtils.readBlockState(net.minecraft.core.registries.BuiltInRegistries.BLOCK.asLookup(),n.getCompound("Original"));
    }
    @Override protected void saveAdditional(CompoundTag n){
      super.saveAdditional(n);n.put("Original",NbtUtils.writeBlockState(saved));
    }
  }
  /** The replacement and its recovery data are in the same chunk save. No record of
      unloaded positions is iterated and no original block is ever dropped. */
  static final class Gap extends Temporary implements EntityBlock {
    Gap(){super(0);}
    @Override public BlockEntity newBlockEntity(BlockPos p,BlockState s){return new Memory(p,s);}
    @Override public void tick(BlockState s,ServerLevel l,BlockPos p,RandomSource r){
      if(!(l.getBlockEntity(p) instanceof Memory m))return;
      l.setBlock(p,m.saved,Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);
      for(var mob:l.getEntitiesOfClass(Mob.class,new AABB(p)))
        if(mob.isInWall()&&mob.invulnerableTime==0)mob.hurt(l.damageSources().inWall(),1);
    }
  }
  private final Spell spell;
  private final Vec3 direction;
  private final Mob target;
  private final BlockPos[] vents=new BlockPos[8];
  private EarthSpells(ServerPlayer p,Spell s,Vec3 at,Mob m,int duration){
    super(p,at,duration);spell=s;target=m;direction=Vec3.directionFromRotation(0,p.getYRot());
  }
  private static boolean terrain(ServerLevel l,BlockPos q){
    if(!l.hasChunkAt(q))return false;
    var s=l.getBlockState(q);
    return !s.hasBlockEntity()&&s.getFluidState().isEmpty()&&s.isCollisionShapeFullBlock(l,q)&&s.getDestroySpeed(l,q)>=0
        &&!(s.getBlock() instanceof FallingBlock)&&(s.is(BlockTags.BASE_STONE_OVERWORLD)||s.is(BlockTags.BASE_STONE_NETHER)
        ||s.is(BlockTags.DIRT)||s.is(Blocks.END_STONE)||s.is(Blocks.COBBLESTONE)||s.is(Blocks.DEEPSLATE));
  }
  static boolean cast(ServerPlayer p,Spell s){
    var l=p.serverLevel();
    if(s==Spell.FAULT_LINE){
      var f=new EarthSpells(p,s,p.position(),null,20);
      if(!f.open(0))return false;
      return f.start();
    }
    if(s==Spell.ERUPTION){
      var hit=p.pick(32,1,false);
      if(!(hit instanceof BlockHitResult b)||hit.getType()==HitResult.Type.MISS||b.getDirection()!=Direction.UP)return false;
      var f=new EarthSpells(p,s,hit.getLocation(),null,36);
      var q=b.getBlockPos().above();
      for(int i=0;i<8;i++){
        var offset=BlockPos.containing(b.getBlockPos().getCenter().add(f.direction.scale(i*2)));
        for(int dy=3;dy>=-4;dy--){
          var cell=new BlockPos(offset.getX(),q.getY()+dy,offset.getZ());
          if(SpellTerrain.allowed(p,cell)&&l.isEmptyBlock(cell)&&l.getBlockState(cell.below()).isFaceSturdy(l,cell.below(),Direction.UP)){
            f.vents[i]=q=cell;break;
          }
        }
        if(f.vents[i]==null)return false;
      }
      if(!f.erupt(0))return false;
      return f.start();
    }
    var m=Spell.aim(p,24);
    if(!eligible(p,m)||m.noPhysics||m.isInvulnerableTo(l.damageSources().inWall())||m.isPassenger()
        ||m.isVehicle()||m.getBbHeight()>4||!m.onGround()||m.getType()==EntityType.VEX)return false;
    var f=new EarthSpells(p,s,m.position(),m,40);
    if(!f.ground())return false;
    m.getNavigation().stop();velocity(m,Vec3.ZERO);
    return f.start();
  }
  private boolean ground(){
    var box=target.getBoundingBox().move(at.subtract(target.position())).deflate(.01);
    for(var pos:BlockPos.betweenClosed(BlockPos.containing(box.minX,at.y-depth(),box.minZ),
        BlockPos.containing(box.maxX,at.y-.01,box.maxZ))){
      if(!world.hasChunkAt(pos)||!world.getBlockState(pos).isSuffocating(world,pos)
          ||world.getBlockState(pos).hasBlockEntity()||!SpellTerrain.allowed(owner,pos))return false;
    }
    return true;
  }
  private int depth(){return (int)Math.ceil(target.getBbHeight())+1;}
  private boolean open(int index){
    boolean any=false;
    var side=new Vec3(-direction.z,0,direction.x);
    var center=at.add(direction.scale(index+1.6)).add(side.scale(Math.sin(index*1.74)*.8));
    for(int x=-1;x<=1;x++){
      var top=BlockPos.containing(center.add(side.scale(x))).below();
      for(int y=0;y<6;y++){
        var q=top.below(y);
        if(!terrain(world,q)||!SpellTerrain.canBreak(owner,q))break;
        var before=world.getBlockState(q);
        if(y==0&&!world.isEmptyBlock(q.above()))break;
        if(!world.setBlock(q,GAP.get().defaultBlockState(),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE))break;
        if(world.getBlockEntity(q) instanceof Memory memory){
          memory.saved=before;memory.setChanged();any=true;
          if(y==0)burst(world,q.above().getCenter(),new BlockParticleOption(ParticleTypes.BLOCK,before),9,.4);
        }else world.setBlock(q,before,2);
      }
    }
    if(any&&index%3==0)world.playSound(null,BlockPos.containing(center),SoundEvents.DEEPSLATE_BREAK,SoundSource.BLOCKS,1,.55f);
    return any;
  }
  private boolean erupt(int index){
    var q=vents[index];
    if(!world.hasChunkAt(q)||!world.isEmptyBlock(q)||!SpellTerrain.put(owner,q,POOL.get().defaultBlockState(),Direction.UP))return false;
    var v=q.getCenter();
    world.playSound(null,q,SoundEvents.LAVA_POP,SoundSource.BLOCKS,1,.6f);
    burst(world,v,ParticleTypes.LAVA,14,.36);
    burst(world,v.add(0,.75,0),new BlockParticleOption(ParticleTypes.BLOCK,Blocks.MAGMA_BLOCK.defaultBlockState()),24,.65);
    for(var m:Spell.nearby(owner,v,2))if(eligible(owner,m)){
      m.hurt(world.damageSources().indirectMagic(owner,owner),8);
      velocity(m,m.getDeltaMovement().add(0,.75,0));
    }
    return true;
  }
  @Override boolean step(){
    if(spell==Spell.ERUPTION){if(age>0&&age%5==0)erupt(age/5);return true;}
    if(spell==Spell.FAULT_LINE){
      int index=(age+1)*16/20;
      if(index<16&&index!=age*16/20)open(index);
      return true;
    }
    if(!target.isAlive()||target.level()!=world||!ground())return false;
    target.getNavigation().stop();velocity(target,Vec3.ZERO);
    double t=Math.max(0,(age-23)/16.);
    target.setPos(at.add(0,-depth()*t*t,0));target.fallDistance=0;
    if(age%2==0)SpellCombat.fx(world,at,"hand",age,target.getId());
    return true;
  }
}

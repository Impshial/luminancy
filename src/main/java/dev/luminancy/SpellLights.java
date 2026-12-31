package dev.luminancy;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.material.*;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.*;
import net.minecraftforge.registries.RegistryObject;

/** A scheduled block tick is the recovery path even if a chunk was saved mid-cast. */
final class SpellLights extends TimedSpell {
  private static final RegistryObject<Block> LIGHT=Luminancy.BLOCKS.register("wand_light",Mote::new);
  static void register(){}
  private static final Map<ServerPlayer,SpellLights> pockets=new HashMap<>();
  private record Cell(ServerLevel world,BlockPos pos){}
  private static final Map<Cell,Set<Source>> cells=new HashMap<>();
  static final class Mote extends Block {
    static final BooleanProperty WET=BlockStateProperties.WATERLOGGED,BRIGHT=BlockStateProperties.LIT;
    Mote(){super(Properties.of().replaceable().noCollission().noOcclusion().noLootTable().strength(-1,3600000)
        .pushReaction(PushReaction.BLOCK).lightLevel(s->s.getValue(BRIGHT)?15:12));}
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(WET,BRIGHT);}
    @Override public FluidState getFluidState(BlockState s){return s.getValue(WET)?Fluids.WATER.getSource(false):super.getFluidState(s);}
    @Override public RenderShape getRenderShape(BlockState s){return RenderShape.INVISIBLE;}
    @Override public VoxelShape getShape(BlockState s,BlockGetter w,BlockPos p,CollisionContext ctx){return Shapes.empty();}
    @Override public void onPlace(BlockState s,Level w,BlockPos p,BlockState old,boolean moving){w.scheduleTick(p,this,10);}
    @Override public void tick(BlockState s,ServerLevel w,BlockPos p,RandomSource rand){
      if(!cells.containsKey(new Cell(w,p)))restore(w,p,s);
      else w.scheduleTick(p,this,10);
    }
    static void restore(ServerLevel w,BlockPos pos,BlockState s){
      w.setBlock(pos,(s.getValue(WET)?Blocks.WATER:Blocks.AIR).defaultBlockState(),2);
    }
  }
  private final List<Source> motes=new ArrayList<>();
  private final boolean pocket;
  private SpellLights(ServerPlayer p,boolean pocket){super(p,p.position(),pocket?Integer.MAX_VALUE:1200);this.pocket=pocket;}
  private final class Source {
    final Vec3 origin;
    final boolean bright=pocket;
    final double phase=world.random.nextDouble()*6.28;
    Vec3 v;
    Cell cell;
    Source(Vec3 v){this.v=origin=v;}
    boolean move(Vec3 next){
      var pos=BlockPos.containing(next);
      if(!world.hasChunkAt(pos)||world.isOutsideBuildHeight(pos))return false;
      var s=world.getBlockState(pos);
      if(cell!=null&&cell.pos.equals(pos)&&s.is(LIGHT.get())){v=next;return true;}
      boolean wet=s.is(Blocks.WATER)&&s.getFluidState().isSource();
      if(!s.is(LIGHT.get())&&!wet&&!s.is(Blocks.AIR)&&!s.is(Blocks.CAVE_AIR))return false;
      if(!s.is(LIGHT.get())){
        var nextState=LIGHT.get().defaultBlockState().setValue(Mote.WET,wet).setValue(Mote.BRIGHT,pocket);
        if(!SpellTerrain.put(owner,pos,nextState,Direction.UP))return false;
      }else if(pocket&&!s.getValue(Mote.BRIGHT))world.setBlock(pos,s.setValue(Mote.BRIGHT,true),2);
      release();
      v=next;cell=new Cell(world,pos);
      cells.computeIfAbsent(cell,k->new HashSet<>()).add(this);
      return true;
    }
    void release(){
      if(cell==null)return;
      var old=cell;cell=null;
      var set=cells.get(old);
      set.remove(this);
      if(set.isEmpty())cells.remove(old);
      if(!world.hasChunkAt(old.pos))return;
      var s=world.getBlockState(old.pos);
      if(!s.is(LIGHT.get()))return;
      if(set.isEmpty())Mote.restore(world,old.pos,s);
      else if(s.getValue(Mote.BRIGHT)&&set.stream().noneMatch(m->m.bright))world.setBlock(old.pos,s.setValue(Mote.BRIGHT,false),2);
    }
    boolean follow(){
      var eye=owner.getEyePosition();
      var target=eye.add(Vec3.directionFromRotation(0,owner.getYRot()).scale(-1)).add(0,.95+.12*Math.sin(age*.14),0);
      var hit=world.clip(new ClipContext(eye,target,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,owner));
      target=eye.lerp(hit.getLocation(),.92);
      if(move(v.distanceToSqr(eye)>9?target:v.lerp(target,.4))||move(target)||move(eye))return true;
      for(var d:Direction.values())if(move(eye.add(Vec3.atLowerCornerOf(d.getNormal()))))return true;
      return false;
    }
  }
  static boolean dismiss(ServerPlayer player){
    var f=pockets.get(player);
    if(f==null)return false;
    stop(f);return true;
  }
  static boolean cast(ServerPlayer p,Spell spell){
    var f=new SpellLights(p,spell==Spell.POCKET_MAGE_LIGHT);
    if(f.pocket){
      var m=f.new Source(p.getEyePosition());
      if(!m.follow())return false;
      f.motes.add(m);pockets.put(p,f);
    }else{
      var rand=f.world.random;
      for(int i=0;i<180&&f.motes.size()<20;i++){
        var pos=p.position().add(Vec3.directionFromRotation(0,rand.nextFloat()*360).scale(rand.nextDouble()*13)).add(0,rand.nextFloat()*4+.2,0);
        var m=f.new Source(pos);
        if(m.move(pos))f.motes.add(m);
      }
      if(f.motes.size()!=20){f.finish();return false;}
    }
    return f.start();
  }
  @Override boolean loaded(){return pocket||super.loaded();}
  @Override boolean step(){
    if(pocket){
      if(Lumina.balance(owner)==0||(age+1)%20==0&&(!Lumina.spend(owner,1)||Lumina.balance(owner)==0))return false;
      var m=motes.get(0);
      if(!m.follow())return false;
      dust(world,m.v,0xffd754,1.45f);
      if(age%3==0)burst(world,m.v,ParticleTypes.END_ROD,1,.02);
    }else{
      for(var m:motes){
        double t=m.phase+age*.025;
        if(age%4==0&&!m.move(m.origin.add(Math.sin(t)*1.15,.48*Math.sin(t*.83),Math.cos(t*1.3)*1.13))){
          if(!world.hasChunkAt(BlockPos.containing(m.v)))m.release();
        }
        if(m.cell!=null&&(age+(int)(m.phase*10))%3==0)dust(world,m.v,0xffed68,.7f);
      }
    }
    return true;
  }
  @Override void finish(){pockets.remove(owner,this);motes.forEach(Source::release);}
}

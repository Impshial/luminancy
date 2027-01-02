package dev.luminancy;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** The ordinary pack loop has no ceiling or void origin, and can truncate a herd
 * halfway through. Prepare each small local group before admitting its first member. */
@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID)
public final class WildSpawns {
  private static final int PERIOD=200;
  @SubscribeEvent public static void tick(TickEvent.LevelTickEvent event){
    if(event.phase!=TickEvent.Phase.END||!(event.level instanceof ServerLevel l)
        ||!l.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING))return;
    for(var p:l.players()){
      if(p.isSpectator()||!p.isAlive()||(l.getGameTime()+p.getId())%PERIOD!=0)continue;
      var rng=l.random;
      if(rng.nextInt(6)==0)tryGroup(l,p,Wildlife.WISP.get());
      if(l.dimension()==Level.OVERWORLD){
        if(rng.nextInt(6)==0)tryGroup(l,p,Wildlife.RAY.get());
        if(rng.nextInt(14)==0)tryGroup(l,p,Wildlife.DEER.get());
        if(rng.nextInt(12)==0)tryGroup(l,p,Wildlife.NEST.get());
      }else if(l.dimension()==Level.NETHER){
        if(rng.nextInt(5)==0)tryGroup(l,p,Wildlife.WIDOW.get());
        if(rng.nextInt(19)==0)tryGroup(l,p,Wildlife.MARE.get());
      }else if(l.dimension()==Level.END){
        if(rng.nextInt(8)==0)tryGroup(l,p,Wildlife.JELLY.get());
        if(rng.nextInt(6)==0)tryGroup(l,p,Wildlife.CUBE.get());
      }
    }
  }
  static boolean habitat(ServerLevel l,BlockPos p,EntityType<?> t){
    if(!l.hasChunkAt(p)||l.isOutsideBuildHeight(p)||!l.getWorldBorder().isWithinBounds(p))return false;
    if(t==Wildlife.WISP.get())return true;
    var b=l.getBiome(p);
    if(l.dimension()==Level.OVERWORLD){
      if(t==Wildlife.NEST.get())return p.getY()<32&&l.getMaxLocalRawBrightness(p)<=7;
      if(t==Wildlife.RAY.get())return b.is(BiomeTags.IS_OCEAN);
      return t==Wildlife.DEER.get()&&(b.is(Biomes.FOREST)||b.is(Biomes.BIRCH_FOREST)||b.is(Biomes.FLOWER_FOREST)
          ||b.is(Biomes.MEADOW)||b.is(Biomes.CHERRY_GROVE)||b.is(Biomes.OLD_GROWTH_PINE_TAIGA)||b.is(Biomes.OLD_GROWTH_SPRUCE_TAIGA));
    }
    if(l.dimension()==Level.NETHER){
      boolean common=b.is(Biomes.NETHER_WASTES)||b.is(Biomes.BASALT_DELTAS);
      return t==Wildlife.WIDOW.get()&&(common||b.is(Biomes.SOUL_SAND_VALLEY))||t==Wildlife.MARE.get()&&common;
    }
    if(l.dimension()!=Level.END||Math.hypot(p.getX(),p.getZ())<1024)return false;
    return t==Wildlife.JELLY.get()||t==Wildlife.CUBE.get()&&
        (b.is(Biomes.END_HIGHLANDS)||b.is(Biomes.END_MIDLANDS)||b.is(Biomes.END_BARRENS)||b.is(Biomes.SMALL_END_ISLANDS));
  }
  static int tryGroup(ServerLevel l,ServerPlayer player,EntityType<? extends Mob> type){
    if(type==Wildlife.BROOD.get())return 0;
    boolean hostile=type.getCategory()==MobCategory.MONSTER;
    if(hostile?(l.getDifficulty()==Difficulty.PEACEFUL||!l.getServer().isSpawningMonsters()):!l.getServer().isSpawningAnimals())return 0;
    var r=l.random;
    boolean deer=type==Wildlife.DEER.get(),ray=type==Wildlife.RAY.get(),jelly=type==Wildlife.JELLY.get();
    int count=deer?8+r.nextInt(5):ray?4+r.nextInt(9):jelly?3+r.nextInt(5):type==Wildlife.WIDOW.get()?1+r.nextInt(3):
        type==Wildlife.MARE.get()||type==Wildlife.CUBE.get()?1+r.nextInt(4):1;
    int cap=deer?12:ray?16:jelly?10:type==Wildlife.WISP.get()?4:type==Wildlife.NEST.get()?2:8;
    var nearby=l.getEntitiesOfClass(Mob.class,player.getBoundingBox().inflate(96),m->m.getType()==type||hostile&&m instanceof Enemy);
    if(nearby.stream().filter(m->m.getType()==type).count()+count>cap||hostile&&nearby.size()+count>70)return 0;
    double angle=r.nextDouble()*2*Math.PI,dist=36+r.nextInt(34);
    BlockPos center=player.blockPosition().offset((int)(Math.cos(angle)*dist),0,(int)(Math.sin(angle)*dist));
    if(!l.hasChunkAt(center))return 0;
    if(jelly){
      int y=l.getHeight(Heightmap.Types.WORLD_SURFACE,center.getX(),center.getZ());
      if(y<=l.getMinBuildHeight()){
        for(int i=0;i<8;i++){
          var q=center.offset(r.nextInt(49)-24,0,r.nextInt(49)-24);
          if(l.hasChunkAt(q))y=Math.max(y,l.getHeight(Heightmap.Types.WORLD_SURFACE,q.getX(),q.getZ()));
        }
      }
      center=center.atY((y<=l.getMinBuildHeight()?58:y)-32+r.nextInt(r.nextInt(12)==0?136:97));
    }
    int young=2+r.nextInt(2),bucks=r.nextInt(3);
    List<Mob> pack=new ArrayList<>();
    for(int i=0;i<count;i++){
      var mob=type.create(l);
      if(mob instanceof Lumideer d){if(i<young)d.setAge(-24000);else d.buck(i<young+bucks);}
      boolean found=false;
      for(int a=0;a<(mob instanceof Nest?28:16);a++){
        var q=center.offset(r.nextInt(25)-12,0,r.nextInt(25)-12);
        if(!l.hasChunkAt(q)||!l.isPositionEntityTicking(q))continue;
        if(!locate(l,mob,q)||!habitat(l,mob.blockPosition(),type)||l.hasNearbyAlivePlayer(mob.getX(),mob.getY(),mob.getZ(),24))continue;
        var box=Wildlife.placementBox(mob);
        if(!Wildlife.loaded(l,box)||!Wildlife.suitable(l,mob,box)||!l.noCollision(mob,box)
            ||(!ray&&l.containsAnyLiquid(box))||!l.getEntitiesOfClass(LivingEntity.class,box).isEmpty()
            ||pack.stream().anyMatch(m->m.getBoundingBox().inflate(ray?1.8:.6).intersects(box)))continue;
        // Our habitat checks replace vanilla ground/light rules (horses on Nether
        // terrain and rays in water), while claim and spawn vetoes still apply.
        var check=new net.minecraftforge.event.entity.living.MobSpawnEvent.PositionCheck(mob,l,MobSpawnType.NATURAL,null);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(check);
        if(check.getResult()==net.minecraftforge.eventbus.api.Event.Result.DENY)continue;
        found=true;break;
      }
      if(!found)return 0;
      pack.add(mob);
    }
    var added=new ArrayList<Mob>();
    for(var m:pack){
      if(!(m instanceof Lumideer))net.minecraftforge.event.ForgeEventFactory.onFinalizeSpawn(m,l,l.getCurrentDifficultyAt(m.blockPosition()),MobSpawnType.NATURAL,null,null);
      if(m.isSpawnCancelled()||!l.addFreshEntity(m)){added.forEach(Entity::discard);return 0;}
      if(m instanceof Nest n)n.natural();
      added.add(m);
    }
    return added.size();
  }
  static boolean locate(ServerLevel l,Mob mob,BlockPos p){
    var r=l.random;
    int y=p.getY();
    if(mob instanceof Nest){
      int ceiling=Math.min(32,y+40);
      for(int j=0;j<12;j++){
        var anchor=p.atY(ceiling-r.nextInt(Math.min(96,Math.max(1,ceiling-l.getMinBuildHeight()-7))));
        if(!l.getBlockState(anchor).is(BlockTags.BASE_STONE_OVERWORLD)||!l.isEmptyBlock(anchor.below()))continue;
        AABB free=new AABB(anchor.getX()-.5,anchor.getY()-6,anchor.getZ()-.5,anchor.getX()+1.5,anchor.getY(),anchor.getZ()+1.5);
        if(!Wildlife.loaded(l,free)||!l.noCollision(free)||l.containsAnyLiquid(free)||!Colony.of(l).spaced(anchor))continue;
        mob.moveTo(p.getX()+.5,anchor.getY()-2.5,p.getZ()+.5,r.nextFloat()*360,0);return true;
      }
      return false;
    }else if(mob instanceof Wisp)y+=r.nextInt(49)-24;
    else if(mob instanceof EnderJelly)y+=r.nextInt(19)-9;
    else if(mob instanceof WhiteWidow||mob instanceof Nethermare){
      int start=Mth.clamp(y+18+r.nextInt(24),16,123);
      for(y=start;y>Math.max(5,start-76);y--){
        var q=p.atY(y);var block=l.getBlockState(q.below());
        if(l.isEmptyBlock(q)&&(block.is(Blocks.NETHERRACK)||block.is(Blocks.BASALT)||block.is(Blocks.SOUL_SOIL)
            ||block.is(Blocks.BLACKSTONE)||block.is(Blocks.SOUL_SAND)))break;
      }
      if(y<=Math.max(5,start-76))return false;
    }else{
      y=l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,p.getX(),p.getZ());
      if(mob instanceof Lumiray){
        int bottom=l.getHeight(Heightmap.Types.OCEAN_FLOOR,p.getX(),p.getZ());
        if(y-bottom<4)return false;
        y=bottom+1+r.nextInt(y-bottom-2);
      }else if(mob instanceof EnderCube){if(!l.getBlockState(p.atY(y-1)).is(Blocks.END_STONE))return false;}
      else if(!l.getBlockState(p.atY(y-1)).is(BlockTags.ANIMALS_SPAWNABLE_ON)||l.getMaxLocalRawBrightness(p.atY(y))<=8)return false;
    }
    mob.moveTo(p.getX()+.5,y,p.getZ()+.5,r.nextFloat()*360,0);
    return true;
  }
}

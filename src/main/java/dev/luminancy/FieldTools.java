package dev.luminancy;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.tags.*;
import net.minecraft.world.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.*;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.player.*;
import net.minecraftforge.event.entity.player.PlayerInteractEvent.*;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import static dev.luminancy.Imbuement.*;
import static dev.luminancy.Powers.*;
import net.minecraft.world.entity.animal.Sheep;

@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID)
public final class FieldTools {
  static final int STRING_PER_WOOL=3;
  static final float RESTORE_CHANCE=.2f;
  private static final class SoulSites extends net.minecraft.world.level.saveddata.SavedData {
    final Set<Long> sites=new HashSet<>();
    static SoulSites load(CompoundTag tag){
      var data=new SoulSites();
      for(long value:tag.getLongArray("Sites"))data.sites.add(value);
      return data;
    }
    static SoulSites of(ServerLevel level){
      return level.getDataStorage().computeIfAbsent(SoulSites::load,SoulSites::new,"luminancy_soul_fire");
    }
    @Override public CompoundTag save(CompoundTag tag){
      tag.putLongArray("Sites",sites.stream().mapToLong(Long::longValue).toArray());return tag;
    }
    void mark(BlockPos pos,boolean active){
      if(active?sites.add(pos.asLong()):sites.remove(pos.asLong()))setDirty();
    }
  }
  public static boolean soulfire(boolean vanilla,LevelReader level,BlockPos pos){
    if(vanilla || !level.getBlockState(pos).is(Blocks.SOUL_FIRE))return vanilla;
    var below=pos.below();
    if(level instanceof ServerLevel world){
      if(!world.getServer().isSameThread())return vanilla;
      var data=SoulSites.of(world);
      if(!data.sites.contains(pos.asLong()))return false;
      if(!world.getBlockState(below).isFaceSturdy(world,below,Direction.UP)){
        data.mark(pos,false);return false;
      }
      return true;
    }
    return level.isClientSide() && level.getBlockState(below).isFaceSturdy(level,below,Direction.UP);
  }
  @SubscribeEvent public static void extinguished(BlockEvent.BreakEvent e){
    if(e.getLevel() instanceof ServerLevel w && e.getState().is(Blocks.SOUL_FIRE))SoulSites.of(w).mark(e.getPos(),false);
  }
  private record Dig(BlockPos pos,BrushableBlockEntity original,Block replacement,ItemStack artifact){}
  private static final Map<ServerPlayer,Dig> finishing=new WeakHashMap<>();
  static List<ItemStack> unravel(List<ItemStack> loot){
    var out=new ArrayList<ItemStack>();
    for(var s:loot)out.add(s.is(ItemTags.WOOL)?new ItemStack(Items.STRING,s.getCount()*STRING_PER_WOOL):s);
    return out;
  }
  @SubscribeEvent(priority=EventPriority.LOWEST) public static void shear(EntityInteract e){
    if(!(e.getEntity() instanceof ServerPlayer p) || !(e.getTarget() instanceof Sheep sheep)
        || !sheep.readyForShearing() || !e.getItemStack().is(Items.SHEARS)
        || !(FLOCK_SHEARING.enabled(e.getItemStack()) || UNRAVELING.enabled(e.getItemStack())))return;
    var w=p.serverLevel();
    var flock=new ArrayList<Sheep>();flock.add(sheep);
    if(FLOCK_SHEARING.enabled(e.getItemStack()))flock.addAll(w.getEntitiesOfClass(Sheep.class,
        sheep.getBoundingBox().inflate(5),a->a!=sheep && a.readyForShearing() && p.hasLineOfSight(a)));
    int n=0;
    for(var a:flock){
      if(!edit(p,a.blockPosition()) || e.getItemStack().isEmpty())continue;
      var drops=a.onSheared(p,e.getItemStack(),w,a.blockPosition(),0);
      for(var s:UNRAVELING.enabled(e.getItemStack())?unravel(drops):drops)a.spawnAtLocation(s);
      wear(p,e.getHand());
      if(++n>=5)break;
    }
    if(n>0)done(e);
  }
  @SubscribeEvent public static void catchFish(ItemFishedEvent e){
    var p=e.getEntity();
    if(!AUTO_SMELT.enabled(p.getMainHandItem().is(Items.FISHING_ROD)?p.getMainHandItem():p.getOffhandItem()))return;
    for(int i=0;i<e.getDrops().size();i++){
      var s=e.getDrops().get(i);
      if(s.is(Items.COD)||s.is(Items.SALMON))e.getDrops().set(i,new ItemStack(s.is(Items.COD)?Items.COOKED_COD:Items.COOKED_SALMON,s.getCount()));
    }
  }
  @SubscribeEvent public static void reel(RightClickItem e){
    if(!(e.getEntity() instanceof ServerPlayer p) || !HAUL.enabled(e.getItemStack()) || p.fishing==null
        || !(p.fishing.getHookedIn() instanceof Mob m) || m.isInWater() || !edit(p,m.blockPosition()))return;
    var v=p.position().subtract(m.position());
    if(v.length()>1){
      // Move in short increments so a diagonal pull cannot slide through a corner.
      var dir=v.normalize();
      for(double left=Math.min(32,v.length()-1);left>0;left-=.25){
        var step=dir.scale(Math.min(left,.25));
        if(!edit(p,BlockPos.containing(m.position().add(step))) || !p.level().noCollision(m,m.getBoundingBox().move(step)))break;
        shift(m,step);
      }
    }
  }
  @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e){
    if(e.phase!=TickEvent.Phase.END || !(e.player instanceof ServerPlayer p))return;
    var dig=finishing.remove(p);
    if(dig!=null && dig.original.getLevel()==p.level() && dig.original.isRemoved() && dig.original.getItem().isEmpty()
        && edit(p,dig.pos) && p.level().getBlockState(dig.pos).is(dig.replacement)
        && p.getRandom().nextFloat()<RESTORE_CHANCE)
      Block.popResource(p.level(),dig.pos.above(),dig.artifact);
    var s=p.getMainHandItem();
    if(p.fishing!=null && p.tickCount%4==0 && TIDE_SENSE.enabled(s.is(Items.FISHING_ROD)?s:p.getOffhandItem())){
      var f=p.fishing;
      double radius=Math.min(1.4,.12+(number(f,"f_37091_")+number(f,"f_37090_"))*.012);
      for(int j=0;j<14;j++)mark(p,f.position().add(radius*Math.sin(j*.449),.12,radius*Math.cos(j*.449)));
    }
    if(p.tickCount%10==0 && (REVELATION.enabled(s)||REVELATION.enabled(p.getOffhandItem())) && p.pick(p.getBlockReach(),1,false) instanceof BlockHitResult b
        && edit(p,b.getBlockPos()) && p.level().getBlockEntity(b.getBlockPos()) instanceof BrushableBlockEntity be){
      be.unpackLootTable(p);be.setChanged();
      if(!be.getItem().isEmpty())p.displayClientMessage(be.getItem().getHoverName(),true);
    }
  }
  @SubscribeEvent(priority=EventPriority.LOWEST) public static void brush(LivingEntityUseItemEvent.Tick e){
    if(!(e.getEntity() instanceof ServerPlayer p) || !e.getItem().is(Items.BRUSH)
        || !(HASTE.enabled(e.getItem()) || RESTORATION.enabled(e.getItem()))
        || !(ProjectileUtil.getHitResultOnViewVector(p,t->!t.isSpectator() && t.isPickable(),
            Math.min(p.getBlockReach(),Math.sqrt(net.minecraft.server.network.ServerGamePacketListenerImpl.MAX_INTERACTION_DISTANCE)-1))
            instanceof BlockHitResult b) || b.getType()!=HitResult.Type.BLOCK || !edit(p,b.getBlockPos())
        || !(p.level().getBlockEntity(b.getBlockPos()) instanceof BrushableBlockEntity be))return;
    int elapsed=e.getItem().getUseDuration()-e.getDuration()+1;
    if(elapsed%10!=5 || (long)read(be,BrushableBlockEntity.class,"f_276557_")>p.level().getGameTime())return;
    if(HASTE.enabled(e.getItem()))set(be,"f_276531_",Math.min(9,number(be,"f_276531_")+4));
    if(RESTORATION.enabled(e.getItem()) && number(be,"f_276531_")==9
        && be.getBlockState().getBlock() instanceof BrushableBlock brush && !be.getItem().isEmpty())
      finishing.put(p,new Dig(b.getBlockPos(),be,brush.getTurnsInto(),snapshot(be.getItem())));
  }
  @SubscribeEvent(priority=EventPriority.LOWEST) public static void fire(RightClickBlock e){
    if(!(e.getEntity() instanceof ServerPlayer p) || !e.getItemStack().is(Items.FLINT_AND_STEEL) || e.getFace()==null)return;
    var w=p.serverLevel();var pos=e.getPos();var s=e.getItemStack();
    var b=w.getBlockState(pos);
    if(!edit(p,pos))return;
    if(p.isShiftKeyDown() && EXTINGUISH.enabled(s)){
      boolean changed=false;
      for(var q:BlockPos.betweenClosed(pos.offset(-8,-8,-8),pos.offset(8,8,8)))
        if(q.distSqr(pos)<=64 && w.hasChunkAt(q) && w.getBlockState(q).is(BlockTags.FIRE) && edit(p,q)
            && w.removeBlock(q.immutable(),false)){
          changed=true;SoulSites.of(w).mark(q,false);
        }
      if(changed){sound(w,pos,SoundEvents.FIRE_EXTINGUISH);wear(p,e.getHand());}
      done(e);return;
    }
    if(AUTO_SMELT.enabled(s) && (b.is(BlockTags.SAND)||b.is(Blocks.CLAY)))
      w.setBlockAndUpdate(pos,(b.is(Blocks.CLAY)?Blocks.TERRACOTTA:Blocks.GLASS).defaultBlockState());
    else if(SOULFIRE.enabled(s) && e.getFace()==Direction.UP && b.isFaceSturdy(w,pos,Direction.UP)
        && w.isEmptyBlock(pos.above()) && edit(p,pos.above())){
      var site=pos.above();var sites=SoulSites.of(w);
      sites.mark(site,true);
      if(!w.setBlockAndUpdate(site,Blocks.SOUL_FIRE.defaultBlockState()) || !w.getBlockState(site).is(Blocks.SOUL_FIRE)){
        sites.mark(site,false);return;
      }
    }
    else return;
    sound(w,pos,SoundEvents.FLINTANDSTEEL_USE);wear(p,e.getHand());done(e);
  }
}

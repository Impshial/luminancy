package dev.luminancy;

import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;

public enum Spell {
  SIGHT(Optics.Color.YELLOW), LIFT(Optics.Color.GREEN), RAIN(Optics.Color.BLUE), CLEAR(Optics.Color.CYAN),
  BOLT(Optics.Color.ORANGE), FLOAT(Optics.Color.VIOLET), SHATTER(Optics.Color.RED), STORM(Optics.Color.BLUE), CREATE(Optics.Color.GREEN);
  public final Optics.Color color;
  Spell(Optics.Color color){this.color=color;}
  public Component title(){return Component.translatable("spell.luminancy."+name().toLowerCase(Locale.ROOT));}
  public Component description(){return Component.translatable("spell.luminancy."+name().toLowerCase(Locale.ROOT)+".description");}
  public int bit(){return 1<<ordinal();}
  private static final String KEY="luminancy:spells";
  private static CompoundTag data(ItemStack s){var n=s.getTagElement(KEY);return n==null?new CompoundTag():n;}
  public boolean known(ItemStack wand){return (data(wand).getInt("Known")&bit())!=0;}
  ItemStack learn(ItemStack wand){
    var out=wand.copyWithCount(1);out.getOrCreateTagElement(KEY).putInt("Known",data(wand).getInt("Known")|bit());return out;
  }
  public static Spell slot(ItemStack wand,int i){
    int n=data(wand).getInt("Slot"+i);
    return i>=0&&i<Rank.of(wand).slots&&n>0&&n<=values().length&&values()[n-1].known(wand)?values()[n-1]:null;
  }
  static void prepare(ItemStack wand,int slot,Spell choice){
    if(slot<0||slot>=Rank.of(wand).slots||choice!=null&&!choice.known(wand))return;
    var tag=wand.getOrCreateTagElement(KEY);
    for(int i=0;i<Rank.of(wand).slots;i++)if(slot(wand,i)==choice)tag.remove("Slot"+i);
    if(choice==null)tag.remove("Slot"+slot);else tag.putInt("Slot"+slot,choice.ordinal()+1);
    if(active(wand)==null)tag.remove("Active");
  }
  public static List<Spell> prepared(ItemStack wand){
    var spells=new ArrayList<Spell>();
    for(int i=0;i<Rank.of(wand).slots;i++){var s=slot(wand,i);if(s!=null&&!spells.contains(s))spells.add(s);}
    return spells;
  }
  public static Spell active(ItemStack wand){
    int bit=data(wand).getInt("Active");
    if(bit!=0)for(var s:prepared(wand))if(s.bit()==bit)return s;
    return null;
  }
  static boolean select(ItemStack wand,int bit){
    if(bit!=0&&prepared(wand).stream().noneMatch(s->s.bit()==bit))return false;
    wand.getOrCreateTagElement(KEY).putInt("Active",bit);return true;
  }
  public MagicRecipe recipe(Level level){
    for(var r:MagicRecipe.all(level,MagicRecipe.Kind.LEARN))if(r.spell()==this)return r;
    return null;
  }
  InteractionResult cast(ServerPlayer p){
    var l=p.serverLevel();var wand=p.getMainHandItem();var recipe=recipe(l);
    if(active(wand)!=this||recipe==null||!Rank.of(wand).meets(recipe.rank())||p.isSpectator()
        ||p.getCooldowns().isOnCooldown(wand.getItem()))return InteractionResult.FAIL;
    if(Lumina.balance(p)<recipe.lumina()){
      p.displayClientMessage(Component.translatable("luminancy.magic.charge",recipe.lumina()),true);return InteractionResult.FAIL;
    }
    if(!perform(p)){
      p.displayClientMessage(description(),true);return InteractionResult.FAIL;
    }
    Lumina.spend(p,recipe.lumina());p.getCooldowns().addCooldown(wand.getItem(),15);
    l.playSound(null,p.blockPosition(),net.minecraft.sounds.SoundEvents.EVOKER_CAST_SPELL,net.minecraft.sounds.SoundSource.PLAYERS,.65f,1.3f);
    return InteractionResult.SUCCESS;
  }
  private boolean perform(ServerPlayer p){
    var l=p.serverLevel();
    if(this==CLEAR||this==RAIN){
      if(!l.dimensionType().hasSkyLight())return false;
      l.setWeatherParameters(this==CLEAR?6000:0,6000,this==RAIN,false);return true;
    }
    if(this==SIGHT){
      if(!l.isNight())return false;
      for(var m:l.getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(24)))m.addEffect(new MobEffectInstance(MobEffects.GLOWING,400));
      return true;
    }
    if(this==LIFT||this==BOLT||this==STORM){
      var eye=p.getEyePosition();var end=p.pick(24,0,false).getLocation();
      var hit=ProjectileUtil.getEntityHitResult(p,eye,end,new AABB(eye,end).inflate(1),e->e instanceof Mob&&e.isAlive(),eye.distanceToSqr(end));
      if(hit==null||!(hit.getEntity() instanceof Mob mob))return false;
      if(this==LIFT)return mob.addEffect(new MobEffectInstance(MobEffects.LEVITATION,60,2));
      var targets=this==STORM?l.getEntitiesOfClass(Mob.class,mob.getBoundingBox().inflate(5),m->m.isAlive()&&!p.isAlliedTo(m)):List.of(mob);
      for(var target:targets.stream().limit(8).toList()){
        var bolt=EntityType.LIGHTNING_BOLT.create(l);
        if(bolt!=null){bolt.moveTo(target.position());bolt.setVisualOnly(true);l.addFreshEntity(bolt);}
        target.hurt(l.damageSources().indirectMagic(p,p),10);
      }
      return !targets.isEmpty();
    }
    if(!(p.pick(5,0,false) instanceof BlockHitResult hit)||hit.getType()!=HitResult.Type.BLOCK||!p.mayBuild())return false;
    var pos=hit.getBlockPos();var state=l.getBlockState(pos);
    if(!l.mayInteract(p,pos))return false;
    if(this==CREATE){
      var place=pos.relative(hit.getDirection());
      if(!l.isEmptyBlock(place)||!l.mayInteract(p,place)||l.isOutsideBuildHeight(place)
          ||!l.isUnobstructed(Blocks.STONE.defaultBlockState(),place,net.minecraft.world.phys.shapes.CollisionContext.empty()))return false;
      var snapshot=net.minecraftforge.common.util.BlockSnapshot.create(l.dimension(),l,place);
      if(!l.setBlockAndUpdate(place,Blocks.STONE.defaultBlockState()))return false;
      if(net.minecraftforge.event.ForgeEventFactory.onBlockPlace(p,snapshot,hit.getDirection())){snapshot.restore(true,false);return false;}
      return true;
    }
    if(state.hasBlockEntity()||state.getDestroySpeed(l,pos)<0||!state.getFluidState().isEmpty())return false;
    if(this==SHATTER)return p.gameMode.destroyBlock(pos);
    if(!state.isCollisionShapeFullBlock(l,pos)||!l.isEmptyBlock(pos.above())||
        net.minecraftforge.common.ForgeHooks.onBlockBreakEvent(l,p.gameMode.getGameModeForPlayer(),p,pos)<0)return false;
    var entity=FallingBlockEntity.fall(l,pos,state);
    entity.setDeltaMovement(0,.55,0);return true;
  }
}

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
  // The first nine ordinals are the original saved masks and slot values.
  SIGHT(Optics.Color.YELLOW,100),
  LIFT(Optics.Color.GREEN,60),
  RAIN(Optics.Color.BLUE,600),
  CLEAR(Optics.Color.CYAN,600),
  BOLT(Optics.Color.ORANGE,60),
  FLOAT(Optics.Color.VIOLET,40),
  SHATTER(Optics.Color.RED,20),
  STORM(Optics.Color.BLUE,240),
  CREATE(Optics.Color.RED,10),
  KINDLE(Optics.Color.ORANGE,20),
  MAGE_LIGHT(Optics.Color.YELLOW,20),
  FEATHER_FALL(Optics.Color.BLUE,200),
  FLOURISH(Optics.Color.GREEN,160),
  FROSTWALK(Optics.Color.CYAN,400),
  REPULSION(Optics.Color.RED,100),
  SHIELD(Optics.Color.VIOLET,400),
  CONJURE_BRIDGE(Optics.Color.BLUE,200),
  GRAVITY_WELL(Optics.Color.BLUE,240),
  MASS_LEVITATION(Optics.Color.GREEN,300),
  SANCTUARY(Optics.Color.YELLOW,600),
  FLIGHT(Optics.Color.BLUE,1200),
  GENESIS(Optics.Color.GREEN,900),
  METEOR(Optics.Color.ORANGE,900),
  POLYMORPH(Optics.Color.VIOLET,600),
  TEMPORAL_STASIS(Optics.Color.VIOLET,600);
  public final Optics.Color color;
  public final int defaultCooldown;
  Spell(Optics.Color color,int cooldown){this.color=color;defaultCooldown=cooldown;}
  static Spell legacy(String name){
    String key=name.replaceFirst("^.*/","").toUpperCase(Locale.ROOT).replace(' ','_').replaceFirst("^LEARN_","");
    return switch(key){
      case "NIGHT_SIGHT","CREATURE_SIGHT"->SIGHT;
      case "LIGHTNING"->BOLT;
      case "LEVITATE"->LIFT;
      case "THUNDERSTORM","MASS_LIGHTNING"->STORM;
      case "ARCANE_SHIELD"->SHIELD;
      default->Arrays.stream(values()).filter(s->s.name().equals(key)).findFirst().orElse(null);
    };
  }
  public Component title(){return Component.translatable("spell.luminancy."+name().toLowerCase(Locale.ROOT));}
  public Component description(){return Component.translatable("spell.luminancy."+name().toLowerCase(Locale.ROOT)+".description");}
  public int bit(){return 1<<ordinal();}
  static final String COOLDOWNS="luminancy:cooldowns";

  // Keep the server's existing per-player deadlines. A snapshot lets the HUD switch
  // spells without polling the server or putting player timers on a shared wand.
  static void syncCooldowns(ServerPlayer player){
    var timers=player.getPersistentData().getCompound(COOLDOWNS);
    var snapshot=new CompoundTag();
    long now=player.level().getGameTime();
    if(!timers.isEmpty()){
      for(var recipe:MagicRecipe.all(player.level(),MagicRecipe.Kind.LEARN)){
        var spell=recipe.spell();
        if(spell==null)continue;
        long end=timers.getLong(spell.name());
        if(end>now && recipe.cooldown()>0)
          snapshot.putLongArray(spell.name(),new long[]{end,recipe.cooldown()});
      }
    }
    LuminaNetwork.update(player,"spell_cooldowns",snapshot);
  }
  // Wands can carry spell assignments across players. A research reset invalidates
  // the holder's access, not the physical wand. Filter a view, never its saved NBT.
  private static int clientAccess=-1;
  public static void clientAccess(int mask){clientAccess=mask;}
  public static ItemStack accessible(net.minecraft.world.entity.player.Player player,ItemStack stack){
    if(!stack.is(Luminancy.LUMINANCE_WAND.get()) || !stack.hasTag())return stack;
    int mask=player instanceof ServerPlayer p ? Knowledge.get(p.server).wandAccess(p.getUUID()) : clientAccess;
    int known=data(stack).getInt("Known");
    if((known & mask)==known)return stack;
    var view=stack.copy();
    view.getOrCreateTagElement(KEY).putInt("Known",known & mask);
    return view;
  }

  // Assignments are permanent until explicitly cleared or moved. Rank gates access only.
  public Rank minimum(){
    return switch(this){
      case SIGHT,LIFT,CREATE,KINDLE,MAGE_LIGHT -> Rank.NOVICE;
      case CLEAR,RAIN,FLOAT,FEATHER_FALL,SHATTER -> Rank.APPRENTICE;
      case BOLT,FLOURISH,FROSTWALK,REPULSION,SHIELD -> Rank.ADEPT;
      case STORM,CONJURE_BRIDGE,GRAVITY_WELL,MASS_LEVITATION,SANCTUARY -> Rank.EXPERT;
      default -> Rank.MASTER;
    };
  }
  static void reconcileRank(ItemStack wand,Level level){
    var active=active(wand);
    var recipe=active==null?null:active.recipe(level);
    if(recipe==null || !Rank.of(wand).meets(recipe.rank()))data(wand).remove("Active");
  }

  private static final String KEY="luminancy:spells";
  private static CompoundTag data(ItemStack s){var n=s.getTagElement(KEY);return n==null?new CompoundTag():n;}
  public boolean known(ItemStack wand){return (data(wand).getInt("Known")&bit())!=0;}
  ItemStack learn(ItemStack wand){
    var out=wand.copyWithCount(1);out.getOrCreateTagElement(KEY).putInt("Known",data(wand).getInt("Known")|bit());return out;
  }
  public static Spell slot(ItemStack wand,int i){
    int n=data(wand).getInt("Slot"+i);
    return i>=0&&i<Rank.of(wand).slots&&n>0&&n<=values().length&&Rank.of(wand).meets(values()[n-1].minimum())&&values()[n-1].known(wand)?values()[n-1]:null;
  }
  static void prepare(ItemStack wand,int slot,Spell choice){
    if(slot<0||slot>=Rank.of(wand).slots)return;
    var tag=wand.getOrCreateTagElement(KEY);
    if(choice!=null){
      tag.putInt("Known",tag.getInt("Known")|choice.bit());
      for(int i=0;i<Rank.MASTER.slots;i++)if(tag.getInt("Slot"+i)==choice.ordinal()+1)tag.remove("Slot"+i);
    }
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
    var l=p.serverLevel();var wand=Lumina.selected(p);var recipe=recipe(l);
    if(wand.isEmpty()||active(accessible(p,wand))!=this||recipe==null||!Rank.of(wand).meets(recipe.rank()))return InteractionResult.FAIL;
    if(this==FLOAT&&SpellEffects.holding(p))return SpellEffects.placeHeld(p)?InteractionResult.SUCCESS:InteractionResult.FAIL;
    long now=l.getGameTime();
    var cooldowns=Knowledge.section(p.getPersistentData(),COOLDOWNS);
    if(cooldowns.getLong(name())>now){
      p.displayClientMessage(Component.translatable("luminancy.magic.cooldown",MagicRecipe.seconds((int)(cooldowns.getLong(name())-now))),true);
      return InteractionResult.FAIL;
    }
    if(Lumina.balance(p)<recipe.lumina()){
      p.displayClientMessage(Component.translatable("luminancy.magic.charge",recipe.lumina()),true);return InteractionResult.FAIL;
    }
    if(!perform(p)){
      p.displayClientMessage(description(),true);return InteractionResult.FAIL;
    }
    GuideProgress.mark(p,"cast");
    Lumina.spend(p,recipe.lumina());cooldowns.putLong(name(),now+recipe.cooldown());
    syncCooldowns(p);
    l.playSound(null,p.blockPosition(),net.minecraft.sounds.SoundEvents.EVOKER_CAST_SPELL,net.minecraft.sounds.SoundSource.PLAYERS,.65f,1.3f);
    return InteractionResult.SUCCESS;
  }
  static boolean ally(ServerPlayer p,Mob mob){
    return mob.isAlliedTo(p)||p.isAlliedTo(mob)||mob instanceof TamableAnimal pet&&pet.isOwnedBy(p);
  }
  static List<Mob> nearby(ServerPlayer p,Vec3 center,double range){
    return p.serverLevel().getEntitiesOfClass(Mob.class,new AABB(center,center).inflate(range),
        m->m.isAlive()&&m.distanceToSqr(center)<=range*range);
  }
  private static Mob aim(ServerPlayer p,double range){
    var eye=p.getEyePosition();var end=p.pick(range,1,false).getLocation();
    var hit=ProjectileUtil.getEntityHitResult(p,eye,end,new AABB(eye,end).inflate(1),e->e instanceof Mob&&e.isAlive(),eye.distanceToSqr(end));
    return hit==null?null:(Mob)hit.getEntity();
  }
  private static boolean lightning(ServerPlayer p,Mob target){
    var l=p.serverLevel();
    if(!target.hurt(l.damageSources().indirectMagic(p,p),10))return false;
    var bolt=EntityType.LIGHTNING_BOLT.create(l);
    if(bolt!=null){bolt.moveTo(target.position());bolt.setVisualOnly(true);l.addFreshEntity(bolt);}
    return true;
  }
  static boolean convert(ServerPlayer p,Vec3 at){
    var l=p.serverLevel();
    int count=3+l.random.nextInt(4);
    var targets=new ArrayList<>(nearby(p,at,16));
    targets.removeIf(m->!(m instanceof net.minecraft.world.entity.monster.Enemy)||ally(p,m)
        ||m.getType().is(net.minecraftforge.common.Tags.EntityTypes.BOSSES)
        ||m instanceof net.minecraft.world.entity.boss.wither.WitherBoss||m instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon);
    boolean changed=false;
    for(int i=0;i<count&&!targets.isEmpty();i++){
      var victim=targets.remove(l.random.nextInt(targets.size()));
      var sheep=EntityType.SHEEP.create(l);
      if(sheep==null)continue;
      sheep.moveTo(victim.position().x,victim.getY(),victim.getZ(),victim.getYRot(),victim.getXRot());
      sheep.setColor(net.minecraft.world.item.DyeColor.byId(l.random.nextInt(16)));
      if(l.addFreshEntity(sheep)){victim.discard();changed=true;}
    }
    return changed;
  }
  private boolean perform(ServerPlayer p){
    var l=p.serverLevel();
    switch(this){
      case RAIN,CLEAR -> {
        if(!l.dimensionType().natural()||!l.dimensionType().hasSkyLight())return false;
        l.setWeatherParameters(this==CLEAR?6000:0,6000,this==RAIN,false);return true;
      }
      case SIGHT -> {
        if(!l.isNight())return false;
        boolean ok=false;
        for(var mob:nearby(p,p.position(),24))ok|=mob.addEffect(new MobEffectInstance(MobEffects.GLOWING,400));
        return ok;
      }
      case LIFT,BOLT,STORM,KINDLE -> {
        var mob=aim(p,this==KINDLE?8:24);
        if(this==KINDLE){
          if(mob==null)return SpellTerrain.cast(p,this);
          if(mob.fireImmune())return false;
          mob.setSecondsOnFire(5);return true;
        }
        if(mob==null)return false;
        if(this==LIFT)return mob.addEffect(new MobEffectInstance(MobEffects.LEVITATION,60,2));
        if(this==BOLT)return lightning(p,mob);
        var list=nearby(p,mob.position(),5);
        list.sort(Comparator.comparingDouble(m->m.distanceToSqr(mob)));
        boolean ok=false;
        for(var m:list.stream().filter(m->!ally(p,m)).limit(8).toList())ok|=lightning(p,m);
        return ok;
      }
      case FEATHER_FALL -> {p.fallDistance=0;p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING,600));return true;}
      case REPULSION -> {
        var list=nearby(p,p.position(),8);
        for(var mob:list){
          var v=mob.position().subtract(p.position()).multiply(1,0,1).normalize().scale(1.7);
          mob.push(v.x,.48,v.z);mob.hurtMarked=true;
        }
        return !list.isEmpty();
      }
      case POLYMORPH,GRAVITY_WELL,MASS_LEVITATION,METEOR -> {
        var mob=aim(p,24);
        var at=mob==null?p.pick(24,1,false).getLocation():mob.position();
        if(this==POLYMORPH)return convert(p,at);
        return SpellEffects.begin(p,this,at);
      }
      case TEMPORAL_STASIS,FLIGHT,FROSTWALK,SHIELD,SANCTUARY -> {return SpellEffects.begin(p,this,p.position());}
      default -> {return SpellTerrain.cast(p,this);}
    }
  }
}

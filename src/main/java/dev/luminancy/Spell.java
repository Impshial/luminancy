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
  SIGHT("sight",Rank.NOVICE,Optics.Color.YELLOW,100),
  LIFT("lift",Rank.NOVICE,Optics.Color.GREEN,60),
  RAIN("rain",Rank.APPRENTICE,Optics.Color.BLUE,600),
  CLEAR("clear",Rank.APPRENTICE,Optics.Color.CYAN,600),
  BOLT("bolt",Rank.ADEPT,Optics.Color.ORANGE,60),
  FLOAT("float",Rank.APPRENTICE,Optics.Color.VIOLET,40),
  SHATTER("shatter",Rank.APPRENTICE,Optics.Color.RED,20),
  STORM("storm",Rank.EXPERT,Optics.Color.BLUE,240),
  CREATE("create",Rank.NOVICE,Optics.Color.RED,10),
  KINDLE("kindle",Rank.NOVICE,Optics.Color.ORANGE,20),
  MAGE_LIGHT("mage_light",Rank.NOVICE,Optics.Color.YELLOW,20),
  FEATHER_FALL("feather_fall",Rank.APPRENTICE,Optics.Color.BLUE,200),
  FLOURISH("flourish",Rank.ADEPT,Optics.Color.GREEN,160),
  FROSTWALK("frostwalk",Rank.ADEPT,Optics.Color.CYAN,400),
  REPULSION("repulsion",Rank.ADEPT,Optics.Color.RED,100),
  SHIELD("shield",Rank.ADEPT,Optics.Color.VIOLET,400),
  CONJURE_BRIDGE("conjure_bridge",Rank.EXPERT,Optics.Color.BLUE,200),
  GRAVITY_WELL("gravity_well",Rank.EXPERT,Optics.Color.BLUE,240),
  MASS_LEVITATION("mass_levitation",Rank.EXPERT,Optics.Color.GREEN,300),
  SANCTUARY("sanctuary",Rank.EXPERT,Optics.Color.YELLOW,600),
  FLIGHT("flight",Rank.MASTER,Optics.Color.BLUE,1200),
  GENESIS("genesis",Rank.MASTER,Optics.Color.GREEN,900),
  METEOR("meteor",Rank.MASTER,Optics.Color.ORANGE,900),
  POLYMORPH("polymorph",Rank.MASTER,Optics.Color.VIOLET,600),
  TEMPORAL_STASIS("temporal_stasis",Rank.MASTER,Optics.Color.VIOLET,600),
  MAGIC_MISSILE("magic_missile",Rank.NOVICE,Optics.Color.YELLOW,10),
  SHEPHERD("shepherd",Rank.NOVICE,Optics.Color.GREEN,300),
  SPEED("speed",Rank.NOVICE,Optics.Color.RED,400),
  HELLO_KITTY("hello_kitty",Rank.NOVICE,Optics.Color.GREEN,2400),
  EXTINGUISH("extinguish",Rank.NOVICE,Optics.Color.CYAN,100),
  POCKET_MAGE_LIGHT("pocket_mage_light",Rank.APPRENTICE,Optics.Color.YELLOW,200),
  GUST("gust",Rank.APPRENTICE,Optics.Color.RED,100),
  MOLTING("molting",Rank.APPRENTICE,Optics.Color.GREEN,300),
  MOB_MAGNET("mob_magnet",Rank.APPRENTICE,Optics.Color.CYAN,700),
  FIREFLY("firefly",Rank.APPRENTICE,Optics.Color.YELLOW,700),
  FIREBALL("fireball",Rank.ADEPT,Optics.Color.ORANGE,100),
  CONFUSION("confusion",Rank.ADEPT,Optics.Color.CYAN,600),
  MIMIC("mimic",Rank.ADEPT,Optics.Color.VIOLET,1200),
  LUGGAGE("luggage",Rank.ADEPT,Optics.Color.CYAN,1200),
  FIRESTARTER("firestarter",Rank.ADEPT,Optics.Color.ORANGE,900),
  FAULT_LINE("fault_line",Rank.EXPERT,Optics.Color.RED,900),
  LEGION("legion",Rank.EXPERT,Optics.Color.VIOLET,6000),
  LAUNCH("launch",Rank.EXPERT,Optics.Color.RED,900),
  GRAVITY("gravity",Rank.EXPERT,Optics.Color.CYAN,1200),
  LINE_DRAWN("line_drawn",Rank.EXPERT,Optics.Color.YELLOW,1200),
  PETRIFICATION("petrification",Rank.MASTER,Optics.Color.VIOLET,1800),
  ERUPTION("eruption",Rank.MASTER,Optics.Color.ORANGE,1200),
  DARK_HAND("dark_hand",Rank.MASTER,Optics.Color.VIOLET,1800),
  SINGULARITY("singularity",Rank.MASTER,Optics.Color.BLUE,3600),
  THE_JERICHO("the_jericho",Rank.MASTER,Optics.Color.ORANGE,1800);
  public final String path,id;
  public final Optics.Color color;
  public final int defaultCooldown;
  private final Rank rank;
  Spell(String path,Rank rank,Optics.Color color,int cooldown){
    this.path=path;this.id="luminancy:"+path;this.rank=rank;this.color=color;defaultCooldown=cooldown;
  }
  private static final Map<String,Spell> CATALOG=new LinkedHashMap<>();
  static { for(var spell:values())if(CATALOG.put(spell.id,spell)!=null)throw new IllegalStateException(spell.id); }
  public static Spell byId(String id){
    return id==null?null:CATALOG.get(id.contains(":")?id:"luminancy:"+id);
  }
  public static Spell require(String id){
    var spell=byId(id);
    if(spell==null)throw new IllegalArgumentException("Unknown spell "+id);
    return spell;
  }
  public Rank minimum(){return rank;}
  public Component title(){return Component.translatable("spell.luminancy."+path);}
  public Component description(){return Component.translatable("spell.luminancy."+path+".description");}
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
        long end=timers.getLong(spell.id);
        if(end>now && recipe.cooldown()>0)
          snapshot.putLongArray(spell.id,new long[]{end,recipe.cooldown()});
      }
    }
    LuminaNetwork.update(player,"spell_cooldowns",snapshot);
  }

  // A borrowed wand keeps its configuration. Only its holder's knowledge grants access.
  private static Set<String> clientAccess=Set.of();
  public static void clientAccess(Set<String> ids){clientAccess=Set.copyOf(ids);}
  static final String KEY="luminancy:attunement";
  private static CompoundTag data(ItemStack s){var n=s.getTagElement(KEY);return n==null?new CompoundTag():n;}
  public static ItemStack accessible(net.minecraft.world.entity.player.Player player,ItemStack stack){
    if(stack.getTagElement(KEY)==null)return stack;
    var ids=player instanceof ServerPlayer p?Knowledge.get(p.server).learned(p.getUUID()):clientAccess;
    var level=player==null?null:player.level();
    var view=stack;
    for(int i=0;i<Rank.of(stack).slots;i++){
      var spell=slot(stack,i);
      if(spell==null)continue;
      var recipe=level==null?null:spell.recipe(level);
      if(!ids.contains(spell.id)||level!=null&&(recipe==null||!Rank.of(stack).meets(recipe.rank()))){
        if(view==stack)view=stack.copy();
        data(view).remove("Slot"+i);
      }
    }
    return view;
  }
  static void reconcileRank(ItemStack wand,Level level){
    var active=active(wand);
    var recipe=active==null?null:active.recipe(level);
    if(recipe==null || !Rank.of(wand).meets(recipe.rank()))data(wand).remove("Active");
  }
  public static UUID identity(ItemStack stack){
    var tag=data(stack);
    return tag.hasUUID("Wand")?tag.getUUID("Wand"):new UUID(0,0);
  }
  public static Spell slot(ItemStack wand,int i){
    if(i<0||i>=Rank.of(wand).slots)return null;
    var s=byId(data(wand).getString("Slot"+i));
    return s!=null&&Rank.of(wand).meets(s.minimum())?s:null;
  }
  static void prepare(ItemStack wand,int slot,Spell choice){
    if(slot<0||slot>=Rank.of(wand).slots)return;
    var tag=wand.getOrCreateTagElement(KEY);
    if(!tag.hasUUID("Wand"))tag.putUUID("Wand",UUID.randomUUID());
    var prior=byId(tag.getString("Slot"+slot));
    if(choice==prior)return;
    if(prior!=null)enable(wand,prior,false);
    if(choice==null)tag.remove("Slot"+slot);
    else{
      boolean moved=false;
      for(int i=0;i<Rank.MASTER.slots;i++)if(choice.id.equals(tag.getString("Slot"+i))){
        tag.remove("Slot"+i);moved=true;
      }
      tag.putString("Slot"+slot,choice.id);
      if(!moved)enable(wand,choice,true);
    }
    if(active(wand)==null)tag.remove("Active");
  }
  public static List<Spell> prepared(ItemStack wand){
    var spells=new ArrayList<Spell>();
    for(int i=0;i<Rank.of(wand).slots;i++){var s=slot(wand,i);if(s!=null&&!spells.contains(s))spells.add(s);}
    return spells;
  }
  public static boolean enabled(ItemStack wand,Spell spell){
    return spell!=null&&data(wand).getList("Enabled",Tag.TAG_STRING).contains(StringTag.valueOf(spell.id));
  }
  static void enable(ItemStack wand,Spell spell,boolean value){
    var tag=wand.getOrCreateTagElement(KEY);
    var list=tag.getList("Enabled",Tag.TAG_STRING);
    var id=StringTag.valueOf(spell.id);
    if(value){if(!list.contains(id))list.add(id);}
    else{
      list.removeIf(id::equals);
      if(spell.id.equals(tag.getString("Active")))tag.remove("Active");
    }
    tag.put("Enabled",list);
  }
  public static Spell active(ItemStack wand){
    var selected=byId(data(wand).getString("Active"));
    return enabled(wand,selected)&&prepared(wand).contains(selected)?selected:null;
  }
  static boolean select(ItemStack wand,Spell spell){
    if(spell==null||!prepared(wand).contains(spell))return false;
    enable(wand,spell,true);
    data(wand).putString("Active",spell.id);return true;
  }
  public MagicRecipe recipe(Level level){return MagicRecipe.lookup(level,this);}
  InteractionResult cast(ServerPlayer p){
    var l=p.serverLevel();var wand=Lumina.selected(p);var recipe=recipe(l);
    if(SpellRotation.open(p)||wand.isEmpty()||active(accessible(p,wand))!=this||recipe==null||!Rank.of(wand).meets(recipe.rank()))return InteractionResult.FAIL;
    if(this==POCKET_MAGE_LIGHT&&SpellLights.dismiss(p))return InteractionResult.SUCCESS;
    if(this==FLOAT&&SpellEffects.holding(p))return SpellEffects.placeHeld(p)?InteractionResult.SUCCESS:InteractionResult.FAIL;
    long now=l.getGameTime();
    var cooldowns=Knowledge.section(p.getPersistentData(),COOLDOWNS);
    if(cooldowns.getLong(id)>now){
      p.displayClientMessage(Component.translatable("luminancy.magic.cooldown",MagicRecipe.seconds((int)(cooldowns.getLong(id)-now))),true);
      return InteractionResult.FAIL;
    }
    if(Lumina.balance(p)<recipe.lumina()){
      p.displayClientMessage(Component.translatable("luminancy.magic.charge",recipe.lumina()),true);return InteractionResult.FAIL;
    }
    if(!perform(p)){
      p.displayClientMessage(description(),true);return InteractionResult.FAIL;
    }
    GuideProgress.mark(p,"cast");
    Lumina.spend(p,recipe.lumina());cooldowns.putLong(id,now+recipe.cooldown());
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
  static Mob aim(ServerPlayer p,double range){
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
      case MAGIC_MISSILE,FIREBALL,THE_JERICHO,GUST,SINGULARITY,LAUNCH -> {return SpellCombat.cast(p,this);}
      case FIREFLY,POCKET_MAGE_LIGHT -> {return SpellLights.cast(p,this);}
      case MIMIC,LUGGAGE,FIRESTARTER,LEGION -> {return SpellCompanion.cast(p,this);}
      case PETRIFICATION -> {return StoneFigure.cast(p);}
      case FAULT_LINE,ERUPTION,DARK_HAND -> {return EarthSpells.cast(p,this);}
      case SHEPHERD,SPEED,HELLO_KITTY,EXTINGUISH,MOLTING,MOB_MAGNET,CONFUSION,LINE_DRAWN,GRAVITY -> {return SpellFields.cast(p,this);}
      default -> {return SpellTerrain.cast(p,this);}
    }
  }
}

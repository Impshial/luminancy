package dev.luminancy;
import java.util.*;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.network.protocol.game.*;
import net.minecraft.sounds.*;
import net.minecraft.tags.*;
import net.minecraft.world.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.*;
import net.minecraft.world.entity.animal.horse.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.*;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.*;
import net.minecraftforge.event.entity.player.*;
import net.minecraftforge.event.entity.player.PlayerInteractEvent.*;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.fml.LogicalSide;
import static net.minecraft.world.InteractionHand.*;
import static net.minecraft.world.entity.EquipmentSlot.*;
import static dev.luminancy.Imbuement.*;
import static dev.luminancy.Imbuement.Family.*;

public class CombatCases extends EffectCase {
 void put(BlockPos at,Block b){w.setBlock(at,b.defaultBlockState(),18);}
 boolean is(BlockPos at,Block b){return w.getBlockState(at).is(b);}
 void aim(BlockPos at){
   p.lookAt(EntityAnchorArgument.Anchor.EYES,at.getCenter());p.xRotO=p.getXRot();p.yRotO=p.getYRot();
 }
 int drops(Item item){return w.getEntitiesOfClass(ItemEntity.class,new AABB(q).inflate(6)).stream().map(ItemEntity::getItem)
  .filter(a->a.is(item)).mapToInt(ItemStack::getCount).sum();}
 <T extends Entity> T make(EntityType<T> type,BlockPos at){
   var e=type.create(w);e.moveTo(at.getX()+.5,at.getY(),at.getZ()+.5,0,0);
   if(!w.addFreshEntity(e))throw new AssertionError("spawn failed "+type);
   return e;
 }
 BlockHitResult hit(BlockPos at){return new BlockHitResult(at.getCenter().add(0,.5,0),Direction.UP,at,false);}
 RightClickBlock click(BlockPos at){return new RightClickBlock(p,MAIN_HAND,at,hit(at));}
 TickEvent.PlayerTickEvent playerTick(){return new TickEvent.PlayerTickEvent(TickEvent.Phase.END,p);}
 TickEvent.LevelTickEvent worldTick(){return new TickEvent.LevelTickEvent(LogicalSide.SERVER,TickEvent.Phase.END,w,()->true);}
 int received(Class<?> type){return (int)packets.stream().filter(type::isInstance).count();}
 String messages(){return packets.stream().filter(x->x instanceof ClientboundSetActionBarTextPacket || x instanceof ClientboundSystemChatPacket)
  .map(x->x instanceof ClientboundSetActionBarTextPacket a?a.getText().getString():((ClientboundSystemChatPacket)x).content().getString())
  .reduce("",(a,b)->a+" "+b);}
 @Override public void test() throws Exception{
   switch(f){
    case PICKAXE,AXE,SHOVEL,HOE,SHEARS -> tools();
    case BRUSH,FISHING_ROD,FLINT_AND_STEEL -> field();
    case SWORD -> sword();
    case BOW,CROSSBOW,TRIDENT,ARROW,SPECTRAL_ARROW -> projectile();
    case SHIELD -> shield();
    default -> gear();
   }
 }
 void tools(){
   switch(i){
    case MAGNETISM -> {
      var item=new ItemEntity(w,q.getX()+.5,q.getY()+.2,q.getZ()+.5,new ItemStack(Items.DIAMOND));
      var xp=new ExperienceOrb(w,item.getX(),item.getY(),item.getZ(),1);
      item.setDeltaMovement(Vec3.ZERO);xp.setDeltaMovement(Vec3.ZERO);
      w.addFreshEntity(item);w.addFreshEntity(xp);Magnetism.attract(worldTick());
      check((item.getDeltaMovement().z>0)==on&&(xp.getDeltaMovement().z>0)==on,"item/XP velocity z="+item.getDeltaMovement().z+"/"+xp.getDeltaMovement().z);
    }
    case COMPRESSION -> {
      var item=new ItemEntity(w,p.getX(),p.getY(),p.getZ(),new ItemStack(Items.IRON_INGOT,10));
      w.addFreshEntity(item);item.playerTouch(p);
      int b=p.getInventory().countItem(Items.IRON_BLOCK),n=p.getInventory().countItem(Items.IRON_INGOT);
      check(b==(on?1:0)&&n==(on?1:10),"10 iron ingots -> blocks="+b+" ingots="+n);
    }
    case EXCAVATION,HEDGE_TRIMMING -> {
      var block=f==SHEARS?Blocks.WHITE_WOOL:f==PICKAXE?Blocks.STONE:Blocks.DIRT;
      var c=q.above();
      for(var at:BlockPos.betweenClosed(q.west(),q.east().above(2)))put(at,block);
      aim(c);
      ImbuedMining.struck(new LeftClickBlock(p,c,Direction.SOUTH,LeftClickBlock.Action.START));
      p.gameMode.destroyBlock(c);
      int n=0;for(var at:BlockPos.betweenClosed(q.west(),q.east().above(2)))if(w.isEmptyBlock(at))n++;
      check(n==(on?9:1),"3x3 south face broken="+n+" durability spent="+s.getDamageValue());
    }
    case VEIN_MINING -> {
      for(int t=0;t<4;t++)put(q.north(t),Blocks.IRON_ORE);
      put(q.north(4),Blocks.COAL_ORE);p.gameMode.destroyBlock(q);
      int n=0;for(int t=0;t<4;t++)if(w.isEmptyBlock(q.north(t)))n++;
      check(n==(on?4:1)&&is(q.north(4),Blocks.COAL_ORE),"connected iron removed="+n+" adjacent coal="+is(q.north(4),Blocks.COAL_ORE));
    }
    case AUTO_SMELT -> {
      Block b=f==PICKAXE?Blocks.IRON_ORE:f==AXE?Blocks.OAK_LOG:Blocks.SAND;
      Item raw=f==PICKAXE?Items.RAW_IRON:f==AXE?Items.OAK_LOG:Items.SAND;
      Item out=f==PICKAXE?Items.IRON_INGOT:f==AXE?Items.CHARCOAL:Items.GLASS;
      int n=0;while(++n<=8&&drops(raw)+drops(out)==0){put(q,b);p.gameMode.destroyBlock(q);}
      check(drops(raw)==(on?0:1)&&drops(out)==(on?1:0),"drops "+raw+"="+drops(raw)+" "+out+"="+drops(out));
    }
    case SIFTING -> {
      int n=150;for(int x=0;x<n;x++){put(q,Blocks.DIRT);p.gameMode.destroyBlock(q);}
      int finds=drops(Items.WHEAT_SEEDS)+drops(Items.BONE_MEAL)+drops(Items.IRON_NUGGET)+drops(Items.GOLD_NUGGET);
      check(finds+drops(Items.DIRT)==n&&(finds>0)==on,"150 digs -> finds="+finds+" dirt="+drops(Items.DIRT));
    }
    case TREE_FELLING,REPLANTING,BARKCRAFT -> {
      put(q.below(),Blocks.DIRT);for(int t=0;t<4;t++)put(q.above(t),Blocks.OAK_LOG);
      put(q.above(4),Blocks.OAK_LEAVES);p.setItemInHand(OFF_HAND,new ItemStack(Items.OAK_SAPLING));
      if(i==BARKCRAFT)ToolUse.use(click(q));else p.gameMode.destroyBlock(q);
      int n=0;for(int t=1;t<4;t++)if(is(q.above(t),i==BARKCRAFT?Blocks.STRIPPED_OAK_LOG:Blocks.AIR))n++;
      boolean planted=is(q,Blocks.OAK_SAPLING);
      check(i==REPLANTING?planted==on&&p.getOffhandItem().getCount()==(on?0:1):n==(on?3:0),
       "upper logs affected="+n+" sapling planted="+planted+" spare="+p.getOffhandItem().getCount());
    }
    case PATHFINDING -> {
      for(int n=0;n<8;n++)put(q.north(n),Blocks.GRASS_BLOCK);
      put(q.north(2).above(),Blocks.DANDELION);ToolUse.use(click(q));
      int count=0;for(int n=0;n<8;n++)if(is(q.north(n),Blocks.DIRT_PATH))count++;
      check(count==(on?7:0)&&w.isEmptyBlock(q.north(2).above())==on&&s.getDamageValue()==(on?1:0),
       "path length="+count+" flower removed="+w.isEmptyBlock(q.north(2).above())+" durability="+s.getDamageValue());
    }
    case CULTIVATION,HARVEST,RESOWING,POLLINATION -> {
      boolean crop=i==HARVEST||i==POLLINATION;
      for(var at:ToolTargets.square(q)){
        put(at.below(),i==CULTIVATION?Blocks.DIRT:Blocks.FARMLAND);
        if(crop)w.setBlock(at,Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE,i==HARVEST&&!at.equals(q.west())?7:0),18);
      }
      if(i==RESOWING)p.setItemInHand(OFF_HAND,new ItemStack(Items.WHEAT_SEEDS,9));
      if(i==POLLINATION)p.setItemInHand(OFF_HAND,new ItemStack(Items.BONE_MEAL));
      if(i==HARVEST)p.gameMode.destroyBlock(q);else ToolUse.use(click(crop?q:q.below()));
      int count=0;
      for(var at:ToolTargets.square(q))if(switch(i){
        case CULTIVATION -> is(at.below(),Blocks.FARMLAND);
        case RESOWING -> is(at,Blocks.WHEAT);
        case HARVEST -> !at.equals(q.west())&&!ToolUse.mature(w.getBlockState(at));
        default -> is(at,Blocks.WHEAT)&&w.getBlockState(at).getValue(CropBlock.AGE)>0;
      })count++;
      check(count==(i==HARVEST?(on?8:1):(on?9:0))&&(i!=HARVEST||is(q.west(),Blocks.WHEAT))&&
        (i!=POLLINATION&&i!=RESOWING||p.getOffhandItem().isEmpty()==on),"affected="+count+" offhand="+p.getOffhandItem()+" wheat drops="+drops(Items.WHEAT));
    }
    case FLOCK_SHEARING -> {
      List<Sheep> flock=new ArrayList<>();for(int n=0;n<6;n++)flock.add(make(EntityType.SHEEP,q.offset(n%3-1,0,n/3)));
      FieldTools.shear(new EntityInteract(p,MAIN_HAND,flock.get(0)));
      long count=flock.stream().filter(Sheep::isSheared).count();check(count==(on?5:0),"sheared="+count+"/6 wear="+s.getDamageValue());
    }
    case UNRAVELING -> {
      put(q,Blocks.RED_WOOL);p.gameMode.destroyBlock(q);
      check(drops(Items.STRING)==(on?3:0)&&drops(Items.RED_WOOL)==(on?0:1),"string="+drops(Items.STRING)+" wool="+drops(Items.RED_WOOL));
    }
    default -> throw new AssertionError(id);
   }
 }

 void field(){
   if(f==FISHING_ROD){
     var hook=new FishingHook(p,w,0,0);hook.setPos(q.getCenter());w.addFreshEntity(hook);
     if(i==AUTO_SMELT){
       var event=new ItemFishedEvent(new ArrayList<>(List.of(new ItemStack(Items.COD,2))),1,hook);
       FieldTools.catchFish(event);var fish=event.getDrops().get(0);
       check(fish.is(on?Items.COOKED_COD:Items.COD)&&fish.getCount()==2,"catch="+fish);
     }else if(i==TIDE_SENSE){
       packets.clear();p.tickCount=40;FieldTools.tick(playerTick());
       int count=received(ClientboundLevelParticlesPacket.class);check(count==(on?14:0),"bobber ring particles="+count);
     }else{
       var target=make(EntityType.ZOMBIE,q.north(3));Powers.set(hook,"f_37094_",target);
       FieldTools.reel(new RightClickItem(p,MAIN_HAND));
       check(Math.abs(target.distanceTo(p)-(on?1:6))<.01,"distance 6 -> "+target.distanceTo(p));
     }
   }else if(f==FLINT_AND_STEEL){
     put(q,i==AUTO_SMELT?Blocks.SAND:Blocks.STONE);
     if(i==EXTINGUISH){p.setShiftKeyDown(true);put(q.east(2),Blocks.FIRE);put(q.west(9),Blocks.FIRE);}
     FieldTools.fire(click(q));
     if(i==EXTINGUISH)check(w.isEmptyBlock(q.east(2))==on&&is(q.west(9),Blocks.FIRE),
      "near fire="+is(q.east(2),Blocks.FIRE)+" outside radius="+is(q.west(9),Blocks.FIRE));
     else if(i==SOULFIRE)check(is(q.above(),Blocks.SOUL_FIRE)==on,"lit on stone="+w.getBlockState(q.above()));
     else check(is(q,on?Blocks.GLASS:Blocks.SAND),"sand -> "+w.getBlockState(q));
   }else{
     int trials=i==RESTORATION?60:1;
     aim(q);
     for(int n=0;n<trials;n++){
       put(q,Blocks.SUSPICIOUS_SAND);
       var be=(BrushableBlockEntity)w.getBlockEntity(q);var tag=new CompoundTag();
       tag.put("item",new ItemStack(Items.DIAMOND).save(new CompoundTag()));be.load(tag);
       if(i==REVELATION){
         p.tickCount=40;packets.clear();FieldTools.tick(playerTick());
         check(messages().contains("Diamond")==on,"pre-brush action bar="+messages());return;
       }
       if(i==RESTORATION)Powers.set(be,"f_276531_",9);
       for(int step=0;step<(i==HASTE?2:1);step++){
         Powers.set(be,"f_276557_",0L);
         FieldTools.brush(new LivingEntityUseItemEvent.Tick(p,s,s.getUseDuration()-4-10*step));
         be.brush(w.getGameTime(),p,Direction.SOUTH);FieldTools.tick(playerTick());
       }
     }
     int n=drops(Items.DIAMOND);
     if(i==HASTE)check(is(q,Blocks.SAND)==on&&(on ? n==1 || (all && n==2) : n==0),"2 strokes -> "+w.getBlockState(q)+" artifacts="+n);
     else check(n>=trials&&n<=trials*2&&(n>trials)==on,"60 completions -> artifacts="+n);
   }
 }
 void sword(){
   var victim=make(EntityType.ZOMBIE,q);var other=make(EntityType.ZOMBIE,q.east(2));
   var damage=w.damageSources().playerAttack(p);
   if(i==SIPHON){
     p.setHealth(12);victim.hurt(damage,50);
     check(victim.isDeadOrDying()&&p.getHealth()==(on?14:12),"lethal hit, player HP 12 -> "+p.getHealth());return;
   }
   if(i==EXECUTION)victim.setHealth(2);
   for(int n=0;n<(i==CHAIN_LIGHTNING?60:1);n++){
     SwordEffects.swing(new AttackEntityEvent(p,victim));
     var e=new LivingDamageEvent(victim,damage,1);SwordEffects.hit(e);
     if(i==EXECUTION)check(e.getAmount()==(on?2:1),"damage against 2/20 HP="+e.getAmount());
     if(other.getHealth()<other.getMaxHealth())break;
   }
   if(i==CHAIN_LIGHTNING)check((other.getHealth()<other.getMaxHealth())==on,"nearby hostile HP 20 -> "+other.getHealth()+" (up to 60 strikes)");
   if(i==FROSTBIND)check(victim.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)==on,"slow="+victim.getEffect(MobEffects.MOVEMENT_SLOWDOWN));
   if(i==AFTERIMAGE){
     int n=w.getEntitiesOfClass(Afterimage.class,new AABB(q).inflate(8)).size();
     check(n==(on?1:0),"decoys="+n+" target="+victim.getTarget());
   }
 }

 int payloads(String token){
   int n=0;
   for(var packet:packets)if(packet instanceof ClientboundCustomPayloadPacket x){
     var data=x.getData();
     try{if(data.toString(java.nio.charset.StandardCharsets.ISO_8859_1).contains(token))n++;}
     finally{data.release();}
   }
   return n;
 }
 public static class WhistleCapture {
   int count;
   @net.minecraftforge.eventbus.api.SubscribeEvent public void hear(net.minecraftforge.event.PlayLevelSoundEvent.AtPosition sound){
      if(sound.getSound()!=null&&sound.getSound().value()==SoundEvents.ARROW_HIT_PLAYER&&sound.getNewVolume()>0)count++;
   }
 }
 void projectile(){
   var ammo=(f==ARROW||f==SPECTRAL_ARROW?s:new ItemStack(Items.ARROW)).copyWithCount(2);
   var weapon=f==ARROW||f==SPECTRAL_ARROW?new ItemStack(Items.BOW):s;
   p.setItemInHand(MAIN_HAND,weapon);p.setItemInHand(OFF_HAND,ammo);
   if(f==CROSSBOW){
     var rounds=new ListTag();rounds.add(ammo.copyWithCount(1).save(new CompoundTag()));
     weapon.getOrCreateTag().put("ChargedProjectiles",rounds);CrossbowItem.setCharged(weapon,true);
     CrossbowItem.performShooting(w,p,MAIN_HAND,weapon,3,0);
   }else weapon.releaseUsing(w,p,weapon.getUseDuration()-24);
   var shots=w.getEntitiesOfClass(AbstractArrow.class,new AABB(q).inflate(8));
   if(i==MULTISHOT){
     long free=shots.stream().filter(x->x.pickup==AbstractArrow.Pickup.DISALLOWED).count();
     check(ammo.getCount()==1&&shots.size()==(on?3:1)&&free==(on?2:0),"shots="+shots.size()+" unrecoverable="+free+" ammo left="+ammo.getCount());return;
   }
   var a=shots.stream().filter(x->x.pickup!=AbstractArrow.Pickup.DISALLOWED).findFirst().orElseThrow();
   p.setItemInHand(MAIN_HAND,new ItemStack(Items.STICK));p.setItemInHand(OFF_HAND,ItemStack.EMPTY);
   a.setDeltaMovement(0,0,-2);packets.clear();
   ((net.minecraft.world.level.storage.ServerLevelData)w.getLevelData()).setGameTime((w.getGameTime()+3)/4*4);
   if(i==HOMING||i==BREAKWATER){
      var enemy=make(EntityType.ZOMBIE,q.east());
      if(i==BREAKWATER){put(a.blockPosition(),Blocks.WATER);Powers.set(a,Entity.class,"f_19798_",true);}
      ProjectilePowers.tick(worldTick());
      if(i==HOMING)check((a.getDeltaMovement().x>.01)==on,"straight shot -> vx="+a.getDeltaMovement().x);
      else check((Math.abs(enemy.getDeltaMovement().x)>.9)==on,"sideways wave vx="+enemy.getDeltaMovement().x);
      return;
   }
   if(i==GUIDING_LIGHT||i==STASIS||i==ILLUMINATE||i==WHISTLER||i==SOUNDING){
     if(i==SOUNDING)put(q,Blocks.WATER);
     var enemy=make(EntityType.ZOMBIE,q.east());
     packets.clear();
     var heard=new WhistleCapture();
     if(i==WHISTLER)net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(heard);
     try{ProjectilePowers.impact(new ProjectileImpactEvent(a,hit(q.below())));}
     finally{if(i==WHISTLER)net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(heard);}
     ProjectilePowers.tick(worldTick());
     switch(i){
       case GUIDING_LIGHT,SOUNDING -> {
         int count=payloads(i==GUIDING_LIGHT?"guide_light":"outline");
         check((count>0)==on,"impact light/outline updates="+count);
       }
       case ILLUMINATE -> check(is(q,Blocks.TORCH)==on,"impact block="+w.getBlockState(q));
       case WHISTLER -> {
          int count=received(ClientboundLevelParticlesPacket.class);
          check((count>0)==on&&heard.count==(on?1:0),"impact marker particles="+count+" whistle sound events="+heard.count);
       }
       case STASIS -> check(enemy.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)==on,"slow on bystander="+enemy.getEffect(MobEffects.MOVEMENT_SLOWDOWN));
       default -> throw new AssertionError(id);
     }
     return;
   }
   var victim=make(EntityType.ZOMBIE,q);var other=make(EntityType.ZOMBIE,q.east(2));
   if(i==STORM_WAKE)for(var t:List.of(victim,other)){put(t.blockPosition(),Blocks.WATER);Powers.set(t,Entity.class,"f_19798_",true);}
   if(f==SPECTRAL_ARROW)victim.addEffect(new MobEffectInstance(MobEffects.GLOWING,200));
   packets.clear();
   ProjectilePowers.damage(new LivingDamageEvent(victim,w.damageSources().arrow(a,p),4));
   switch(i){
     case FROSTBIND -> check(victim.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)==on,"slow="+victim.getEffect(MobEffects.MOVEMENT_SLOWDOWN));
     case UNDERTOW -> check(Math.abs(victim.distanceTo(p)-(on?1:3))<.01,"distance 3 -> "+victim.distanceTo(p));
     case RICOCHET -> {
       var extras=w.getEntitiesOfClass(AbstractArrow.class,new AABB(q).inflate(8),x->x!=a&&x.pickup==AbstractArrow.Pickup.DISALLOWED&&x.getDeltaMovement().x>0);
       check(extras.size()==(on?1:0),"new arrows aimed at neighbor="+extras.size());
     }
     case SNARE -> {
       victim.setPos(victim.position().add(0,0,-5));ProjectilePowers.hold(new LivingEvent.LivingTickEvent(victim));
       double d=q.getZ()+.5-victim.getZ();check(Math.abs(d-(on?2:5))<.01,"5 block displacement corrected to "+d);
     }
     case SHATTERPOINT,STORM_WAKE -> check(other.getHealth()==(on?18:20),"bystander HP 20 -> "+other.getHealth());
     case CONTAGION -> check(other.hasEffect(MobEffects.GLOWING)==on,"bystander glow="+other.getEffect(MobEffects.GLOWING));
     case BEACON_SHOT,WITNESS -> {
       packets.clear();ProjectilePowers.tick(worldTick());
       if(i==WITNESS)check(messages().contains("20 HP")==on,"target report="+messages());
       else check((received(ClientboundLevelParticlesPacket.class)>0)==on,"trail particles="+received(ClientboundLevelParticlesPacket.class));
     }
     default -> throw new AssertionError(id);
   }
 }
 Arrow hostileArrow(){
   var a=new Arrow(w,make(EntityType.SKELETON,q));a.setPos(p.getEyePosition().add(1,0,-1));a.setDeltaMovement(0,0,1);
   w.addFreshEntity(a);return a;
 }
 void shield(){
   p.startUsingItem(MAIN_HAND);
   if(i==INTERCEPTION||i==PARRY){
     var a=hostileArrow();
     if(i==PARRY){
       ProjectilePowers.impact(new ProjectileImpactEvent(a,new EntityHitResult(p)));
       check((a.getDeltaMovement().z<0)==on&&(a.getOwner()==p)==on,"returned="+(a.getOwner()==p)+" vz="+a.getDeltaMovement().z);
     }else{
       Powers.set(p,LivingEntity.class,"f_20936_",s.getUseDuration()-6);WearablePowers.tick(playerTick());
       check(p.isBlocking()&&(a.getDeltaMovement().x<-.5)==on,"blocking="+p.isBlocking()+" shot vx="+a.getDeltaMovement().x);
     }
     return;
   }
   p.setShiftKeyDown(true);p.setHealth(4);var enemy=make(EntityType.ZOMBIE,q);
   ProjectilePowers.block(new ShieldBlockEvent(p,w.damageSources().mobAttack(enemy),4));
   if(i==BRACE){
     var e=new LivingKnockBackEvent(p,1,0,1);ProjectilePowers.knockback(e);check(e.isCanceled()==on,"knockback canceled="+e.isCanceled());
   }else if(i==REPRISAL)check(enemy.isOnFire()==on,"attacker burn ticks="+enemy.getRemainingFireTicks());
   else check(p.getAbsorptionAmount()==(on?4:0),"bearer absorption="+p.getAbsorptionAmount());
 }

 void wearTicks(int n){for(int k=0;k<n;k++){p.tickCount++;WearablePowers.tick(playerTick());}}
 void gear() throws Exception{
   p.setItemInHand(MAIN_HAND,ItemStack.EMPTY);
   if(f==HORSE_ARMOR){horse();return;}
   p.setItemSlot(switch(f){case HELMET,TURTLE_SHELL->HEAD;case CHESTPLATE,ELYTRA->EquipmentSlot.CHEST;case LEGGINGS->LEGS;case BOOTS->FEET;default -> throw new AssertionError(id);},s);
   var here=p.blockPosition();var start=p.position();
   switch(i){
    case LAMPLIGHTER -> throw new AssertionError("requires client lighting check");
    case ECHO_SENSE -> {
      packets.clear();w.playSound(null,q,SoundEvents.ZOMBIE_AMBIENT,SoundSource.HOSTILE,1,1);
      int n=payloads("echo_direction");check(n==(on?1:0),"zombie ambient direction packets="+n);
    }
    case CLARITY -> {
      p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS,500));p.setShiftKeyDown(true);wearTicks(39);
      boolean before=p.hasEffect(MobEffects.BLINDNESS);wearTicks(1);
      check(before&&p.hasEffect(MobEffects.BLINDNESS)!=on,"blind at 39/40 ticks="+before+"/"+p.hasEffect(MobEffects.BLINDNESS));
    }
    case SURVEYOR -> {
      put(q,Blocks.DIAMOND_ORE);put(q.east(2),Blocks.DIAMOND_ORE);put(q.west(2),Blocks.IRON_ORE);
      aim(q);packets.clear();wearTicks(40);int n=payloads("outline");
      check(n==(on?2:0),"2 diamonds and 1 iron -> outlines="+n);
    }
    case SAFE_KEEPING -> {
      var victimItem=new ItemStack(Items.IRON_AXE);p.setItemInHand(MAIN_HAND,victimItem);
      WearablePowers.attacked(new LivingAttackEvent(p,w.damageSources().mobAttack(make(EntityType.ZOMBIE,q)),3));
      p.setItemInHand(MAIN_HAND,ItemStack.EMPTY);var drop=new ItemEntity(w,p.getX(),p.getY(),p.getZ(),victimItem);
      boolean spawned=w.addFreshEntity(drop);int n=p.getInventory().countItem(Items.IRON_AXE);
      check(spawned!=on&&n==(on?1:0),"disarmed axe dropped="+spawned+" inventory="+n);
    }
    case HEAT_SINK -> {
      var pet=make(EntityType.WOLF,here.west(2));pet.tame(p);p.setSecondsOnFire(6);pet.setSecondsOnFire(6);wearTicks(1);
      check(p.isOnFire()!=on&&pet.isOnFire()!=on,"player/pet fire="+p.isOnFire()+"/"+pet.isOnFire());
    }
    case AEGIS -> {
      p.setShiftKeyDown(true);wearTicks(40);var a=hostileArrow();wearTicks(1);
      check((a.getDeltaMovement().y<0)==on,"barrier arrow velocity="+a.getDeltaMovement());
    }
    case SECOND_WIND -> {
      wearTicks(1);p.setHealth(4);wearTicks(1);
      long started=w.getGameTime();
      for(int k=1;k<=8;k++){((net.minecraft.world.level.storage.ServerLevelData)w.getLevelData()).setGameTime(started+k*20);wearTicks(1);}
      check(p.getHealth()==(on?12:4),"after 8s healing HP 4 -> "+p.getHealth());
    }
    case SURE_STRIDE -> {
      put(here.below(),Blocks.SOUL_SAND);p.setDeltaMovement(0,0,-.25);
      p.move(MoverType.SELF,new Vec3(0,0,-.12));
      check(Math.abs(p.getDeltaMovement().z+(on?.25:.1))<.001,"soul sand vz -0.25 -> "+p.getDeltaMovement().z);
    }
    case TRAILBLAZER -> {
      var b=Blocks.SWEET_BERRY_BUSH.defaultBlockState().setValue(SweetBerryBushBlock.AGE,3);
      w.setBlock(here,b,18);p.xOld=p.getX()-.1;Powers.set(p,net.minecraft.server.level.ServerPlayer.class,"f_8921_",0);
      b.entityInside(w,here,p);var v=(Vec3)Powers.read(p,Entity.class,"f_19865_");
      check((v.lengthSqr()==0)==on&&(p.getHealth()==20)==on,"bush stuck vector="+v+" HP="+p.getHealth());
    }
    case SIDESTEP -> {
      WearablePowers.motion(p,1);WearablePowers.motion(p,1);double d=start.distanceTo(p.position());
      check(Math.abs(d-(on?2:0))<.01,"double dodge with cooldown, moved="+d);
    }
    case RESERVE -> {
      var meal=new ItemStack(Items.BREAD);var food=p.getFoodData();food.setFoodLevel(19);
      WearablePowers.eat(new LivingEntityUseItemEvent.Tick(p,meal,1));
      food.setFoodLevel(20);WearablePowers.ate(new LivingEntityUseItemEvent.Finish(p,meal,0,ItemStack.EMPTY));
      food.setFoodLevel(15);wearTicks(1);
      check(food.getFoodLevel()==(on?18:15),"hunger 15 -> "+food.getFoodLevel());
    }
    case HIGH_STEP -> {
      // Dedicated ServerPlayer starts at 1.0 for movement validation. Exercise vanilla client baseline of .6.
      p.setMaxUpStep(.6f);
      double height=p.maxUpStep();p.setShiftKeyDown(true);double crouch=p.maxUpStep();
      p.setShiftKeyDown(false);put(here.north(),Blocks.STONE);p.move(MoverType.SELF,new Vec3(0,0,-.75));
      check((height>=1)==on&&crouch<1&&(p.getY()>start.y+.95)==on,"0.6 base step height="+height+" crouched="+crouch+" ledge climb="+(p.getY()-start.y));
    }
    case SOFT_LANDING -> {
      put(here.below(),Blocks.FARMLAND);
      Blocks.FARMLAND.fallOn(w,w.getBlockState(here.below()),here.below(),p,3);
      check(is(here.below(),Blocks.FARMLAND)==on,"landed on farmland -> "+w.getBlockState(here.below()));
    }
    case ANCHOR -> {
      p.setShiftKeyDown(true);p.onInsideBubbleColumn(false);double first=p.getDeltaMovement().y;
      p.setShiftKeyDown(false);p.onInsideBubbleColumn(false);double second=p.getDeltaMovement().y;
      check((first==0)==on&&second>first,"bubble vy crouch="+first+" released="+second);
    }
    case AIR_STEP -> {
      p.setOnGround(false);p.fallDistance=2;WearablePowers.motion(p,0);double dy=p.getDeltaMovement().y;
      p.setDeltaMovement(Vec3.ZERO);WearablePowers.motion(p,0);
      check((dy>.4)==on&&p.getDeltaMovement().y==0&&p.fallDistance==2,"first/second vy="+dy+"/"+p.getDeltaMovement().y+" fall="+p.fallDistance);
    }
    case BACKTRACK -> {
      wearTicks(1);p.setOnGround(false);p.setPos(p.getX(),w.getMinBuildHeight()-15,p.getZ());wearTicks(1);
      check(p.blockPosition().equals(here)==on,"void -> y="+p.getY()+" safe y="+here.getY());
    }
    case WINDSOCK,AIR_BRAKE,THERMAL,FLARE -> {
      p.setPos(start.add(0,3,0));p.setOnGround(false);p.startFallFlying();p.tickCount=4;p.setDeltaMovement(0,i==WINDSOCK?-.5:-.1,-1);
      if(i==AIR_BRAKE)p.setShiftKeyDown(true);
      if(i==THERMAL)put(here,Blocks.CAMPFIRE);
      if(i==FLARE)put(here.above(3).north(2),Blocks.STONE);
      packets.clear();wearTicks(1);var d=p.getDeltaMovement();
      if(i==WINDSOCK)check((payloads("outline")>0)==on,"glide landing markers="+payloads("outline"));
      else if(i==AIR_BRAKE)check(Math.abs(d.z+(on?.85:1))<.001,"braked glide velocity="+d);
      else check((d.y>.6)==on&&(i!=FLARE||(d.z>-.5)==on),"glide velocity="+d);
    }
    case AIR_GAUGE,AIR_SHARE,DEEP_RENEWAL -> {
      if(i==DEEP_RENEWAL){
        put(here,Blocks.BUBBLE_COLUMN);wearTicks(100);put(here,Blocks.WATER);p.setAirSupply(0);wearTicks(1);
        check(p.getAirSupply()==(on?300:0),"air after 5s bubble charge and depletion="+p.getAirSupply());return;
      }
      var pet=make(EntityType.WOLF,here.west(2));pet.tame(p);
      for(LivingEntity e:List.of(p,pet)){
        put(e.blockPosition(),Blocks.WATER);put(e.blockPosition().above(),Blocks.WATER);
        Powers.set(e,Entity.class,"f_19798_",true);Powers.set(e,Entity.class,"f_19800_",true);
      }
      p.setAirSupply(300);pet.setAirSupply(0);p.tickCount=29;packets.clear();wearTicks(1);
      if(i==AIR_GAUGE)check(messages().contains("Air ")==on,"air bearing="+messages());
      else check(p.getAirSupply()==(on?200:300)&&pet.getAirSupply()==(on?100:0),"player/pet air="+p.getAirSupply()+"/"+pet.getAirSupply());
    }
    default -> throw new AssertionError(id);
   }
 }

 void horse(){
   var h=make(EntityType.HORSE,q);h.tameWithName(p);h.equipSaddle(null);h.equipArmor(p,s);h.setOnGround(true);
   var e=new LivingEvent.LivingTickEvent(h);
   if(i==RECOVERY){
     put(q.below(),Blocks.GRASS_BLOCK);h.setHealth(8);
     for(int n=0;n<200;n++)WearablePowers.horse(e);
     check(h.getHealth()==(on?10:8),"200 ticks on grass, HP 8 -> "+h.getHealth());return;
   }
   if(!p.startRiding(h,true))throw new AssertionError("mount");
   if(i==REINS){
     p.stopRiding();h.setPos(q.getX()+6.5,q.getY(),q.getZ()+.5);h.tickCount=20;WearablePowers.horse(e);
     var target=h.getNavigation().getTargetPos();
     check((target!=null&&target.distSqr(q)<=1)==on,"6 blocks away, return path target="+target+" dismount="+q);
   }else if(i==WATER_STRIDE){
     put(q.below(),Blocks.WATER);h.setOnGround(false);h.setDeltaMovement(0,-.4,0);WearablePowers.horse(e);
     check(h.onGround()==on&&(h.getDeltaMovement().y==0)==on&&is(q.below(),Blocks.WATER),"mounted grounded="+h.onGround()+" vy="+h.getDeltaMovement().y);
   }else{
     p.zza=0;h.onPlayerJump(90);WearablePowers.horse(e);
     float stored=(float)Powers.read(h,AbstractHorse.class,"f_30522_");
     Powers.set(h,AbstractHorse.class,"f_30522_",0f);p.zza=1;WearablePowers.horse(e);
     float release=(float)Powers.read(h,AbstractHorse.class,"f_30522_");
     check(stored==(on?0:1)&&release==(on?1:0),"jump scale stationary/forward="+stored+"/"+release);
   }
 }
}

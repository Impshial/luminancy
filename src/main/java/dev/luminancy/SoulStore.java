package dev.luminancy;

import com.mojang.logging.LogUtils;
import java.io.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.tags.TagKey;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.npc.InventoryCarrier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.*;
import net.minecraftforge.registries.ForgeRegistries;
import static dev.luminancy.SoulVessel.*;

/** One server-wide record per suspended creature, keyed by an unguessable
 * single-use ticket. Copying a Creative stack does not copy its payload. */
final class SoulStore extends SavedData {
  private static final TagKey<EntityType<?>> EXCLUDED=TagKey.create(Registries.ENTITY_TYPE,Luminancy.id("soul_vessel_excluded"));
  private static final int MAX_SAVE=512*1024, MAX_VIEW=16*1024;
  static boolean available(ServerLevel level,ItemStack vessel){
    var tag=vessel.getTagElement(KEY);
    if(tag==null||!tag.hasUUID("Ticket"))return false;
    var store=get(level);
    var record=store.records.get(tag.getUUID("Ticket"));
    if(record==null||!record.hasUUID("UUID"))return false;
    var uuid=record.getUUID("UUID");
    if(store.busy.contains(uuid)||!store.suspended.contains(uuid))return false;
    var type=EntityType.by(record).orElse(null);
    if(type==null||type.is(EXCLUDED)||type.is(TimedSpell.IMMUNE)
        ||type.is(net.minecraftforge.common.Tags.EntityTypes.BOSSES)
        ||type==EntityType.ENDER_DRAGON||type==EntityType.WITHER)return false;
    var view=appearance(vessel);
    if(view.sizeInBytes()>MAX_VIEW)return false;
    for(var k:LOOK)if(!Objects.equals(record.get(k),view.get(k)))return false;
    for(var world:level.getServer().getAllLevels())if(world.getEntity(uuid)!=null)return false;
    return true;
  }
  final Map<UUID,CompoundTag> records=new HashMap<>();
  final Set<UUID> suspended=new HashSet<>(), busy=new HashSet<>();
  long checkpoint;
  static SoulStore get(ServerLevel level){
    return level.getServer().overworld().getDataStorage().computeIfAbsent(SoulStore::read,SoulStore::new,"luminancy_souls");
  }
  // Older stacks also have a ticket, but their View omits custom names.
  // Only send the plain label, never the record or an interactive component.
  static void copyDisplayName(ServerLevel level,ItemStack vessel,CompoundTag view){
    var tag=vessel.getTagElement(KEY);
    if(tag==null||!tag.hasUUID("Ticket"))return;
    var record=get(level).records.get(tag.getUUID("Ticket"));
    if(record==null||!record.contains("CustomName",Tag.TAG_STRING))return;
    try{
      var name=net.minecraft.network.chat.Component.Serializer.fromJson(record.getString("CustomName"));
      if(name!=null)view.putString("DisplayName",name.getString(256));
    }catch(com.google.gson.JsonParseException ignored){
      // A malformed name must not prevent the rest of the display from syncing.
    }
  }
  private static SoulStore read(CompoundTag n){
    var store=new SoulStore();
    store.checkpoint=n.getLong("Checkpoint");
    for(String id:n.getAllKeys()){
      if(id.equals("Checkpoint"))continue;
      var mob=n.getCompound(id);
      store.records.put(UUID.fromString(id),mob);
      if(mob.hasUUID("UUID"))store.suspended.add(mob.getUUID("UUID"));
    }
    return store;
  }
  @Override public CompoundTag save(CompoundTag n){
    n.putLong("Checkpoint",checkpoint);
    records.forEach((key,mob)->n.put(key.toString(),mob));
    return n;
  }
  static boolean eligible(ServerPlayer p,Mob m){
    var id=ForgeRegistries.ENTITY_TYPES.getKey(m.getType());
    return !(m instanceof Wisp) && (!(m instanceof SoulBinding.Display custom)||custom.canCapture()) && id!=null&&!m.getType().is(EXCLUDED)
        &&m.isAlive()&&!m.isRemoved()&&m.isAddedToWorld()&&m.level()==p.level()&&!m.isPassenger()&&!m.isVehicle()
        &&!(m instanceof Afterimage)&&!(m instanceof SpellCompanion)&&!TimedSpell.boss(m)&&!m.isLeashed()
        &&!(m instanceof AbstractVillager v&&v.getTradingPlayer()!=null)
        &&(!(m instanceof OwnableEntity pet)||pet.getOwnerUUID()==null||pet.getOwnerUUID().equals(p.getUUID()));
  }
  // Use visual state only. Never ship the saved brain, inventory, trades,
  // ownership, coordinates or arbitrary capabilities in an item or effect.
  private static final String[] LOOK={
    "id","Age","IsBaby","Baby","Variant","variant","Type","CatType","CollarColor",
    "Color","Sheared","Size","PuffState","Pattern","Strength","RabbitType","VillagerData",
    "Tame","Sitting","Saddle","ChestedHorse","HasLeftHorn","HasRightHorn","IsTame",
    "HasPumpkin","Pumpkin","AngerTime","MainGene","HiddenGene","LeftHanded","NoAI",
    "GlowingEyes","SkeletonType","IsImmuneToZombification","IsChickenJockey","IsBabyZombie"
  };
  static CompoundTag view(Mob m,CompoundTag saved){
    var view=new CompoundTag();
    for(var k:LOOK)if(saved.contains(k))view.put(k,saved.get(k).copy());
    if(m instanceof TamableAnimal pet)view.putBoolean("Tamed",pet.isTame());
    if(m instanceof SoulBinding.Display custom)custom.writeDisplay(view);
    view.putFloat("Health",m.getHealth());view.putFloat("MaxHP",m.getMaxHealth());
    // Use just the equipment's public appearance. Strip storage components
    // even from nested equipment, such as a carried shulker box.
    for(var slot:EquipmentSlot.values()){
      ItemStack stack=m.getItemBySlot(slot);
      if(stack.isEmpty())continue;
      var visible=new ItemStack(stack.getItem());
      if(stack.hasTag())for(var k:List.of("Damage","CustomModelData","Trim","Enchantments","Potion","CustomPotionColor")){
        if(stack.getTag().contains(k))visible.addTagElement(k,stack.getTag().get(k).copy());
      }
      var display=stack.getTagElement("display");
      if(display!=null&&display.contains("color"))
        visible.getOrCreateTagElement("display").putInt("color",display.getInt("color"));
      view.put(slot.getName(),visible.save(new CompoundTag()));
    }
    for(var key:List.of("ArmorItem","SaddleItem","DecorItem")){
      if(saved.contains(key,Tag.TAG_COMPOUND)){
        var gear=ItemStack.of(saved.getCompound(key));
        if(!gear.isEmpty())view.put(key,new ItemStack(gear.getItem()).save(new CompoundTag()));
      }
    }
    return view;
  }
  private static boolean same(Mob mob,CompoundTag data){
    return mob!=null&&mob.isAlive()&&mob.getUUID().equals(data.getUUID("UUID"))
        &&mob.getType()==EntityType.by(data).orElse(null)&&!mob.isVehicle()&&!mob.isPassenger()
        &&Float.compare(mob.getHealth(),data.getFloat("Health"))==0;
  }
  static Mob restore(ServerLevel l,CompoundTag saved,Vec3 where){
    var n=saved.copy();
    ListTag pos=new ListTag(),motion=new ListTag();
    for(double d:new double[]{where.x,where.y,where.z}){
      pos.add(DoubleTag.valueOf(d));motion.add(DoubleTag.valueOf(0));
    }
    n.put("Pos",pos);n.put("Motion",motion);n.putFloat("FallDistance",0);
    for(var k:List.of("SleepingX","SleepingY","SleepingZ","Leash","HurtByTimestamp","FallFlying","PortalCooldown"))n.remove(k);
    if(!(EntityType.create(n,l).orElse(null) instanceof Mob m))return null;
    // Taming (notably Wolf.setTame) can reset attributes and heal the mob
    // after LivingEntity has already read its health.
    if(m instanceof TamableAnimal pet&&pet.isTame()){
      m.getAttributes().load(saved.getList("Attributes",Tag.TAG_COMPOUND));
      m.setHealth(saved.getFloat("Health"));
    }
    if(!same(m,saved)||m instanceof SoulBinding.Display custom&&!custom.canCapture())return null;
    if(saved.contains("LuminancySlots")){
      if(!(m instanceof InventoryCarrier carrier))return null;
      var slots=saved.getList("LuminancySlots",Tag.TAG_COMPOUND);
      var inventory=carrier.getInventory();
      if(slots.size()!=inventory.getContainerSize())return null;
      for(int i=0;i<slots.size();i++){
        var stack=slots.getCompound(i);
        var item=stack.isEmpty()?ItemStack.EMPTY:ItemStack.of(stack);
        if(!stack.isEmpty()&&item.isEmpty())return null;
        inventory.setItem(i,item);
      }
    }
    m.moveTo(where.x,where.y,where.z,m.getYRot(),m.getXRot());
    m.setDeltaMovement(Vec3.ZERO);m.fallDistance=0;
    return m;
  }

  // Exercise the actual save format before removing the live mob. A tag can
  // fit the heap estimate yet contain strings or nesting NBT cannot persist.
  static boolean serializable(CompoundTag data){
    if(data.sizeInBytes()>MAX_SAVE)return false;
    try{
      var bytes=new ByteArrayOutputStream();
      NbtIo.write(data,new DataOutputStream(bytes));
      return bytes.size()<=MAX_SAVE&&data.equals(NbtIo.read(new DataInputStream(new ByteArrayInputStream(bytes.toByteArray()))));
    }catch(IOException invalid){return false;}
  }
  static InteractionResult capture(ServerPlayer p,InteractionHand hand,Mob mob){
    var level=p.serverLevel();
    var original=p.getItemInHand(hand);
    if(!isVessel(original)||isOccupied(original)||!eligible(p,mob))return error(p,"excluded");
    if(!allowed(p,mob.blockPosition())||!p.canReach(mob,1.5))return error(p,"denied");
    int slot=original.getCount()>1?p.getInventory().getFreeSlot():-1;
    if(original.getCount()>1&&slot<0)return error(p,"full");
    var store=get(level);var uuid=mob.getUUID();
    if(store.suspended.contains(uuid)||!store.busy.add(uuid))return error(p,"excluded");
    try{
      var data=new CompoundTag();
      if(!mob.save(data)||!data.hasUUID("UUID")||data.contains("Passengers")||data.contains("Leash")
          ||data.contains("LuminancySlots"))return error(p,"unsafe");
      // A released Nest uses the new ceiling, never its former natural spawn claim.
      if(mob instanceof Nest)data.remove("Ceiling");
      // SimpleContainer.createTag omits empty slots and addItem merges stacks
      // on load. Preserve their positions as well as the mob's native save.
      if(mob instanceof InventoryCarrier carrier){
        var slots=new ListTag();
        var inventory=carrier.getInventory();
        for(int i=0;i<inventory.getContainerSize();i++){
          var item=inventory.getItem(i);
          slots.add(item.isEmpty()?new CompoundTag():item.save(new CompoundTag()));
        }
        data.put("LuminancySlots",slots);
      }
      if(!serializable(data))return error(p,"unsafe");
      var test=restore(level,data,mob.position());
      if(test==null||test.getMaxHealth()!=mob.getMaxHealth())return error(p,"unsafe");
      var visible=view(mob,data);
      if(visible.sizeInBytes()>MAX_VIEW||!serializable(visible))return error(p,"unsafe");
      var full=original.copyWithCount(1);
      var ticket=UUID.randomUUID();
      var tag=full.getOrCreateTagElement(KEY);
      tag.putUUID("Ticket",ticket);tag.put("View",visible);
      if(full.serializeNBT().sizeInBytes()>32768||!eligible(p,mob)||p.getItemInHand(hand)!=original||isOccupied(original)
          ||(slot>=0&&!p.getInventory().getItem(slot).isEmpty()))return error(p,"unsafe");

      store.records.put(ticket,data);store.suspended.add(uuid);store.setDirty();
      mob.discard();
      if(slot<0)p.setItemInHand(hand,full);
      else{original.shrink(1);p.getInventory().setItem(slot,full);}
      p.getInventory().setChanged();p.containerMenu.broadcastChanges();
      effect(level,mob,visible,p,hand,null,false);
      return InteractionResult.CONSUME;
    }catch(RuntimeException ex){
      LogUtils.getLogger().warn("Could not store creature {}",uuid,ex);
      return error(p,"unsafe");
    }finally{store.busy.remove(uuid);}
  }
  static InteractionResult release(ServerLevel level,BlockPos pos,ItemStack vessel,ServerPlayer player,
                                    InteractionHand hand,SoulCradle.Seat seat){
    var tag=vessel.getTagElement(KEY);
    if(!isOccupied(vessel)||vessel.getCount()!=1||tag==null||!tag.hasUUID("Ticket"))return error(player,"missing");
    var store=get(level);
    var ticket=tag.getUUID("Ticket");
    var data=store.records.get(ticket);
    if(data==null||!data.hasUUID("UUID"))return error(player,"missing");
    var uuid=data.getUUID("UUID");
    if(SoulBinding.reserved(store,ticket)||!store.busy.add(uuid))return error(player,"duplicate");
    try{
      for(var world:level.getServer().getAllLevels())if(world.getEntity(uuid)!=null)return error(player,"duplicate");
      if(!level.hasChunkAt(pos)||level.isOutsideBuildHeight(pos)||!level.getWorldBorder().isWithinBounds(pos))
        return error(player,"blocked");
      var mob=restore(level,data,Vec3.atBottomCenterOf(pos));
      if(mob==null)return error(player,"missing");
      if(mob instanceof Nest)mob.setPos(pos.getX()+.5,pos.getY()+1-mob.getBbHeight(),pos.getZ()+.5);
      var box=Wildlife.placementBox(mob);
      if(!Double.isFinite(box.getSize())||box.getSize()>32||box.minY<level.getMinBuildHeight()||box.maxY>level.getMaxBuildHeight()
          ||!level.hasChunksAt(BlockPos.containing(box.minX,box.minY,box.minZ),BlockPos.containing(box.maxX,box.maxY,box.maxZ)))
        return error(player,"blocked");
      var inner=box.deflate(1e-6);
      for(var q:BlockPos.betweenClosed(BlockPos.containing(inner.minX,inner.minY,inner.minZ),
          BlockPos.containing(inner.maxX,inner.maxY,inner.maxZ))){
        if(!level.getWorldBorder().isWithinBounds(q))return error(player,"blocked");
        if(player!=null?!allowed(player,q):seat==null||!seat.permitted(level,q))return error(player,"denied");
      }
      if(!Wildlife.suitable(level,mob,box)||!level.noCollision(mob,box)||!level.isUnobstructed(mob)
          ||!level.getEntities(mob,box,e->e instanceof LivingEntity&&!e.isSpectator()).isEmpty())return error(player,"blocked");
      var visible=view(mob,data);
      if(visible.sizeInBytes()>MAX_VIEW)return error(player,"unsafe");
      if((seat==null?(player==null||player.getItemInHand(hand)!=vessel):seat.isRemoved()||seat.vessel()!=vessel))
        return error(player,"missing");
      if(!level.addFreshEntity(mob))return error(player,"failed");
      store.records.remove(ticket);store.suspended.remove(uuid);store.setDirty();
      vessel.removeTagKey(KEY);
      if(seat!=null)seat.changed();
      else{player.getInventory().setChanged();player.containerMenu.broadcastChanges();}
      effect(level,mob,visible,player,hand,seat,true);
      return InteractionResult.CONSUME;
    }catch(RuntimeException ex){
      LogUtils.getLogger().warn("Could not release creature {}",uuid,ex);
      return error(player,"failed");
    }finally{store.busy.remove(uuid);}
  }
  static void effect(ServerLevel level,Mob mob,CompoundTag view,ServerPlayer p,InteractionHand hand,
                             SoulCradle.Seat seat,boolean release){
    var n=new CompoundTag();
    n.put("View",view);n.putBoolean("Release",release);n.putInt("Entity",mob.getId());
    n.putDouble("X",mob.getX());n.putDouble("Y",mob.getY());n.putDouble("Z",mob.getZ());
    n.putFloat("Yaw",mob.getYRot());n.putFloat("Height",mob.getBbHeight());
    if(seat!=null)n.putLong("Seat",seat.getBlockPos().asLong());
    else{n.putInt("Player",p.getId());n.putBoolean("Offhand",hand==InteractionHand.OFF_HAND);}
    try{
      level.playSound(null,mob.getX(),mob.getY(),mob.getZ(),SpectraEquipment.BINDER_WHOOSH.get(),
          net.minecraft.sounds.SoundSource.PLAYERS,1f,1f);
      LuminaNetwork.tracking(level,mob.blockPosition(),"soul_fx",n);
    }
    catch(RuntimeException ex){LogUtils.getLogger().warn("Soul transfer animation unavailable",ex);}
  }
}

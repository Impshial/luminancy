package dev.luminancy;

import java.util.*;
import java.util.function.Consumer;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID)
public final class SampleJar extends Item {
  static final int YIELD=250;
  private static final String KEY="CaptiveWisp";
  SampleJar(){super(new Properties().stacksTo(16));}
  static boolean occupied(ItemStack s){return s.getItem() instanceof SampleJar&&s.getTag()!=null&&s.getTag().contains(KEY);}
  @Override public int getMaxStackSize(ItemStack s){return occupied(s)?1:16;}
  public static Optics.Color color(ItemStack s){
    if(!occupied(s)||s.getCount()!=1)return null;
    var n=s.getTagElement(KEY);
    if(n==null||!n.hasUUID("Ticket"))return null;
    String name=n.getString("Color");
    var c=Optics.Color.stored(name);
    return c!=null&&c.id().equals(name)?c:null;
  }
  static ItemStack empty(ItemStack s){var jar=s.copyWithCount(1);jar.removeTagKey(KEY);return jar;}
  @Override public void appendHoverText(ItemStack s,Level level,List<Component> lines,TooltipFlag flag){
    var c=color(s);
    if(c!=null)lines.add(Component.translatable("jar.luminancy.contents",c.spectrumName(),YIELD).withStyle(st->st.withColor(c.rgb)));
  }
  @Override public void initializeClient(Consumer<IClientItemExtensions> out){
    out.accept(new dev.luminancy.client.JarRenderer.Extension());
  }

  // The item carries only the display color and a one-use reference. Creative copies
  // cannot release or extract a second Wisp, even in another dimension.
  static final class Captives extends SavedData {
    final CompoundTag records;
    Captives(CompoundTag n){records=n;}
    @Override public CompoundTag save(CompoundTag n){return n.merge(records);}
  }
  private static Captives store(ServerLevel l){
    return l.getServer().overworld().getDataStorage().computeIfAbsent(Captives::new,()->new Captives(new CompoundTag()),"luminancy_wisps");
  }
  private static String ticket(ItemStack stack){return stack.getTagElement(KEY).getUUID("Ticket").toString();}
  static boolean valid(ServerLevel l,ItemStack s){
    var c=color(s);
    if(c==null)return false;
    var record=store(l).records.getCompound(ticket(s));
    return record.hasUUID("UUID")&&c.id().equals(record.getString("Color"));
  }
  static void consume(ServerLevel l,ItemStack s){
    var data=store(l);data.records.remove(ticket(s));data.setDirty();
  }

  @SubscribeEvent(priority=EventPriority.LOW)
  public static void specific(PlayerInteractEvent.EntityInteractSpecific e){capture(e,e.getTarget());}
  @SubscribeEvent(priority=EventPriority.LOW)
  public static void general(PlayerInteractEvent.EntityInteract e){capture(e,e.getTarget());}
  private static void capture(PlayerInteractEvent event,Entity target){
    if(!(target instanceof Wisp w))return;
    var player=event.getEntity();
    var hand=event.getHand();
    if(!(player.getItemInHand(hand).getItem() instanceof SampleJar))hand=InteractionHand.OFF_HAND;
    var held=player.getItemInHand(hand);
    if(!(held.getItem() instanceof SampleJar))return;
    event.setCanceled(true);
    event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
    if(player instanceof ServerPlayer p)fill(p,hand,w);
  }
  static boolean fill(ServerPlayer p,InteractionHand hand,Wisp w){
    var s=p.getItemInHand(hand);
    if(!(s.getItem() instanceof SampleJar)||occupied(s)||!w.isAlive()||!w.isAddedToWorld()||p.level()!=w.level()
        ||w.isPassenger()||w.isVehicle()||w.isLeashed()||!SoulVessel.allowed(p,w.blockPosition())||!p.canReach(w,1.5))return false;
    int slot=p.getInventory().getFreeSlot();
    if(s.getCount()>1&&slot<0){SoulVessel.error(p,"full");return false;}
    var record=new CompoundTag();
    record.putUUID("UUID",w.getUUID());record.putString("Color",w.color().id());
    if(w.hasCustomName())record.putString("Name",Component.Serializer.toJson(w.getCustomName()));
    record.putBoolean("Visible",w.isCustomNameVisible());
    var id=UUID.randomUUID();
    var filled=s.copyWithCount(1);
    var tag=filled.getOrCreateTagElement(KEY);
    tag.putString("Color",w.color().id());tag.putUUID("Ticket",id);
    var data=store(p.serverLevel());data.records.put(id.toString(),record);data.setDirty();
    w.discard();
    if(s.getCount()==1)p.setItemInHand(hand,filled);
    else{s.shrink(1);p.getInventory().setItem(slot,filled);}
    p.getInventory().setChanged();p.containerMenu.broadcastChanges();
    animate(p,hand,w,false);
    return true;
  }
  private static void animate(ServerPlayer p,InteractionHand hand,Wisp w,boolean release){
    var view=new CompoundTag();view.putString("id","luminancy:wisp");view.putInt("Color",w.color().ordinal());
    SoulStore.effect(p.serverLevel(),w,view,p,hand,null,release);
  }
  @Override public InteractionResult onItemUseFirst(ItemStack s,UseOnContext ctx){
    if(!occupied(s))return InteractionResult.PASS;
    var l=ctx.getLevel();var q=ctx.getClickedPos();
    if(l.getBlockState(q).is(Optics.PLATFORM.get()))return InteractionResult.PASS;
    if(!(ctx.getPlayer() instanceof ServerPlayer p))return InteractionResult.SUCCESS;
    var dest=q.relative(ctx.getClickedFace());
    var level=p.serverLevel();
    if(!p.canReach(q,0)||!SoulVessel.allowed(p,q)||!level.hasChunkAt(dest)||!SoulVessel.allowed(p,dest)
        ||!p.mayUseItemAt(dest,ctx.getClickedFace(),s)||!valid(level,s))return InteractionResult.FAIL;
    var w=Wildlife.WISP.get().create(level);
    var rec=store(level).records.getCompound(ticket(s));
    w.setUUID(rec.getUUID("UUID"));w.color(color(s));w.setPersistenceRequired();
    if(rec.contains("Name"))w.setCustomName(Component.Serializer.fromJson(rec.getString("Name")));
    w.setCustomNameVisible(rec.getBoolean("Visible"));
    w.setPos(Vec3.atCenterOf(dest));
    var b=w.getBoundingBox();
    if(!Wildlife.loaded(level,b)||!level.noCollision(w,b)||level.containsAnyLiquid(b)
        ||!level.getEntitiesOfClass(LivingEntity.class,b).isEmpty())return InteractionResult.FAIL;
    for(var world:level.getServer().getAllLevels())if(world.getEntity(w.getUUID())!=null)return InteractionResult.FAIL;
    if(p.getItemInHand(ctx.getHand())!=s)return InteractionResult.FAIL;
    consume(level,s);
    if(!level.addFreshEntity(w)){
      store(level).records.put(ticket(s),rec);return InteractionResult.FAIL;
    }
    s.removeTagKey(KEY);p.getInventory().setChanged();p.containerMenu.broadcastChanges();
    animate(p,ctx.getHand(),w,true);
    return InteractionResult.CONSUME;
  }
}

package dev.luminancy;

import java.math.BigDecimal;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;

/** Public, side-neutral item queries. The mob itself is only held by SoulStore. */
@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID)
public final class SoulVessel extends Item {
  static final String KEY="LuminancySoul";
  SoulVessel(){super(new Properties().stacksTo(16));}
  public static boolean isVessel(ItemStack stack){return stack.getItem() instanceof SoulVessel;}
  /** Read-only server check for an available capture. Never exposes the stored entity. */
  public static boolean liveCapture(ServerLevel level,ItemStack stack){
    return level.getServer().isSameThread() && stack.getCount()==1 && isOccupied(stack)
        && SoulStore.available(level,stack);
  }
  public static boolean isOccupied(ItemStack stack){
    return isVessel(stack)&&stack.getTag()!=null&&stack.getTag().contains(KEY);
  }
  public static CompoundTag appearance(ItemStack stack){
    if(!isOccupied(stack))return new CompoundTag();
    return stack.getTagElement(KEY)==null?new CompoundTag():stack.getTagElement(KEY).getCompound("View");
  }
  @Override public int getMaxStackSize(ItemStack stack){return isOccupied(stack)?1:16;}
  private static String hp(float value){
    return Float.isFinite(value)?new BigDecimal(Float.toString(value)).stripTrailingZeros().toPlainString():"?";
  }
  @Override public void appendHoverText(ItemStack stack,Level level,List<Component> lines,TooltipFlag flag){
    if(!isOccupied(stack)){
      lines.add(Component.translatable("soul.luminancy.empty"));
      return;
    }
    var view=appearance(stack);
    var type=EntityType.byString(view.getString("id")).map(EntityType::getDescription).orElse(Component.literal("?"));
    lines.add(Component.translatable("soul.luminancy.occupied"));
    lines.add(Component.translatable("soul.luminancy.creature",type));
    lines.add(Component.translatable("soul.luminancy.health",hp(view.getFloat("Health")),hp(view.getFloat("MaxHP"))));
  }
  @Override public void initializeClient(Consumer<IClientItemExtensions> out){
    out.accept(new dev.luminancy.client.SoulVesselRenderer.Extension());
  }

  static InteractionResult error(Player p,String key){
    if(p!=null)p.displayClientMessage(Component.translatable("soul.luminancy."+key),true);
    return InteractionResult.FAIL;
  }
  static boolean allowed(ServerPlayer p,BlockPos pos){
    return p.isAlive()&&!p.isSpectator()&&p.mayBuild()&&p.serverLevel().mayInteract(p,pos)
        &&LuminaHooks.get().canProcess(p.serverLevel(),pos,p.getUUID());
  }
  @SubscribeEvent(priority=EventPriority.LOWEST)
  public static void specific(PlayerInteractEvent.EntityInteractSpecific e){interact(e,e.getTarget());}
  @SubscribeEvent(priority=EventPriority.LOWEST)
  public static void general(PlayerInteractEvent.EntityInteract e){interact(e,e.getTarget());}

  // Route sneaking and ordinary clicks through the same block action. Don't
  // let a denied Cradle click fall through to release on the adjacent face.
  @SubscribeEvent(priority=EventPriority.LOWEST)
  public static void cradle(PlayerInteractEvent.RightClickBlock e){
    if(!e.getItemStack().isEmpty()&&!isVessel(e.getItemStack()))return;
    if(!e.getLevel().getBlockState(e.getPos()).is(Luminancy.SOUL_CRADLE.get()))return;
    if(e.getUseBlock()==Event.Result.DENY||e.getUseItem()==Event.Result.DENY){
      e.setCanceled(true);
      e.setCancellationResult(InteractionResult.FAIL);
      return;
    }
    e.setUseItem(Event.Result.DENY);
    e.setUseBlock(Event.Result.ALLOW);
  }

  private static void interact(PlayerInteractEvent e,Entity target){
    if(!(target instanceof LivingEntity||target instanceof StoneFigure))return;
    var p=e.getEntity();
    var hand=e.getHand();
    // Vanilla tries the main hand first, even with nothing in it. Intercept
    // before the mob can open a trading screen or mount its passenger.
    if(!isVessel(p.getItemInHand(hand))&&hand==InteractionHand.MAIN_HAND&&isVessel(p.getOffhandItem()))
      hand=InteractionHand.OFF_HAND;
    var held=p.getItemInHand(hand);
    if(!isVessel(held)||isOccupied(held)||p.isSpectator())return;
    e.setCanceled(true);
    // Consume even a rejected click, so vanilla cannot run its second handler.
    e.setCancellationResult(InteractionResult.sidedSuccess(e.getLevel().isClientSide));
    if(p instanceof ServerPlayer player){
      if(target instanceof Mob mob)SoulStore.capture(player,hand,mob);
      else error(player,"excluded");
    }
  }

  @Override public InteractionResult onItemUseFirst(ItemStack stack,UseOnContext ctx){
    var p=ctx.getPlayer();
    if(p==null||!isVessel(stack))return InteractionResult.PASS;
    var q=ctx.getClickedPos();
    if(ctx.getLevel().getBlockState(q).is(Luminancy.SOUL_CRADLE.get()))
      return SoulCradle.interact(ctx.getLevel(),q,p,ctx.getHand());
    if(!isOccupied(stack))return InteractionResult.PASS;
    if(!(p instanceof ServerPlayer server))return InteractionResult.SUCCESS;
    var dest=q.relative(ctx.getClickedFace());
    if(!allowed(server,q)||!server.canReach(q,0)||!server.mayUseItemAt(dest,ctx.getClickedFace(),stack))
      return error(server,"denied");
    return SoulStore.release(server.serverLevel(),dest,stack,server,ctx.getHand(),null);
  }
}

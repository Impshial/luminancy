package dev.luminancy;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** The menu has no inventory slots. Clients can request a choice only. */
public final class AltarMenu extends AbstractContainerMenu {
  private final Level level;
  private final BlockPos pos;
  private final RitualEntity original;
  private final ItemStack target;
  public final long session;

  public AltarMenu(int id,Inventory inventory,FriendlyByteBuf buf){
    this(id,inventory,buf.readBlockPos(),buf.readLong());
  }
  AltarMenu(int id,Inventory inventory,BlockPos pos,long session){
    super(Industry.ALTAR_MENU.get(),id);
    this.pos=pos;this.session=session;level=inventory.player.level();
    original=altar();target=original==null?ItemStack.EMPTY:original.stack();
  }
  public RitualEntity altar(){
    return level.hasChunkAt(pos) && level.getBlockEntity(pos) instanceof RitualEntity be && !be.pylon()?be:null;
  }
  @Override public boolean stillValid(Player p){
    return level==p.level() && p.isAlive() && original!=null && altar()==original && (level.isClientSide ||
        p instanceof ServerPlayer player && target==original.stack() && !original.locked() && RitualAreas.mayUse(player,pos));
  }
  void select(ServerPlayer player,long token,long revision,int row){
    if(player.containerMenu!=this || token!=session || row<0 || row>=Imbuement.LEARNED.size()
        || !stillValid(player) || revision!=original.revision() || !Imbuement.valid(target))return;
    var choice=Imbuement.LEARNED.get(row);
    if(!choice.applies(target))return;
    if(choice.installed(target)){RitualAreas.message(player,"duplicate");return;}
    if(!Rank.altar(original.getBlockState()).meets(Rank.required(choice))){
      RitualAreas.requireRank(player,Rank.required(choice),"altar");return;
    }
    var areas=RitualAreas.get(player.serverLevel());
    if(!areas.formed(player.serverLevel(),pos.below())){RitualAreas.message(player,"incomplete");return;}
    original.select(choice);
    GuideProgress.mark(player,"choose");
  }
  @Override public ItemStack quickMoveStack(Player player,int slot){return ItemStack.EMPTY;}
}

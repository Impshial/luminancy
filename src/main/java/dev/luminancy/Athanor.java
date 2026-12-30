package dev.luminancy;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.*;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.*;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import net.minecraftforge.items.*;

public final class Athanor extends BlockEntity implements MenuProvider {
  public static final int MB=4000, SU=1000;
  private SpectraContents spectra=SpectraContents.EMPTY;
  private ResourceLocation recipe;
  private int progress,duration;
  private Optics.Color flame;
  private boolean changed=true;
  private AthanorRecipe active;
  private int[] costs;
  final FluidTank tank=new FluidTank(MB,f->f.getFluid().isSame(Luminall.SOURCE.get())){
    @Override public FluidStack drain(int n,FluidAction a){return FluidStack.EMPTY;}
    @Override public FluidStack drain(FluidStack f,FluidAction a){return FluidStack.EMPTY;}
    @Override protected void onContentsChanged(){mark();}
  };
  final ItemStackHandler items=new ItemStackHandler(7){
    @Override public boolean isItemValid(int slot,ItemStack stack){
      return slot>=0&&slot<6&&level!=null&&accepts(level,stack);
    }
    @Override protected void onContentsChanged(int i){mark();}
  };
  static boolean accepts(Level w,ItemStack stack){
    for(var r:w.getRecipeManager().getAllRecipesFor(Industry.TYPE.get()))if(r.accepts(stack))return true;
    return false;
  }
  private final IItemHandler automation=new IItemHandler(){
    public int getSlots(){return 7;}
    public int getSlotLimit(int i){return items.getSlotLimit(i);}
    public boolean isItemValid(int i,ItemStack s){return items.isItemValid(i,s);}
    public ItemStack getStackInSlot(int i){return items.getStackInSlot(i).copy();}
    public ItemStack insertItem(int i,ItemStack s,boolean simulate){
      return isRemoved()||!isItemValid(i,s)?s:items.insertItem(i,s,simulate);
    }
    public ItemStack extractItem(int i,int n,boolean simulate){
      return !isRemoved()&&i==6&&n>0?items.extractItem(i,n,simulate):ItemStack.EMPTY;
    }
  };
  private LazyOptional<IItemHandler> inventory=LazyOptional.of(()->automation);
  private LazyOptional<IFluidHandler> fluid=LazyOptional.of(()->tank);
  public Athanor(BlockPos p,BlockState s){super(Industry.FURNACE.get(),p,s);}
  @Override public <T> LazyOptional<T> getCapability(Capability<T> cap,Direction side){
    if(cap==ForgeCapabilities.ITEM_HANDLER)return inventory.cast();
    if(cap==ForgeCapabilities.FLUID_HANDLER)return fluid.cast();
    return super.getCapability(cap,side);
  }
  @Override public void invalidateCaps(){super.invalidateCaps();inventory.invalidate();fluid.invalidate();}
  @Override public void reviveCaps(){super.reviveCaps();inventory=LazyOptional.of(()->automation);fluid=LazyOptional.of(()->tank);}
  void mark(){changed=true;setChanged();}
  String workStatus(){
    if(active!=null)return "Working "+progress+" / "+duration+" ticks";
    AthanorRecipe match=null;
    for(var candidate:level.getRecipeManager().getAllRecipesFor(Industry.TYPE.get())){
      if(candidate.plan(items::getStackInSlot)==null)continue;
      if(match==null)match=candidate;
      if(candidate.color==spectra.color()){match=candidate;break;}
    }
    if(match!=null){
      var r=match;
      if(tank.getFluidAmount()<r.fluid)return "Insufficient Luminall";
      if(spectra.color()!=r.color || spectra.units()<r.units)return "Needs "+r.units+" SU "+r.color.spectrumName().getString();
      if(!fits(r))return "Output blocked";
      return "Ready";
    }
    return "No matching ingredients";
  }
  public SpectraContents contents(){return spectra;}
  void setContents(SpectraContents value){spectra=value;mark();}
  public Optics.Color flame(){return flame;}
  private boolean fits(AthanorRecipe r){
    var out=items.getStackInSlot(6);
    return tank.getFluidAmount()>=r.fluid&&spectra.color()==r.color&&spectra.units()>=r.units
        &&(out.isEmpty()||ItemStack.isSameItemSameTags(out,r.result)&&out.getCount()<=out.getMaxStackSize()-r.result.getCount());
  }
  private boolean select(AthanorRecipe r){
    if(!fits(r))return false;
    int[] plan=r.plan(items::getStackInSlot);
    if(plan==null)return false;
    active=r;costs=plan;
    if(!r.id.equals(recipe))progress=0;
    recipe=r.id;duration=r.ticks;
    return true;
  }
  private void refresh(){
    changed=false;active=null;
    var recipes=level.getRecipeManager().getAllRecipesFor(Industry.TYPE.get());
    for(var r:recipes)if(r.id.equals(recipe)&&select(r))return;
    for(var r:recipes)if(select(r))return;
    progress=duration=0;recipe=null;
  }
  private void setFlame(Optics.Color c){
    if(flame==c)return;
    flame=c;setChanged();
    level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),2);
  }
  static void tick(Level w,BlockPos pos,BlockState state,Athanor a){
    // Recheck periodically for data-pack reloads, including while idle.
    if(a.changed || (w.getGameTime()+pos.asLong())%20==0) a.refresh();
    if(a.active==null){a.setFlame(null);return;}
    var r=a.active;
    a.setFlame(r.color);
    a.setChanged();
    if(++a.progress<r.ticks)return;
    var current=w.getRecipeManager().byKey(r.id).orElse(null);
    if(current!=r||!a.select(r)){a.progress=0;a.changed=true;return;}
    int bottles=0;
    for(int i=0;i<6;i++)if(a.costs[i]>0){
      var used=a.items.extractItem(i,a.costs[i],false);
      if(used.getItem() instanceof PotionItem)bottles+=used.getCount();
    }
    var out=a.items.getStackInSlot(6);
    a.items.setStackInSlot(6,r.result.copyWithCount(out.getCount()+r.result.getCount()));
    a.tank.setFluid(new FluidStack(a.tank.getFluid(),a.tank.getFluidAmount()-r.fluid));
    a.setContents(new SpectraContents(r.color,a.spectra.units()-r.units));
    // Eject only after committing a batch. Never occupy an input or the output-only port.
    if(bottles>0)net.minecraft.world.Containers.dropItemStack(w,pos.getX()+.5,pos.getY()+1.05,pos.getZ()+.5,
        new ItemStack(Items.GLASS_BOTTLE,bottles));
    a.progress=0;a.refresh();a.setFlame(a.active==null?null:a.active.color);
    w.playSound(null,pos,SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.BLOCKS,.42f,1.3f);
  }
  private void sound(){
    if(level!=null && level.isClientSide && flame!=null)
      net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT,
          ()->()->dev.luminancy.client.AthanorSound.update(this));
  }
  @Override public void onLoad(){super.onLoad();sound();}
  @Override public void load(CompoundTag n){
    super.load(n);
    flame=Optics.Color.stored(n.getString("Flame"));sound();
    if(n.contains("Items"))items.deserializeNBT(n.getCompound("Items"));
    tank.readFromNBT(n.getCompound("Tank"));spectra=SpectraContents.read(n);
    recipe=ResourceLocation.tryParse(n.getString("Recipe"));progress=Math.max(0,n.getInt("Progress"));changed=true;
  }
  @Override protected void saveAdditional(CompoundTag n){
    super.saveAdditional(n);n.put("Items",items.serializeNBT());n.put("Tank",tank.writeToNBT(new CompoundTag()));
    spectra.write(n);
    if(recipe!=null){n.putString("Recipe",recipe.toString());n.putInt("Progress",progress);}
  }
  @Override public CompoundTag getUpdateTag(){
    var n=saveWithoutMetadata();n.putString("Flame",flame==null?"":flame.name());return n;
  }
  @Override public ClientboundBlockEntityDataPacket getUpdatePacket(){return ClientboundBlockEntityDataPacket.create(this);}
  @Override public Component getDisplayName(){return getBlockState().getBlock().getName();}
  @Override public AthanorMenu createMenu(int id,Inventory inv,Player player){
    return new AthanorMenu(id,inv,this,items,new ContainerData(){
      public int getCount(){return 5;}
      public void set(int i,int n){}
      public int get(int i){return switch(i){
        case 0->tank.getFluidAmount();case 1->spectra.units();case 2->spectra.color()==null?0:spectra.color().ordinal();
        case 3->progress;default->duration;
      };}
    });
  }
}

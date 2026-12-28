package dev.luminancy;

import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.*;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.templates.FluidTank;

public final class ArtisanBench extends BlockEntity implements MenuProvider {
  public static final int CAPACITY=1000;
  // The tank and vial are shared. Each player's nine working slots live in their own menu.
  final SimpleContainer vial=new SimpleContainer(1){
    @Override public int getMaxStackSize(){return 1;}
    @Override public void setChanged(){super.setChanged();ArtisanBench.this.setChanged();}
  };
  final FluidTank tank=new FluidTank(CAPACITY,f->f.getFluid().isSame(Luminall.SOURCE.get())){
    @Override public FluidStack drain(int n,FluidAction action){return FluidStack.EMPTY;}
    @Override public FluidStack drain(FluidStack f,FluidAction action){return FluidStack.EMPTY;}
    @Override protected void onContentsChanged(){setChanged();}
  };
  private LazyOptional<IFluidHandler> port=LazyOptional.of(()->tank);
  public ArtisanBench(BlockPos p,BlockState s){super(Industry.BENCH.get(),p,s);}
  @Override public <T> LazyOptional<T> getCapability(Capability<T> cap,Direction side){
    if(cap!=ForgeCapabilities.FLUID_HANDLER)return super.getCapability(cap,side);
    if(getBlockState().getValue(WorkshopBlock.TOP))
      return level!=null && level.getBlockEntity(worldPosition.below()) instanceof ArtisanBench base
          && !base.getBlockState().getValue(WorkshopBlock.TOP)?base.getCapability(cap,side):LazyOptional.empty();
    return port.cast();
  }
  @Override public void onLoad(){
    super.onLoad();
    WorkshopBlock.checkClearance(level,worldPosition,getBlockState());
  }
  @Override public void invalidateCaps(){super.invalidateCaps();port.invalidate();}
  @Override public void reviveCaps(){super.reviveCaps();port=LazyOptional.of(()->tank);}
  public boolean ready(ArtisanRecipe r){
    var stack=vial.getItem(0);
    var stored=SpectraContents.of(stack);
    return stack.is(SpectraEquipment.VIAL.get()) && stack.getCount()==1 && stored.color()==r.color()
        && stored.units()>=r.units() && tank.getFluidAmount()>=r.fluid();
  }
  void pay(ArtisanRecipe r){
    var stack=vial.getItem(0).copy();
    new SpectraContents(r.color(),SpectraContents.of(stack).units()-r.units()).set(stack);
    vial.setItem(0,stack);
    tank.setFluid(new FluidStack(tank.getFluid(),tank.getFluidAmount()-r.fluid()));
    setChanged();
  }
  @Override public void load(CompoundTag n){
    super.load(n);
    tank.readFromNBT(n.getCompound("Tank"));
    vial.setItem(0,ItemStack.of(n.getCompound("Vial")));
  }
  @Override protected void saveAdditional(CompoundTag n){
    super.saveAdditional(n);
    n.put("Tank",tank.writeToNBT(new CompoundTag()));
    if(!vial.isEmpty())n.put("Vial",vial.getItem(0).save(new CompoundTag()));
  }
  @Override public Component getDisplayName(){return getBlockState().getBlock().getName();}
  @Override public ArtisanMenu createMenu(int id,Inventory inv,Player p){return new ArtisanMenu(id,inv,this);}
}

package dev.luminancy;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.*;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.registries.ForgeRegistries;

import static dev.luminancy.TestingCommands.*;

final class CommandTanks {
  private CommandTanks(){}

  private static Set<ResourceLocation> fluids(){
    var ids=new TreeSet<>(ForgeRegistries.FLUIDS.getKeys());
    ids.remove(ForgeRegistries.FLUIDS.getKey(Fluids.EMPTY));
    return ids;
  }

  static CompletableFuture<Suggestions> suggest(boolean spectra,SuggestionsBuilder b){
    var choices=new Choices(b);
    if(spectra){
      for(var c:LibrumCatalog.COLORS)choices.mod(c.id(),c.spectrumName());
    }else{
      for(var id:fluids()){
        var stack=new FluidStack(ForgeRegistries.FLUIDS.getValue(id),1);
        choices.registry(id,stack.getDisplayName());
      }
    }
    return choices.result();
  }

  private static void access(ServerPlayer p,BlockPos pos,boolean write)throws CommandSyntaxException{
    var level=p.serverLevel();
    var rules=LuminaHooks.get();
    if(!level.hasChunkAt(pos) || !level.getWorldBorder().isWithinBounds(pos)
        || !level.mayInteract(p,pos) || !rules.canProcess(level,pos,p.getUUID())
        || write && (!p.mayBuild() || !rules.canDraw(level,pos,p.getUUID())))
      throw error("No access to the loaded block at "+pos.toShortString()+".");
  }

  static BlockEntity target(ServerPlayer p,boolean write)throws CommandSyntaxException{
    double reach=p.getBlockReach();
    var from=p.getEyePosition();
    var to=from.add(p.getLookAngle().scale(reach));
    var level=p.serverLevel();
    // Do not let a ray through a chunk boundary load terrain.
    if(!BlockGetter.traverseBlocks(from,to,level,(w,pos)->w.hasChunkAt(pos)?null:Boolean.FALSE,w->Boolean.TRUE))
      throw error("The target is outside loaded chunks.");
    if(!(p.pick(reach,1,false) instanceof BlockHitResult hit) || hit.getType()!=HitResult.Type.BLOCK)return null;
    var pos=hit.getBlockPos();
    if(!p.canReach(pos,0))return null;
    access(p,pos,write);
    var state=level.getBlockState(pos);
    if(!write && state.getBlock() instanceof WorkshopBlock && WorkshopBlock.proxy(state)){
      pos=WorkshopBlock.owner(pos,state);
      access(p,pos,false);
      if(!level.getBlockState(pos).is(state.getBlock()))return null;
    }
    return level.getBlockEntity(pos);
  }

  static List<TankCell> checkedGroup(ServerPlayer p,TankCell cell,boolean write)throws CommandSyntaxException{
    var members=cell.members();
    for(var other:members){
      var pos=other.getBlockPos();
      access(p,pos,write);
      if(other.isRemoved() || p.level().getBlockEntity(pos)!=other)throw error("Tank connections changed. Try again.");
    }
    return members;
  }

  static String title(Object value){
    if(value instanceof Optics.Color c)return c.spectrumName().getString();
    if(value instanceof FluidStack f)return f.getDisplayName().getString();
    return "Empty";
  }

  static int assign(ServerPlayer p,boolean spectra,String name,long amount)throws CommandSyntaxException{
    var target=target(p,true);
    if(!(target instanceof TankCell tank) || !tank.ordinary() || (tank instanceof SpectraTank)!=spectra)
      throw error("Look directly at "+(spectra?"a finite Spectra Tank":"a Fluid Tank")+" within reach.");
    Object type;
    if(spectra){
      String path=shortName(name);
      type=LibrumCatalog.COLORS.stream().filter(c->c.id().equals(path) || c.spectrumName().getString().equalsIgnoreCase(path))
          .findFirst().orElseThrow(()->error("Unknown Spectra "+name+"."));
    }else{
      var id=resolve(name,fluids(),"fluid");
      type=new FluidStack(ForgeRegistries.FLUIDS.getValue(id),1);
    }
    var cells=checkedGroup(p,tank,true);
    long previous=tank.total(),max=tank.limit();
    String unit=spectra?" SU":" mB";
    if(!tank.accepts(type))throw error(tank.getBlockState().getBlock().getName().getString()+" contains "+title(tank.sharedType())+". Empty it before changing type.");
    if(amount>max)throw error("Choose a whole amount from 0 to "+max+unit+".");
    if(!tank.setTotal(cells,type,amount))throw error("Tank contents changed. Try again.");
    return report(p,title(type)+" "+previous+" -> "+amount+" / "+max+unit+".");
  }
}

package dev.luminancy;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.*;
import java.util.stream.Collectors;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import static dev.luminancy.TestingCommands.*;

/** Read live state without starting work, creating menu sessions or simulating transfers. */
final class CommandInspection {
  private CommandInspection(){}
  private static String item(ItemStack stack){return stack.isEmpty()?"Empty":stack.getHoverName().getString();}
  private static String list(List<String> rows){return rows.isEmpty()?"None":String.join(", ",rows);}
  private static String spell(Spell s){return s==null?"Empty":s.title().getString();}

  static int inspect(ServerPlayer p)throws CommandSyntaxException{
    var block=CommandTanks.target(p,false);
    var lines=new ArrayList<String>();
    var pages=new ArrayList<Component>();
    if(block!=null && describe(p,block,lines,pages)){
      report(p,block.getBlockState().getBlock().getName().getString()+" at "+block.getBlockPos().toShortString());
    }else{
      var stack=held(p);
      if(stack.isEmpty() || !describe(p,stack,lines))
        throw error("Look at a Luminancy machine or select a wand, tool, Vestment or Altar.");
      report(p,"Main hand · "+item(stack));
    }
    for(var line:lines)report(p,line);
    pages.forEach(p::sendSystemMessage);
    return 1;
  }

  private static boolean describe(ServerPlayer p,ItemStack stack,List<String> out){
    if(WheelEntry.wand(stack)){
      var rank=Rank.of(stack);
      var view=Spell.accessible(p,stack);
      out.add(rank.label().getString()+" · "+chargeText(stack));
      var known=new ArrayList<String>();
      for(var r:definitions(p))if(knows(p,stack,r))
        known.add(spell(r.spell())+(rank.meets(r.rank())?"":" ("+r.rank().id()+" required)"));
      out.add("Learned · "+list(known));
      var slots=new ArrayList<String>();
      for(int i=0;i<rank.slots;i++)slots.add((i+1)+" "+spell(Spell.slot(view,i)));
      out.add("Prepared · "+list(slots));
      out.add("Active · "+spell(Spell.active(view)));
      var timers=p.getPersistentData().getCompound(Spell.COOLDOWNS);
      var cooling=new ArrayList<String>();
      for(var s:Spell.values()){
        long left=timers.getLong(s.name())-p.level().getGameTime();
        if(left>0)cooling.add(spell(s)+" "+left+" ticks");
      }
      out.add("Cooldowns · "+list(cooling));
    }else if(altar(stack)!=null){
      out.add("Altar rank "+altar(stack).label().getString());
    }else if(garment(stack)!=null){
      var part=garment(stack);
      out.add("Rank "+Rank.of(stack).label().getString());
      if(part==Garment.HAT)out.add("Oculus Lens · "+(VestmentItem.hasLens(stack)?"Installed":"None"));
      for(var region:part.rows){
        var color=region.color(stack);
        out.add(region.label().getString()+" · "+(color==null?"Default":color.getName()));
      }
    }else if(Imbuement.eligible(stack)){
      var entries=new ArrayList<String>();
      for(var power:Imbuement.choices(stack))entries.add(power.title().getString()+" ("+
          (!power.installed(stack)?"available":power.enabled(stack)?"enabled":"disabled")+")");
      out.add("Imbuements · "+list(entries));
    }else return false;
    return true;
  }

  private static void tank(ServerPlayer p,TankCell cell,List<String> out,List<Component> pages)throws CommandSyntaxException{
    var members=CommandTanks.checkedGroup(p,cell,false);
    String name=cell instanceof SpectraTank?"Spectra Tank":"Fluid Tank";
    String unit=cell instanceof SpectraTank?" SU":" mB";
    var faces=Arrays.stream(Direction.values()).filter(cell::connected).map(Direction::getName).toList();
    out.add(CommandTanks.title(cell.sharedType())+" · Local "+cell.amount()+" / "+cell.capacity()+unit+
        (cell.ordinary()?"":" (unlimited)"));
    out.add("Group "+cell.total()+" / "+cell.limit()+unit+" · "+members.size()+" "+name+(members.size()==1?"":"s")+" · Connected "+list(faces));
    // Large builds stay readable in chat. Each line expands to a page on hover.
    if(members.size()<2)return;
    for(int start=0;start<members.size();start+=10){
      int end=Math.min(members.size(),start+10);
      var rows=members.subList(start,end).stream()
          .map(c->c.getBlockPos().toShortString()+" · "+c.amount()+unit).toList();
      if(members.size()<=10)out.addAll(rows);
      else{
        var text=Component.literal(String.join("\n",rows));
        var hover=new HoverEvent(HoverEvent.Action.SHOW_TEXT,text);
        pages.add(Component.literal(name+"s "+(start+1)+"–"+end+" (hover for amounts)")
            .withStyle(s->s.withHoverEvent(hover)));
      }
    }
  }

  private static boolean describe(ServerPlayer p,BlockEntity block,List<String> out,List<Component> pages)throws CommandSyntaxException{
    if(block instanceof LuminallTankBlockEntity c && c.collector){
      out.add(c.amount()+" / "+c.capacity()+" mB Luminall · Stand "+item(c.stand));
      if(WheelEntry.wand(c.stand))out.add(chargeText(c.stand));
    }else if(block instanceof TankCell c){
      tank(p,c,out,pages);
    }else if(block instanceof SpectraReservoirBlockEntity r){
      out.add(r.contents().label(LuminaConfig.RESERVOIR_SU.get()).getString());
    }else if(block instanceof Station s){
      out.add(s.amount()+" / "+Station.CAPACITY+" mB Luminall · "+s.workStatus(p));
      if(s.kind!=Magic.Kind.ORRERY)out.add(LibrumCatalog.COLORS.stream()
          .map(c->c.spectrumName().getString()+" "+s.tanks.total(c)+" SU").collect(Collectors.joining(", ")));
    }else if(block instanceof Athanor a){
      out.add(a.tank.getFluidAmount()+" / "+Athanor.MB+" mB Luminall · "+a.contents().label(Athanor.SU).getString());
      out.add(a.workStatus());
    }else if(block instanceof ArtisanBench bench){
      out.add(bench.tank.getFluidAmount()+" / "+ArtisanBench.CAPACITY+" mB Luminall · Vial "+
          SpectraContents.of(bench.vial.getItem(0)).label(LuminaConfig.VIAL_SU.get()).getString());
    }else if(block instanceof RitualEntity r){
      var rank=Rank.altar(r.getBlockState());
      if(rank!=null){
        var area=RitualAreas.get(p.serverLevel()).at(r.getBlockPos());
        long now=p.level().getGameTime();
        String status=area==null || !area.formed()?"Incomplete":area.running(now)?
            "Running "+(now-area.start())+" / "+Ritual.DURATION+" ticks":"Idle";
        out.add(rank.label().getString()+" · "+status+" · "+(r.selected()==null?"No selection":r.selected().title().getString()));
      }
      var vessel=r.vessel();
      out.add(vessel!=null?vessel.contents().label(LuminaConfig.RESERVOIR_SU.get()).getString():"Item · "+item(r.stack()));
    }else if(block instanceof OpticDevice o){
      out.add(o.status().getString());
      boolean active=ExtractionCycles.locked(o.getLevel(),o.getBlockPos());
      if(o.kind()==Optics.Kind.RESONATOR){
        int fuel=o.tank.getFluidAmount();
        out.add(fuel+" / "+o.tank.getCapacity()+" mB Luminall · "+(active?"Extracting":o.simulating()?"Simulating":
            o.parts.getStackInSlot(0).isEmpty()?"Missing lens":fuel<ExtractionCycles.EXTRACTION_COST_MB?"Insufficient Luminall":"Idle"));
      }
      if(o.kind()==Optics.Kind.SPLITTER || o.kind()==Optics.Kind.RESONATOR)
        out.add("Lens · "+item(o.parts.getStackInSlot(0))+(o.dampened()?" · Dampened":""));
    }else if(block instanceof PlatformSample sample){
      out.add("Sample · "+item(sample.stack()));
    }else if(block instanceof Infuser infuser){
      for(int i=0;i<infuser.shards.length;i++){
        var stack=infuser.shards[i];
        var recipe=PedestalInfusion.forInput(stack);
        out.add((i+1)+" "+item(stack)+(recipe==null?"":" · "+recipe.paid(stack)+" / "+recipe.costThirds+
            " thirds of Lumina"+(infuser.transferring[i]?" · Charging":" · Waiting")));
      }
    }else if(block instanceof Line line){
      out.add(line.description().getString()+" · "+
          (line.moving()?"Transferring":"Idle")+" · "+Integer.bitCount(line.faces())+" connections");
    }else return false;
    return true;
  }
}

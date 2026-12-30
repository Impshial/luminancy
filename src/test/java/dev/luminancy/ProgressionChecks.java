package dev.luminancy;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import static dev.luminancy.Optics.Color.*;

final class ProgressionChecks {
  private static void require(boolean ok,String message){if(!ok)throw new AssertionError(message);}
  static void run(){
    var entries=new CompoundTag();
    String key="item/minecraft:gold_block";
    Librum.discover(entries,key,Map.of(RED,10,YELLOW,126));
    var before=LibrumCatalog.row(entries,key);
    require(before.verified().isEmpty()&&before.cell(RED).equals("?"),"legacy scans grant presence only");
    entries.getCompound(key).putBoolean("Analyzed",true);
    var verified=LibrumCatalog.row(entries,key);
    require(verified.cell(RED).equals("10")&&verified.cell(YELLOW).equals("126")&&verified.cell(CYAN).isEmpty(),"all channels published");
    var buf=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
    try{
      var packet=new LibrumSnapshot(UUID.randomUUID(),0,true,true,List.of(before,verified));
      packet.write(buf);
      require(packet.equals(LibrumSnapshot.read(buf))&&!buf.isReadable(),"mixed journal wire round-trip");
    }finally{buf.release();}
    var tank=new MiniTanks();var n=new CompoundTag();
    for(int i=0;i<7;i++){
      var tag=new CompoundTag();new SpectraContents(i<3?CYAN:YELLOW,100).write(tag);n.put("Cell"+i,tag);
    }
    tank.read(n);
    require(!tank.pay(Map.of(CYAN,301,YELLOW,100))&&tank.total(YELLOW)==400,"failed payment preserves all channels");
    require(tank.pay(Map.of(CYAN,251,YELLOW,300))&&tank.total(CYAN)==49&&tank.total(YELLOW)==100,"multi-cell debit");
    var saved=new CompoundTag();tank.write(saved);var copy=new MiniTanks();copy.read(saved);
    for(int i=0;i<7;i++)require(copy.get(i).equals(tank.get(i)),"cell persistence");
    for(int duration:new int[]{6,10,94,709,11000}){
      var quote=new Station.Analysis(duration,9);
      int paid=0;
      for(int t=1;t<=duration;t++){
        int due=quote.payment(t)-paid;require(due>=0&&paid+due<=9,"bounded payment");
        paid+=due;
      }
      require(paid==9,"exact final payment");
    }
    int[] counts=new int[5];
    for(var i:Imbuement.LEARNED)counts[Rank.required(i).ordinal()]++;
    require(Arrays.equals(counts,new int[]{56,62,61,29,15}),"cumulative altar tiers");
    require(Arrays.equals(Arrays.stream(Rank.values()).mapToInt(r->r.slots).toArray(),new int[]{3,5,6,9,10}),"prepared slots");
    System.out.println("Progression checks passed for verified scans, packets, payments, mini-tanks and ranks.");
  }
}

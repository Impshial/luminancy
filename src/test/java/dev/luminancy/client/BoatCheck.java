package dev.luminancy.client;
import java.nio.file.*;
import java.util.*;
import dev.luminancy.*;
import dev.luminancy.Imbuement.Family;
import static dev.luminancy.Imbuement.*;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.vehicle.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.nbt.CompoundTag;

public final class BoatCheck {
 public static void check(Minecraft mc,Path report)throws Exception{
   Files.writeString(report,"family\tid\tmode\tstatus\tevidence\n");
   var p=mc.player;var level=mc.level;
   var start=p.position();var velocity=p.getDeltaMovement();
   float yaw=p.getYRot(),pitch=p.getXRot();
   var q=p.blockPosition().above(8).north(15);
   var saved=new LinkedHashMap<BlockPos,BlockState>();
   try{
     for(var at:BlockPos.betweenClosed(q.offset(-2,0,-2),q.offset(2,1,34))){
       saved.put(at.immutable(),level.getBlockState(at));
       level.setBlock(at,(at.getY()==q.getY()?Blocks.WATER:Blocks.AIR).defaultBlockState(),18);
     }
     for(var f:List.of(Family.BOAT_WITH_CHEST,Family.BOAT)){
       for(var power:f==Family.BOAT?List.of(WAKE_RIDER,PORTAGE):List.of(WAKE_RIDER)){
         if(power==PORTAGE)for(var at:BlockPos.betweenClosed(q.offset(-2,0,4),q.offset(2,1,13)))
           level.setBlock(at,Blocks.STONE.defaultBlockState(),18);
         for(int mode=0;mode<3;mode++){
           String line=f+"\t"+power.name().toLowerCase(Locale.ROOT)+"\t"+List.of("off","single","all").get(mode)+"\t";
           try{line+=drive(mc,q,f,power,mode);}
           catch(Throwable ex){ex.printStackTrace();line+="FAIL\t"+ex;}
           Files.writeString(report,line+"\n",StandardOpenOption.APPEND);
         }
       }
     }
   }finally{
     saved.forEach((at,state)->level.setBlock(at,state,18));
     p.setPos(start);p.setYRot(yaw);p.setXRot(pitch);p.setDeltaMovement(velocity);
   }
 }
 static String drive(Minecraft mc,BlockPos q,Family f,Imbuement power,int mode){
   var p=mc.player;var world=mc.level;
   var item=Fixture.item(f,power,mode);
   Boat b=f==Family.BOAT?EntityType.BOAT.create(world):EntityType.CHEST_BOAT.create(world);
   b.moveTo(q.getX()+.5,q.getY()+.65,q.getZ()+.5,0,0);
   world.putNonPlayerEntity(b.getId(),b);
   try{
     if(!p.startRiding(b,true)||!b.isControlledByLocalInstance())throw new AssertionError("client mount");
     b.positionRider(p);
     // Same driver payload checked independently by CargoCases on the dedicated server.
     var data=new CompoundTag();data.putInt("Entity",b.getId());
     data.putBoolean("Wake",WAKE_RIDER.enabled(item));data.putBoolean("Portage",PORTAGE.enabled(item));
     PowerDisplay.receive("boat_powers",data);
     boolean on=mode>0;
     int limit=power==PORTAGE?40:68;
     double early=0,late=0,after=0;
     for(int t=1;t<=limit;t++){
       var origin=b.position();
       b.setInput(t>64,false,true,false);b.tick();b.positionRider(p);
       double speed=b.getDeltaMovement().horizontalDistance();
       double ratio=b.position().subtract(origin).horizontalDistance()/speed;
       if(t==57)early=ratio;
       if(t==64)late=ratio;
       if(t==68)after=ratio;
     }
     if(power==PORTAGE){
       double z=b.getZ()-q.getZ(),height=b.getY()-q.getY();
       boolean ok=on?(z>4.5&&height>=1.95):(z<4&&height<1.5);
       return (ok?"PASS":"FAIL")+"\tbank starts at 4, height 2; boat z="+z+" height="+height;
     }
     boolean ok=b.isInWater()&&Math.abs(early-1)<.001&&Math.abs(late-(on?1.20:1))<.001&&Math.abs(after-1)<.001;
     return (ok?"PASS":"FAIL")+"\tstride/vanilla speed tick57="+early+" tick64="+late+" turning="+after+" in water="+b.isInWater();
   }finally{
     if(p.getVehicle()==b)p.stopRiding();
     world.removeEntity(b.getId(),Entity.RemovalReason.DISCARDED);
   }
 }
}

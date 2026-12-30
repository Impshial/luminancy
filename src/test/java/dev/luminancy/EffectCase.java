package dev.luminancy;
import java.util.*;
import java.nio.file.*;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.*;
import net.minecraft.network.*;
import net.minecraft.network.protocol.*;
import net.minecraft.server.level.*;
import net.minecraft.server.network.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

public abstract class EffectCase {
 public ServerLevel w;
 public ServerPlayer p;
 public BlockPos q;
 public ItemStack s;
 public Imbuement.Family f;
 public Imbuement i;
 public boolean all,on;
 public String id;
 public final List<Packet<?>> packets=new ArrayList<>();
 private final List<String> evidence=new ArrayList<>();
 public abstract void test() throws Exception;
 public void check(boolean ok,String detail){
   evidence.add(detail);
   if(!ok)throw new AssertionError(detail);
 }
 public void place(){place(Block.byItem(s.getItem()).defaultBlockState());}
 public void place(BlockState state){
   w.setBlock(q,state,18);
   PlacedPowers.put(w,q,s,p.getUUID());
   p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
 }
 void start(ServerLevel world,Imbuement.Family family,Imbuement power,String mode,int num) throws Exception {
   w=world;f=family;i=power;id=i.path;
   on=!mode.equals("off");all=mode.equals("all");
   q=new BlockPos(((num%5)-2)*48+8,-48,((num/5%5)-2)*48+8);
   w.setDayTime(2000);w.setWeatherParameters(12000,0,false,false);
   for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)w.getChunkAt(q.offset(x*16,0,z*16));
   for(var at:BlockPos.betweenClosed(q.offset(-9,-1,-9),q.offset(9,-1,9)))w.setBlock(at,Blocks.STONE.defaultBlockState(),18);
   p=new ServerPlayer(w.getServer(),w,new GameProfile(UUID.randomUUID(),"Tester"+num));
   new ServerGamePacketListenerImpl(w.getServer(),new Connection(PacketFlow.SERVERBOUND){
      @Override public void send(Packet<?> pkt, PacketSendListener cb){packets.add(pkt);}
   },p);
   p.moveTo(q.getX()+.5,q.getY(),q.getZ()+3.5,180,0);
   p.setOnGround(true);p.setGameMode(GameType.SURVIVAL);
   w.addNewPlayer(p);
   s=new ItemStack(f.item());
   if(all)for(var a:f.choices)a.append(s);else i.append(s);
   if(!on)Imbuement.setDisabled(s,i.bit(f));
   if(i.enabled(s)!=on||Imbuement.count(s)!=(all?f.choices.size():1)||all&&f.choices.stream().anyMatch(a->!a.enabled(s)))throw new AssertionError("setup");
   p.setItemInHand(InteractionHand.MAIN_HAND,s);packets.clear();
   test();
   if(evidence.isEmpty())throw new AssertionError("no evidence");
 }
 void clean(){
   if(p!=null){
     p.closeContainer();p.stopRiding();
     if(!p.isRemoved())w.removePlayerImmediately(p,Entity.RemovalReason.DISCARDED);
   }
   for(var e:w.getEntities((Entity)null,new AABB(q).inflate(21)))e.discard();
   for(var pos:BlockPos.betweenClosed(q.offset(-10,-4,-10),q.offset(10,13,10))){
     if(!w.getBlockState(pos).isAir() && !(pos.getY()==q.getY()-1 && w.getBlockState(pos).is(Blocks.STONE))){
       var a=pos.immutable();
       if(!PlacedPowers.saved(w,a).isEmpty())PlacedPowers.put(w,a,ItemStack.EMPTY,null);
       w.setBlock(a,Blocks.AIR.defaultBlockState(),18);
     }
   }
   PlacedPowers.put(w,q,ItemStack.EMPTY,null);
   for(var e:w.getEntities((Entity)null,new AABB(q).inflate(21)))e.discard();
 }
 @Mod.EventBusSubscriber(modid="luminancy")
 public static class Driver {
   static int tick,idx;
   static final Path out=Path.of("results.tsv");
   record Run(Imbuement.Family f,Imbuement i,String mode){}
   static final List<Run> runs=new ArrayList<>();
   @SubscribeEvent public static void server(TickEvent.ServerTickEvent ev)throws Exception {
     if(!"All".equals(System.getProperty("luminancy.gameplay")))return;
     if(ev.phase!=TickEvent.Phase.END||++tick<12)return;
     var server=ev.getServer();var w=server.overworld();
     if(tick==12){
       for(var f:Imbuement.Family.values())
         for(var i:f.choices)if(!Set.of(Imbuement.LAMPLIGHTER,Imbuement.CONTOUR,Imbuement.NIGHTGLASS,Imbuement.CALLSIGN).contains(i)
             && (f.name()+"."+i.path).matches(System.getProperty("luminancy.filter",".*")))
           for(String mode:new String[]{"off","single","all"})runs.add(new Run(f,i,mode));
       Files.writeString(out,"family\tid\tmode\tstatus\tevidence\n");
       w.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,server);

     }
     for(int r=0;r<4&&idx<runs.size();r++){
       Run job=runs.get(idx++);
       int family=job.f.ordinal()+1;
       EffectCase t=family<=22?new CombatCases():family<=34?new ExploreCases():family<=44?new CargoCases()
           :family<=57?new WorkCases():new EnvironmentCases();
       String key=job.f+"\t"+job.i.path+"\t"+job.mode;
       String status="PASS";
       try{t.start(w,job.f,job.i,job.mode,idx);}
       catch(Throwable e){status="FAIL";System.out.println("FAIL "+key); e.printStackTrace();t.evidence.add(e.toString());}
       finally{t.clean();}
       String line=key+"\t"+status+"\t"+String.join("; ",t.evidence).replaceAll("[\\r\\n\\t]+"," ")+"\n";
       Files.writeString(out,line,StandardOpenOption.APPEND);
     }
     if(idx==runs.size()&&tick>0){
       System.out.println("TEST_DONE "+idx);
       tick=Integer.MIN_VALUE;
       server.halt(false);
     }
   }
 }
}

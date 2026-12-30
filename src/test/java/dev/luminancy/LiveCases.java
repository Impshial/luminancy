package dev.luminancy;
import java.util.*;
import java.nio.file.*;
import net.minecraft.core.*;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.*;

@Mod.EventBusSubscriber(modid="luminancy")
public class LiveCases extends EffectCase {
 static int clock,group,completed;
 static final Path out=Path.of("results.tsv");
 static final List<LiveCases> current=new ArrayList<>();
 static final String[] modes={"off","single","all"};
 String error="";
 String key;
 long startAt;
 List<String> observations=new ArrayList<>();
 boolean[] outPower=new boolean[104], lamp=new boolean[104], piston=new boolean[104];
 int[] brightness=new int[104], illumination=new int[104], remote=new int[104];
 int[] remoteEmission=new int[104];
 String gauge="";
 BlockPos source;
 BlockPos front;
 BlockState here(){return w.getBlockState(q);}
 void set(BlockPos pos,Block block){w.setBlockAndUpdate(pos,block.defaultBlockState());}
 void rightClick(BlockPos pos,Direction dir){
   p.setShiftKeyDown(true);
   var event=ForgeHooks.onRightClickBlock(p,InteractionHand.MAIN_HAND,pos,new BlockHitResult(pos.getCenter(),dir,pos,false));
   p.setShiftKeyDown(false);
   if(event.isCanceled()!=on)throw new AssertionError("configuration "+pos+" face "+dir+" consumed="+event.isCanceled());
 }
 void require(boolean ok,String what){observations.add(what);if(!ok)throw new AssertionError(what);}
 static List<Integer> rising(boolean[] samples){
   var moments=new ArrayList<Integer>();for(int t=8;t<samples.length;t++)if(!samples[t-1]&&samples[t])moments.add(t);return moments;
 }
 static String changes(boolean[] samples){
   StringBuilder b=new StringBuilder();
   for(int n=1;n<samples.length;n++)if(samples[n]!=samples[n-1])b.append(samples[n]?"+":"-").append(n);
   return b.toString();
 }
 @Override public void test(){
   startAt=w.getGameTime();source=q.south();
   if(f==Imbuement.Family.REDSTONE_LAMP){
     place();
     if(i==Imbuement.DIMMER){
       for(int k=1;k<=8;k++)set(q.north(k),Blocks.REDSTONE_WIRE);
       source=q.north(9);
     }
     if(i==Imbuement.LIGHT_LINK){
       set(q.east(4),Blocks.REDSTONE_LAMP);
       p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.REDSTONE));
       rightClick(q,Direction.UP);rightClick(q.east(4),Direction.UP);
       p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
     }
   }else if(f==Imbuement.Family.OBSERVER){
     front=q.north(i==Imbuement.DISTANT_EYE?4:1);
     set(front,Blocks.STONE);set(q.south(),Blocks.REDSTONE_LAMP);
     place(Blocks.OBSERVER.defaultBlockState().setValue(FACING,Direction.NORTH));
     var face=i==Imbuement.STATE_FILTER?Direction.NORTH:i==Imbuement.RATE_LIMIT?Direction.SOUTH:Direction.EAST;
     if(i!=Imbuement.DISTANT_EYE){rightClick(q,face);if(i!=Imbuement.STATE_FILTER)rightClick(q,face);}
   }else{
     place(Block.byItem(s.getItem()).defaultBlockState().setValue(FACING,Direction.NORTH));
     int size=i==Imbuement.HEAVY_LIFT?16:i==Imbuement.LOAD_GAUGE?2:1;
     for(int n=1;n<=size;n++)set(q.north(n),Blocks.STONE);
     if(i==Imbuement.STROKE_DELAY){rightClick(q,Direction.UP);rightClick(q,Direction.UP);}
     if(i==Imbuement.LOAD_GAUGE){
       source=q.west();p.setShiftKeyDown(true);p.moveTo(q.getX()+.5,q.getY(),q.getZ()+3.5,180,20);
       p.setYHeadRot(180);p.xRotO=20;p.yRotO=180;packets.clear();
     }
   }
   check(here().getBlock()==Block.byItem(s.getItem()),"placed "+here());
 }
 void sample(int t){
   if(w.getGameTime()!=startAt+t)throw new AssertionError("game time discontinuity");
   if(t==8&&!w.shouldTickBlocksAt(q))throw new AssertionError("chunk not ticking");
   if(f==Imbuement.Family.OBSERVER){
     if(t==10||t==22)set(front,Blocks.GLASS);
     if(t==16||t==28)set(front,Blocks.STONE);
     outPower[t]=w.getBestNeighborSignal(q.south())>0;
     lamp[t]=w.getBlockState(q.south()).getValue(LIT);
     return;
   }
   if(t==10)set(source,Blocks.REDSTONE_BLOCK);
   if(t==28)set(source,Blocks.AIR);
   if(f==Imbuement.Family.REDSTONE_LAMP){
     lamp[t]=here().getValue(LIT);
     brightness[t]=here().getLightEmission(w,q);illumination[t]=w.getBrightness(LightLayer.BLOCK,q);
     remote[t]=w.getBrightness(LightLayer.BLOCK,q.east(4));
     remoteEmission[t]=w.getBlockState(q.east(4)).getLightEmission(w,q.east(4));
     if(t==22)require(w.getBestNeighborSignal(q)==(i==Imbuement.DIMMER?8:15),"input="+w.getBestNeighborSignal(q));
   }else{
     if(i==Imbuement.RELEASE){
       if(t==22)set(q.east(),Blocks.REDSTONE_BLOCK);
       if(t==42)set(q.east(),Blocks.AIR);
       if(t==54)require(w.getBlockState(q.north(on?2:1)).is(Blocks.STONE),"stone at 1/2="+w.getBlockState(q.north())+"/"+w.getBlockState(q.north(2)));
     }
     if(i==Imbuement.STROKE_DELAY){
       if(t==42)set(source,Blocks.REDSTONE_BLOCK);
       if(t==43)set(source,Blocks.AIR);
     }
     if(i==Imbuement.LOAD_GAUGE&&t<=10){
       // A capture connection has no network loop, so tick the player's interaction in its place.
       p.doTick();
       for(var a:packets)if(a instanceof ClientboundSystemChatPacket msg&&msg.content().getString().startsWith("Load "))gauge=msg.content().getString();
     }
     piston[t]=!here().is(Blocks.MOVING_PISTON)&&here().getValue(EXTENDED);
     if(i==Imbuement.HEAVY_LIFT&&t==24)require(w.getBlockState(q.north(17)).is(Blocks.STONE)==on,"17th block="+w.getBlockState(q.north(17)));
   }
 }
 void validate(){
   if(f==Imbuement.Family.OBSERVER){
     var edges=rising(outPower);
     observations.add("output="+changes(outPower)+" receiver="+changes(lamp));
     if(!on){
       require(edges.size()==(i==Imbuement.DISTANT_EYE?0:4),"vanilla rising edges="+edges);
     }else{
       var expected=all?(i==Imbuement.RATE_LIMIT?List.of(19):List.of(19,31)):switch(i){
         case STATE_FILTER -> List.of(19,31);
         case RATE_LIMIT -> List.of(13);
         default -> List.of(13,19,25,31);
       };
       require(edges.equals(expected),"rising edges="+edges+" expected="+expected);
     }
     for(var t:edges){
       int len=0;while(outPower[t+len])len++;
       require(len==(on&&i==Imbuement.PULSE_LENGTH?4:2)&&lamp[t],"pulse="+len+" receiver lit="+lamp[t]);
     }
     require(!lamp[45]&&!outPower[45],"receiver clear at 45");
   }else if(f==Imbuement.Family.REDSTONE_LAMP){
     observations.add("LIT changes="+changes(lamp)+" source emission="+brightness[22]+"/"+brightness[58]+"/"+brightness[100]+
       " local light="+illumination[22]+"/"+illumination[58]+"/"+illumination[100]+" remote emission="+remoteEmission[22]+" remote light="+remote[22]);
     int level=i==Imbuement.DIMMER&&on?8:15;boolean fade=all||i==Imbuement.AFTERGLOW&&on;
     require(lamp[22]&&!lamp[100]&&brightness[22]==level&&brightness[100]==0,"requested level="+level+" off="+brightness[100]);
     require(illumination[22]==level&&illumination[100]==0,"actual light="+illumination[22]+" off="+illumination[100]);
     int mid=fade?(level+1)/2:0;
     require(brightness[58]==mid&&Math.abs(illumination[58]-mid)<=1,"fade halfway expected="+mid+" actual="+illumination[58]);
     if(i==Imbuement.LIGHT_LINK)require(remoteEmission[22]==(on?15:0)&&(remote[22]==15)==on&&remote[100]==0,"linked actual light="+remote[22]+" off="+remote[100]);
   }else{
     var rises=rising(piston);observations.add("extended changes="+changes(piston));
     require(piston[24]==(on||i!=Imbuement.HEAVY_LIFT)&&!piston[60],"extended at 24/60="+piston[24]+"/"+piston[60]);
     if(i==Imbuement.STROKE_DELAY)require(rises.equals(on?List.of(15):List.of(11,43)),"extension events="+rises);
     if(i==Imbuement.LOAD_GAUGE)require(gauge.contains("Load 2/"+(all?16:12))==on,"gauge="+gauge);
     if(i==Imbuement.RELEASE)require(piston[37]!=on,"extended with release control only="+piston[37]);
   }
 }
 void finish()throws Exception{
   if(error.isEmpty())try{validate();}catch(Throwable ex){error=ex.toString();}
   if(i==Imbuement.HEAVY_LIFT)for(int j=11;j<=17;j++)set(q.north(j),Blocks.AIR);
   clean();
   String result=key+"\t"+(error.isEmpty()?"PASS":"FAIL")+"\t"+String.join("; ",observations)+" "+error;
   Files.writeString(out,result+"\n",StandardOpenOption.APPEND);
   if(!error.isEmpty())System.out.println("FAIL "+result);completed++;
 }
 @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e)throws Exception{
   if(!"Live".equals(System.getProperty("luminancy.gameplay"))||e.phase!=TickEvent.Phase.END||++clock<12)return;
   var server=e.getServer();var world=server.overworld();
   if(clock==12){
     if(group==0)Files.writeString(out,"family\tid\tmode\tstatus\tevidence\n");
     world.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,server);
     int num=0;
     for(var family:Imbuement.Family.values())if(family.ordinal()+1>=71&&family.ordinal()+1<=74)
       for(var power:family.choices)if((family.name()+"."+power.path).matches(System.getProperty("luminancy.filter",".*"))){
         LiveCases test=new LiveCases();
         test.key=family.name()+"\t"+power.path+"\t"+modes[group];
         try{test.start(world,family,power,modes[group],++num);}
         catch(Throwable ex){ex.printStackTrace();test.error=ex.toString();}
         current.add(test);
       }
   }
   int elapsed=clock-12;
   for(var test:current)if(test.error.isEmpty())try{test.sample(elapsed);}catch(Throwable ex){ex.printStackTrace();test.error=ex.toString();}
   if(elapsed==103){
     for(var test:current)test.finish();current.clear();clock=0;
     if(++group==3){System.out.println("TEST_DONE "+completed);clock=Integer.MIN_VALUE;server.halt(false);}
   }
 }
}

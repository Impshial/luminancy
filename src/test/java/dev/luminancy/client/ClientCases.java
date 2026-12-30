package dev.luminancy.client;
import java.nio.file.*;
import dev.luminancy.*;
import dev.luminancy.Imbuement.Family;
import dev.luminancy.client.light.LightSources;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraft.world.InteractionHand;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import java.util.*;
import static dev.luminancy.Imbuement.*;
import net.minecraft.client.*;
import net.minecraft.core.BlockPos;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
@Mod.EventBusSubscriber(modid="luminancy",value=net.minecraftforge.api.distmarker.Dist.CLIENT)
public class ClientCases{
 static int count;
 static Path root=Path.of(".");
 static Minecraft mc;
 @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e){
  if(!Boolean.getBoolean("luminancy.clientChecks") || e.phase!=TickEvent.Phase.END)return;
  mc=Minecraft.getInstance();
  try{
    if(mc.player==null||mc.level==null||mc.getOverlay()!=null)return;
    if(++count!=60)return;
    Files.writeString(root.resolve("client.tsv"),"family\tid\tmode\tstatus\tevidence\n");
    for(var f:List.of(Family.HELMET,Family.SPYGLASS,Family.MAP,Family.NAME_TAG))for(int mode=0;mode<=2;mode++){
     var i=switch(f){case HELMET->LAMPLIGHTER;case SPYGLASS->NIGHTGLASS;case MAP->CONTOUR;default->CALLSIGN;};
     String line=f+"\t"+i.name().toLowerCase(Locale.ROOT)+"\t"+List.of("off","single","all").get(mode)+"\t";
     try{line+=scenario(f,i,mode);}catch(Throwable ex){ex.printStackTrace();line+="FAIL\t"+ex;}
     Files.writeString(root.resolve("client.tsv"),line+"\n",StandardOpenOption.APPEND);
    }
    BucketCheck.check(mc,root.resolve("buckets.tsv"));
    BoatCheck.check(mc,root.resolve("boats.tsv"));
    System.out.println("Client gameplay checks finished. Review client.tsv, boats.tsv and buckets.tsv.");
  }catch(Exception ex){throw new IllegalStateException("Client gameplay checks failed",ex);}
 }
 static String scenario(Family f,Imbuement i,int mode){
   var p=mc.player;var w=mc.level;boolean on=mode!=0;
   var item=Fixture.item(f,i,mode);
   p.stopUsingItem();p.setItemInHand(InteractionHand.MAIN_HAND,item);
   switch(f){
    case HELMET -> {
     p.setItemSlot(EquipmentSlot.HEAD,item);p.setXRot(89);p.xRotO=89;
     var lights=new HashMap<Object,LightSources.Moving>();
     PowerDisplay.lights(w,lights);
     boolean hit=p.pick(5,1,false).getType()==net.minecraft.world.phys.HitResult.Type.BLOCK;
     return (hit&&lights.containsKey("lamp")==on?"PASS":"FAIL")+"\tblock hit="+hit+" light="+lights.get("lamp");
    }
    case SPYGLASS -> {
     p.startUsingItem(InteractionHand.MAIN_HAND);
     var rgb=new org.joml.Vector3f(0,0,0);PowerDisplay.brighten(rgb);
     boolean scoping=p.isScoping();p.stopUsingItem();var lowered=new org.joml.Vector3f();PowerDisplay.brighten(lowered);
     return (scoping&&lowered.length()==0&&Math.abs(rgb.x-(on?.24:0))<.001?"PASS":"FAIL")+"\tscope red="+rgb.x+", lowered="+lowered.x;
    }
    case MAP -> {
     item.getOrCreateTag().putInt("map",83);
     var a=MapItemSavedData.createFresh(p.getX(),p.getZ(),(byte)0,true,false,w.dimension());
     int z=p.getBlockZ()-a.centerZ+64,x=p.getBlockX()-a.centerX+64;int k=x+128*z;
     a.colors[k]=39;var b=PowerDisplay.contour(83,a,false);
     return ((b.colors[k]!=39)==on&&a.colors[k]==39&&PowerDisplay.contour(83,a,true)==a?"PASS":"FAIL")+"\tmap original=39 held="+b.colors[k]+" framed="+a.colors[k];
    }
    default -> {
     var animal=EntityType.PIG.create(w);animal.setPos(p.getX()+5,p.getY(),p.getZ());animal.setCustomName(Component.literal("Maple"));
     var tag=item.save(new CompoundTag());tag.putString("Label","Maple");tag.putUUID("Entity",animal.getUUID());InlayDisplay.sync(tag);
     boolean near=label(animal);animal.setPos(p.getX()+18,p.getY(),p.getZ());boolean far=label(animal);
     return (near==on&&!far?"PASS":"FAIL")+"\tlabel allowed at 5m="+near+", at 18m="+far;
    }
   }
 }
 static boolean label(Entity e){
   var event=new net.minecraftforge.client.event.RenderNameTagEvent(e,e.getName(),mc.getEntityRenderDispatcher().getRenderer(e),new com.mojang.blaze3d.vertex.PoseStack(),mc.renderBuffers().bufferSource(),0,1f);
   InlayDisplay.callsign(event);return event.getResult()==net.minecraftforge.eventbus.api.Event.Result.ALLOW;
 }
}

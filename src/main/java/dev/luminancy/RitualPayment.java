package dev.luminancy;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.item.ItemStack;

/** A reservation is private to this server session. Only completed mutations go on disk. */
record RitualPayment(UUID owner,long start,Imbuement ability,List<Integer> lanes,List<Input> inputs) {
  record Input(int index,RitualEntity entity,ItemStack original,ItemStack snapshot) {
    boolean matches(ServerLevel w,BlockPos c){
      return RitualPlan.mount(w,c,index)==entity && original==entity.stack() && ItemStack.matches(snapshot,original);
    }
  }

  static RitualPayment reserve(ServerPlayer player,BlockPos center,RitualPlan plan){
    var w=player.serverLevel();
    List<Input> inputs=new ArrayList<>();
    var lanes=new ArrayList<>(plan.debits());
    lanes.set(plan.catalyst()-9,-1);
    for(int i=0;i<17;i++){
      if(i!=0 && (i<9 || lanes.get(i-9)==0))continue;
      var be=RitualPlan.mount(w,center,i);
      if(be==null || !allowed(player,be))return null;
      inputs.add(new Input(i,be,be.stack(),be.stack().copy()));
    }
    return new RitualPayment(player.getUUID(),w.getGameTime(),plan.choice(),List.copyOf(lanes),List.copyOf(inputs));
  }
  private static boolean allowed(ServerPlayer player,RitualEntity be){
    var w=player.serverLevel();var pos=be.getBlockPos();
    return player.isAlive() && !player.isSpectator() && player.mayBuild() && w==be.getLevel()
        && w.getWorldBorder().isWithinBounds(pos) && w.mayInteract(player,pos)
        && LuminaHooks.get().canProcess(w,pos,player.getUUID());
  }
  boolean clear(){
    var altar=inputs.get(0).entity;
    var pos=altar.getBlockPos();
    for(int i=1;i<=3;i++)if(!altar.getLevel().getBlockState(pos.above(i)).isAir())return false;
    for(var input:inputs)if(input.index!=0 && !input.entity.clear())return false;
    return true;
  }
  boolean commit(ServerLevel w,BlockPos center){
    var player=w.getServer().getPlayerList().getPlayer(owner);
    if(player==null || player.level()!=w)return false;
    for(var input:inputs)if(!allowed(player,input.entity))return false;
    var altar=inputs.get(0).entity;
    if(altar.selected()!=ability)return false;
    var plan=RitualPlan.quote(altar,ability,true);
    if(!plan.ready())return false;
    var after=new LinkedHashMap<RitualEntity,ItemStack>();
    for(var input:inputs){
      if(!input.matches(w,center))return false;
      if(input.index==0)continue;
      int debit=lanes.get(input.index-9);
      if(debit<0){
        if(input.index!=plan.catalyst())return false;
        after.put(input.entity,ItemStack.EMPTY);
      }else{
        if(debit!=plan.debits().get(input.index-9))return false;
        var next=input.snapshot.copy();var stored=SpectraContents.of(next);
        new SpectraContents(stored.color(),stored.units()-debit).set(next);
        after.put(input.entity,next);
      }
    }
    // All potentially failing checks and stack preparation precede mutation. Publish only
    // after the complete set is installed, keeping the original tool and its capabilities.
    ability.append(altar.stack());
    after.forEach(RitualEntity::settle);
    altar.select(null);
    after.keySet().forEach(be->be.sync(true));
    return true;
  }
}

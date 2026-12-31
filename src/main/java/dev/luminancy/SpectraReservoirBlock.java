package dev.luminancy;

import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

public final class SpectraReservoirBlock extends BaseEntityBlock {
  private static final VoxelShape SHAPE=Shapes.or(box(2,0,2,14,11,14),box(3,11,3,13,13,13),box(4,13,4,12,14,12),box(3,14,3,13,16,13));
  // Same block and block entity. Only the moving shell needs a dynamic render pass.
  static final net.minecraft.world.level.block.state.properties.BooleanProperty MOUNTED=
      net.minecraft.world.level.block.state.properties.BooleanProperty.create("mounted");
  SpectraReservoirBlock(){
    super(Properties.copy(Blocks.GLASS).noOcclusion().lightLevel(StorageLight::emission).dynamicShape().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK));
    registerDefaultState(defaultBlockState().setValue(MOUNTED,false));
  }
  @Override protected void createBlockStateDefinition(net.minecraft.world.level.block.state.StateDefinition.Builder<Block,BlockState> b){
    b.add(MOUNTED,StorageLight.SPECTRA);
  }
  @Override public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext ctx){
    var level=ctx.getLevel();
    var pos=ctx.getClickedPos().below();
    if(!(level.getBlockEntity(pos) instanceof RitualEntity pylon) || !pylon.pylon())return defaultBlockState();
    if(!pylon.stack().isEmpty() || !pylon.clear() || pylon.locked()
        || ctx.getPlayer() instanceof ServerPlayer player && !RitualAreas.mayUse(player,pos))return null;
    return defaultBlockState().setValue(MOUNTED,true);
  }
  @Override public void setPlacedBy(Level level,BlockPos pos,BlockState state,net.minecraft.world.entity.LivingEntity placer,ItemStack item){
    super.setPlacedBy(level,pos,state,placer,item);
    // BlockItem plays the placement sound for the placer and the other listeners.
    // Its custom-tag loader runs only on the server, so seed prediction from the same item.
    if(state.getValue(MOUNTED) && level.getBlockEntity(pos) instanceof SpectraReservoirBlockEntity store){
      if(!level.isClientSide)store.remember(item);
      store.set(SpectraContents.of(item));
    }
  }
  @Override public BlockState updateShape(BlockState state,net.minecraft.core.Direction side,BlockState neighbor,
      LevelAccessor level,BlockPos pos,BlockPos other){
    return side==net.minecraft.core.Direction.DOWN?state.setValue(MOUNTED,neighbor.is(Ritual.PYLON.get())):state;
  }
  @Override public RenderShape getRenderShape(BlockState s){
    return s.getValue(MOUNTED)?RenderShape.ENTITYBLOCK_ANIMATED:RenderShape.MODEL;
  }
  @Override public VoxelShape getShape(BlockState s,BlockGetter w,BlockPos p,CollisionContext c){
    if(!s.getValue(MOUNTED) || !(w instanceof Level level))return SHAPE;
    var pos=p.below();
    long now=level.getGameTime();
    var state=level instanceof net.minecraft.server.level.ServerLevel server?RitualAreas.get(server).runningAt(pos,now)
        :dev.luminancy.client.RitualView.forPylon(pos);
    if(state==null || state.lane(pos)<=0 || !state.running(now))return SHAPE;
    return SHAPE.move(0,RitualAreas.State.capLift(state.frame(now,0)),0);
  }
  @Override public SpectraReservoirBlockEntity newBlockEntity(BlockPos p,BlockState s){return new SpectraReservoirBlockEntity(p,s);}
  @Override public InteractionResult use(BlockState s,Level w,BlockPos pos,Player p,InteractionHand hand,BlockHitResult hit){
    if(!(w.getBlockEntity(pos) instanceof SpectraReservoirBlockEntity store))return InteractionResult.PASS;
    var held=p.getItemInHand(hand);
    if(held.is(SpectraEquipment.CONTAINER.get()))return transfer(w,pos,p,hand,store);
    if(store.mounted() && held.isEmpty() && p.isShiftKeyDown() && p.getOffhandItem().isEmpty() && p.getMainHandItem().isEmpty()){
      if(w.isClientSide)return InteractionResult.SUCCESS;
      if(!(p instanceof ServerPlayer player) || !allowed(w,pos,player)
          || !(w.getBlockEntity(pos.below()) instanceof RitualEntity mount))return InteractionResult.FAIL;
      return mount.retrieve(player,hand);
    }
    if(p.isShiftKeyDown() && held.is(SpectraEquipment.VIAL.get()))return InteractionResult.PASS;
    if(store.locked() && held.is(SpectraEquipment.VIAL.get()))return InteractionResult.FAIL;
    if(held.is(SpectraEquipment.VIAL.get()))return exchange(w,pos,p,hand,store.contents(),LuminaConfig.RESERVOIR_SU.get(),true,store::set);
    if(!held.isEmpty())return InteractionResult.PASS;
    if(!w.isClientSide)p.displayClientMessage(store.contents().label(LuminaConfig.RESERVOIR_SU.get()),true);
    return InteractionResult.sidedSuccess(w.isClientSide);
  }
  static InteractionResult transfer(Level world,BlockPos pos,Player player,InteractionHand hand,SpectraReservoirBlockEntity store){
    if(player.isShiftKeyDown())return InteractionResult.PASS;
    if(world.isClientSide)return InteractionResult.SUCCESS;
    if(!(player instanceof ServerPlayer p) || !allowed(world,pos,p) || store.locked()
        || store.mounted() && !RitualAreas.mayUse(p,pos.below()))return InteractionResult.FAIL;
    var held=p.getItemInHand(hand);
    if(!held.is(SpectraEquipment.CONTAINER.get()))return InteractionResult.FAIL;
    var carried=SpectraContents.of(held);
    boolean pour=carried.units()>0;
    if(!pour && !LuminaHooks.get().canDraw(p.serverLevel(),pos,p.getUUID()))return InteractionResult.FAIL;
    return move(p,hand,carried,store.contents(),LuminaConfig.RESERVOIR_SU.get(),pour,store::set);
  }
  private static boolean allowed(Level world,BlockPos pos,ServerPlayer player){
    return !player.isSpectator()&&player.mayBuild()&&player.canReach(pos,0)&&world.mayInteract(player,pos)
        &&LuminaHooks.get().canProcess(player.serverLevel(),pos,player.getUUID())&&!ExtractionCycles.locked(world,pos);
  }
  static InteractionResult transferTank(Level world,BlockPos pos,Player player,InteractionHand hand){
    if(player.isShiftKeyDown())return InteractionResult.PASS;
    if(world.isClientSide)return InteractionResult.SUCCESS;
    if(!(player instanceof ServerPlayer p)||!allowed(world,pos,p)||!(world.getBlockEntity(pos) instanceof SpectraTank tank))
      return InteractionResult.FAIL;
    var held=p.getItemInHand(hand);
    if(!held.is(SpectraEquipment.CONTAINER.get())&&!held.is(SpectraEquipment.VIAL.get()))return InteractionResult.FAIL;
    var carried=SpectraContents.of(held);
    boolean pour=carried.units()>0;
    var stored=(Optics.Color)tank.sharedType();
    var color=pour?carried.color():stored;
    if(color==null || stored!=null && stored!=color || !carried.accepts(color))return InteractionResult.FAIL;
    var rules=LuminaHooks.get();
    if(!pour && !rules.canDraw(p.serverLevel(),pos,p.getUUID()))return InteractionResult.FAIL;
    int wanted=pour?carried.units():SpectraContents.capacity(held)-carried.units();
    if(wanted<=0)return InteractionResult.FAIL;
    // Creative tanks accept matching manual returns without changing their
    // fixed supply. Automation must never route surplus into an infinite sink.
    int n=tank.ordinary()?(int)Math.min(wanted,pour?tank.limit()-tank.total():tank.total()):wanted;
    if(n<=0)return InteractionResult.FAIL;
    int delta=pour?n:-n;
    var next=new SpectraContents(color,carried.units()-delta);
    if(!tank.ordinary())return replaceOne(p,hand,next);
    boolean changed=tank.transferByHand(color,delta,
        at->world.mayInteract(p,at) && rules.canProcess(p.serverLevel(),at,p.getUUID())
            && (pour || rules.canDraw(p.serverLevel(),at,p.getUUID())) && !ExtractionCycles.locked(world,at),
        ()->replaceOne(p,hand,next).consumesAction());
    return changed?InteractionResult.CONSUME:InteractionResult.FAIL;
  }
  static InteractionResult exchange(Level world,BlockPos pos,Player player,InteractionHand hand,SpectraContents placed,
      int capacity,boolean vial,Consumer<SpectraContents> commit){
    if(player.isShiftKeyDown())return InteractionResult.PASS;
    if(world.isClientSide)return InteractionResult.SUCCESS;
    if(!(player instanceof ServerPlayer p)||!allowed(world,pos,p))return InteractionResult.FAIL;
    ItemStack held=p.getItemInHand(hand);
    if(!held.is(vial?SpectraEquipment.VIAL.get():SpectraEquipment.CONTAINER.get()))return InteractionResult.FAIL;
    var carried=SpectraContents.of(held);
    return move(p,hand,carried,placed,capacity,vial&&carried.units()>0,commit);
  }
  private static InteractionResult move(ServerPlayer p,InteractionHand hand,SpectraContents carried,SpectraContents placed,
      int capacity,boolean deposit,Consumer<SpectraContents> commit){
    ItemStack held=p.getItemInHand(hand);
    var src=deposit?carried:placed;var dst=deposit?placed:carried;
    int n=Math.min(src.units(),(deposit?capacity:SpectraContents.capacity(held))-dst.units());
    if(n<=0||!dst.accepts(src.color()))return InteractionResult.FAIL;
    var remaining=new SpectraContents(src.color(),src.units()-n);var filled=new SpectraContents(src.color(),dst.units()+n);
    var result=replaceOne(p,hand,deposit?remaining:filled);
    if(result.consumesAction())commit.accept(deposit?filled:remaining);
    return result;
  }
  private static InteractionResult replaceOne(ServerPlayer p,InteractionHand hand,SpectraContents contents){
    var held=p.getItemInHand(hand);
    var next=held.copyWithCount(1);contents.set(next);
    if(held.getCount()==1)p.setItemInHand(hand,next);
    else {
      int slot=p.getInventory().getFreeSlot();if(slot<0)return InteractionResult.FAIL;
      p.getInventory().setItem(slot,next);held.shrink(1);
    }
    p.getInventory().setChanged();p.containerMenu.broadcastChanges();
    return InteractionResult.CONSUME;
  }
}

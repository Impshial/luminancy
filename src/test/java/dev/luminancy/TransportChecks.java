package dev.luminancy;

import java.util.List;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraftforge.fluids.FluidStack;
import static dev.luminancy.Optics.Color.*;
import static net.minecraft.core.Direction.*;

/** Dedicated Forge integration fixture. Use only in a disposable flat world with
 * chunks -1..1 loaded. Call prepare, wait for onLoad, then run on the server thread.
 * Measure rates across 20 ticks after run, then call persisted after a restart. */
public final class TransportChecks {
  private final ServerPlayer player;
  private final ServerLevel level;
  private static final BlockPos ANY=new BlockPos(9,-60,10), FLUID=new BlockPos(10,-60,4),
      METER=new BlockPos(10,-60,0), STACK=new BlockPos(10,-60,-6);
  private static final FluidStack WATER=new FluidStack(Fluids.WATER,1), LAVA=new FluidStack(Fluids.LAVA,1);

  public TransportChecks(ServerPlayer player){this.player=player;level=player.serverLevel();}
  private void put(BlockPos pos,Block b){level.setBlockAndUpdate(pos,b.defaultBlockState());}
  private TankCell tank(BlockPos pos){return (TankCell)level.getBlockEntity(pos);}
  private Line line(BlockPos pos){return (Line)level.getBlockEntity(pos);}
  private void move(BlockPos pos){player.connection.teleport(pos.getX()+.5,pos.getY(),pos.getZ()+2.5,180,20);}
  private static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
  private static BlockPos fixture(boolean spectra,int z){return new BlockPos(spectra?15:-10,-57,z);}
  private void click(BlockPos pos,Direction side){
    move(pos);
    var part=line(pos);
    double distance=part.retracted(side)?(part.spectra?3:4)/16d:.46;
    var hit=side==null?pos.getCenter():pos.getCenter().add(Vec3.atLowerCornerOf(side.getNormal()).scale(distance));
    check(part.configure(player,hit,side).consumesAction(),"configure "+pos+" "+side);
  }
  private void cycle(BlockPos pos,int n){for(int i=0;i<n;i++)click(pos,null);}
  private void stock(BlockPos p,Object type,long amount){
    var cell=tank(p);
    check(cell.setTotal(cell.members(),type,amount),"set "+amount+" at "+p);
  }
  private static BlockPos group(boolean spectra,int layout){
    return new BlockPos(spectra?4:-7,-57,layout*3-10);
  }
  private static final BlockPos LIQUID=new BlockPos(-6,-60,11);
  private static final BlockPos RESERVOIR=new BlockPos(0,-60,8);
  // Run before prepare() in an otherwise dark area. Let the light engine propagate
  // between placing, filling, checking and draining these fixtures.
  private static final BlockPos LIGHTS=new BlockPos(-4,-60,0), HOT=LIGHTS.west(10);
  public void placeLights(){
    for(var entry:Industry.CREATIVE_TANKS.entrySet()){
      var state=entry.getValue().get().defaultBlockState();
      check(StorageLight.hue(state)==entry.getKey().rgb,"creative color "+entry.getKey());
    }
    put(HOT,Luminall.TANK.get());
    put(HOT.east(3),Luminall.TANK.get());
    put(HOT.east(6),Luminall.TANK.get());
    put(LIGHTS,Industry.CREATIVE_TANKS.get(BLUE).get());
    put(LIGHTS.east(),Industry.CONDUIT.get());
    put(LIGHTS.east(2),Industry.TANK.get());
    put(LIGHTS.east(5),SpectraEquipment.RESERVOIR.get());
    put(LIGHTS.east(8),Industry.TANK.get());
  }
  public void fillLights(){
    stock(HOT,LAVA,4000);
    stock(HOT.east(3),WATER,4000);
    stock(HOT.east(6),new FluidStack(Luminall.SOURCE.get(),1),4000);
    cycle(LIGHTS.east(),8);
    click(LIGHTS.east(),WEST);
    ((SpectraReservoirBlockEntity)level.getBlockEntity(LIGHTS.east(5))).set(new SpectraContents(RED,700));
    stock(LIGHTS.east(8),VIOLET,11000);
  }
  private void emission(BlockPos pos,int light,Optics.Color color){
    var state=level.getBlockState(pos);
    check(state.getLightEmission(level,pos)==light,"emission "+pos+" "+state);
    if(color!=null)check(StorageLight.hue(state)==color.rgb,"wrong color "+pos+" "+state);
  }
  public void lit(){
    emission(HOT,15,null);
    emission(HOT.east(3),0,null);
    emission(HOT.east(6),3,null);
    for(int i=0;i<3;i++)emission(LIGHTS.east(i),6,BLUE);
    emission(LIGHTS.east(5),6,RED);
    emission(LIGHTS.east(8),6,VIOLET);
    check(level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK,HOT.above())==14,"lava propagation");
    check(level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK,LIGHTS.east().above())==5,"duct propagation");
  }
  public void drainLights(){
    stock(HOT,LAVA,0);
    stock(HOT.east(6),new FluidStack(Luminall.SOURCE.get(),1),0);
    click(LIGHTS.east(),WEST);
    stock(LIGHTS.east(2),BLUE,0);
    ((SpectraReservoirBlockEntity)level.getBlockEntity(LIGHTS.east(5))).set(SpectraContents.EMPTY);
    stock(LIGHTS.east(8),VIOLET,0);
    stock(LIGHTS.east(8),GREEN,400);
  }
  public void drained(){
    emission(HOT,0,null);
    emission(HOT.east(6),0,null);
    emission(LIGHTS,6,BLUE);
    emission(LIGHTS.east(),0,WHITE);
    emission(LIGHTS.east(2),0,WHITE);
    emission(LIGHTS.east(5),0,WHITE);
    emission(LIGHTS.east(8),6,GREEN);
    check(level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK,HOT.above())==0,"residual lava light");
    for(int i=0;i<=18;i++)level.removeBlock(HOT.east(i),false);
  }
  public void prepare(){
    put(RESERVOIR,SpectraEquipment.RESERVOIR.get());
    put(RESERVOIR.east(),Industry.CONDUIT.get());
    put(RESERVOIR.east(2),Industry.TANK.get());
    put(LIQUID,Luminall.TANK.get());
    put(LIQUID.east(),Industry.PIPE.get());
    put(LIQUID.east(2),Luminall.TANK.get());
    put(LIQUID.east(3),Luminall.TANK.get());
    put(LIQUID.east().south(),Industry.ATHANOR.get());
    for(boolean spectra:List.of(true,false)){
      var block=spectra?Industry.CONDUIT.get():Industry.PIPE.get();
      var storage=spectra?Industry.TANK.get():Luminall.TANK.get();
      for(int z:new int[]{-10,-5,0,5,10}){
        var pos=fixture(spectra,z);
        put(pos,block);
        for(var d:Direction.values())
          if(z<0 || z==0 && d.getAxis()==Direction.Axis.X || z==5 && (d==NORTH||d==EAST) || z==10 && (d==UP||d==EAST||d==WEST))
            put(pos.relative(d),z==-5?storage:block);
      }
      for(int i=0;i<5;i++){
        var p=group(spectra,i);
        for(int k=0;k<(i==0?1:4);k++)put(switch(i){
          case 1 -> p.east(k);
          case 2 -> p.above(k);
          case 3 -> p.east(k%2).south(k/2);
          default -> p.east(k%2).above(k/2);
        },storage);
      }
    }
    for(int i=0;i<=4;i++)put(ANY.east(i),Industry.CONDUIT.get());
    for(int i=0;i<3;i++){
      put(ANY.east(i*2).north(),Industry.CREATIVE_TANKS.get(List.of(RED,YELLOW,CYAN).get(i)).get());
      put(ANY.east(i*2).south(),Industry.TANK.get());
    }
    put(ANY.west(),Industry.TANK.get());
    for(var p:List.of(METER,FLUID)){
      boolean s=p==METER;
      var b=s?Industry.CONDUIT.get():Industry.PIPE.get();
      put(p,s?Industry.CREATIVE_TANKS.get(RED).get():Luminall.CREATIVE_TANK.get());
      put(p.east(),b);
      for(int x=0;x<=3;x++)put(p.above().east(x),b);
      put(p.east(2),s?Industry.TANK.get():Luminall.TANK.get());
      put(p.east(3),s?Industry.TANK.get():Luminall.TANK.get());
    }
    put(STACK,SpectraEquipment.RESERVOIR.get());
  }
  private void joints(boolean spectra){
    var center=fixture(spectra,-10);
    var e=fixture(spectra,-5);
    var old=new CompoundTag();
    old.putUUID("Owner",player.getUUID());old.putInt("Pull",4);old.putString("Color","CYAN");
    var copy=new Line(center,line(center).getBlockState());copy.load(old);
    check(copy.enabled()&&(!spectra||copy.color()==CYAN)&&copy.owner.equals(player.getUUID())
        &&copy.saveWithFullMetadata().getInt("Pull")==4,"legacy data");
    copy.load(line(center).saveWithFullMetadata());
    check(!copy.enabled(),"saved Off");
    for(var d:Direction.values()){
      click(e,d);
      check((line(e).caps()&Line.bit(d))!=0,"Pull "+d);
      click(e,d);
      check(line(e).retracted(d)&&!line(e).endpoint(d),"Blocked "+d);
    }
    check(line(e).faces()==0 && line(e).network.ends.isEmpty(),"blocked stub");
    blockedTargets(e);
    for(var d:Direction.values())click(e,d);
    check(line(e).faces()==63&&line(e).caps()==0,"all receiving");
    for(int z:new int[]{0,5,10,-10}){
      var pos=fixture(spectra,z);
      var a=line(pos);
      int original=a.faces();
      for(var d:Direction.values())if((original&Line.bit(d))!=0){
        var next=pos.relative(d);
        var connected=a.getBlockState().getCollisionShape(level,pos);
        check(d.getAxisDirection().getStep()>0?connected.max(d.getAxis())==1:connected.min(d.getAxis())==0,"connected collision "+d);
        click(pos,d);
        check(a.retracted(d)&&line(next).retracted(d.getOpposite())&&a.network!=line(next).network,"split "+d);
        check(a.faces()==(original&~Line.bit(d)),"independent faces");
        var shape=a.getBlockState().getCollisionShape(level,pos);
        var axis=d.getAxis();
        check(d.getAxisDirection().getStep()>0?shape.max(axis)<1:shape.min(axis)>0,"gap collision");
        click(next,d.getOpposite());
        check(a.network==line(next).network && a.faces()==original,"rejoin "+d);
      }
    }
    click(center,EAST);
    var other=line(center.east());
    check(!other.configure(player,center.east().getCenter().add(-.46,0,0),UP).consumesAction() && !other.enabled(),
        "stale seam click changed a body");
    click(center,NORTH);cycle(center,1);
    check(!line(center.east()).enabled() && !line(center.north()).enabled(),"isolated mode");
    check(!line(center).configure(player,center.getCenter().add((spectra?3:4)/16d,0,0),EAST).consumesAction(),"incompatible join");
    cycle(center,spectra?8:1);
    level.updateNeighborsAt(center,line(center).getBlockState().getBlock());
    Transport.grid(level).rebuild();
    check(line(center).retracted(EAST)&&line(center).retracted(NORTH),"neighbor refresh");
    click(e,DOWN);click(e,DOWN);
  }
  private void blockedTargets(BlockPos p){
    var part=line(p);
    var state=part.getBlockState();
    var hand=InteractionHand.MAIN_HAND;
    var held=player.getItemInHand(hand);
    var wand=new ItemStack(Luminancy.LUMINANCE_WAND.get());
    wand.getOrCreateTag().putInt("Mode",3);
    player.setItemInHand(hand,wand);
    try{
      var ctx=CollisionContext.of(player);
      var outline=state.getShape(level,p,ctx);
      var solid=state.getCollisionShape(level,p,ctx);
      check(part.target(p.getCenter().add(0,(part.spectra?3:4)/16d,0),UP)==UP,"exposed face");
      for(var d:Direction.values()){
        var across=d.getAxis()==Direction.Axis.Y?EAST:UP;
        var normal=Vec3.atLowerCornerOf(d.getNormal());
        var side=Vec3.atLowerCornerOf(across.getNormal());
        var lateral=normal.cross(side);
        for(double depth:new double[]{5.25,6.5,7.75})for(double edge:new double[]{0,part.spectra?3.5:4.5}){
          var to=p.getCenter().add(normal.scale(depth/16)).add(lateral.scale(edge/16));
          var from=to.add(side.scale(.49));
          var hit=outline.clip(from,to,p);
          check(hit!=null && part.target(hit.getLocation(),hit.getDirection())==d,"Wrench gap "+d);
          check(solid.clip(from,to,p)==null && state.getShape(level,p).clip(from,to,p)==null,"clear gap "+d);
        }
      }
      player.setShiftKeyDown(true);
      check(state.getShape(level,p,ctx)==solid,"no hidden pickup");
      player.setShiftKeyDown(false);
      player.setItemInHand(hand,ItemStack.EMPTY);
      check(state.getShape(level,p,CollisionContext.of(player))==solid,"ordinary selection");
      player.setItemInHand(hand,wand);
      move(p);
      var to=p.getCenter().add(.43,0,0);
      var hit=outline.clip(to.add(0,.49,0),to,p);
      player.gameMode.useItemOn(player,level,wand,hand,hit);
      check(part.endpoint(EAST) && !part.retracted(EAST) && !part.enabled(),"ghost restores only the contact");
      click(p,EAST);click(p,EAST);
    }finally{player.setShiftKeyDown(false);player.setItemInHand(hand,held);}
  }
  private void groups(boolean spectra){
    Object type=spectra?YELLOW:WATER;
    for(int i=0;i<5;i++){
      var pos=group(spectra,i);var t=tank(pos);
      long cap=t.limit();
      check(cap==(i==0?1:4)*t.capacity(),"layout "+i+" capacity "+cap);
      stock(pos,type,cap-2);
      check(t.insert(type,10,false)==2 && t.total()==cap-2,"simulate residual");
      check(t.insert(type,1,true)==1 && t.total()==cap-1,"one paid");
      check(t.insert(type,100,true)==1 && t.total()==cap && t.insert(type,1,true)==0,"exact capacity");
      check(t.withdraw(type,2,true)==2,"drain");
      var last=t.members().get(t.members().size()-1);
      check(last.insert(type,2,true)==2&&t.total()==cap,"alternate inlet");
      if(i==2){
        stock(pos,type,5);
        check(last.withdraw(type,2,true)==0,"dry upper port");
      }
      if(i==1){
        check(t.insert(spectra?RED:LAVA,1,true)==0,"reject mixing");
        stock(pos,type,cap-1000);
        if(!spectra)check(t.insertBucket(new FluidStack(WATER,1000)) && t.total()==cap,"bucket reaches residual");
      }
    }
  }
  private void any(){
    var reservoir=(SpectraReservoirBlockEntity)level.getBlockEntity(RESERVOIR);
    var pipe=RESERVOIR.east();var source=pipe.east();
    stock(source,RED,153);
    cycle(pipe,8);click(pipe,EAST);
    line(pipe).network.route(level);
    check(reservoir.contents().equals(new SpectraContents(RED,100)) && tank(source).total()==53,
        "Any fills empty reservoir from ordinary tank");
    line(pipe).network.route(level);
    check(reservoir.contents().units()==153 && tank(source).total()==0,"Any finishes reservoir transfer");
    stock(source,YELLOW,100);
    line(pipe).network.route(level);
    check(reservoir.contents().equals(new SpectraContents(RED,153)) && tank(source).total()==100,
        "Any cannot mix reservoir colors");
    for(int i=1;i<=8;i++){
      cycle(ANY,1);check(i==8?line(ANY).any():line(ANY).color()==Optics.Color.values()[i],"mode "+i);
    }
    for(int i=0;i<3;i++)click(ANY.east(i*2),NORTH);
    // Isolate the spare receiver while three creative sources share three tanks.
    click(ANY,WEST);click(ANY,WEST);
    var left=ANY.south();var middle=ANY.east(2).south();var right=ANY.east(4).south();
    stock(left,RED,1);stock(right,CYAN,1);
    var net=line(ANY).network;
    net.route(level);
    check(line(ANY).movingColor()==YELLOW && tank(middle).kind()==YELLOW && tank(middle).total()==100
        && tank(left).total()==1 && tank(right).total()==1,"unmatched Lux starts empty tank");
    for(int i=0;i<3;i++)net.route(level);
    check(tank(left).total()==101 && tank(right).total()==101 && tank(middle).total()==200
        && tank(ANY.west()).total()==0,"fair Any with blocked spare");
    stock(left,RED,0);stock(middle,YELLOW,0);stock(right,CYAN,0);
    for(int i=0;i<3;i++)net.route(level);
    var colors=java.util.EnumSet.noneOf(Optics.Color.class);
    for(var pos:List.of(left,middle,right)){
      check(tank(pos).total()==100,"one batch per empty tank");
      colors.add((Optics.Color)tank(pos).kind());
    }
    check(colors.equals(java.util.EnumSet.of(RED,YELLOW,CYAN)),"three empty tanks get distinct colors");
    for(var pos:List.of(left,middle,right))stock(pos,tank(pos).kind(),tank(pos).limit());
    net.route(level);
    check(!line(ANY).moving(),"full tanks stop Any");
    click(ANY,WEST);
    line(ANY).network.route(level);
    check(tank(ANY.west()).total()==100 && colors.contains(tank(ANY.west()).kind()),
        "any available color starts a spare tank even when all colors have destinations");
  }
  private void meter(BlockPos pos){
    boolean spectra=pos==METER;
    var a=pos.east();var b=pos.above();
    var t=tank(pos.east(2));
    check(!line(a).enabled(),"fresh Off");
    click(a,WEST);line(a).network.route(level);check(t.total()==0,"paused");
    cycle(a,1);line(a).network.route(level);check(t.total()==100,"one Pull "+pos+" "+t.total());
    click(a,WEST);line(a).network.route(level);
    check(!line(a).moving() && t.total()==100 && line(a).retracted(WEST),"blocked source");
    click(a,WEST);click(a,WEST);click(b,DOWN);
    line(a).network.route(level);check(t.total()==300,"two Pulls");
    var type=t.sharedType();stock(t.getBlockPos(),type,t.limit()-1);
    line(a).network.route(level);check(t.total()==t.limit(),"last unit");
    line(a).network.route(level);check(!line(a).moving(),"stopped full");
    stock(t.getBlockPos(),type,0);
  }
  private void containers(){
    move(STACK);
    var r=(SpectraReservoirBlockEntity)level.getBlockEntity(STACK);
    r.set(new SpectraContents(RED,17));
    player.setGameMode(GameType.SURVIVAL);
    for(var hand:InteractionHand.values()){
      var vial=new ItemStack(SpectraEquipment.VIAL.get());
      new SpectraContents(RED,13).set(vial);player.setItemInHand(hand,vial);
      player.setShiftKeyDown(true);
      player.gameMode.useItemOn(player,level,vial,hand,new BlockHitResult(STACK.getCenter(),UP,STACK,false));
      check(r.contents().units()==17&&SpectraContents.of(vial).units()==13,"vial bypass "+hand);
      var held=new ItemStack(SpectraEquipment.CONTAINER.get());new SpectraContents(CYAN,90).set(held);
      player.setItemInHand(hand,held);
      var side=hand==InteractionHand.MAIN_HAND?UP:EAST;
      player.gameMode.useItemOn(player,level,held,hand,new BlockHitResult(STACK.getCenter(),side,STACK,false));
      check(level.getBlockEntity(STACK.relative(side)) instanceof SpectraReservoirBlockEntity placed &&
          placed.contents().equals(new SpectraContents(CYAN,90)) && r.contents().units()==17,"independent placement "+hand);
      player.setShiftKeyDown(false);
    }
    var empty=new ItemStack(SpectraEquipment.CONTAINER.get());
    player.setItemInHand(InteractionHand.MAIN_HAND,empty);
    for(int i=0;i<2;i++){
      player.gameMode.useItemOn(player,level,player.getMainHandItem(),InteractionHand.MAIN_HAND,new BlockHitResult(STACK.getCenter(),SOUTH,STACK,false));
      check(r.contents().units()==i*17,"normal exchange");
    }
    player.getInventory().clearContent();player.setGameMode(GameType.CREATIVE);
  }
  private void fluids(){
    var pos=LIQUID.east();
    var source=tank(LIQUID);
    var dest=tank(pos.east());
    var pipe=line(pos);
    var water=new FluidStack(WATER,1);
    water.getOrCreateTag().putInt("test",27);
    var plain=new FluidStack(Fluids.WATER,1);
    var luminall=new FluidStack(Luminall.SOURCE.get(),1);
    cycle(pos,1);click(pos,WEST);
    click(pos,SOUTH);click(pos,SOUTH);
    for(var fluid:List.of(luminall,plain,LAVA,water)){
      stock(LIQUID,fluid,103);
      pipe.network.route(level);
      check(source.total()==3 && dest.total()==100 && pipe.movingFluid().isFluidEqual(fluid),"fluid batch "+fluid);
      pipe.network.route(level);
      check(source.total()==0 && dest.total()==103 && TankCell.same(dest.sharedType(),fluid),"fluid tail "+fluid);
      pipe.network.route(level);
      check(!pipe.moving(),"idle fluid");
      stock(pos.east(),fluid,0);
    }
    stock(LIQUID,water,40);stock(pos.east(),plain,200);
    pipe.network.route(level);
    check(dest.total()==200 && source.total()==40 && !pipe.moving(),"NBT mismatch");
    click(pos,SOUTH);
    pipe.network.route(level);
    check(source.total()==40 && ((Athanor)level.getBlockEntity(pos.south())).tank.isEmpty(),"Athanor rejects water");
    var legacy=new CompoundTag();
    legacy.putInt(Long.toString(LIQUID.asLong()),5);
    var refunds=Transport.Refunds.load(legacy);
    refunds.add(LIQUID,Transport.Payload.of(water),7);
    refunds.add(LIQUID,Transport.Payload.of(plain),13);
    refunds.add(LIQUID,Transport.Payload.of(LAVA),19);
    var read=Transport.Refunds.load(refunds.save(new CompoundTag()));
    check(read.amount(LIQUID,Transport.Payload.of(luminall))==5 &&
        read.amount(LIQUID,Transport.Payload.of(water.copy()))==7 &&
        read.amount(LIQUID,Transport.Payload.of(plain))==13 &&
        read.amount(LIQUID,Transport.Payload.of(LAVA))==19,"typed refund round trip");
    var hooks=LuminaHooks.get();
    try{
      pipe.owner=player.getUUID();
      LuminaHooks.install(new LuminaHooks(){
        @Override public boolean canDraw(ServerLevel world,BlockPos p,java.util.UUID id){return false;}
        @Override public boolean canProcess(ServerLevel world,BlockPos p,java.util.UUID id){return !p.equals(pos);}
      });
      move(pos);
      check(!pipe.configure(player,pos.getCenter(),UP).consumesAction() && pipe.enabled(),"protected mode");
      stock(pos.east(),plain,0);
      pipe.network.route(level);
      check(!pipe.moving() && source.total()==40 && dest.total()==0,"protected supply");
    }finally{LuminaHooks.install(hooks);}
    pipe.network.route(level);
    check(dest.total()==40 && source.total()==0,"permission restored");
    System.out.println("QA_PASS Luminall, water, lava, NBT, refunds, Athanor, permissions");
  }
  public void run(){
    Transport.grid(level).rebuild();
    for(boolean s:List.of(true,false)){joints(s);groups(s);}
    any();containers();fluids();meter(METER);meter(FLUID);
    System.out.println("QA_PASS joints, legacy, contacts, exact capacity, Any, containers, one and two Pull batches");
  }
  public long amount(boolean spectra){return tank((spectra?METER:FLUID).east(2)).total();}
  public void single(){
    for(var pos:List.of(METER,FLUID))click(pos.above(),DOWN);
  }
  public void persisted(){
    for(boolean s:List.of(true,false)){
      var a=line(fixture(s,-10));
      check(a.retracted(EAST)&&a.retracted(NORTH)&&!a.enabled(),"restart isolation "+s);
      check(line(fixture(s,-5)).retracted(DOWN),"restart blocked");
    }
    check(line(ANY).any() && line(ANY).network.ends.size()>=6,"restart Any");
  }
}

package dev.luminancy;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.capabilities.*;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import net.minecraftforge.registries.ForgeRegistries;
import static dev.luminancy.Magic.Kind.*;

public final class Station extends BlockEntity implements MenuProvider {
  public static final int CAPACITY=2000;
  public final Magic.Kind kind;
  public final SimpleContainer inventory;
  public final MiniTanks tanks=new MiniTanks();
  private final FluidTank fuel=new FluidTank(CAPACITY,f->f.getFluid().isSame(Luminall.SOURCE.get())){
    @Override public FluidStack drain(int n,FluidAction action){return FluidStack.EMPTY;}
    @Override public FluidStack drain(FluidStack f,FluidAction action){return FluidStack.EMPTY;}
    @Override protected void onContentsChanged(){setChanged();}
  };
  private LazyOptional<IFluidHandler> port=LazyOptional.of(()->fuel);
  private UUID owner;
  private long researchRevision;
  private String sample="",work="",status="idle";
  private int ticks,duration,cost,paid;
  private AlchemyJob batch;
  // A repeat request belongs only to the initiating player's open menu.
  private record Repeat(ServerPlayer player,StationMenu menu){}
  private Repeat repeat;
  int outcome; // Signed commit sequence for open screens only.
  private String lastSample="";
  private boolean hasBook, running;
  private ItemStack displayedWand=ItemStack.EMPTY;
  private long motionStart,rollStart;
  public boolean running(){return running;}
  public ItemStack displayedWand(){return displayedWand;}
  public long motionStart(){return motionStart;}
  public long rollStart(){return rollStart;}
  public Station(BlockPos pos,BlockState state){
    super(Magic.ENTITY.get(),pos,state);
    kind=((StationBlock)state.getBlock()).kind;
    inventory=new SimpleContainer(kind==ORRERY?1:kind==ALCHEMY_TABLE?3:8);
    inventory.addListener(c->{
      if(kind==ORRERY&&c.isEmpty())owner=null;
      setChanged();
    });
  }
  @Override public <T> LazyOptional<T> getCapability(Capability<T> cap,Direction side){
    if(cap==ForgeCapabilities.FLUID_HANDLER){
      if(getBlockState().getValue(StationBlock.TOP) || getBlockState().getValue(StationBlock.RIGHT))
        return level!=null&&level.getBlockEntity(WorkshopBlock.owner(worldPosition,getBlockState())) instanceof Station base&&base.kind==kind
            &&!WorkshopBlock.proxy(base.getBlockState())?base.getCapability(cap,side):LazyOptional.empty();
      return port.cast();
    }
    return super.getCapability(cap,side);
  }
  @Override public void onLoad(){
    super.onLoad();
    WorkshopBlock.checkClearance(level,worldPosition,getBlockState());
  }
  @Override public void invalidateCaps(){super.invalidateCaps();port.invalidate();}
  @Override public void reviveCaps(){super.reviveCaps();port=LazyOptional.of(()->fuel);}
  @Override public AABB getRenderBoundingBox(){return new AABB(worldPosition).expandTowards(0,1,0).inflate(1,0,1);}
  @Override public Component getDisplayName(){return getBlockState().getBlock().getName();}
  @Override public StationMenu createMenu(int id,Inventory inv,Player player){return new StationMenu(id,inv,this);}
  String workStatus(ServerPlayer viewer){
    if(kind==ORRERY && owner!=null && !Knowledge.get(viewer.server).members(owner).contains(viewer.getUUID()))
      return "Private research";
    String progress=Component.translatable("luminancy.magic."+status).getString()+" "+ticks+" / "+duration+" ticks";
    if(kind==ORRERY)return progress+", "+paid+" / "+cost+" mB paid";
    return progress+(work.isEmpty()?"":" ("+work+")");
  }
  public boolean hasBook(){return hasBook;}
  public String sample(){return sample;}
  public int amount(){return fuel.getFluidAmount();}
  public static ItemStack material(String key){
    int split=key.indexOf('/');
    if(split<0)return ItemStack.EMPTY;
    var id=ResourceLocation.tryParse(key.substring(split+1));
    if(id==null)return ItemStack.EMPTY;
    var item=ForgeRegistries.ITEMS.getValue(id);
    return item==null?ItemStack.EMPTY:new ItemStack(item);
  }
  void spend(int n){
    if(n>0)fuel.setFluid(new FluidStack(Luminall.SOURCE.get(),amount()-n));
  }
  void insert(ServerPlayer p){
    if(kind==ORRERY&&inventory.getItem(0).is(Luminancy.LIBRUM.get())){
      Knowledge.get(p.server).records(p);owner=p.getUUID();setChanged();
    }
  }
  static int analysisTicks(int su){
    return Math.min(1200,6+(su<=25?4*su:(int)Math.round(20*Math.sqrt(su))));
  }
  record Analysis(int ticks,int cost){
    static Analysis quote(CompoundTag profile){
      int total=LibrumCatalog.COLORS.stream().mapToInt(c->profile.getInt(c.id())).sum();
      return new Analysis(analysisTicks(total),
          1+(int)(Math.sqrt(total)/LuminaConfig.ANALYSIS_DIVISOR.get()));
    }
    int payment(int next){return (int)(((long)cost*next+ticks-1)/ticks);}
  }
  private void analyze(){
    sample="";status="book";ticks=duration=cost=paid=0;
    if(owner==null||!inventory.getItem(0).is(Luminancy.LIBRUM.get()))return;
    var k=Knowledge.get(level.getServer());var queue=k.queue(owner);
    if(queue.isEmpty()){status="idle";return;}
    String key=queue.get(0);
    var job=k.job(owner,key);
    if(job==null){status="shared";return;}
    if(!job.contains("Duration")){
      var a=Analysis.quote(k.records(owner).getCompound(key).getCompound("Spectra"));
      job.putInt("Duration",a.ticks);job.putInt("Cost",a.cost);k.setDirty();
    }
    duration=job.getInt("Duration");cost=job.getInt("Cost");
    ticks=job.getInt("Ticks");paid=job.getInt("Paid");
    int due=new Analysis(duration,cost).payment(ticks+1)-paid;
    if(amount()<due){status="fuel";k.release(owner,key);return;}
    spend(due);paid+=due;
    job.putInt("Paid",paid);job.putInt("Ticks",++ticks);k.setDirty();
    status="running";sample=key;
    if(ticks>=duration){
      k.complete(owner,key);sample="";status="idle";ticks=duration=cost=paid=0;
    }
  }
  public boolean busy(){return !work.isEmpty();}
  boolean alchemyAction(ServerPlayer p,StationMenu menu,int action){
    if(kind!=ALCHEMY_TABLE || menu.station!=this || !AlchemyJob.present(menu,p))return false;
    if(action==StationMenu.TRANSMUTE)return repeat==null && transmute(p,menu);
    if(action==StationMenu.LOCK){
      if(repeat!=null || batch!=null && batch.menu!=menu)return false;
      repeat=new Repeat(p,menu);
    }else if(action==StationMenu.UNLOCK || action==StationMenu.STOP){
      if(repeat==null || repeat.menu!=menu)return false;
      repeat=null;
      if(action==StationMenu.STOP && batch!=null && batch.menu==menu)cancel();
    }else return false;
    menu.broadcastChanges();
    return true;
  }
  private boolean transmute(ServerPlayer p,StationMenu menu){
    if(busy())return false;
    var row=AlchemyJob.recipe(this);
    if(!AlchemyJob.check(this,p,row).equals("ready"))return false;
    batch=new AlchemyJob(menu,p,row);
    ticks=0;duration=batch.price.ticks();owner=p.getUUID();work="transmute";status="running";
    menu.broadcastChanges();
    return true;
  }
  void close(StationMenu menu){
    if(repeat!=null && repeat.menu==menu)repeat=null;
    if(batch!=null && batch.menu==menu)cancel();
  }
  // A remove-and-replace pair can arrive between ticks. Invalidate on the first change.
  void validateOutfit(StationMenu menu){
    if(batch!=null && batch.menu==menu && !batch.valid())cancel();
  }
  @Override public void onChunkUnloaded(){
    repeat=null;
    if(batch!=null)cancel();
    super.onChunkUnloaded();
  }
  private void transmute(){
    if(repeat!=null && !AlchemyJob.present(repeat.menu,repeat.player))close(repeat.menu);
    if(batch==null){
      if(repeat!=null)transmute(repeat.player,repeat.menu);
      return;
    }
    if(!batch.valid()){cancel();return;}
    if(++ticks<duration)return;
    batch.commit(level.random.nextDouble());
    cancel();
  }
  private String check(Player p,MagicRecipe r){
    var wand=inventory.getItem(0);
    if(!wand.is(Luminancy.LUMINANCE_WAND.get())||wand.getCount()!=1)return "wand";
    if(!Rank.of(wand).meets(r.rank()))return "rank";
    if(Knowledge.get(p.getServer()).knows(p.getUUID(),r))return "known";
    return supplies(r,amount(),r.fluid(),r.spectra());
  }
  String supplies(MagicRecipe r,int stored,int cost,java.util.Map<Optics.Color,Integer> required){
    if(!inventory.getItem(r.limit()).isEmpty())return "output";
    if(!r.matchesInputs(inventory))return "items";
    if(stored<cost)return "fuel";
    if(!tanks.canPay(required))return "spectra";
    return "running";
  }
  boolean start(ServerPlayer actor,MagicRecipe r){
    if(busy()||r==null||kind!=WAND_CRAFTER)return false;
    status=check(actor,r);
    if(!status.equals("running"))return false;
    researchRevision=Knowledge.get(actor.server).revision(actor.getUUID());
    owner=actor.getUUID();work=r.spell().id;ticks=0;duration=r.ticks();cost=r.fluid();setChanged();return true;
  }
  void cancel(){batch=null;work="";owner=null;ticks=duration=cost=0;status="idle";setChanged();}
  private void process(){
    if(!busy())return;
    if(owner==null){cancel();return;}
    var actor=level.getServer().getPlayerList().getPlayer(owner);
    if(actor==null||!actor.isAlive()||actor.isSpectator()){status="offline";return;}
    var spell=Spell.byId(work);
    var r=spell==null?null:spell.recipe(level);
    if(r==null){cancel();return;}
    // An unloaded crafter must not restore cleared knowledge when its chunk returns.
    var knowledge=Knowledge.get(actor.server);
    if(researchRevision!=knowledge.revision(owner)
        || r.kind()==MagicRecipe.Kind.LEARN && knowledge.knows(owner,r)){cancel();return;}
    status=check(actor,r);
    if(!status.equals("running"))return;
    duration=r.ticks();cost=r.fluid();setChanged();
    if(++ticks<duration)return;
    var result=r.output(inventory.getItem(0));
    if(result.isEmpty()||!tanks.pay(r.spectra())){cancel();return;}
    spend(r.fluid());r.consume(inventory);
    if(kind==WAND_CRAFTER)inventory.removeItem(0,1);
    inventory.setItem(r.limit(),result);
    Knowledge.get(actor.server).learn(owner,r.kind().name(),work,r.note());
    cancel();
  }
  void tick(){
    if(kind==ORRERY)analyze();
    else if(kind==ALCHEMY_TABLE)transmute();
    else process();
    // Compare only visible state. Idle machines do not build or send inventory tags every tick.
    boolean active=busy()&&status.equals("running");
    boolean changed=running!=active;
    if(changed){
      running=active;motionStart=level.getGameTime();
      if(active)rollStart=motionStart;
    }
    switch(kind){
      case ORRERY -> {
        boolean book=inventory.getItem(0).is(Luminancy.LIBRUM.get());
        changed=hasBook!=book||!lastSample.equals(sample);
        hasBook=book;lastSample=sample;
      }
      case WAND_CRAFTER -> {
        if(!ItemStack.matches(displayedWand,inventory.getItem(0))){
          displayedWand=inventory.getItem(0).copy();
          changed=true;
        }
      }
    }
    if(changed)level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),2);
  }
  CompoundTag view(ServerPlayer p,StationMenu menu){
    var tag=new CompoundTag();tag.putInt("Menu",menu.containerId);tag.putInt("Fuel",amount());
    if(kind==ORRERY&&owner!=null){
      var k=Knowledge.get(p.server);
      if(!owner.equals(p.getUUID())&&!k.members(owner).contains(p.getUUID())){
        tag.putString("Status","private");return tag;
      }
      var queue=k.queue(owner);
      if(menu.queue!=queue){
        menu.queue=queue;var packet=new CompoundTag();packet.putInt("Menu",menu.containerId);
        var list=new ListTag();queue.forEach(s->list.add(StringTag.valueOf(s)));packet.put("Queue",list);
        LuminaNetwork.update(p,"queue",packet);
      }
      if(!queue.isEmpty())tag.putInt("Mask",Librum.recall(k.records(owner),queue.get(0)));
      String last=k.last(owner);tag.putString("Last",last);
      if(!last.isEmpty())tag.put("Result",k.records(owner).getCompound(last).getCompound("Spectra").copy());
    }else if(kind!=ORRERY){
      if(kind==WAND_CRAFTER)tanks.write(tag);
      tag.putString("Work",work);tag.putBoolean("Owner",p.getUUID().equals(owner));
    }
    if(kind==WAND_CRAFTER){
      var learned=new net.minecraft.nbt.ListTag();
      Knowledge.get(p.server).learned(p.getUUID()).forEach(id->learned.add(net.minecraft.nbt.StringTag.valueOf(id)));
      tag.put("Learned",learned);
      tag.putInt("Tab",menu.tab().ordinal());
    }
    tag.putString("Status",status);tag.putInt("Ticks",ticks);tag.putInt("Duration",duration);
    if(kind==ALCHEMY_TABLE){
      tag.putBoolean("Locked",repeat!=null && repeat.menu==menu);
      tag.putBoolean("Other",repeat!=null && repeat.menu!=menu || batch!=null && batch.menu!=menu);
      AlchemyJob.view(this,p,tag);
      return tag;
    }
    tag.putInt("Cost",cost);tag.putInt("Paid",paid);
    return tag;
  }
  @Override public CompoundTag getUpdateTag(){
    var n=new CompoundTag();
    n.putBoolean("Visual",true);
    if(kind==ORRERY){
      n.putBoolean("Book",inventory.getItem(0).is(Luminancy.LIBRUM.get()));
      n.putString("Sample",sample);
    }else{
      n.putBoolean("Active",running);
      if(kind==WAND_CRAFTER){
        n.putLong("Motion",motionStart);n.putLong("Roll",rollStart);
        var wand=inventory.getItem(0);
        if(wand.is(Luminancy.LUMINANCE_WAND.get()))n.put("Wand",wand.save(new CompoundTag()));
      }
    }
    return n;
  }
  @Override public ClientboundBlockEntityDataPacket getUpdatePacket(){return ClientboundBlockEntityDataPacket.create(this);}
  @Override protected void saveAdditional(CompoundTag n){
    super.saveAdditional(n);
    for(int i=0;i<inventory.getContainerSize();i++)n.put("Slot"+i,inventory.getItem(i).save(new CompoundTag()));
    n.put("Tank",fuel.writeToNBT(new CompoundTag()));
    if(kind==ALCHEMY_TABLE)return;
    tanks.write(n);
    if(owner!=null)n.putUUID("Owner",owner);
    n.putLong("ResearchRevision",researchRevision);
    n.putString("Work",work);n.putInt("Progress",ticks);n.putInt("Duration",duration);
  }
  @Override public void load(CompoundTag n){
    super.load(n);
    if(n.getBoolean("Visual")){
      sample=n.getString("Sample");hasBook=n.getBoolean("Book");
      running=n.getBoolean("Active");motionStart=n.getLong("Motion");rollStart=n.getLong("Roll");
      if(kind==WAND_CRAFTER)displayedWand=ItemStack.of(n.getCompound("Wand"));
      return;
    }
    for(int i=0;i<inventory.getContainerSize();i++)inventory.setItem(i,ItemStack.of(n.getCompound("Slot"+i)));
    fuel.readFromNBT(n.getCompound("Tank"));
    if(kind==ALCHEMY_TABLE){batch=null;repeat=null;owner=null;work="";ticks=duration=0;status="idle";return;}
    tanks.read(n);
    owner=n.hasUUID("Owner")?n.getUUID("Owner"):null;
    researchRevision=n.getLong("ResearchRevision");
    work=n.getString("Work");ticks=n.getInt("Progress");duration=n.getInt("Duration");
    // Old upgrades paid only on completion. All inputs are still in their original slots.
    if(kind==WAND_CRAFTER && work.startsWith("luminancy:magic/wand_")){
      work="";owner=null;ticks=duration=cost=0;status="idle";
    }
  }
}

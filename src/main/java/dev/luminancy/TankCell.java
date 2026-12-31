package dev.luminancy;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fluids.FluidStack;

/** Only the local value is persistent. Groups are indices over loaded, compatible members. */
@Mod.EventBusSubscriber(modid = Luminancy.MOD_ID)
public abstract class TankCell extends BlockEntity {
  private static final Map<Level,Grid> grids = new IdentityHashMap<>();
  private static final Direction[] SIDES = Direction.values();
  private static final class Group {
    Object type;
    long total, limit;
    Group(Object type) { this.type = type; }
  }
  private Grid grid;
  private Group group;
  private int faces;
  private long nextSync, nextNotice;
  private Object assigned;
  protected TankCell(BlockEntityType<?> type,BlockPos pos,BlockState state) { super(type,pos,state); }
  public boolean ordinary() { return true; }
  public abstract int capacity();
  public abstract int amount();
  abstract Object kind();
  abstract void store(Object type,int units);
  public boolean connected(Direction d) { return (faces & 1 << d.ordinal()) != 0; }
  public net.minecraft.network.chat.Component inspection() {
    long stored=0,cap=0;
    Object type=null;
    if(level!=null && level.isClientSide) {
      var seen=new HashSet<TankCell>();var q=new ArrayDeque<TankCell>();q.add(this);seen.add(this);
      while(!q.isEmpty()) {
        var t=q.remove();stored+=t.amount();cap+=t.capacity();
        if(t.kind()!=null)type=t.kind();
        for(var d:SIDES) if(t.connected(d) && level.hasChunkAt(t.worldPosition.relative(d))
            && level.getBlockEntity(t.worldPosition.relative(d)) instanceof TankCell x
            && x.connected(d.getOpposite()) && seen.add(x)) q.add(x);
      }
    } else { stored=total();cap=limit();type=sharedType(); }
    if(type instanceof FluidStack f)
      return net.minecraft.network.chat.Component.translatable("luminancy.storage.fluid",f.getDisplayName(),stored,cap);
    if(this instanceof LuminallTankBlockEntity)
      return net.minecraft.network.chat.Component.literal("0 / "+cap+" mB");
    return type instanceof Optics.Color color
        ? net.minecraft.network.chat.Component.translatable("luminancy.spectra.contents",color.spectrumName(),stored,cap)
        : net.minecraft.network.chat.Component.translatable("luminancy.spectra.empty",cap);
  }
  void writeFaces(CompoundTag n) { n.putInt("TankFaces",faces); }
  void readFaces(CompoundTag n) { faces=n.getInt("TankFaces"); }
  static boolean same(Object a,Object b) {
    return a==b || a instanceof FluidStack x && b instanceof FluidStack y && x.isFluidEqual(y);
  }
  @Override public void onLoad() {
    super.onLoad();
    StorageLight.refresh(this);
    if (ordinary() && !level.isClientSide && !isRemoved()) {
      grid=grids.computeIfAbsent(level,l->new Grid());
      grid.cells.put(worldPosition,this);
      grid.touch(this);
    }
  }
  private void detach() {
    if (grid!=null) {
      if(grid.cells.remove(worldPosition,this)) grid.touch(this);
      grid.dirty.remove(this); grid.active.remove(this); grid.sync.remove(this); grid.notice.remove(this);
      group=null; grid=null;
    }
  }
  @Override public void setRemoved() { detach(); super.setRemoved(); }
  @Override public void onChunkUnloaded() { detach(); super.onChunkUnloaded(); }
  @SubscribeEvent public static void unload(LevelEvent.Unload e) { if (!e.getLevel().isClientSide()) grids.remove(e.getLevel()); }
  @SubscribeEvent public static void tick(TickEvent.LevelTickEvent e) {
    if(e.phase==TickEvent.Phase.END && !e.level.isClientSide) {
      Grid g=grids.get(e.level);
      if(g!=null) g.step(e.level.getGameTime());
    }
  }
  // Client presentation belongs to this particular block entity. It is never saved,
  // counted in a transaction, or reused by a replacement at the same block position.
  private double from, target;
  private long transition;
  private Object shown;

  public double surface(double time) {
    if (!ordinary() || level==null || !level.isClientSide)
      return Math.min(1,amount()/(double)capacity());
    double t = Math.max(0,Math.min(1,(time-transition)/12));
    return from+(target-from)*t*t*(3-2*t);
  }
  // A new space directly beneath a full cell receives the descending column.
  // Both animation endpoints come from the same connection update.
  public boolean fallingFrom(TankCell upper,double time) {
    return from==0 && target==1 && time<transition+12 && upper!=null
        && upper.from>upper.target && Math.abs(transition-upper.transition)<=1
        && same(shown,upper.shown);
  }
  public Object displayedType(){return ordinary()?shown:kind();}

  void refreshed() {
    StorageLight.refresh(this);
    if (grid!=null) grid.touch(this);
    if (!ordinary()) return;
    double next=Math.min(1,amount()/(double)capacity());
    Object type=kind();
    if (level==null || !level.isClientSide) {
      shown=type;
      from=target=next;
    } else if (next!=target || type!=null && !same(type,shown)) {
      long now=level.getGameTime();
      from=type!=null && !same(type,shown)?0:surface(now);
      if (type!=null) shown=type;
      target=next;
      transition=now;
    }
  }
  private TankCell adjacent(Direction d) {
    if (grid==null) return null;
    TankCell other=grid.cells.get(worldPosition.relative(d));
    return other!=null && other.getClass()==getClass() && !other.isRemoved() ? other : null;
  }
  private TankCell linked(Direction d) {
    TankCell t=adjacent(d);
    return t!=null && group!=null && t.group==group ? t : null;
  }
  private Group current() {
    if(grid!=null) grid.rebuild();
    if(group!=null) return group;
    Group single=new Group(kind());single.total=amount();single.limit=capacity();return single;
  }
  Object identity() { return grid==null ? this : current(); }
  Object sharedType() { return current().type; }
  public long total() { return current().total; }
  public long limit() { return current().limit; }
  boolean accepts(Object type) { Object stored=sharedType();return type!=null && (stored==null||same(stored,type)); }

  /** Snapshot exactly the same loaded component used for capacity and transfers. */
  List<TankCell> members(){
    current();
    var result=new ArrayList<TankCell>();
    var seen=new HashSet<TankCell>();
    result.add(this);
    seen.add(this);
    for(int i=0;i<result.size();i++){
      for(Direction side:SIDES){
        var other=result.get(i).linked(side);
        if(other!=null && seen.add(other))result.add(other);
      }
    }
    result.sort(Comparator.comparing(TankCell::getBlockPos));
    return result;
  }

  // The caller checks access to every member. Validate the entire snapshot before
  // committing, then use the normal change, balance and sync paths.
  boolean setTotal(List<TankCell> cells,Object type,long units){
    if(!ordinary() || grid==null || units<0 || !accepts(type) || units>limit()
        || !cells.equals(members()))return false;
    long left=units;
    int[] amounts=new int[cells.size()];
    for(int i=0;i<cells.size();i++){
      var c=cells.get(i);
      if(c.isRemoved() || c.group!=group || !c.ordinary())return false;
      amounts[i]=(int)Math.min(left,c.capacity());
      left-=amounts[i];
    }
    if(left!=0)return false;
    if(units!=group.total){
      for(int i=0;i<cells.size();i++){
        var c=cells.get(i);
        c.change(type,amounts[i]);
        c.nextSync=0;
      }
      grid.rebuild();
    }
    return true;
  }

  int insert(Object type,int offered,boolean commit) {
    if(this instanceof SpectraTank && (!(type instanceof Optics.Color c)||c==Optics.Color.WHITE))return 0;
    if(offered<=0 || isRemoved() || !accepts(type)) return 0;
    Group g=current();
    int left=(int)Math.min(offered,Math.max(0,g.limit-g.total)),initial=left;
    for(TankCell c=this;c!=null && left>0;c=c.linked(Direction.UP)) {
      int moved=Math.min(left,Math.max(0,c.capacity()-c.amount()));
      if(moved>0 && commit) c.change(type,c.amount()+moved);
      left-=moved;
    }
    // The group already bounds the offer. A saturated inlet must not strand
    // space beyond the one-unit horizontal leveling tolerance. Only walk the
    // rest of the loaded group when a committed fill exhausted this column.
    if(commit && left>0){
      var seen=new HashSet<TankCell>();
      var queue=new ArrayDeque<TankCell>();
      seen.add(this);queue.add(this);
      while(left>0 && !queue.isEmpty()){
        var c=queue.remove();
        int moved=Math.min(left,Math.max(0,c.capacity()-c.amount()));
        if(moved>0){c.change(type,c.amount()+moved);left-=moved;}
        for(var side:SIDES){
          var next=c.linked(side);
          if(next!=null && seen.add(next))queue.add(next);
        }
      }
    }
    return commit?initial-left:initial;
  }
  /** Build one complete fill plan over the current group before changing any cell. */
  boolean insertBucket(FluidStack fluid) {
    return fluid.getAmount()==1000 && transferByHand(new FluidStack(fluid,1),1000,p->true,()->true);
  }

  // Hand containers can reach the whole connected tank, including from a dry
  // upper block. Change no cell until the hand/inventory exchange succeeds.
  boolean transferByHand(Object type,int delta,java.util.function.Predicate<BlockPos> access,
                         java.util.function.BooleanSupplier exchange) {
    if (!ordinary() || isRemoved() || grid==null || delta==0 || !accepts(type)) return false;
    Group g=current();
    if (g.limit-g.total<delta || g.total+delta<0) return false;
    var queue=new ArrayDeque<TankCell>();
    var seen=new HashSet<TankCell>();
    var plan=new LinkedHashMap<TankCell,Integer>();
    queue.add(this);
    seen.add(this);
    int left=Math.abs(delta);
    while (!queue.isEmpty() && left>0) {
      TankCell cell=queue.remove();
      int n=Math.min(left,delta>0?cell.capacity()-cell.amount():cell.amount());
      if (n>0) {
        if(!access.test(cell.getBlockPos()))return false;
        plan.put(cell,cell.amount()+(delta>0?n:-n));
        left-=n;
      }
      for (Direction side:SIDES) {
        var other=cell.linked(side);
        if (other!=null && seen.add(other)) queue.add(other);
      }
    }
    if (left!=0 || !exchange.getAsBoolean()) return false;
    plan.forEach((cell,value)->cell.change(type,value));
    return true;
  }

  int withdraw(Object type,int wanted,boolean commit) {
    if(wanted<=0||isRemoved()||type==null||!same(kind(),type))return 0;
    current();
    TankCell top=this;
    for(TankCell t=linked(Direction.UP);t!=null && same(t.kind(),type);t=t.linked(Direction.UP)) top=t;
    int left=wanted;
    for(TankCell c=top;c!=null&&left>0;c=c.linked(Direction.DOWN)) {
      int n=Math.min(left,c.amount());
      if(commit && n>0)c.change(type,c.amount()-n);
      left-=n;
      if(c==this)break;
    }
    return wanted-left;
  }
  private void change(Object type,int n) {
    int old=amount();
    if(n==old)return;
    store(type,n);
    StorageLight.refresh(this);
    if(level!=null)level.blockEntityChanged(worldPosition);
    if(grid!=null) {
      group.total+=(long)n-old;
      if(group.type==null)group.type=type;
      grid.wake(this);grid.sync.add(this);grid.notice.add(this);
      if(group.total==0 || assigned==null)grid.dirty.add(this);
    }
  }
  private void balance() {
    if(amount()==0 || grid==null)return;
    Object type=kind();
    TankCell below=linked(Direction.DOWN);
    if(below!=null) {
      int n=Math.min(amount(),Math.max(0,below.capacity()-below.amount()));
      if(n>0) { below.change(type,below.amount()+n);change(type,amount()-n); }
    }
    if(amount()==0)return;
    List<TankCell> row=new ArrayList<>(5);row.add(this);
    for(Direction d:Direction.Plane.HORIZONTAL){TankCell t=linked(d);if(t!=null)row.add(t);}
    if(row.size()==1)return;
    int[] amounts=new int[row.size()];
    for(int i=0;i<amounts.length;i++)amounts[i]=row.get(i).amount();
    Distribution.level(amounts,capacity());
    // A saturated column can still feed the last unit of adjacent space under
    // gravity. A dry column must retain the normal horizontal tolerance.
    TankCell above=linked(Direction.UP);
    if(above!=null && above.amount()>0 && amounts[0]==capacity()) {
      int head=above.amount();
      for(int i=1;i<amounts.length && head>0;i++) {
        int gap=capacity()-amounts[i];
        if(gap>0 && gap<=3){
          int n=Math.min(head,gap);
          amounts[0]-=n;amounts[i]+=n;head-=n;
        }
      }
    }
    for(int i=0;i<amounts.length;i++)row.get(i).change(type,amounts[i]);
  }

  private static final class Grid {
    final Map<BlockPos,TankCell> cells=new HashMap<>();
    final Set<TankCell> dirty=new LinkedHashSet<>(), active=new LinkedHashSet<>(), sync=new HashSet<>(), notice=new HashSet<>();
    void touch(TankCell t) {
      if(cells.get(t.worldPosition)==t)dirty.add(t);
      for(Direction d:SIDES){var other=t.adjacent(d);if(other!=null)dirty.add(other);}
    }
    void wake(TankCell t) {
      active.add(t);
      for(Direction d:SIDES){var other=t.linked(d);if(other!=null)active.add(other);}
    }
    void rebuild() {
      while(!dirty.isEmpty()){
        TankCell first=dirty.iterator().next();
        var region=new LinkedHashSet<TankCell>();
        var queue=new ArrayDeque<TankCell>();
        region.add(first); queue.add(first);
        while(!queue.isEmpty()){
          var c=queue.remove();dirty.remove(c);c.group=null;c.assigned=c.kind();
          for(Direction d:SIDES){var x=c.adjacent(d);if(x!=null&&region.add(x))queue.add(x);}
        }
        // Nearest wet seed wins. Position order resolves equidistant incompatible stores.
        region.stream().filter(c->c.assigned!=null).sorted(Comparator.comparing(TankCell::getBlockPos)).forEach(queue::add);
        while(!queue.isEmpty()) {
          var c=queue.remove();
          for(Direction d:SIDES){var x=c.adjacent(d);if(x!=null&&x.assigned==null){x.assigned=c.assigned;queue.add(x);}}
        }
        for(var root:region)if(root.group==null){
          var g=new Group(root.assigned);root.group=g;queue.add(root);
          while(!queue.isEmpty()){
            var c=queue.remove();g.total+=c.amount();g.limit+=c.capacity();
            int mask=0;
            for(Direction d:SIDES){
              var x=c.adjacent(d);
              if(x==null||!same(x.assigned,g.type))continue;
              mask|=1<<d.ordinal();
              if(x.group==null){x.group=g;queue.add(x);}
            }
            if(c.faces!=mask){c.faces=mask;sync.add(c);c.nextSync=0;}
            active.add(c);
          }
        }
      }
    }
    void step(long time) {
      rebuild();
      if(!active.isEmpty()) {
        var batch=List.copyOf(active);active.clear();
        for(var c:batch)if(c.grid==this)c.balance();
      }
      for(var c:List.copyOf(sync)) if(time>=c.nextSync){
        sync.remove(c);c.nextSync=time+8;
        c.level.sendBlockUpdated(c.worldPosition,c.getBlockState(),c.getBlockState(),2);
      }
      for(var c:List.copyOf(notice)) if(time>=c.nextNotice){
        notice.remove(c);c.nextNotice=time+20;
        c.level.updateNeighbourForOutputSignal(c.worldPosition,c.getBlockState().getBlock());
      }
    }
  }
}

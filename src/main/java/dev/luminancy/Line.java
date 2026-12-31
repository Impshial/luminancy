package dev.luminancy;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;

public final class Line extends BlockEntity {
  public final boolean spectra;
  UUID owner;
  Transport.Network network;
  private static final Optics.Color[] COLORS=Optics.Color.values();
  // Mode 0 is Off. Ducts use 1..7 for fixed colors, 8 for Any. Pipes use 1 for Flow.
  private int mode,links,ports,pulls,missing,blocked,separated,gaps;
  private Transport.Payload payload;
  int cursor,sourceCursor;
  private final Map<Direction,LazyOptional<?>> observed=new EnumMap<>(Direction.class);

  public Line(BlockPos p,BlockState state){
    super(Industry.LINE.get(),p,state);spectra=((LineBlock)state.getBlock()).spectra;
  }
  public boolean any(){return spectra && mode==COLORS.length;}
  public boolean enabled(){return mode!=0;}
  public Optics.Color color(){return spectra && enabled() && !any()?COLORS[mode]:null;}
  Transport.Payload payload(){return payload;}
  public boolean moving(){return payload!=null;}
  public Optics.Color movingColor(){return moving()?payload.color():null;}
  public FluidStack movingFluid(){return moving() && !spectra?payload.fluid():FluidStack.EMPTY;}
  public int faces(){return links|(ports&~blocked);}
  public int caps(){return ports&pulls&~blocked;}
  static int bit(Direction d){return 1<<d.ordinal();}
  @Override public void onLoad(){super.onLoad();if(!isRemoved() && level instanceof ServerLevel w){Transport.grid(w).add(this);if(spectra)StorageLight.refresh(this);}}
  private void detach(){
    observed.clear();
    if(level instanceof ServerLevel w)Transport.detach(w,this);
  }
  @Override public void setRemoved(){detach();super.setRemoved();}
  @Override public void onChunkUnloaded(){detach();super.onChunkUnloaded();}
  void invalidate(){if(level instanceof ServerLevel w&&!isRemoved())Transport.grid(w).dirty.add(this);}
  void motion(Transport.Payload next){
    if(!Objects.equals(payload,next)){
      payload=next;
      if(spectra)StorageLight.refresh(this);
      level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),2);
    }
  }
  private void sync(){setChanged();level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),2);}
  boolean joins(Direction d,Line other){
    return other!=null && other.spectra==spectra && other.mode==mode && !cut(d,other);
  }
  private boolean cut(Direction d,Line other){
    return (separated&bit(d))!=0 || (other.separated&bit(d.getOpposite()))!=0;
  }
  boolean partial(){return missing!=0;}
  void refresh(Transport.Grid grid){
    int edges=0,ends=0,unknown=0,stubs=0;
    for(var d:Direction.values()){
      var at=worldPosition.relative(d);
      int flag=bit(d);
      if(!level.hasChunkAt(at)){observed.remove(d);unknown|=(links|missing)&flag;continue;}
      var part=grid.lines.get(at);
      if(part!=null){
        observed.remove(d);
        if(joins(d,part))edges|=flag;
        else if(spectra==part.spectra && cut(d,part))stubs|=flag;
        continue;
      }
      var target=level.getBlockEntity(at);
      if(target==null||target instanceof Line){
        observed.remove(d);
        if(target instanceof Line)unknown|=(links|missing)&flag;
        continue;
      }
      if(spectra){
        if(Transport.spectraTarget(target))ends|=flag;
      }else{
        var cap=target.getCapability(ForgeCapabilities.FLUID_HANDLER,d.getOpposite());
        if(cap.isPresent()){
          ends|=flag;
          if(observed.put(d,cap)!=cap){
            var weak=new java.lang.ref.WeakReference<>(this);
            cap.addListener(old->{
              var line=weak.get();
              if(line!=null && line.observed.remove(d,old))line.invalidate();
            });
          }
        }else observed.remove(d);
      }
    }
    if(links!=edges||ports!=ends||missing!=unknown||gaps!=stubs){
      if(network!=null)network.motion(null);
      gaps=stubs;
      links=edges;ports=ends;missing=unknown;sync();
    }
  }
  boolean endpoint(Direction d){return (ports&~blocked&bit(d))!=0;}
  private boolean allowed(ServerPlayer p){
    return !isRemoved()&&level==p.level()&&level.mayInteract(p,worldPosition)
        &&LuminaHooks.get().canProcess(p.serverLevel(),worldPosition,p.getUUID());
  }
  int retractedMask(){return gaps|(ports&blocked);}
  public boolean retracted(Direction d){return d!=null && (retractedMask()&bit(d))!=0;}
  public boolean preview(Player p){
    return retractedMask()!=0 && !p.isSpectator() && !p.isShiftKeyDown() && p.isHolding(LuminanceWandItem::wrench);
  }
  // Local coordinates. Give the Wrench one extra pixel on each side of the missing arm.
  public AABB missingArm(Direction d,boolean padded){
    var normal=Vec3.atLowerCornerOf(d.getNormal());
    double radius=(spectra?3:4)/16d;
    double width=radius+(padded?1/16d:0);
    var center=new Vec3(.5,.5,.5);
    return new AABB(center.add(normal.scale(radius)),center.add(normal.scale(.5)))
        .inflate(normal.x==0?width:0,normal.y==0?width:0,normal.z==0?width:0);
  }
  public Direction target(Vec3 hit,Direction face){
    var offset=hit.subtract(worldPosition.getCenter());
    double radius=(spectra?3:4)/16d;
    Direction best=null,ghost=null;
    double ghostDistance=0;
    double farthest=5/16d-.0001;
    for(var d:Direction.values()){
      var normal=Vec3.atLowerCornerOf(d.getNormal());
      double distance=offset.dot(normal);
      if(distance<0)continue;
      var cross=offset.subtract(normal.scale(distance));
      double lateral=Math.max(Math.abs(cross.x),Math.max(Math.abs(cross.y),Math.abs(cross.z)));
      double armRadius=radius+((caps()&bit(d))!=0?2/16d:0);
      if((faces()&bit(d))!=0 && distance>=farthest && lateral<=armRadius+.0001){
        best=d;farthest=distance;
      }
      if(face!=null && retracted(d)){
        if(face==d && Math.abs(distance-radius)<.001 && lateral<=radius+.0001)return d;
        // Only accept a hit on the selection surface. A delayed click on the old
        // narrower arm must not reconnect it after another player has cut it.
        var arm=missingArm(d,true);
        var local=offset.add(.5,.5,.5);
        if((distance>ghostDistance || distance==ghostDistance && face==d)
            && arm.inflate(.0001).contains(local) && !arm.contains(local.relative(face,.001))){
          ghost=d;ghostDistance=distance;
        }
      }
    }
    return best!=null?best:ghost;
  }
  private Component text(String key){return Component.translatable("luminancy.network."+key);}
  public Component description(){
    if(!spectra)return text(enabled()?"flow":"off").copy().withStyle(s->s.withColor(enabled()?0xd9bbf5:0xffffff));
    var type=color();
    var label=type!=null?type.spectrumName():text(any()?"any":"unassigned");
    return Component.translatable("luminancy.network.spectra",label.copy().withStyle(s->s.withColor(type==null?0xffffff:type.rgb)));
  }
  public Component contact(Direction d){
    if((ports&bit(d))!=0)return text(retracted(d)?"blocked":(caps()&bit(d))!=0?"pull":"receive");
    return text(retracted(d)?"disconnected":"connected");
  }
  private void edited(){
    if(network!=null)network.motion(null);
    invalidate();sync();
  }
  InteractionResult configure(Player actor,Vec3 hit,Direction face){
    if(level.isClientSide)return InteractionResult.SUCCESS;
    if(!(actor instanceof ServerPlayer p)||!p.mayBuild()||p.isSpectator()||!p.canReach(worldPosition,0)||!allowed(p))return InteractionResult.FAIL;
    var grid=Transport.grid(p.serverLevel());
    grid.rebuild();
    if(network==null)return InteractionResult.FAIL;
    var end=target(hit,face);
    Component message;
    if(end!=null){
      int flag=bit(end);
      var at=worldPosition.relative(end);
      if(!level.hasChunkAt(at))return InteractionResult.FAIL;
      if((ports&flag)!=0){
        if(!level.mayInteract(p,at)||!LuminaHooks.get().canProcess(p.serverLevel(),at,p.getUUID()))return InteractionResult.FAIL;
        if((blocked&flag)!=0)blocked&=~flag;
        else if((pulls&flag)!=0){pulls&=~flag;blocked|=flag;}
        else pulls|=flag;
        edited();
      }else{
        var other=grid.lines.get(at);
        if(other==null||!other.allowed(p))return InteractionResult.FAIL;
        if(other.spectra!=spectra || other.mode!=mode){
          p.displayClientMessage(text("mismatch"),true);return InteractionResult.FAIL;
        }
        int opposite=bit(end.getOpposite());
        if(cut(end,other)){separated&=~flag;other.separated&=~opposite;}
        else {separated|=flag;other.separated|=opposite;}
        edited();other.edited();
      }
      grid.rebuild();
      message=contact(end);
    }else{
      // A second player's click can arrive after the arm has retracted.
      // Never reinterpret a stale seam click as a body edit.
      var offset=hit.subtract(worldPosition.getCenter());
      if(Math.max(Math.abs(offset.x),Math.max(Math.abs(offset.y),Math.abs(offset.z)))>=5/16d-.0001)
        return InteractionResult.FAIL;
      var parts=network.parts;
      if(parts.stream().anyMatch(Line::partial)){
        p.displayClientMessage(text("unloaded"),true);return InteractionResult.FAIL;
      }
      if(parts.stream().anyMatch(x->!x.allowed(p)))return InteractionResult.FAIL;
      int next=(mode+1)%(spectra?COLORS.length+1:2);
      network.motion(null);
      for(var line:parts){line.mode=next;line.sync();line.invalidate();}
      grid.rebuild();
      message=description();
    }
    p.displayClientMessage(message,true);
    level.playSound(null,worldPosition,SoundEvents.STONE_BUTTON_CLICK_ON,SoundSource.BLOCKS,.6f,1.15f);
    return InteractionResult.CONSUME;
  }
  @Override protected void saveAdditional(CompoundTag n){
    super.saveAdditional(n);n.putInt("Links",links|missing);n.putInt("Pull",pulls);n.putInt("Cursor",cursor);
    n.putInt("Mode",mode);n.putInt("Blocked",blocked);n.putInt("Separated",separated);n.putInt("SourceCursor",sourceCursor);
    if(owner!=null)n.putUUID("Owner",owner);
    if(color()!=null)n.putString("Color",color().name());
  }
  @Override public void load(CompoundTag n){
    super.load(n);links=n.getInt("Links");ports=n.getInt("Ports");pulls=n.getInt("Pull");cursor=n.getInt("Cursor");
    missing=0;gaps=n.getInt("Gaps");separated=n.getInt("Separated");blocked=n.getInt("Blocked");sourceCursor=n.getInt("SourceCursor");
    var old=Optics.Color.stored(n.getString("Color"));
    mode=n.contains("Mode")?n.getInt("Mode"):!spectra?1:old==null?0:old.ordinal();
    if(mode<0||mode>(spectra?COLORS.length:1))mode=0;
    payload=Transport.Payload.read(n.getCompound("Payload"),spectra);
    owner=n.hasUUID("Owner")?n.getUUID("Owner"):null;
  }
  @Override public CompoundTag getUpdateTag(){
    var n=saveWithoutMetadata();n.putInt("Links",links);n.putInt("Ports",ports);n.putInt("Gaps",gaps);
    if(moving())n.put("Payload",payload.save());
    return n;
  }
  @Override public ClientboundBlockEntityDataPacket getUpdatePacket(){return ClientboundBlockEntityDataPacket.create(this);}
}

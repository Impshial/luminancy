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
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;

public final class Line extends BlockEntity {
  public final boolean spectra;
  UUID owner;
  Transport.Network network;
  private int links,ports,pulls,missing;
  private Optics.Color assignment;
  private boolean moving;
  int cursor;
  private final Map<Direction,LazyOptional<?>> observed=new EnumMap<>(Direction.class);

  public Line(BlockPos p,BlockState state){
    super(Industry.LINE.get(),p,state);spectra=((LineBlock)state.getBlock()).spectra;
  }
  public Optics.Color color(){return assignment;}
  public boolean moving(){return moving;}
  public int faces(){return links|ports;}
  public int caps(){return ports&pulls;}
  static int bit(Direction d){return 1<<d.ordinal();}
  @Override public void onLoad(){super.onLoad();if(!isRemoved() && level instanceof ServerLevel w)Transport.grid(w).add(this);}
  private void detach(){
    observed.clear();
    if(level instanceof ServerLevel w)Transport.detach(w,this);
  }
  @Override public void setRemoved(){detach();super.setRemoved();}
  @Override public void onChunkUnloaded(){detach();super.onChunkUnloaded();}
  void invalidate(){if(level instanceof ServerLevel w&&!isRemoved())Transport.grid(w).dirty.add(this);}
  void motion(boolean value){if(moving!=value){moving=value;sync();}}
  private void sync(){setChanged();level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),2);}
  boolean joins(Line other){return other!=null && other.spectra==spectra && other.assignment==assignment;}
  boolean partial(){return missing!=0;}
  void refresh(Transport.Grid grid){
    int edges=0,ends=0,unknown=0;
    for(var d:Direction.values()){
      var at=worldPosition.relative(d);
      int flag=bit(d);
      if(!level.hasChunkAt(at)){unknown|=(links|missing)&flag;continue;}
      var part=grid.lines.get(at);
      if(part!=null){if(joins(part))edges|=flag;continue;}
      var target=level.getBlockEntity(at);
      if(target==null||target instanceof Line){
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
            cap.addListener(ignored->{var line=weak.get();if(line!=null)line.invalidate();});
          }
        }
      }
    }
    if(links!=edges||ports!=ends||missing!=unknown){
      links=edges;ports=ends;missing=unknown;sync();
    }
  }
  boolean endpoint(Direction d){return (ports&bit(d))!=0;}
  private boolean allowed(ServerPlayer p){
    return !isRemoved()&&level==p.level()&&level.mayInteract(p,worldPosition)
        &&LuminaHooks.get().canProcess(p.serverLevel(),worldPosition,p.getUUID());
  }
  InteractionResult configure(Player actor,Vec3 hit){
    if(level.isClientSide)return InteractionResult.SUCCESS;
    if(!(actor instanceof ServerPlayer p)||!p.mayBuild()||p.isSpectator()||!p.canReach(worldPosition,0)||!allowed(p))return InteractionResult.FAIL;
    var grid=Transport.grid(p.serverLevel());grid.rebuild();
    if(network==null)return InteractionResult.FAIL;
    var offset=hit.subtract(Vec3.atCenterOf(worldPosition));
    Direction end=null;
    double best=0;
    for(var d:Direction.values())if(endpoint(d)){
      double distance=offset.dot(Vec3.atLowerCornerOf(d.getNormal()));
      if(distance>=5/16d-.0001 && distance>best){end=d;best=distance;}
    }
    Component message;
    if(end!=null){
      pulls^=bit(end);
      message=Component.translatable((caps()&bit(end))!=0?"luminancy.network.pull":"luminancy.network.flow");
      sync();invalidate();
    }else if(spectra){
      var parts=network.parts;
      if(parts.stream().anyMatch(Line::partial)){
        p.displayClientMessage(Component.translatable("luminancy.network.unloaded"),true);return InteractionResult.FAIL;
      }
      if(parts.stream().anyMatch(x->!x.allowed(p)))return InteractionResult.FAIL;
      var next=assignment==null?Optics.Color.RED:assignment==Optics.Color.VIOLET?null:Optics.Color.values()[assignment.ordinal()+1];
      for(var line:parts){line.assignment=next;line.moving=false;line.sync();line.invalidate();}
      message=next==null?Component.translatable("luminancy.network.unassigned"):next.spectrumName();
    }else return InteractionResult.CONSUME;
    grid.rebuild();
    p.displayClientMessage(message,true);
    level.playSound(null,worldPosition,SoundEvents.STONE_BUTTON_CLICK_ON,SoundSource.BLOCKS,.6f,1.15f);
    return InteractionResult.CONSUME;
  }
  @Override protected void saveAdditional(CompoundTag n){
    super.saveAdditional(n);n.putInt("Links",links|missing);n.putInt("Pull",pulls);n.putInt("Cursor",cursor);
    if(owner!=null)n.putUUID("Owner",owner);
    if(assignment!=null)n.putString("Color",assignment.name());
  }
  @Override public void load(CompoundTag n){
    super.load(n);links=n.getInt("Links");ports=n.getInt("Ports");pulls=n.getInt("Pull");cursor=n.getInt("Cursor");
    assignment=spectra?Optics.Color.stored(n.getString("Color")):null;moving=n.getBoolean("Moving");
    owner=n.hasUUID("Owner")?n.getUUID("Owner"):null;
  }
  @Override public CompoundTag getUpdateTag(){
    var n=saveWithoutMetadata();n.putInt("Links",links);n.putInt("Ports",ports);n.putBoolean("Moving",moving);return n;
  }
  @Override public ClientboundBlockEntityDataPacket getUpdatePacket(){return ClientboundBlockEntityDataPacket.create(this);}
}

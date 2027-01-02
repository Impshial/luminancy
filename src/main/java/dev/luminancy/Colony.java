package dev.luminancy;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

/** Server-wide occupancy survives child unloads and time spent in a Binder. */
final class Colony extends net.minecraft.world.level.saveddata.SavedData {
  private final Map<UUID,Set<UUID>> broods=new HashMap<>();
  private final Map<Long,Map<UUID,BlockPos>> ceilings=new HashMap<>();
  private static long cell(BlockPos p){return ChunkPos.asLong(p.getX()>>6,p.getZ()>>6);}
  static Colony of(ServerLevel l){
    return l.getServer().overworld().getDataStorage().computeIfAbsent(Colony::read,Colony::new,"luminancy_colonies");
  }
  boolean spaced(BlockPos p){
    for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++){
      var nearby=ceilings.get(cell(p.offset(x*64,0,z*64)));
      if(nearby!=null)for(var q:nearby.values())if(q.distSqr(p)<4096)return false;
    }
    return true;
  }
  void anchor(UUID id,BlockPos pos,boolean add){
    var sector=ceilings.computeIfAbsent(cell(pos),k->new HashMap<>());
    if(add)sector.put(id,pos.immutable());else sector.remove(id);
    if(sector.isEmpty())ceilings.remove(cell(pos));
    setDirty();
  }
  int count(UUID id){return broods.getOrDefault(id,Set.of()).size();}
  void child(UUID parent,UUID child,boolean add){
    if(parent==null)return;
    var set=broods.computeIfAbsent(parent,k->new HashSet<>());
    if(add)set.add(child);else set.remove(child);
    if(set.isEmpty())broods.remove(parent);
    setDirty();
  }
  @Override public CompoundTag save(CompoundTag tag){
    var locations=new CompoundTag();
    ceilings.values().forEach(group->group.forEach((k,v)->locations.putLong(k.toString(),v.asLong())));
    tag.put("Locations",locations);
    var occupants=new CompoundTag();
    broods.forEach((k,v)->{
      var list=new ListTag();v.forEach(id->list.add(NbtUtils.createUUID(id)));
      occupants.put(k.toString(),list);
    });
    tag.put("Occupants",occupants);return tag;
  }
  static Colony read(CompoundTag tag){
    var c=new Colony();
    var loc=tag.getCompound("Locations");
    for(var k:loc.getAllKeys())c.anchor(UUID.fromString(k),BlockPos.of(loc.getLong(k)),true);
    var sets=tag.getCompound("Occupants");
    for(var k:sets.getAllKeys())for(var v:sets.getList(k,Tag.TAG_INT_ARRAY))c.child(UUID.fromString(k),NbtUtils.loadUUID(v),true);
    return c;
  }
}

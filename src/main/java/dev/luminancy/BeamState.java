package dev.luminancy;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

public record BeamState(UUID id,BlockPos origin,long start,boolean attack,List<BeamTrace.Segment> segments,
    BlockPos sampleAt,ItemStack sample,Map<BlockPos,Gain> gains, boolean completed){
  public BeamState(UUID id,BlockPos origin,long start,boolean attack,List<BeamTrace.Segment> segments,
      BlockPos sampleAt,ItemStack sample,Map<BlockPos,Gain> gains){
    this(id,origin,start,attack,segments,sampleAt,sample,gains,false);
  }
  public record Gain(Optics.Color color,int initial,int amount,int capacity){}
  public static final int DURATION=160;
  BeamState quiet(){return new BeamState(id,origin,start,false,segments,sampleAt,sample,gains);}
  static BeamState ended(BeamState s,boolean complete){return new BeamState(s.id,s.origin,s.start,false,List.of(),s.sampleAt,ItemStack.EMPTY,complete?s.gains:Map.of(),complete);}
  static void vector(FriendlyByteBuf b,Vec3 v){b.writeDouble(v.x).writeDouble(v.y).writeDouble(v.z);}
  static Vec3 vector(FriendlyByteBuf b){return new Vec3(b.readDouble(),b.readDouble(),b.readDouble());}
  public static void writeSegments(FriendlyByteBuf b,List<BeamTrace.Segment> segments){
    b.writeCollection(segments,(buf,s)->{vector(buf,s.from());vector(buf,s.to());buf.writeMap(s.mix(),FriendlyByteBuf::writeEnum,FriendlyByteBuf::writeVarInt);buf.writeBoolean(s.reflected());});
  }
  public static List<BeamTrace.Segment> readSegments(FriendlyByteBuf b){
    return b.readList(buf->new BeamTrace.Segment(vector(buf),vector(buf),buf.readMap(p->p.readEnum(Optics.Color.class),FriendlyByteBuf::readVarInt),buf.readBoolean()));
  }
  static void write(BeamState s,FriendlyByteBuf b){
    b.writeUUID(s.id);b.writeBlockPos(s.origin);b.writeLong(s.start);b.writeBoolean(s.attack);writeSegments(b,s.segments);
    b.writeBlockPos(s.sampleAt);b.writeItem(s.sample);b.writeMap(s.gains,FriendlyByteBuf::writeBlockPos,(buf,g)->{
      buf.writeEnum(g.color);buf.writeVarInt(g.initial);buf.writeVarInt(g.amount);buf.writeVarInt(g.capacity);});
    b.writeBoolean(s.completed);
  }
  static BeamState read(FriendlyByteBuf b){
    return new BeamState(b.readUUID(),b.readBlockPos(),b.readLong(),b.readBoolean(),readSegments(b),b.readBlockPos(),b.readItem(),
      b.readMap(FriendlyByteBuf::readBlockPos,buf->new Gain(buf.readEnum(Optics.Color.class),buf.readVarInt(),buf.readVarInt(),buf.readVarInt())),b.readBoolean());
  }
}

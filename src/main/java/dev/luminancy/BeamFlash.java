package dev.luminancy;

import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** One-shot presentation only. No collector gains, item stack, cycle registration or end packet. */
public record BeamFlash(UUID id, ResourceLocation dimension, BlockPos origin, BlockPos sampleAt,
                        List<BeamTrace.Segment> segments, List<Vec3> sparks) {
  static void write(BeamFlash flash, FriendlyByteBuf buffer) {
    buffer.writeUUID(flash.id);
    buffer.writeResourceLocation(flash.dimension);
    buffer.writeBlockPos(flash.origin);
    buffer.writeBlockPos(flash.sampleAt);
    BeamState.writeSegments(buffer, flash.segments);
    buffer.writeCollection(flash.sparks, BeamState::vector);
  }

  static BeamFlash read(FriendlyByteBuf buffer) {
    return new BeamFlash(buffer.readUUID(), buffer.readResourceLocation(), buffer.readBlockPos(),
        buffer.readBlockPos(), BeamState.readSegments(buffer), buffer.readList(BeamState::vector));
  }
}

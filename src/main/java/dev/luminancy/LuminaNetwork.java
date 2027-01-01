package dev.luminancy;

import java.util.Optional;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;

public final class LuminaNetwork {
  private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
      Luminancy.id("main"), () -> "21", "21"::equals, "21"::equals);

  private record OpenWheel(long id,int slot,int item,int installed,int count,int disabled){}
  private record SetWheel(long id,int disabled){}
  private record DismissWheel(long id){}
  public static void openWheel(long id,int slot,net.minecraft.world.item.ItemStack held){
    CHANNEL.sendToServer(new OpenWheel(id,slot,net.minecraft.world.item.Item.getId(held.getItem()),WheelEntry.installed(held),held.getCount(),WheelEntry.disabled(held)));
  }
  public static void setWheel(long id,int disabled){CHANNEL.sendToServer(new SetWheel(id,disabled));}
  static void dismissWheel(ServerPlayer p,long id){
    CHANNEL.send(PacketDistributor.PLAYER.with(()->p),new DismissWheel(id));
  }

  private record ChainStrike(ResourceLocation dimension,long seed,List<Vec3> path){}
  static void chainStrike(ServerLevel level,List<Vec3> path){
    var start=path.get(0);
    var target=new PacketDistributor.TargetPoint(start.x,start.y,start.z,64,level.dimension());
    CHANNEL.send(PacketDistributor.NEAR.with(()->target),
        new ChainStrike(level.dimension().location(),level.random.nextLong(),List.copyOf(path)));
  }

  private record TakeAltarItem(ResourceLocation dimension,BlockPos pos,long revision){}
  public static void takeAltarItem(RitualEntity altar){
    CHANNEL.sendToServer(new TakeAltarItem(altar.getLevel().dimension().location(),altar.getBlockPos(),altar.revision()));
  }

  private record Choose(int menu,long session,long revision,String row){}
  public static void select(AltarMenu menu,long revision,Imbuement choice){
    CHANNEL.sendToServer(new Choose(menu.containerId,menu.session,revision,choice.id));
  }
  private record WandPulse(int slot) {}
  private record Pickup(int orb, int player) {}
  private record Turn(net.minecraft.core.BlockPos pos, int step) {}
  public static void rotate(net.minecraft.core.BlockPos pos, int step) { CHANNEL.sendToServer(new Turn(pos,step)); }

  static void beam(ServerPlayer p,BeamState state){CHANNEL.send(PacketDistributor.PLAYER.with(()->p),state);}
  static void flash(ServerPlayer p,BeamFlash flash){CHANNEL.send(PacketDistributor.PLAYER.with(()->p),flash);}
  static void oculus(ServerPlayer player, OculusScan.View view) {
    CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), view);
  }

  private record OpenLibrum() {}
  private record CloseLectern(UUID opening, boolean take) {}
  private record ToggleLens() {}
  private record HatPose(int entity, boolean down) {}

  public static void toggleLens() { CHANNEL.sendToServer(new ToggleLens()); }
  static void hatPose(ServerPlayer player, boolean down) {
    CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player), new HatPose(player.getId(), down));
  }
  static void syncHat(ServerPlayer viewer, ServerPlayer wearer) {
    CHANNEL.send(PacketDistributor.PLAYER.with(() -> viewer), new HatPose(wearer.getId(), true));
  }

  public static void requestLibrum() { CHANNEL.sendToServer(new OpenLibrum()); }

  public static void closeLectern(UUID opening, boolean take) {
    CHANNEL.sendToServer(new CloseLectern(opening, take));
  }

  static void openLibrum(ServerPlayer player) { openLibrum(player, null); }

  static void openLibrum(ServerPlayer player, LecternBlockEntity lectern) {
    UUID id = UUID.randomUUID();
    boolean canTake = LibrumLectern.begin(player, id, lectern);
    var target = PacketDistributor.PLAYER.with(() -> player);
    Knowledge.get(player.server).notes(player);
    Knowledge.get(player.server).syncGuide(player,false);
    LibrumSnapshot.send(id, canTake, Librum.catalog(player), packet -> CHANNEL.send(target, packet));
  }

  static void refreshCatalog(ServerPlayer player){
    var target=PacketDistributor.PLAYER.with(()->player);
    LibrumSnapshot.send(LibrumSnapshot.REFRESH,false,Librum.catalog(player),packet->CHANNEL.send(target,packet));
  }

  private record GuildRequest(String action,String value){}
  private record MagicUpdate(String kind,net.minecraft.nbt.CompoundTag data){}
  public static void guild(String action,String value){CHANNEL.sendToServer(new GuildRequest(action,value));}
  static void tracking(ServerLevel world,net.minecraft.core.BlockPos pos,String kind,net.minecraft.nbt.CompoundTag data){
    CHANNEL.send(PacketDistributor.TRACKING_CHUNK.with(()->world.getChunkAt(pos)),new MagicUpdate(kind,data));
  }
  static void update(ServerPlayer player,String kind,net.minecraft.nbt.CompoundTag data){
    CHANNEL.send(PacketDistributor.PLAYER.with(()->player),new MagicUpdate(kind,data.copy()));
  }
  private record CraftRequest(int menu,net.minecraft.world.item.ItemStack wand,List<net.minecraft.world.item.ItemStack> parts){}
  public static void craftWand(StationMenu menu){
    CHANNEL.sendToServer(new CraftRequest(menu.containerId,menu.wand().copy(),
        java.util.stream.IntStream.range(0,4).mapToObj(i->menu.edit.getItem(i).copy()).toList()));
  }
  private record RotateSpell(int slot,UUID wand,SpellRotation.Action action,String id,boolean skip){}
  public static void rotateSpell(int slot,UUID wand,SpellRotation.Action action,Spell spell,boolean skip){
    CHANNEL.sendToServer(new RotateSpell(slot,wand,action,spell==null?"":spell.id,skip));
  }
  private record SpellRequest(int menu,StationMenu.Action action,String spell,int slot,net.minecraft.world.item.ItemStack wand){}
  public static void workstation(StationMenu menu,StationMenu.Action action,String spell,int slot){
    CHANNEL.sendToServer(new SpellRequest(menu.containerId,action,spell,slot,menu.wand().copy()));
  }
  private record Motion(int key){}
  public static void motion(int key){CHANNEL.sendToServer(new Motion(key));}
  private record Bench(int menu,int shortcut){}
  public static void bench(int menu,int shortcut){CHANNEL.sendToServer(new Bench(menu,shortcut));}
  static void init() {
    CHANNEL.registerMessage(24,RotateSpell.class,(m,b)->{
      b.writeByte(m.slot);b.writeUUID(m.wand).writeEnum(m.action).writeUtf(m.id,128).writeBoolean(m.skip);
    },b->new RotateSpell(b.readUnsignedByte(),b.readUUID(),b.readEnum(SpellRotation.Action.class),b.readUtf(128),b.readBoolean()),(m,c)->{
      var ctx=c.get();var p=ctx.getSender();
      if(p!=null)ctx.enqueueWork(()->SpellRotation.handle(p,m.slot,m.wand,m.action,m.id,m.skip));
      ctx.setPacketHandled(true);
    },Optional.of(NetworkDirection.PLAY_TO_SERVER));
    CHANNEL.registerMessage(23,Bench.class,(m,b)->b.writeVarInt(m.menu).writeByte(m.shortcut),b->new Bench(b.readVarInt(),b.readUnsignedByte()),(m,c)->{
      var ctx=c.get();var p=ctx.getSender();
      if(p!=null)ctx.enqueueWork(()->WorkshopPowers.action(p,m.menu,m.shortcut));
      ctx.setPacketHandled(true);
    },Optional.of(NetworkDirection.PLAY_TO_SERVER));
    CHANNEL.registerMessage(22,Motion.class,(m,b)->b.writeByte(m.key),b->new Motion(b.readByte()),(m,c)->{
      var ctx=c.get();var p=ctx.getSender();
      if(p!=null)ctx.enqueueWork(()->WearablePowers.motion(p,m.key));
      ctx.setPacketHandled(true);
    },Optional.of(NetworkDirection.PLAY_TO_SERVER));
    CHANNEL.registerMessage(21,CraftRequest.class,(m,b)->{
      b.writeVarInt(m.menu).writeItem(m.wand);
      m.parts.forEach(b::writeItem);
    },b->new CraftRequest(b.readVarInt(),b.readItem(),List.of(b.readItem(),b.readItem(),b.readItem(),b.readItem())),(m,c)->{
      var ctx=c.get();var p=ctx.getSender();
      if(p!=null)ctx.enqueueWork(()->{
        if(p.containerMenu instanceof StationMenu menu && menu.containerId==m.menu)menu.craft(p,m.wand,m.parts);
      });
      ctx.setPacketHandled(true);
    },Optional.of(NetworkDirection.PLAY_TO_SERVER));
    CHANNEL.registerMessage(20,SpellRequest.class,(m,b)->{
      b.writeVarInt(m.menu).writeEnum(m.action).writeUtf(m.spell,128).writeInt(m.slot);
      b.writeItem(m.wand);
    },b->new SpellRequest(b.readVarInt(),b.readEnum(StationMenu.Action.class),b.readUtf(128),b.readInt(),b.readItem()),(m,c)->{
      var ctx=c.get();var p=ctx.getSender();
      if(p!=null)ctx.enqueueWork(()->{
        if(p.containerMenu instanceof StationMenu menu&&menu.containerId==m.menu)menu.request(p,m.action,m.spell,m.slot,m.wand);
      });
      ctx.setPacketHandled(true);
    },Optional.of(NetworkDirection.PLAY_TO_SERVER));
    CHANNEL.registerMessage(18,GuildRequest.class,(m,b)->{b.writeUtf(m.action,16);b.writeUtf(m.value,48);},
        b->new GuildRequest(b.readUtf(16),b.readUtf(48)),(m,c)->{
          var ctx=c.get();var p=ctx.getSender();
          if(p!=null)ctx.enqueueWork(()->Knowledge.get(p.server).guild(p,m.action,m.value));
          ctx.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_SERVER));
    CHANNEL.registerMessage(19,MagicUpdate.class,(m,b)->{b.writeUtf(m.kind);b.writeNbt(m.data);},
        b->new MagicUpdate(b.readUtf(),b.readNbt()),(m,c)->{
          var ctx=c.get();
          ctx.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->
              dev.luminancy.client.MagicClient.receive(m.kind,m.data)));
          ctx.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    CHANNEL.registerMessage(15,OpenWheel.class,
        (m,b)->{b.writeLong(m.id).writeByte(m.slot);b.writeVarInt(m.item).writeVarInt(m.installed).writeVarInt(m.count).writeVarInt(m.disabled);},
        b->new OpenWheel(b.readLong(),b.readUnsignedByte(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt()),(m,c)->{
          var ctx=c.get();var p=ctx.getSender();
          if(p!=null)ctx.enqueueWork(()->WheelSession.open(p,m.id,m.slot,m.item,m.installed,m.count,m.disabled));
          ctx.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_SERVER));
    CHANNEL.registerMessage(16,SetWheel.class,
        (m,b)->{b.writeLong(m.id);b.writeVarInt(m.disabled);},b->new SetWheel(b.readLong(),b.readVarInt()),(m,c)->{
          var ctx=c.get();var p=ctx.getSender();
          if(p!=null)ctx.enqueueWork(()->WheelSession.edit(p,m.id,m.disabled));
          ctx.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_SERVER));
    CHANNEL.registerMessage(17,DismissWheel.class,
        (m,b)->b.writeLong(m.id),b->new DismissWheel(b.readLong()),(m,c)->{
          var ctx=c.get();
          ctx.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->
              dev.luminancy.client.ImbuementWheel.dismiss(m.id)));
          ctx.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    CHANNEL.registerMessage(14,ChainStrike.class,
        (m,b)->{b.writeResourceLocation(m.dimension).writeLong(m.seed);b.writeCollection(m.path,BeamState::vector);},
        b->new ChainStrike(b.readResourceLocation(),b.readLong(),b.readList(BeamState::vector)),(m,context)->{
          var ctx=context.get();
          ctx.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->
              dev.luminancy.client.OpticalEffects.chainStrike(m.dimension,m.seed,m.path)));
          ctx.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    CHANNEL.registerMessage(13,TakeAltarItem.class,
        (m,b)->b.writeResourceLocation(m.dimension).writeBlockPos(m.pos).writeLong(m.revision),
        b->new TakeAltarItem(b.readResourceLocation(),b.readBlockPos(),b.readLong()),(m,context)->{
          var ctx=context.get();var player=ctx.getSender();
          if(player!=null)ctx.enqueueWork(()->AltarTarget.take(player,m.dimension,m.pos,m.revision));
          ctx.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_SERVER));
    CHANNEL.registerMessage(12,Choose.class,
        (m,b)->{b.writeVarInt(m.menu).writeLong(m.session).writeLong(m.revision);b.writeUtf(m.row,100);},
        b->new Choose(b.readVarInt(),b.readLong(),b.readLong(),b.readUtf(100)),(m,context)->{
          var ctx=context.get();var player=ctx.getSender();
          ctx.enqueueWork(()->{
            if(player!=null && player.containerMenu instanceof AltarMenu menu && menu.containerId==m.menu)
              menu.select(player,m.session,m.revision,m.row);
          });
          ctx.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_SERVER));
    CHANNEL.registerMessage(11, CloseLectern.class,
        (request,b) -> b.writeUUID(request.opening).writeBoolean(request.take),
        b -> new CloseLectern(b.readUUID(), b.readBoolean()), (request,context) -> {
          var ctx = context.get();
          var player = ctx.getSender();
          if (player != null) ctx.enqueueWork(() -> LibrumLectern.finish(player, request.opening, request.take));
          ctx.setPacketHandled(true);
        }, Optional.of(NetworkDirection.PLAY_TO_SERVER));
    CHANNEL.registerMessage(9, ToggleLens.class, (request, buffer) -> {}, buffer -> new ToggleLens(), (request, context) -> {
      var ctx = context.get();
      var player = ctx.getSender();
      if (player != null) ctx.enqueueWork(() -> OculusScan.toggle(player));
      ctx.setPacketHandled(true);
    }, Optional.of(NetworkDirection.PLAY_TO_SERVER));
    CHANNEL.registerMessage(10, HatPose.class,
        (pose,b) -> b.writeVarInt(pose.entity).writeBoolean(pose.down),
        b -> new HatPose(b.readVarInt(),b.readBoolean()), (pose, context) -> {
          var ctx = context.get();
          ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
              () -> () -> dev.luminancy.client.OculusView.hatPose(pose.entity, pose.down)));
          ctx.setPacketHandled(true);
        }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    CHANNEL.registerMessage(7, OpenLibrum.class, (request, buffer) -> {}, buffer -> new OpenLibrum(), (request, context) -> {
      var ctx = context.get();
      var player = ctx.getSender();
      ctx.enqueueWork(() -> {
        if (player == null || !player.isAlive() || player.containerMenu != player.inventoryMenu) return;
        if (Librum.unlocked(player)) openLibrum(player);
        else player.displayClientMessage(net.minecraft.network.chat.Component.translatable("luminancy.librum.locked"), true);
      });
      ctx.setPacketHandled(true);
    }, Optional.of(NetworkDirection.PLAY_TO_SERVER));
    CHANNEL.registerMessage(8, LibrumSnapshot.class, LibrumSnapshot::write, LibrumSnapshot::read, (packet, context) -> {
      var ctx = context.get();
      ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
          () -> () -> dev.luminancy.client.LibrumClient.receive(packet)));
      ctx.setPacketHandled(true);
    }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    CHANNEL.registerMessage(6, OculusScan.View.class, OculusScan.View::write, OculusScan.View::read, (view,context)->{
      var ctx=context.get();
      ctx.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->dev.luminancy.client.OculusView.receive(view)));
      ctx.setPacketHandled(true);
    },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    CHANNEL.registerMessage(5,BeamFlash.class,BeamFlash::write,BeamFlash::read,(flash,context)->{
      var ctx=context.get();ctx.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->dev.luminancy.client.OpticalEffects.flash(flash)));
      ctx.setPacketHandled(true);
    },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    CHANNEL.registerMessage(4,BeamState.class,BeamState::write,BeamState::read,(state,context)->{
      var ctx=context.get();ctx.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->dev.luminancy.client.OpticalEffects.receive(state)));
      ctx.setPacketHandled(true);
    },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    CHANNEL.registerMessage(3, RitualSync.class,
        (msg,b)->{
          b.writeResourceLocation(msg.dimension).writeBoolean(msg.pulse);
          RitualAreas.State.write(msg.state,b);
        },b->new RitualSync(b.readResourceLocation(),b.readBoolean(),RitualAreas.State.read(b)),
        (s,context)->{
          var ctx=context.get();
          ctx.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->dev.luminancy.client.RitualView.receive(s.dimension,s.state,s.pulse)));
          ctx.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    CHANNEL.registerMessage(2, Turn.class, (m,b)->b.writeBlockPos(m.pos).writeByte(m.step),
        b->new Turn(b.readBlockPos(),b.readByte()), (m,context)->{
          var ctx=context.get(); var p=ctx.getSender();
          ctx.enqueueWork(()->{
            if(p==null || Math.abs(m.step)!=1 || !p.isShiftKeyDown() || p.containerMenu!=p.inventoryMenu
                || !p.serverLevel().hasChunkAt(m.pos) || !p.canReach(m.pos,0)
                || LuminaHooks.get().packingTool(p.getMainHandItem()) || LuminaHooks.get().packingTool(p.getOffhandItem()))return;
            var hit=p.pick(p.getBlockReach(),1,false);
            if(hit instanceof net.minecraft.world.phys.BlockHitResult b && b.getType()==net.minecraft.world.phys.HitResult.Type.BLOCK
                && b.getBlockPos().equals(m.pos) && p.level().getBlockEntity(m.pos) instanceof OpticDevice d && d.allowed(p))
              { d.authorize(p,false); d.rotate(m.step); }
          });ctx.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_SERVER));
    CHANNEL.registerMessage(0, WandPulse.class,
        (m, b) -> b.writeByte(m.slot),
        b -> new WandPulse(b.readUnsignedByte()),
        (m, context) -> {
          context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
              () -> () -> dev.luminancy.client.LuminaHud.pulse(m.slot)));
          context.get().setPacketHandled(true);
        }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    CHANNEL.registerMessage(1, Pickup.class,
        (m, b) -> b.writeVarInt(m.orb).writeVarInt(m.player),
        b -> new Pickup(b.readVarInt(), b.readVarInt()),
        (m, context) -> {
          context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
              () -> () -> dev.luminancy.client.LuminaHud.pickup(m.orb, m.player)));
          context.get().setPacketHandled(true);
        }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
  }

  static void pulse(ServerPlayer player, int slot) {
    CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new WandPulse(slot));
  }

  private record RitualSync(ResourceLocation dimension,boolean pulse,RitualAreas.State state){}
  static void ritual(ServerPlayer player,RitualAreas.State state) {
    CHANNEL.send(PacketDistributor.PLAYER.with(()->player),new RitualSync(player.level().dimension().location(),false,state));
  }
  static void ritual(ServerLevel level,RitualAreas.State state,boolean pulse) {
    var chunk=new net.minecraft.world.level.ChunkPos(state.center());
    for(var p:level.getChunkSource().chunkMap.getPlayers(chunk,false)){
      boolean nearby=pulse && state.center().closerToCenterThan(p.position(),48);
      CHANNEL.send(PacketDistributor.PLAYER.with(()->p),new RitualSync(level.dimension().location(),nearby,state));
    }
  }

  static void pickup(LuminaOrb orb, Player player) {
    CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(() -> orb), new Pickup(orb.getId(), player.getId()));
  }
}

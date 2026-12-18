package dev.luminancy.client;

import dev.luminancy.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.*;
import net.minecraft.util.RandomSource;

@net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid=Luminancy.MOD_ID,value=net.minecraftforge.api.distmarker.Dist.CLIENT)
public final class AthanorSound extends AbstractTickableSoundInstance {
  private static final Map<Athanor,AthanorSound> playing=new WeakHashMap<>();
  private final Athanor machine;
  private int age;
  private AthanorSound(Athanor a) {
    super(SoundEvents.BEACON_AMBIENT,SoundSource.BLOCKS,RandomSource.create());
    machine=a;var p=a.getBlockPos();x=p.getX()+.5;y=p.getY()+.5;z=p.getZ()+.5;
    looping=true;volume=.14f;pitch=.86f;
  }
  public static void update(Athanor a) {
    if(a.flame()==null||a.isRemoved()||playing.containsKey(a))return;
    var loop=new AthanorSound(a);playing.put(a,loop);Minecraft.getInstance().getSoundManager().play(loop);
  }
  @net.minecraftforge.eventbus.api.SubscribeEvent
  public static void unload(net.minecraftforge.event.level.LevelEvent.Unload event) {
    if(event.getLevel().isClientSide())playing.values().removeIf(loop->{
      if(loop.machine.getLevel()!=event.getLevel())return false;
      loop.stop();return true;
    });
  }
  @Override public void tick(){
    var w=Minecraft.getInstance().level;
    if(w==null||machine.isRemoved()||machine.getLevel()!=w||machine.flame()==null||!w.hasChunkAt(machine.getBlockPos())){
      stop();playing.remove(machine);return;
    }
    if(++age%65==0)w.playLocalSound(x,y,z,SoundEvents.FIRE_AMBIENT,SoundSource.BLOCKS,.13f,1.15f,false);
  }
}

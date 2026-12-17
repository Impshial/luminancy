package dev.luminancy.client.light;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.Event;

/** Client Forge event for items whose emission is defined by the item itself, e.g. a powered lamp. */
public final class CarriedLightEvent extends Event {
  private final Entity carrier;
  private final ItemStack stack;
  private int level, rgb;

  CarriedLightEvent(Entity carrier, ItemStack stack, int level, int rgb) {
    this.carrier = carrier;
    this.stack = stack;
    setLight(level, rgb);
  }

  public Entity getCarrier() { return carrier; }
  public ItemStack getStack() { return stack; }
  public int getLightLevel() { return level; }
  public int getColor() { return rgb; }
  public void setLight(int level, int rgb) {
    this.level = Mth.clamp(level, 0, 15);
    this.rgb = rgb & 0xffffff;
  }
}

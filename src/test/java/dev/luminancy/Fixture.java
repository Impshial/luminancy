package dev.luminancy;
import net.minecraft.world.item.*;
public class Fixture {
 public static ItemStack item(Imbuement.Family f,Imbuement i,int mode) {
  var s=new ItemStack(f==Imbuement.Family.MAP?Items.FILLED_MAP:f.item());
  if(mode==2)for(var a:f.choices)a.append(s);else i.append(s);
  if(mode==0)Imbuement.setDisabled(s,i.bit(f));
  return s;
 }
}

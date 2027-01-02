package dev.luminancy.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import dev.luminancy.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

public final class JarRenderer extends BlockEntityWithoutLevelRenderer {
  private JarRenderer(){super(Minecraft.getInstance().getBlockEntityRenderDispatcher(),Minecraft.getInstance().getEntityModels());}
  public static final class Extension implements net.minecraftforge.client.extensions.common.IClientItemExtensions {
    private JarRenderer renderer;
    @Override public BlockEntityWithoutLevelRenderer getCustomRenderer(){
      if(renderer==null)renderer=new JarRenderer();
      return renderer;
    }
  }
  @Override public void renderByItem(ItemStack stack,ItemDisplayContext ctx,PoseStack pose,MultiBufferSource out,int light,int overlay){
    pose.pushPose();pose.translate(.5,0,.5);
    var mc=Minecraft.getInstance();
    draw(stack,mc.level==null?0:mc.level.getGameTime()+mc.getFrameTime(),0,pose,out,light);
    pose.popPose();
  }
  static void draw(ItemStack stack,double time,double erosion,PoseStack pose,MultiBufferSource out,int light){
    var m=new WildMesh(pose,out,light);
    m.box(0,.05,0,.78,.1,.78,0x302839);
    m.box(0,.13,0,.745,.06,.745,0x17141e);
    m.box(0,.225,0,.78,.135,.78,0x5d5668);
    m.box(0,.3,0,.79,.027,.79,0x858096);
    for(int side:new int[]{-1,1}){
      m.box(.282*side,.099,.396,.082,.1,.058,0x9b94a6);
      m.box(.282*side,.158,.396,.082,.022,.058,0xcac6cd);
    }
    m.box(0,.214,.398,.157,.155,.034,0x221a2b);
    m.glow(0,.215,.42,.11,.112,.024,0xb33aff,1);
    m.glow(-.012,.24,.434,.067,.034,.012,0xf3cfff,1);
    var color=SampleJar.color(stack);
    if(color!=null&&erosion<1){
      m.push(0,.66+.035*Math.sin(time*.12),0);m.scale(.68);
      m.orb(color.rgb,time,1-erosion);m.pop();
      m.glow(0,.318,0,.61,.006,.61,color.rgb,.32*(1-erosion));
    }
    for(int i=0;i<4;i++){
      m.draw(0,.669,.375,.728,.704,.009,0xb898ff,.085,false);
      m.draw(.374,.669,.374,.023,.724,.023,0xd5ccff,.74,false);
      for(double y:new double[]{.324,1.014})m.draw(0,y,.376,.741,.02,.018,0xeeeaff,.78,false);
      for(int g=0;g<3;g++)m.glow(-.309+.042*g,.86+.042*g,.382,.042,.042,.008,0xf7fbff,.8);
      m.ry(Math.PI/2);
    }
    m.draw(0,1.02,0,.758,.014,.758,0xcdc9ff,.26,false);
  }
}

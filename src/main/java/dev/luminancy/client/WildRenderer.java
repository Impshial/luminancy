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

@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
public final class WildRenderer<T extends Mob> extends EntityRenderer<T> {
  @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e){
    e.registerEntityRenderer(Wildlife.WISP.get(),WildRenderer::new);
    e.registerEntityRenderer(Wildlife.RAY.get(),WildRenderer::new);
    e.registerEntityRenderer(Wildlife.NEST.get(),WildRenderer::new);
    e.registerEntityRenderer(Wildlife.BROOD.get(),WildRenderer::new);
    e.registerEntityRenderer(Wildlife.DEER.get(),WildRenderer::new);
    e.registerEntityRenderer(Wildlife.WIDOW.get(),WildRenderer::new);
    e.registerEntityRenderer(Wildlife.MARE.get(),MareRenderer::new);
    e.registerEntityRenderer(Wildlife.JELLY.get(),WildRenderer::new);
    e.registerEntityRenderer(Wildlife.CUBE.get(),WildRenderer::new);
  }
  WildRenderer(EntityRendererProvider.Context ctx){super(ctx);}
  @Override public ResourceLocation getTextureLocation(T entity){return WildMesh.SKIN;}
  @Override public void render(T mob,float yaw,float partial,PoseStack pose,MultiBufferSource out,int light){
    super.render(mob,yaw,partial,pose,out,light);
    if(mob.isInvisible()||SoulTransfer.releasing(mob))return;
    double time=mob.level().getGameTime()+partial,t=time+mob.getId()*19.;
    WildMesh m=new WildMesh(pose,out,light);
    shadowRadius=mob instanceof Lumideer||mob instanceof WhiteWidow||mob instanceof EnderCube?mob.getBbWidth()*.46f:0;
    if(mob instanceof EnderCube c&&time-c.echoTime()>=0&&time-c.echoTime()<40){
      Vec3 v=c.echo().subtract(mob.getPosition(partial));
      m.push(v.x,v.y,v.z);m.ry(-Math.toRadians(c.echoYaw()));m.opacity=.52*(1-(time-c.echoTime())/40);
      cube(m,c,c.echoTime()+mob.getId()*19.,true);m.pop();m.opacity=1;
    }
    m.push(0,0,0);
    if(!(mob instanceof EnderJelly))m.ry(-Math.toRadians(Mth.rotLerp(partial,mob.yBodyRotO,mob.yBodyRot)));
    if(mob.deathTime>0){m.rz(Math.min(1,(mob.deathTime+partial)/15)*Math.PI/2);}
    if(mob instanceof Wisp w){m.push(0,.14,0);m.orb(w.color().rgb,t,1);m.pop();}
    else if(mob instanceof Lumiray ray)ray(m,ray,t);
    else if(mob instanceof Nest nest)nest(m,nest,t);
    else if(mob instanceof Brood)brood(m,t);
    else if(mob instanceof Lumideer deer)deer(m,deer,t,partial);
    else if(mob instanceof WhiteWidow widow)widow(m,widow,partial);
    else if(mob instanceof EnderJelly jelly)jelly(m,jelly,time);
    else if(mob instanceof EnderCube cube)cube(m,cube,t,false);
    m.pop();
  }
  private static void ray(WildMesh m,Lumiray ray,double t){
    int c=ray.rgb();
    m.scale(ray.getBbWidth()/48.);m.push(0,2.7,0);
    m.box(0,0,0,13,3,17,0x1a2949);m.box(0,-1.7,0,12,1,16,0xffe5b5);
    for(int i=0;i<4;i++){
      m.push(Math.sin(t*.1-i*.54)*i*.32,0,-8-i*5);
      m.ry(.107*Math.sin(t*.1-i*.54));double w=2.2-i*.47;
      m.box(0,0,-2.3,w,w*.64,6.4,0x19203c);m.glow(0,w*.33,-2.3,w*.44,.16,6,c,.9);m.pop();
    }
    for(int i=-7;i<8;i+=3)m.glow(0,1.53,i,1.1,.13,2,c,1);
    for(int sign:new int[]{-1,1}){
      m.cube(sign*5,0,8.45,1.25,0x090e24);m.glow(sign*5,.2,9.09,.55,.63,.1,0xeefaff,1);
      m.push(sign*4,0,8.4);m.rx(.3);m.box(0,0,2,1.45,1.35,4.7,0x1b2841);m.glow(0,.69,2,.75,.12,4,c,1);m.pop();
      m.push(sign*6,0,0);
      for(int i=0;i<6;i++){
        m.rz(sign*(.13*Math.sin(t*.112-i*.63)+(i==5?.21:0)));
        double d=15-i*2.32,h=2.5-i*.32,z=-i*.5;
        m.box(sign*1.5,0,z,3.1,h,d,0x203252);
        m.box(sign*1.5,-h*.48,z,3.08,.65,d+.12,0xffe2ab);
        m.glow(sign*1.5,h*.51,z+d*.34,3.05,.11,.74,c,.98);
        m.glow(sign*1.5,h*.51,z-d*.21,1,.12,.86,c,.94);
        if(i%2==0)m.glow(sign*.4,h*.54,z-.1,.6,.11,.6,c,.9);
        m.p.translate(sign*3,0,0);
      }
      m.pop();
    }
    m.pop();
  }
  private static void nest(WildMesh m,Nest n,double t){
    double pulse=.5+.5*Math.sin(t*(n.phase()==0?.09:.29));
    for(int i=0;i<6;i++){
      m.push(0,2.22,0);m.ry(i*Math.PI/3);
      m.link(new Vec3(0,0,.38),new Vec3(.13,.16,.94),.22,0x462423,false,1);
      m.link(new Vec3(.13,.16,.94),new Vec3(-.14,.2,1.42),.17,0x63352a,false,1);m.pop();
    }
    m.push(0,1.24,0);m.scale(.97+pulse*.025-(n.phase()==1?.07:0));
    for(int i=0;i<7;i++){
      double r=new double[]{.26,.49,.68,.87,.95,.9,.73}[i];
      double y=-1.06+i*.34;
      m.push(0,y,0);m.ry(i*.08+Math.pow(pulse,18)*.05);
      m.box(0,0,0,1.49*r,.43,1.49*r,0x351a20);
      for(int j=0;j<8;j++){
        m.push(0,0,0);m.ry(j*Math.PI/4);
        if((i==3||i==5)&&j%3==0){
          double open=n.phase()==3?.25:n.phase()==1?.06*pulse:.018;
          m.glow(0,0,r*.89,r*.7,.33,.09,0xc240ff,.35+open*2);
          for(int s:new int[]{1,-1}){
            m.push(s*(.17+open),0,r);m.ry(s*open);
            m.box(0,0,0,.32,.385,.12,0x722743);m.box(s*.09,0,.064,.031,.38,.03,0xb75565);m.pop();
          }
        }else{
          m.rx(-.16);m.box(0,0,r,r*.83,.41,.15,i%2==0?0x6c3428:0x552521);
          m.box(0,-.16,r+.065,r*.84,.08,.08,0x3b1b21);
          if(j%2==0)for(int k=0;k<4;k++)
            m.glow((k-2)*.055,k*.09-.14,r+.115,.056,.104,.028,0xd05bff,(n.phase()==0?.24:.65)+pulse*.25);
        }
        m.pop();
      }
      m.pop();
    }
    m.pop();
  }
  private static void brood(WildMesh m,double t){
    m.scale(.026);m.push(0,7,0);
    m.box(0,0,0,5,5,6,0x45213a);m.box(0,0,4.5,5,4.5,4,0x2f1828);
    for(int i=0;i<5;i++){
      double d=5.5-i*.72;
      m.box(0,i*.35,-3-i*1.7,d,d,1,0x30102e);
      m.glow(0,i*.35,-3.8-i*1.7,d*.92,d*.92,.8,0xd918ff,1);
    }
    for(int s:new int[]{-1,1}){
      m.glow(s*1.4,.3,6.54,1.2,1.4,.2,0xff46fb,1);
      m.link(new Vec3(s*1.4,-1.4,6),new Vec3(s*.6,-2.5,9),.84,0x221222,false,1);
      for(int i=0;i<3;i++)m.link(new Vec3(s*2,-1.4,i*2-2),new Vec3(s*3,-4,i*2-3),.75,0x291427,false,1);
      for(int i=0;i<2;i++){
        m.push(s*2,1,1-i*3);m.ry(s*(i*.52-.17));m.rz(s*(.48+.72*Math.sin(t*2.48+i*.67)));
        m.glow(s*4.4,0,0,9,.29,2.7,0xbf99fd,.53);m.glow(s*4,.18,0,8,.13,.39,0xf5caff,.74);
        m.glow(s*9,0,0,1,.3,1.5,0xe7deff,.7);m.pop();
      }
    }
    m.pop();
  }
  private static void deer(WildMesh m,Lumideer d,double t,float partial){
    boolean baby=d.isBaby();
    int tan=0xb46b40,cream=0xffdda3,magic=0xeaafff;
    m.scale((baby?.55:1)/16);
    double walk=d.walkAnimation.position(partial)*.68, speed=d.walkAnimation.speed(partial);
    m.box(0,14,0,8,8,17,tan);m.box(0,11,0,7,2.4,16,cream);
    m.box(0,15,-8.5,5,5,2,cream);m.box(0,17,-9.65,2,3,2,0x834229);
    for(int s:new int[]{-1,1}){
      if(baby)for(int i=0;i<6;i++)m.box(s*4,15+(i%2)*1.5,i*2-6,.24,1,1,0xfff1dd);
      for(int f:new int[]{-1,1}){
        m.push(s*2.7,13,f*6);m.rx(s*f*Math.cos(walk)*speed*.89);
        m.box(0,-2,0,2.62,5,3,tan);m.box(0,-7,0,1.8,7,1.8,0x945438);
        m.draw(0,-11.6,.24,2,2.8,2.38,baby?0x452d28:magic,1,!baby);
        if(!baby)m.glow(0,-11.25,.2,2.55,3.3,2.81,0xbb47ff,.32);
        m.pop();
      }
    }
    m.push(0,15,6);
    m.ry(Math.toRadians(Mth.wrapDegrees(d.yHeadRot-d.yBodyRot))*.65);
    m.rx(.42+Math.min(.81,Math.pow(Math.max(0,Math.sin(t*.042)),8)*(1-speed)));
    m.box(0,4,0,4.8,10,5.2,tan);m.box(0,4,2.38,3.8,9,1,cream);
    m.push(0,9,0);m.rx(-.29+Math.toRadians(d.getXRot())*.5);
    m.box(0,0,1,5.7,5.4,6,tan);m.box(0,-1,4.4,4,3,3.2,cream);m.box(0,-.6,6,3.2,1.8,.85,0x301e22);
    for(int s:new int[]{-1,1}){
      m.box(s*2.86,.44,2.6,.3,1.55,1.15,0x160e13);m.box(s*2.4,.4,4,.86,1.3,.2,0x211318);
      m.push(s*2.6,2,0);m.rz(-s*(.87+.11*Math.sin(t*.14+s)));
      m.box(0,1.5,0,2,4,1.2,tan);m.box(0,1.7,.6,1.25,2.7,.35,cream);m.pop();
      int stage=d.rack();
      if(stage<0)continue;
      m.glow(s*1.65,3,1,1.45,2,1.5,magic,1);
      for(int k=0;k<stage;k++){
        m.glow(s*(2.35+k*2),4+k*2,1,2.83,1.1,1.18,magic,1);
        m.glow(s*(3.25+k*2),5.15+k*2,1,1.16,3.23,1.18,magic,1);
        if(k>0)m.glow(s*(1.6+k*2),5+k*2,1,1,2.76,1,0xffdafa,1);
      }
    }
    m.pop();m.pop();
  }
  private static void widow(WildMesh m,WhiteWidow w,float partial){
    int white=0xffeadf,orange=0xff5511;
    m.scale(.056);
    m.box(0,7,1,6,5,6,white);m.box(0,8,-5.5,9,8,10,white);
    for(int i=-3;i<=3;i++)m.glow(0,12.03,-5.5+i,1+Math.abs(i)*1.43,.11,1.03,orange,1);
    m.push(0,6,6);m.ry(Math.toRadians(w.yHeadRot-w.yBodyRot));m.rx(Math.toRadians(w.getXRot()));
    m.box(0,0,0,6,5,5,white);
    for(int s:new int[]{-1,1}){
      m.glow(1.78*s,-2.8,2,1,2.7,1.16,orange,1);
      for(int i=0;i<4;i++)m.glow(s*(i%2==0?.87:2.08),i<2?.96:-.54,2.54,.84,.83,.26,orange,1);
    }
    m.pop();
    double stride=w.walkAnimation.position(partial)*1.3324;
    for(int s:new int[]{-1,1})for(int i=0;i<4;i++){
      double a=(i-1.5)*.52+Math.cos(stride+i*Math.PI*.5)*.38*w.walkAnimation.speed(partial)*s;
      double lift=Math.max(0,s*Math.sin(stride+i*Math.PI*.5))*3*w.walkAnimation.speed(partial);
      m.push(2.5*s,6,i*1.35-1.5);m.ry(-a*s);
      var knee=new Vec3(7*s,2+lift*.54,0);var foot=new Vec3(12*s,-5.5+lift,0);
      m.link(Vec3.ZERO,knee,1.35,white,false,1);
      m.link(knee,foot,1.15,white,false,1);
      m.link(knee.lerp(foot,.38),knee.lerp(foot,.6),1.26,orange,true,1);
      m.pop();
    }
  }
  private static void jelly(WildMesh m,EnderJelly j,double time){
    double d=j.getBbWidth(),pulse=Math.sin(time*.135),hue=j.feeding()?1:.71+.13*pulse;
    for(int i=0;i<8;i++){
      var prev=j.strand(i,0,time);
      for(int k=1;k<=10;k++){
        var next=j.strand(i,k*.1,time);
        m.link(prev,next,d*(.043-.0016*k),0xcd8dff,true,.65);
        if(k==10||(k+(int)(time/4)+i)%6==0)m.glow(next.x,next.y,next.z,d*.044,d*.059,d*.044,0xfccaff,hue);
        prev=next;
      }
    }
    m.scale(d);m.p.scale((float)(1-.058*pulse),(float)(1+.07*pulse),(float)(1-.058*pulse));
    m.glow(0,.152,0,.18,.21,.18,0xffbaff,1);
    m.glow(0,.161,0,.295,.285,.295,0xc139ff,hue*.71);
    for(int i=0;i<4;i++){
      double w=1-i*.18;
      m.glow(0,.064+i*.12,0,w,.12,w,0xc899ff,.21);
      m.glow(0,.012+i*.12,0,w+.002,.014,w+.002,0xf2bfff,i==0?.76:.35);
    }
  }
  private static void cube(WildMesh m,EnderCube c,double t,boolean ghost){
    m.scale(c.getBbWidth());
    double h=ghost?1:1-c.crouch()*.022+Mth.clamp(c.getDeltaMovement().y*.34,-.18,.17);
    double d=1/Math.sqrt(h);
    m.push(0,h*.5,0);m.ry(t*.054);m.rx(t*.033);
    m.glow(0,0,0,.364,.364,.364,c.crouch()>5?0xffabff:0xf14aff,1);m.pop();
    for(int k=0;k<7;k++)m.glow(.37*Math.sin(t*.04+k),h*(.5+.33*Math.cos(t*.06+k*3)),.36*Math.cos(t*.04+k),.034,.034,.034,0xe894ff,.87);
    m.draw(0,h*.5,0,d,h,d,0x180b26,.84,false);
    for(int s:new int[]{-1,1})m.glow(s*d*.26,h*.66,d*.504,.205*d,.084*h,.015,0xe4aaff,1);
  }
}

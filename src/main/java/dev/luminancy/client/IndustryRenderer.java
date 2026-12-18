package dev.luminancy.client;

import dev.luminancy.*;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.core.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;

/** Local geometry in block model pixels. Glass and transport contents have separate surfaces. */
final class IndustryRenderer {
  private final PoseStack.Pose pose;
  private final MultiBufferSource buffers;
  private final int worldLight;
  private static final ResourceLocation METAL=Luminancy.id("block/tempered_metal");
  private static final ResourceLocation GLASS=Luminancy.id("block/clear_panel");
  private static final RenderType SPECTRA=RenderType.entityTranslucent(SpectraReservoirRenderer.TEXTURE);
  private static final RenderType SOLID=RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS);
  private static final RenderType CLEAR=RenderType.entityTranslucent(InventoryMenu.BLOCK_ATLAS);

  // Glass must never obscure the adjacent segment's contents in the depth buffer.
  private abstract static class Panel extends RenderType {
    private Panel(String name,VertexFormat format,VertexFormat.Mode mode,int size,
        boolean crumble,boolean sort,Runnable setup,Runnable clear){
      super(name,format,mode,size,crumble,sort,setup,clear);
    }
    static final RenderType TYPE=create("luminancy_clear_panel",DefaultVertexFormat.NEW_ENTITY,
        VertexFormat.Mode.QUADS,4096,false,true,CompositeState.builder()
            .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_SHADER)
            .setTextureState(new TextureStateShard(InventoryMenu.BLOCK_ATLAS,false,false))
            .setTransparencyState(TRANSLUCENT_TRANSPARENCY).setWriteMaskState(COLOR_WRITE)
            .setCullState(NO_CULL).setLightmapState(LIGHTMAP).setOverlayState(OVERLAY)
            .createCompositeState(false));
  }
  private final TextureAtlasSprite metal=sprite(METAL),glass=sprite(GLASS);
  private TextureAtlasSprite tile;
  private VertexConsumer out;
  private int rgb,alpha,light;
  private float v0,v1,u0,u1;
  private IndustryRenderer(PoseStack stack,MultiBufferSource buffers,int light){
    this.pose=stack.last();this.buffers=buffers;this.worldLight=light;
  }
  private static TextureAtlasSprite sprite(ResourceLocation id){
    return Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(id);
  }
  private void material(TextureAtlasSprite sprite,int tint,int opacity,int lighting){
    tile=sprite;out=buffers.getBuffer(opacity==255?SOLID:sprite==glass?Panel.TYPE:CLEAR);rgb=tint;alpha=opacity;light=lighting;
    u0=tile.getU0();u1=tile.getU1();v0=tile.getV0();v1=tile.getV1();
  }
  private void spectral(int tint,long time){
    out=buffers.getBuffer(SPECTRA);rgb=tint;alpha=255;light=LightTexture.FULL_BRIGHT;
    int frame=SpectraReservoirRenderer.frame(time,0);
    u0=0;u1=1;v0=frame/(float)SpectraReservoirRenderer.FRAMES;v1=(frame+1f)/SpectraReservoirRenderer.FRAMES;
  }
  private void vertex(Vec3 p,float u,float v){
    out.vertex(pose.pose(),(float)p.x/16,(float)p.y/16,(float)p.z/16)
      .color(rgb>>16&255,rgb>>8&255,rgb&255,alpha).uv(u,v).overlayCoords(OverlayTexture.NO_OVERLAY)
      .uv2(light).normal(pose.normal(),0,1,0).endVertex();
  }
  private void quad(Vec3 a,Vec3 b,Vec3 c,Vec3 d){
    vertex(a,u0,v1);vertex(b,u1,v1);vertex(c,u1,v0);vertex(d,u0,v0);
  }
  private static Vec3 at(int axis,double depth,double a,double b){
    return switch(axis){case 0->new Vec3(depth,a,b);case 1->new Vec3(b,depth,a);default->new Vec3(a,b,depth);};
  }
  private void plane(int axis,double depth,double x,double y,double width,double height){
    quad(at(axis,depth,x,y),at(axis,depth,x+width,y),at(axis,depth,x+width,y+height),at(axis,depth,x,y+height));
  }
  private void box(double x,double y,double z,double w,double h,double d){
    plane(0,x,y,z,h,d);plane(0,x+w,y,z,h,d);
    plane(1,y,z,x,d,w);plane(1,y+h,z,x,d,w);
    plane(2,z,x,y,w,h);plane(2,z+d,x,y,w,h);
  }
  private static final int DARK_GRAY=0x444444;
  private static int frameColor(Line line){
    if(!line.spectra || line.color()==null)return DARK_GRAY;
    // One part Spectra to seven parts dark gray, including the Pull rims.
    int rgb=line.color().rgb;
    int base=7*(DARK_GRAY&255);
    return ((base+(rgb>>16&255))/8)<<16 | ((base+(rgb>>8&255))/8)<<8 | (base+(rgb&255))/8;
  }
  private static TankCell neighbor(TankCell c,Direction d){
    if(c==null||!c.connected(d))return null;
    var w=c.getLevel();var pos=c.getBlockPos().relative(d);
    return w.hasChunkAt(pos)&&w.getBlockEntity(pos) instanceof TankCell other&&other.connected(d.getOpposite())?other:null;
  }
  private static boolean wet(TankCell c){return c!=null&&c.amount()>0;}
  private static boolean full(TankCell c){return wet(c)&&c.amount()>=c.capacity();}
  private static double height(TankCell c){return 16d*Math.min(1,c.amount()/(double)c.capacity());}
  private static double ripple(double x,double z,double t){return .052*Math.sin(.1*t+1.7*x+2.1*z);}
  private static double corner(TankCell c,Direction dx,Direction dz,double time){
    var x=neighbor(c,dx);var z=neighbor(c,dz);
    var diagonal=neighbor(x,dz);if(diagonal==null)diagonal=neighbor(z,dx);
    double sum=height(c);int count=1;
    if(wet(x)){sum+=height(x);count++;}
    if(wet(z)){sum+=height(z);count++;}
    if(wet(diagonal)){sum+=height(diagonal);count++;}
    if(full(c)&&wet(neighbor(c,Direction.UP)))return 16;
    double h=sum/count;
    var pos=c.getBlockPos();
    if(h<16)h+=ripple(pos.getX()+(dx==Direction.EAST?1:0),pos.getZ()+(dz==Direction.SOUTH?1:0),time);
    return Math.max(.09,Math.min(15.96,h));
  }
  static void tank(TankCell c,float partial,PoseStack pose,MultiBufferSource source,int light,int overlay){
    var render=new IndustryRenderer(pose,source,light);
    if(!wet(c)){render.frame(c);return;}
    long ticks=c.getLevel().getGameTime();
    if(c instanceof SpectraTank t)render.spectral(t.kind().rgb,ticks);
    else {
      var f=((LuminallTankBlockEntity)c).tank.getFluid();
      var prop=IClientFluidTypeExtensions.of(f.getFluid());
      render.material(sprite(prop.getStillTexture(f)),prop.getTintColor(f),228,light);
    }
    // Draw contents behind the glass, even when they use a separate texture atlas.
    render.liquid(c,ticks%100000+partial);
    render.frame(c);
  }
  static void tankItem(SpectraContents value,PoseStack pose,MultiBufferSource source,int light){
    var draw=new IndustryRenderer(pose,source,light);
    if(value.units()>0){
      var w=Minecraft.getInstance().level;
      draw.spectral(value.color().rgb,w==null?0:w.getGameTime());
      draw.box(.09,.09,.09,15.82,Math.max(.1,15.8*value.units()/SpectraTank.CAPACITY),15.82);
    }
    draw.frame(null);
  }
  private void frame(TankCell c){
    material(metal,DARK_GRAY,255,worldLight);
    for(int i=0;i<3;i++)for(int a=0;a<=1;a++)for(int b=0;b<=1;b++){
      var d=direction((i+1)%3,a);var e=direction((i+2)%3,b);
      var n=neighbor(c,d);var m=neighbor(c,e);
      // Keep perimeter and re-entrant corners. No bars along a flat shared wall.
      if((n!=null||m!=null)&&(n==null||m==null||neighbor(n,e)!=null||neighbor(m,d)!=null))continue;
      double r=.68;
      var start=at(i,.015,a*(16-r),b*(16-r));var size=at(i,15.97,r,r);
      box(start.x,start.y,start.z,size.x,size.y,size.z);
    }
    material(glass,0xffffff,230,worldLight);
    for(var d:Direction.values())if(neighbor(c,d)==null)
      plane(d.getAxis().ordinal(),d.getAxisDirection()==Direction.AxisDirection.POSITIVE?15.985:.015,0,0,16,16);
  }
  private static Direction direction(int axis,int side){
    return Direction.fromAxisAndDirection(Direction.Axis.values()[axis],side==0?Direction.AxisDirection.NEGATIVE:Direction.AxisDirection.POSITIVE);
  }
  private void liquid(TankCell cell,double time){
    boolean below=full(neighbor(cell,Direction.DOWN)),above=full(cell)&&wet(neighbor(cell,Direction.UP));
    double floor=below?0:.045;
    Vec3[] top=new Vec3[4];
    Direction[] dirs={Direction.NORTH,Direction.EAST,Direction.SOUTH,Direction.WEST};
    for(int i=0;i<4;i++){
      Direction dx=direction(0,i==1||i==2?1:0),dz=direction(2,i>=2?1:0);
      double x=dx==Direction.EAST?16:0,z=dz==Direction.SOUTH?16:0;
      if(neighbor(cell,dx)==null)x=x==0?.045:15.955;
      if(neighbor(cell,dz)==null)z=z==0?.045:15.955;
      top[i]=new Vec3(x,above?16:corner(cell,dx,dz,time),z);
    }
    double mid=height(cell);
    var center=new Vec3(8,Math.min(15.96,Math.max(.09,mid)),8);
    for(int i=0;i<4;i++){
      Vec3 a=top[i],b=top[(i+1)%4];
      if(!wet(neighbor(cell,dirs[i])))quad(new Vec3(a.x,floor,a.z),new Vec3(b.x,floor,b.z),b,a);
      if(!above){surface(a);surface(b);surface(center);surface(center);}
    }
    if(!below)plane(1,floor,0,0,16,16);
  }
  private void surface(Vec3 p){vertex(p,u0+(u1-u0)*(float)p.x/16,v0+(v1-v0)*(float)p.z/16);}

  static void line(Line line,float partial,PoseStack pose,MultiBufferSource source,int light,int overlay){
    var r=new IndustryRenderer(pose,source,light);
    int mask=line.faces(),rad=line.spectra?3:4;
    int tint=frameColor(line);
    int contents=line.color()==null?Luminall.COLOR:line.color().rgb;
    long time=line.getLevel().getGameTime();
    int axis=-1;
    for(int i=0;i<3;i++)if(mask!=0&&(mask&~(3<<direction(i,0).ordinal()))==0)axis=i;
    if(axis>=0){
      boolean low=(mask&(1<<direction(axis,0).ordinal()))!=0;
      boolean high=(mask&(1<<direction(axis,1).ordinal()))!=0;
      double lo=low?0:8-rad,hi=high?16:8+rad;
      if(line.moving())r.core(axis,lo,hi,rad,contents,line.spectra,time);
      r.run(axis,lo,hi,rad,tint,line.spectra,false);
      if(!low||!high){r.material(r.glass,0xffffff,230,light);r.plane(axis,low?hi:lo,8-rad,8-rad,2*rad,2*rad);}
    }else{
      r.joint(mask,rad,tint,line.moving(),contents,time);
      for(var d:Direction.values())if((mask&1<<d.ordinal())!=0){
        int i=d.getAxis().ordinal();boolean pos=d.getAxisDirection()==Direction.AxisDirection.POSITIVE;
        if(line.moving())r.core(i,pos?8+rad-1:0,pos?16:8-rad+1,rad,contents,line.spectra,time);
        r.run(i,pos?8+rad:0,pos?16:8-rad,rad,tint,line.spectra,false);
      }
    }
    for(var d:Direction.values())if((line.caps()&1<<d.ordinal())!=0){
      int i=d.getAxis().ordinal();double low=d.getAxisDirection()==Direction.AxisDirection.POSITIVE?13:0;
      r.run(i,low,low+1,rad+2,tint,line.spectra,true);
      r.run(i,low+2,low+3,rad+2,tint,line.spectra,true);
      if(line.moving())r.core(i,low+1,low+2,rad+2,contents,line.spectra,time);
      r.window(i,low+1,low+2,rad+2,line.spectra);
      r.material(r.metal,tint,255,light);
      for(double depth:new double[]{low+.01,low+.99,low+2.01,low+2.99})r.ring(i,depth,rad+2,rad-.01,line.spectra);
    }
  }
  private void joint(int mask,int r,int tint,boolean moving,int contents,long time){
    for(var dir:Direction.values())if((mask&1<<dir.ordinal())==0){
      int axis=dir.getAxis().ordinal();
      int pos=dir.getAxisDirection()==Direction.AxisDirection.POSITIVE?1:0;
      double depth=8+(pos*2-1)*r;
      if(moving){spectral(contents,time);plane(axis,depth-(pos*2-1)*.9,9-r,9-r,2*r-2,2*r-2);}
      material(glass,0xffffff,230,worldLight);plane(axis,depth,8-r,8-r,2*r,2*r);
      material(metal,tint,255,worldLight);
      for(int side=0;side<2;side++)for(int j=1;j<=2;j++){
        if((mask&1<<direction((axis+j)%3,side).ordinal())!=0)continue;
        double edge=8-r+side*(2*r-1);
        plane(axis,depth+(pos*2-1)*.015,j==1?edge:8-r,j==2?edge:8-r,j==1?1:2*r,j==2?1:2*r);
      }
    }
  }
  private static Vec3 point(int i,double depth,double radius,int index,boolean square){
    int side=index/2;double a=(index%2==0?-1:1)*(radius-(square?0:1));
    return switch(side){
      case 0->at(i,depth,8+a,8-radius);
      case 1->at(i,depth,8+radius,8+a);
      case 2->at(i,depth,8-a,8+radius);
      default->at(i,depth,8-radius,8-a);
    };
  }
  private void ring(int i,double depth,double r,double inner,boolean square){
    for(int k=0;k<8;k+=square?2:1){
      int n=(k+1)%8;
      quad(point(i,depth,r,k,square),point(i,depth,r,n,square),point(i,depth,inner,n,square),point(i,depth,inner,k,square));
    }
  }
  private void shell(int i,double a,double b,double radius,boolean square){
    for(int k=0;k<8;k+=square?2:1){
      int n=(k+1)%8;
      quad(point(i,a,radius,k,square),point(i,a,radius,n,square),point(i,b,radius,n,square),point(i,b,radius,k,square));
    }
  }
  private void window(int i,double a,double b,int r,boolean square){
    material(glass,0xffffff,254,worldLight);shell(i,a,b,r-.035,square);
  }
  private void core(int i,double a,double b,int r,int tint,boolean square,long time){
    spectral(tint,time);shell(i,a,b,r-.91,square);
  }
  private void run(int i,double a,double b,int r,int tint,boolean square,boolean rim){
    if(!rim)window(i,a,b,r,square);
    material(metal,tint,255,worldLight);
    if(rim){shell(i,a,b,r,square);return;}
    for(int k=0;k<4;k++){
      int start=2*k+1,next=(start+1)%8;
      if(!square){
        var p=point(i,a,r,start,false);var q=point(i,a,r,next,false);
        var u=point(i,b,r,start,false);var v=point(i,b,r,next,false);
        quad(p,q,v,u);
        // Leave a narrow dark rail visible even when viewed square-on.
        var pre=point(i,a,r,start-1,false);var post=point(i,a,r,next+1,false);
        var endPre=point(i,b,r,start-1,false);var endPost=point(i,b,r,next+1,false);
        quad(p.lerp(pre,.1),p,u,u.lerp(endPre,.1));
        quad(q,q.lerp(post,.1),v.lerp(endPost,.1),v);
      }else{
        double u=8+(k==0||k==1?r-1:-r),v=8+(k==0||k==3?-r:r-1);
        // Longitudinal faces only. Closing each rail at a block boundary
        // would put two coplanar end faces inside every straight run.
        for(int j=0;j<2;j++){
          quad(at(i,a,u+j,v),at(i,a,u+j,v+1),at(i,b,u+j,v+1),at(i,b,u+j,v));
          quad(at(i,a,u,v+j),at(i,a,u+1,v+j),at(i,b,u+1,v+j),at(i,b,u,v+j));
        }
      }
    }
  }
  static void hearth(Athanor a,float partial,PoseStack stack,MultiBufferSource source,int light,int overlay){
    if(a.flame()==null)return;
    stack.pushPose();
    stack.translate(.5,0,.5);
    stack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180-a.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING).toYRot()));
    stack.translate(-.5,0,-.5);
    var r=new IndustryRenderer(stack,source,LightTexture.FULL_BRIGHT);
    int tick=(int)((a.getLevel().getGameTime()+a.getBlockPos().asLong())/4%4);
    int c=a.flame().rgb;
    r.material(r.metal,c,255,LightTexture.FULL_BRIGHT);
    r.plane(2,-.02,5,2,6,2);r.plane(2,-.02,6,4,4,1);
    r.plane(2,-.02,tick==1?8:7,5,2,tick==2?1:2);
    r.material(r.metal,a.flame()==Optics.Color.ORANGE?0xffec6b:0xfff6db,255,LightTexture.FULL_BRIGHT);
    r.plane(2,-.04,6,2,4,1);r.plane(2,-.04,7,3,2,1);
    stack.popPose();
  }
}

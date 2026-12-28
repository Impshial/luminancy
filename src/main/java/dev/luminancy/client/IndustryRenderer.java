package dev.luminancy.client;

import dev.luminancy.*;
import static dev.luminancy.client.ConduitMesh.at;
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
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandlerItem;

/** Local geometry in block model pixels. Glass and transport contents have separate surfaces. */
final class IndustryRenderer {
  private final PoseStack.Pose pose;
  private final MultiBufferSource buffers;
  private final int worldLight;
  private static final ResourceLocation METAL=Luminancy.id("block/tempered_metal");
  private static final ResourceLocation GLASS=Luminancy.id("block/clear_panel");
  private static final RenderType CONDUIT=RenderType.entityCutoutNoCull(Luminancy.id("textures/block/spectra_conduit.png"));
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
  private void plane(int axis,double depth,double x,double y,double width,double height){
    quad(at(axis,depth,x,y),at(axis,depth,x+width,y),at(axis,depth,x+width,y+height),at(axis,depth,x,y+height));
  }
  private void box(double x,double y,double z,double w,double h,double d){
    plane(0,x,y,z,h,d);plane(0,x+w,y,z,h,d);
    plane(1,y,z,x,d,w);plane(1,y+h,z,x,d,w);
    plane(2,z,x,y,w,h);plane(2,z+d,x,y,w,h);
  }
  private static final int DARK_GRAY=0x444444;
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
    else render.fluidMaterial(((LuminallTankBlockEntity)c).tank.getFluid());
    // Draw contents behind the glass, even when they use a separate texture atlas.
    render.liquid(c,ticks%100000+partial);
    render.frame(c);
  }
  private void fluidMaterial(FluidStack fluid){
    var prop=IClientFluidTypeExtensions.of(fluid.getFluid());
    var texture=prop.getStillTexture(fluid);
    material(sprite(texture==null?MissingTextureAtlasSprite.getLocation():texture),prop.getTintColor(fluid),228,worldLight);
  }
  private void itemFill(int amount,int capacity){
    double fraction=Math.min(1,amount/(double)Math.max(1,capacity));
    box(.09,.09,.09,15.82,Math.max(.1,15.8*fraction),15.82);
  }
  static void fluidTankItem(IFluidHandlerItem tank,PoseStack pose,MultiBufferSource source,int light){
    var draw=new IndustryRenderer(pose,source,light);
    var fluid=tank==null?FluidStack.EMPTY:tank.getFluidInTank(0);
    if(!fluid.isEmpty()){
      draw.fluidMaterial(fluid);
      draw.itemFill(fluid.getAmount(),tank.getTankCapacity(0));
    }
    draw.frame(null);
  }
  static void tankItem(SpectraContents value,PoseStack pose,MultiBufferSource source,int light){
    var draw=new IndustryRenderer(pose,source,light);
    if(value.units()>0){
      var w=Minecraft.getInstance().level;
      draw.spectral(value.color().rgb,w==null?0:w.getGameTime());
      draw.itemFill(value.units(),SpectraTank.CAPACITY);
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

  private void drawLine(ConduitMesh mesh, int color, boolean moving, long time) {
    out=buffers.getBuffer(CONDUIT);
    alpha=255;light=worldLight;
    u0=v0=0;u1=v1=1f/32;
    for(var q:mesh.frame){
      rgb=q.tint(color);
      draw(q);
    }
    if(moving){
      spectral(color,time);
      for(var q:mesh.contents)draw(q);
    }
    if(!mesh.glass.isEmpty()){
      material(glass,0xffffff,254,worldLight);
      for(var q:mesh.glass)draw(q);
    }
  }
  private void draw(ConduitMesh.Quad q){
    emit(q.a(),q.normal());emit(q.b(),q.normal());emit(q.c(),q.normal());emit(q.d(),q.normal());
  }
  private void emit(ConduitMesh.Vertex v,Vec3 normal){
    Vec3 p=v.point();
    out.vertex(pose.pose(),(float)p.x/16,(float)p.y/16,(float)p.z/16)
        .color(rgb>>16&255,rgb>>8&255,rgb&255,alpha).uv(u0+(u1-u0)*v.u(),v0+(v1-v0)*v.v())
        .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light)
        .normal(pose.normal(),(float)normal.x,(float)normal.y,(float)normal.z).endVertex();
  }

  static void line(Line line,float partial,PoseStack pose,MultiBufferSource source,int light,int overlay){
    var r=new IndustryRenderer(pose,source,light);
    var mesh=line.spectra ? ConduitMesh.get(line.faces(),line.caps()) : PipeMesh.get(line.faces(),line.caps());
    int tint=line.spectra ? (line.color()==null ? 0xffffff : line.color().rgb) : Luminall.COLOR;
    r.drawLine(mesh,tint,line.moving() && (!line.spectra || line.color()!=null),line.getLevel().getGameTime());
  }
  static void pipeItem(PoseStack pose,MultiBufferSource source,int light){
    new IndustryRenderer(pose,source,light).drawLine(PipeMesh.ITEM,Luminall.COLOR,false,0);
  }
  static void hearth(Athanor a,float partial,PoseStack stack,MultiBufferSource source,int light,int overlay){
    stack.pushPose();
    stack.translate(.5,0,.5);
    stack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180-a.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING).toYRot()));
    stack.translate(-.5,0,-.5);
    var r=new IndustryRenderer(stack,source,LightTexture.FULL_BRIGHT);
    // The atlas keeps the top embers ticking independently of the recipe and its sound.
    r.material(sprite(Luminancy.id("block/workshop/machines/embers")),0xffffff,255,LightTexture.FULL_BRIGHT);
    r.plane(1,14.15,5,5,6,6);
    if(a.flame()==null){stack.popPose();return;}
    long time=a.getLevel().getGameTime()+a.getBlockPos().asLong();
    // Two banks of fire sit behind the jambs, above the recessed hearth floor.
    var fire=sprite(Luminancy.id("block/workshop/fire"));
    for(int i=0;i<9;i++) {
      double h=1.35+1.9*Math.exp(-Math.pow((i-4)*.44,2))+.7*Math.sin((time+partial)*.52+i*4.3);
      double x=4.4+i*.8;
      r.material(fire,a.flame().rgb,255,LightTexture.FULL_BRIGHT);
      r.plane(2,4,x,2.5,.8,h);
      r.material(fire,0xffb628,255,LightTexture.FULL_BRIGHT);
      r.plane(2,3.8,x,2.5,.8,h*.69);
      r.material(fire,0xffed83,255,LightTexture.FULL_BRIGHT);
      r.plane(2,3.6,x,2.5,.8,h*.35);
    }
    stack.popPose();
  }
}

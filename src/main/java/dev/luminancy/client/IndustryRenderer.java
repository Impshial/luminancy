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
  private static final ResourceLocation GLASS=Luminancy.id("block/clear_panel");
  private static final RenderType CONDUIT=RenderType.entityCutoutNoCull(Luminancy.id("textures/block/spectra_conduit.png"));
  private static final RenderType SPECTRA=RenderType.entityTranslucent(SpectraReservoirRenderer.TEXTURE);
  private static final RenderType BLACK_FRAME=RenderType.entityCutoutNoCull(Luminancy.id("textures/block/tank_frame.png"));
  private static final RenderType GOLD_FRAME=RenderType.entityCutoutNoCull(Luminancy.id("textures/block/spectra_tank_frame.png"));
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
  private final TextureAtlasSprite glass=sprite(GLASS);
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
  private void spectral(Optics.Color color,long time){
    out=buffers.getBuffer(SPECTRA);rgb=color.rgb;alpha=255;light=LightTexture.FULL_BRIGHT;
    int frame=SpectraAnimation.frame(time,0,color);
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
  private static TankCell neighbor(TankCell c,Direction d){
    if(c==null||c.isRemoved()||!c.connected(d))return null;
    var w=c.getLevel();var pos=c.getBlockPos().relative(d);
    return w.hasChunkAt(pos)&&w.getBlockEntity(pos) instanceof TankCell other&&!other.isRemoved()
        &&other.getClass()==c.getClass()&&other.connected(d.getOpposite())?other:null;
  }
  private static boolean wet(TankCell c,double time){
    return c!=null && c.displayedType()!=null && c.surface(time)>0.000001;
  }
  private static boolean column(TankCell c,double time){
    if(!wet(c,time))return false;
    var upper=neighbor(c,Direction.UP);
    return wet(upper,time) && (c.surface(time)>=.99999 || c.fallingFrom(upper,time));
  }
  private static double wave(double level,double position,double time){
    if(level>=1)return 15.965;
    return 16*Math.max(.004,Math.min(.997,level+.025*Math.sin(.1*time+.5*position)));
  }
  // Every tank meeting at a corner uses the same wet cells and world-space phase.
  private static double corner(TankCell c,Direction dx,Direction dz,double time){
    var x=neighbor(c,dx);var z=neighbor(c,dz);
    var diagonal=neighbor(x,dz);if(diagonal==null)diagonal=neighbor(z,dx);
    double sum=c.surface(time);int count=1;
    if(wet(x,time)){sum+=x.surface(time);count++;}
    if(wet(z,time)){sum+=z.surface(time);count++;}
    if(wet(diagonal,time)){sum+=diagonal.surface(time);count++;}
    if(column(c,time)||column(x,time)||column(z,time)||column(diagonal,time))return 16;
    var pos=c.getBlockPos();
    return wave(sum/count,pos.getX()+pos.getY()+pos.getZ()+.5+
        (dx==Direction.EAST?1:0)+(dz==Direction.SOUTH?1:0),time);
  }
  static void tank(TankCell c,float partial,PoseStack pose,MultiBufferSource source,int light,int overlay){
    if(c.isRemoved() || c.getLevel()==null || c.getLevel().getBlockEntity(c.getBlockPos())!=c)return;
    var render=new IndustryRenderer(pose,source,light);
    long ticks=c.getLevel().getGameTime();
    double time=ticks+(double)partial;
    if(!(c instanceof SpectraTank) || c.ordinary())render.frame(c,c instanceof SpectraTank);
    if(!wet(c,time))return;
    if(c.displayedType() instanceof Optics.Color color){
      render.spectral(color,ticks);
      render.out=source.getBuffer(RenderType.entityCutout(SpectraReservoirRenderer.TEXTURE));
    }else{
      render.fluidMaterial((FluidStack)c.displayedType());
      render.out=source.getBuffer(RenderType.entityTranslucentCull(InventoryMenu.BLOCK_ATLAS));
    }
    render.liquid(c,time);
  }
  private void fluidMaterial(FluidStack fluid){
    var prop=IClientFluidTypeExtensions.of(fluid.getFluid());
    var texture=prop.getStillTexture(fluid);
    if(texture==null)texture=prop.getFlowingTexture(fluid);
    var tile=sprite(texture==null?MissingTextureAtlasSprite.getLocation():texture);
    if(tile.contents().name().equals(MissingTextureAtlasSprite.getLocation()))
      tile=sprite(new ResourceLocation("minecraft","block/water_still"));
    material(tile,prop.getTintColor(fluid),228,worldLight);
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
    draw.frame(null,false);
  }
  static void tankItem(SpectraContents value,PoseStack pose,MultiBufferSource source,int light){
    var draw=new IndustryRenderer(pose,source,light);
    if(value.units()>0){
      var w=Minecraft.getInstance().level;
      draw.spectral(value.color(),w==null?0:w.getGameTime());
      draw.out=source.getBuffer(RenderType.entityCutoutNoCull(SpectraReservoirRenderer.TEXTURE));
      draw.itemFill(value.units(),SpectraTank.CAPACITY);
    }
    draw.frame(null,true);
  }
  private void frame(TankCell c,boolean gold){
    int links=0;
    if(c!=null)for(var side:Direction.values())if(neighbor(c,side)!=null)links|=1<<side.ordinal();
    out=buffers.getBuffer(gold?GOLD_FRAME:BLACK_FRAME);
    u0=v0=0;u1=v1=1;
    rgb=0xffffff;alpha=255;light=worldLight;
    var frame=gold?TankFrame.GOLD:TankFrame.BLACK;
    for(var face:frame.faces(links))draw(face);
    for(var corner:frame.corners(links)){
      if(neighbor(neighbor(c,corner.x()),corner.y())==null &&
          neighbor(neighbor(c,corner.y()),corner.x())==null)draw(corner.pixel());
    }
  }
  private static Direction direction(int axis,int side){
    return Direction.fromAxisAndDirection(Direction.Axis.values()[axis],side==0?Direction.AxisDirection.NEGATIVE:Direction.AxisDirection.POSITIVE);
  }
  private void liquid(TankCell cell,double time){
    boolean below=column(neighbor(cell,Direction.DOWN),time),above=column(cell,time);
    double floor=below?0:.035;
    // Lower the bottom of a falling column instead of growing a second pool
    // from the bottom up with a band of air separating the two volumes.
    if(above && !below && cell.fallingFrom(neighbor(cell,Direction.UP),time))
      floor=16-15.965*cell.surface(time);
    Vec3[] top=new Vec3[4];
    Direction[] dirs={Direction.NORTH,Direction.EAST,Direction.SOUTH,Direction.WEST};
    for(int i=0;i<4;i++){
      Direction dx=direction(0,i==1||i==2?1:0),dz=direction(2,i>=2?1:0);
      double x=dx==Direction.EAST?16:0,z=dz==Direction.SOUTH?16:0;
      if(neighbor(cell,dx)==null)x=x==0?.035:15.965;
      if(neighbor(cell,dz)==null)z=z==0?.035:15.965;
      top[i]=new Vec3(x,above?16:corner(cell,dx,dz,time),z);
    }
    var p=cell.getBlockPos();
    var center=new Vec3(8,wave(cell.surface(time),p.getX()+p.getY()+p.getZ()+1.5,time),8);
    // Outward winding and backface culling prevent a translucent far wall or the
    // underside of the floor from punching triangles through the visible volume.
    for(int i=0;i<4;i++){
      Vec3 a=top[i],b=top[(i+1)%4];
      if(!wet(neighbor(cell,dirs[i]),time)){
        // Reveal a bottom-aligned part of the same tile instead of squeezing it into a thin fill.
        float dv=(v1-v0)/16;
        vertex(new Vec3(b.x,floor,b.z),u0,v1-dv*(float)floor);
        vertex(new Vec3(a.x,floor,a.z),u1,v1-dv*(float)floor);
        vertex(a,u1,v1-dv*(float)a.y);
        vertex(b,u0,v1-dv*(float)b.y);
      }
      if(!above){surface(b);surface(a);surface(center);surface(center);}
    }
    if(!below)for(Vec3 v:top)surface(new Vec3(v.x,floor,v.z));
  }
  private void surface(Vec3 p){vertex(p,u0+(u1-u0)*(float)p.x/16,v0+(v1-v0)*(float)p.z/16);}

  private void drawLine(ConduitMesh mesh, int color, Optics.Color spectra, FluidStack fluid, long time) {
    out=buffers.getBuffer(CONDUIT);
    alpha=255;light=worldLight;
    u0=v0=0;u1=v1=1f/32;
    for(var q:mesh.frame){
      rgb=q.tint(color);
      draw(q);
    }
    if(spectra!=null || !fluid.isEmpty()){
      if(spectra!=null)spectral(spectra,time);
      else fluidMaterial(fluid);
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
    long time=line.getLevel().getGameTime();
    int tint=0xffffff;
    if(line.any()){
      float phase=(Math.floorMod(time,280)+partial)/40f;
      int index=(int)phase;
      tint=net.minecraft.util.FastColor.ARGB32.lerp(phase-index,COLORS[index%7+1].rgb,COLORS[(index+1)%7+1].rgb);
    }else if(line.enabled())tint=line.spectra?line.color().rgb:FLOW;
    r.drawLine(mesh,tint,line.movingColor(),line.movingFluid(),time);
  }
  private static final int FLOW=0xffd9bbf5;
  private static final Optics.Color[] COLORS=Optics.Color.values();
  static void pipeItem(PoseStack pose,MultiBufferSource source,int light){
    new IndustryRenderer(pose,source,light).drawLine(PipeMesh.ITEM,0xffffff,null,FluidStack.EMPTY,0);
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

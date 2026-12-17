package dev.luminancy.client.light;

import com.mojang.blaze3d.shaders.Program;
import java.io.*;
import java.nio.IntBuffer;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.core.*;
import org.lwjgl.BufferUtils;
import static org.lwjgl.opengl.GL11.*;
import static org.lwjgl.opengl.GL12.*;
import static org.lwjgl.opengl.GL13.*;
import static org.lwjgl.opengl.GL20.*;

/** Draw-time terrain light. Each texture stores voxel centers plus a halo for smooth section edges. */
public final class LanternTerrain {
  private static final int SIDE=BeamLighting.SIDE,CELLS=SIDE*SIDE*SIDE,UNIT=7;
  private static final IntBuffer pixels=BufferUtils.createIntBuffer(2*CELLS);
  private static final Set<String> terrain=Set.of("rendertype_solid","rendertype_cutout","rendertype_cutout_mipped","rendertype_translucent","rendertype_tripwire");
  private static final Set<String> incompatible=new HashSet<>();
  private static final Map<ShaderInstance,Uniforms> programs=new WeakHashMap<>();
  private static final Map<Long,Page> pages=new HashMap<>();
  private static Uniforms current;
  private static int mode;
  private static boolean bound,uploading;
  private static int previousTexture,previousUnit;
  private static int rowLength,skipRows,skipPixels,alignment;
  static boolean supported=true;

  private record Uniforms(int on,int sampler,int lighting){
    Uniforms(int program){this(glGetUniformLocation(program,"LuminaHeldOn"),glGetUniformLocation(program,"LuminaHeldPage"),
        glGetUniformLocation(program,"LuminaHeldStyle"));}
  }
  private static final class Page {
    final int texture=glGenTextures();
    long revision=-1;
    LightField.Page beam;
  }
  public static String shader(String source,String name,Program.Type type){
    if(type!=Program.Type.VERTEX)return source;
    String path=name.startsWith("minecraft:")?name.substring(10):name;
    if(!terrain.contains(path))return source;
    String sample="minecraft_sample_lightmap(Sampler2, UV2)";
    boolean compatible=source.contains(sample)&&source.contains("void main()")&&source.contains("in vec3 Normal")&&source.contains("in vec3 Position");
    if(compatible)incompatible.remove(path);else incompatible.add(path);
    supported=incompatible.isEmpty();
    if(!compatible)return source;
    try(var input=LanternTerrain.class.getResourceAsStream("/assets/luminancy/shaders/held_lantern.glsl")){
      if(input==null)throw new FileNotFoundException("held_lantern.glsl");
      String function=new String(input.readAllBytes(),StandardCharsets.UTF_8);
      return source.replace(sample,"luminaHeldLight(Sampler2, UV2, Position + Normal * 0.49)")
        .replace("void main()",function+"\nvoid main()");
    }catch(IOException e){throw new UncheckedIOException(e);}
  }
  public static void begin(ShaderInstance shader){
    current=programs.computeIfAbsent(shader,key->new Uniforms(key.getId()));
    mode=0;bound=false;
    if(current.on<0){current=null;return;}
    glUniform1i(current.on,0);
    if(!HeldLanterns.active()&&!BeamLighting.active()){current=null;return;}
    glUniform1i(current.sampler,UNIT);
    glUniform2f(current.lighting,ClientLighting.strength,ClientLighting.day);
  }
  public static void section(BlockPos origin){
    if(current==null)return;
    long key=SectionPos.asLong(origin);
    var nearby=HeldLanterns.near(key);
    var beam=BeamLighting.page(key);
    int nextMode=beam!=null?2:nearby!=null?1:0;
    if(mode!=nextMode){glUniform1i(current.on,nextMode);mode=nextMode;}
    if(mode==0)return;
    if(!bound){
      previousUnit=glGetInteger(GL_ACTIVE_TEXTURE);glActiveTexture(GL_TEXTURE0+UNIT);
      previousTexture=glGetInteger(GL_TEXTURE_BINDING_2D);bound=true;
    }
    Page page=pages.computeIfAbsent(key,k->new Page());
    glBindTexture(GL_TEXTURE_2D,page.texture);
    long revision=nearby==null?0:HeldLanterns.revision+1;
    if(page.revision!=revision||page.beam!=beam){
      fill(origin,nearby,beam);
      if(!uploading)beginUpload();
      if(page.revision<0){
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_S,GL_CLAMP_TO_EDGE);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_T,GL_CLAMP_TO_EDGE);
        glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA8,SIDE,2*SIDE*SIDE,0,GL_BGRA,GL_UNSIGNED_INT_8_8_8_8_REV,pixels);
      }else glTexSubImage2D(GL_TEXTURE_2D,0,0,0,SIDE,2*SIDE*SIDE,GL_BGRA,GL_UNSIGNED_INT_8_8_8_8_REV,pixels);
      page.revision=revision;page.beam=beam;
    }
  }
  private static void beginUpload(){
    rowLength=glGetInteger(GL_UNPACK_ROW_LENGTH);alignment=glGetInteger(GL_UNPACK_ALIGNMENT);
    skipRows=glGetInteger(GL_UNPACK_SKIP_ROWS);skipPixels=glGetInteger(GL_UNPACK_SKIP_PIXELS);
    glPixelStorei(GL_UNPACK_ROW_LENGTH,0);glPixelStorei(GL_UNPACK_SKIP_ROWS,0);
    glPixelStorei(GL_UNPACK_SKIP_PIXELS,0);glPixelStorei(GL_UNPACK_ALIGNMENT,1);
    uploading=true;
  }
  private static void fill(BlockPos origin,List<LanternVolume> nearby,LightField.Page beam){
    int ox=origin.getX()-BeamLighting.HALO,oy=origin.getY()-BeamLighting.HALO,oz=origin.getZ()-BeamLighting.HALO;
    org.lwjgl.system.MemoryUtil.memSet(pixels,0);
    if(nearby!=null)for(var v:nearby){
      int r=LanternVolume.RADIUS,cx=v.cell.getX()-ox,cy=v.cell.getY()-oy,cz=v.cell.getZ()-oz;
      for(int y=Math.max(0,cy-r);y<=Math.min(SIDE-1,cy+r);y++)
        for(int z=Math.max(0,cz-r);z<=Math.min(SIDE-1,cz+r);z++)
          for(int x=Math.max(0,cx-r);x<=Math.min(SIDE-1,cx+r);x++){
            int i=(y*SIDE+z)*SIDE+x;
            pixels.put(i,v.blend(pixels.get(i),ox+x,oy+y,oz+z));
          }
    }
    // First tile: carried-light channel deficits and combined brightness. Second tile: beam tint and spectral share.
    for(int i=0;i<CELLS;i++){
      int held=pixels.get(i),level=held>>>24;
      int deficit=level*0x010101-(held&0xffffff);
      int light=beam==null?level:Math.max(level,beam.moving()[i]);
      pixels.put(i,light<<24|deficit);
      if(beam!=null)pixels.put(CELLS+i,beam.tint()[i]);
    }
  }
  public static void end(){
    if(mode!=0)glUniform1i(current.on,0);
    if(uploading){
      glPixelStorei(GL_UNPACK_ALIGNMENT,alignment);glPixelStorei(GL_UNPACK_ROW_LENGTH,rowLength);
      glPixelStorei(GL_UNPACK_SKIP_ROWS,skipRows);glPixelStorei(GL_UNPACK_SKIP_PIXELS,skipPixels);
      uploading=false;
    }
    if(bound){glBindTexture(GL_TEXTURE_2D,previousTexture);glActiveTexture(previousUnit);}
    current=null;mode=0;bound=false;
  }
  static void prune(){
    pages.entrySet().removeIf(e->{if(HeldLanterns.near(e.getKey())!=null||BeamLighting.near(e.getKey()))return false;glDeleteTextures(e.getValue().texture);return true;});
  }
}

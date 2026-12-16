package dev.luminancy.client.light;

import com.mojang.blaze3d.shaders.Program;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.core.*;
import org.lwjgl.BufferUtils;
import static org.lwjgl.opengl.GL11.*;
import static org.lwjgl.opengl.GL12.*;
import static org.lwjgl.opengl.GL13.*;
import static org.lwjgl.opengl.GL20.*;
import static org.lwjgl.opengl.GL30.GL_R8;

/** Draw-time terrain light. Each texture stores voxel centers plus a halo for smooth section edges. */
public final class LanternTerrain {
  private static final int SIDE=20,UNIT=7;
  private static final ByteBuffer pixels=BufferUtils.createByteBuffer(SIDE*SIDE*SIDE);
  private static final Set<String> terrain=Set.of("rendertype_solid","rendertype_cutout","rendertype_cutout_mipped","rendertype_translucent","rendertype_tripwire");
  private static final Set<String> incompatible=new HashSet<>();
  private static final Map<ShaderInstance,Uniforms> programs=new WeakHashMap<>();
  private static final Map<Long,Page> pages=new HashMap<>();
  private static Uniforms current;
  private static boolean enabled,bound,uploading;
  private static int previousTexture,previousUnit;
  private static int rowLength,skipRows,skipPixels,alignment;
  static boolean supported=true;

  private record Uniforms(int on,int sampler,int lighting,int color){
    Uniforms(int program){this(glGetUniformLocation(program,"LuminaHeldOn"),glGetUniformLocation(program,"LuminaHeldPage"),
        glGetUniformLocation(program,"LuminaHeldStyle"),glGetUniformLocation(program,"LuminaHeldColor"));}
  }
  private static final class Page {
    final int texture=glGenTextures();
    long revision=-1;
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
    enabled=false;bound=false;
    if(current.on<0){current=null;return;}
    glUniform1i(current.on,0);
    if(!HeldLanterns.active()){current=null;return;}
    glUniform1i(current.sampler,UNIT);
    glUniform2f(current.lighting,ClientLighting.strength,ClientLighting.day);
    int rgb=LightSources.VIOLET;
    glUniform3f(current.color,(rgb>>16)/255f,(rgb>>8&255)/255f,(rgb&255)/255f);
  }
  public static void section(BlockPos origin){
    if(current==null)return;
    long key=SectionPos.asLong(origin);
    var nearby=HeldLanterns.near(key);
    if(nearby==null){
      if(enabled){glUniform1i(current.on,0);enabled=false;}
      return;
    }
    if(!bound){
      previousUnit=glGetInteger(GL_ACTIVE_TEXTURE);glActiveTexture(GL_TEXTURE0+UNIT);
      previousTexture=glGetInteger(GL_TEXTURE_BINDING_2D);bound=true;
    }
    Page page=pages.computeIfAbsent(key,k->new Page());
    glBindTexture(GL_TEXTURE_2D,page.texture);
    if(page.revision!=HeldLanterns.revision){
      fill(origin,nearby);
      if(!uploading)beginUpload();
      if(page.revision<0){
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_S,GL_CLAMP_TO_EDGE);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_T,GL_CLAMP_TO_EDGE);
        glTexImage2D(GL_TEXTURE_2D,0,GL_R8,SIDE,SIDE*SIDE,0,GL_RED,GL_UNSIGNED_BYTE,pixels);
      }else glTexSubImage2D(GL_TEXTURE_2D,0,0,0,SIDE,SIDE*SIDE,GL_RED,GL_UNSIGNED_BYTE,pixels);
      page.revision=HeldLanterns.revision;
    }
    if(!enabled){glUniform1i(current.on,1);enabled=true;}
  }
  private static void beginUpload(){
    rowLength=glGetInteger(GL_UNPACK_ROW_LENGTH);alignment=glGetInteger(GL_UNPACK_ALIGNMENT);
    skipRows=glGetInteger(GL_UNPACK_SKIP_ROWS);skipPixels=glGetInteger(GL_UNPACK_SKIP_PIXELS);
    glPixelStorei(GL_UNPACK_ROW_LENGTH,0);glPixelStorei(GL_UNPACK_SKIP_ROWS,0);
    glPixelStorei(GL_UNPACK_SKIP_PIXELS,0);glPixelStorei(GL_UNPACK_ALIGNMENT,1);
    uploading=true;
  }
  private static void fill(BlockPos origin,List<LanternVolume> nearby){
    int ox=origin.getX()-2,oy=origin.getY()-2,oz=origin.getZ()-2;
    org.lwjgl.system.MemoryUtil.memSet(pixels,0);
    for(var v:nearby){
      int r=LanternVolume.RADIUS,cx=v.cell.getX()-ox,cy=v.cell.getY()-oy,cz=v.cell.getZ()-oz;
      for(int y=Math.max(0,cy-r);y<=Math.min(SIDE-1,cy+r);y++)
        for(int z=Math.max(0,cz-r);z<=Math.min(SIDE-1,cz+r);z++)
          for(int x=Math.max(0,cx-r);x<=Math.min(SIDE-1,cx+r);x++){
            int i=(y*SIDE+z)*SIDE+x,value=v.sample(ox+x,oy+y,oz+z);
            if(value>(pixels.get(i)&255))pixels.put(i,(byte)value);
          }
    }
  }
  public static void end(){
    if(enabled)glUniform1i(current.on,0);
    if(uploading){
      glPixelStorei(GL_UNPACK_ALIGNMENT,alignment);glPixelStorei(GL_UNPACK_ROW_LENGTH,rowLength);
      glPixelStorei(GL_UNPACK_SKIP_ROWS,skipRows);glPixelStorei(GL_UNPACK_SKIP_PIXELS,skipPixels);
      uploading=false;
    }
    if(bound){glBindTexture(GL_TEXTURE_2D,previousTexture);glActiveTexture(previousUnit);}
    current=null;enabled=false;bound=false;
  }
  static void prune(){
    pages.entrySet().removeIf(e->{if(HeldLanterns.near(e.getKey())!=null)return false;glDeleteTextures(e.getValue().texture);return true;});
  }
}

package dev.luminancy.client.light;

import java.util.*;
import it.unimi.dsi.fastutil.ints.*;
import net.minecraft.core.*;
import net.minecraft.util.Mth;

/** Solve one section plus its 15-cell halo. Equal-hue static emitters use a single multi-source flood. */
final class LightField {
  static final int SIDE=48, SIZE=SIDE*SIDE*SIDE;
  static final int[] STEP={-SIDE*SIDE,SIDE*SIDE,-SIDE,SIDE,-1,1};
  record Page(int[] tint,int[] moving) {
    boolean same(Page other){return other!=null && Arrays.equals(tint,other.tint)&&Arrays.equals(moving,other.moving);}
  }
  private final int ox,oy,oz,outputSide,first;
  private final short[] barriers=new short[SIZE];
  private final Map<Integer,IntArrayList> staticSeeds=new HashMap<>();
  private final int[] levels=new int[SIZE];
  private final IntArrayFIFOQueue queue=new IntArrayFIFOQueue();
  private final int[][] sums;
  private final int[] dynamic;

  LightField(long key,LightSection[] sections) {
    this(key,sections,0,true);
  }
  LightField(long key,LightSection[] sections,int halo,boolean includeStatic) {
    outputSide=16+2*halo;first=16-halo;
    int cells=outputSide*outputSide*outputSide;
    sums=new int[5][cells];dynamic=new int[cells];
    ox=(SectionPos.x(key)-1)<<4;oy=(SectionPos.y(key)-1)<<4;oz=(SectionPos.z(key)-1)<<4;
    for(int y=0;y<3;y++)for(int z=0;z<3;z++)for(int x=0;x<3;x++) {
      var s=sections[y*9+z*3+x];
      if(s==LightSection.AIR)continue;
      for(int ly=0;ly<16;ly++)for(int lz=0;lz<16;lz++) {
        int dst=index(x*16,y*16+ly,z*16+lz);
        if(s==null)Arrays.fill(barriers,dst,dst+16,(short)15);
        else if(s.barrier!=null)System.arraycopy(s.barrier,(ly<<8)|(lz<<4),barriers,dst,16);
      }
      if(includeStatic&&s!=null)for(var seed:s.seeds)staticSeeds.computeIfAbsent(seed.rgb(),k->new IntArrayList())
          .add(index(seed.x()-ox,seed.y()-oy,seed.z()-oz)<<5 | Math.min(15,seed.level()));
    }
  }
  static int visualLight(int incoming,int moving){
    int block=Math.max(incoming&0xffff,Mth.clamp(moving,0,240));
    return (incoming&0xffff0000)|block;
  }
  static float tintFactor(float strength,int block,float sky,float spectralShare){
    float ambient=block/Math.max(1f,sky+block);
    return Math.min(1f,strength*(ambient+1.45f*spectralShare/255f))/255f;
  }
  static int index(int x,int y,int z){return (y*SIDE+z)*SIDE+x;}
  void seed(int at,int strength){if(strength>levels[at]){levels[at]=strength;queue.enqueue(at);}}
  private void spread() {
    while(!queue.isEmpty()){
      int at=queue.dequeueInt(),v=levels[at],x=at%SIDE,z=at/SIDE%SIDE,y=at/(SIDE*SIDE);
      if(v<=1)continue;
      for(int d=0;d<6;d++){
        if(d==0&&y==0||d==1&&y==47||d==2&&z==0||d==3&&z==47||d==4&&x==0||d==5&&x==47)continue;
        int to=at+STEP[d],bar=barriers[to],cost=Math.max(1,bar&15);
        if(cost==15 || (barriers[at]&(16<<d))!=0 || (bar&(16<<(d^1)))!=0)continue;
        if(v-cost>levels[to])seed(to,v-cost);
      }
    }
  }
  private void collect(int rgb,LightSources.Moving source,int reach) {
    for(int y=0;y<outputSide;y++)for(int z=0;z<outputSide;z++)for(int x=0;x<outputSide;x++){
      int value=levels[index(first+x,first+y,first+z)]; if(value==0)continue;
      int cell=(y*outputSide+z)*outputSide+x;
      if(source!=null){
        double dist=source.distance(ox+first+.5+x,oy+first+.5+y,oz+first+.5+z);
        double f=Math.min(1-dist/source.range(),value/(double)reach);
        if(f<=0)continue;
        if(source.spectral())f*=2-f;
        value=Mth.clamp((int)Math.round(16*source.level()*f),1,240);
        dynamic[cell]=Math.max(dynamic[cell],value);
      }else value*=16;
      int weight=Math.max(1,value*value/240);
      if(source!=null&&source.spectral())sums[4][cell]+=weight;
      sums[0][cell]+=weight;
      sums[1][cell]+=weight*(rgb>>16&255);sums[2][cell]+=weight*(rgb>>8&255);sums[3][cell]+=weight*(rgb&255);
    }
  }
  Page solve(List<LightSources.Moving> lights) {
    for(var group:staticSeeds.entrySet()){
      Arrays.fill(levels,0);
      for(int packed:group.getValue())seed(packed>>5,packed&31);
      spread();collect(group.getKey(),null,0);
    }
    for(var s:lights){
      Arrays.fill(levels,0);int reach=(int)Math.ceil(s.range()*1.73)+1;
      int steps=Math.max(1,(int)Math.ceil(s.start().distanceTo(s.end())*2));
      for(int i=0;i<=steps;i++){
        double t=(double)i/steps;
        int x=Mth.floor(Mth.lerp(t,s.start().x,s.end().x))-ox,
            y=Mth.floor(Mth.lerp(t,s.start().y,s.end().y))-oy,z=Mth.floor(Mth.lerp(t,s.start().z,s.end().z))-oz;
        if(x>=0&&x<SIDE&&y>=0&&y<SIDE&&z>=0&&z<SIDE)seed(index(x,y,z),reach);
      }
      spread();collect(s.rgb(),s,reach);
    }
    int[] tint=new int[dynamic.length];boolean active=false;
    for(int i=0;i<tint.length;i++){
      int weight=sums[0][i];if(weight==0)continue;
      int r=sums[1][i]/weight,g=sums[2][i]/weight,b=sums[3][i]/weight;
      // Encode departure from neutral. Weak illumination contributes proportionally less tint.
      int a=Math.min(255,(int)Math.sqrt(weight*240));
      // The high byte records how much of this cell's light comes from colored beams.
      int spectralShare=Math.round(255f*sums[4][i]/weight);
      tint[i]=spectralShare<<24 | ((255-r)*a/255)<<16 | ((255-g)*a/255)<<8 | ((255-b)*a/255);
      active|=tint[i]!=0||dynamic[i]!=0;
    }
    return active? new Page(tint,dynamic):null;
  }
}

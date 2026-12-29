package dev.luminancy.client;

import dev.luminancy.Imbuement;
import dev.luminancy.Rank;
import dev.luminancy.client.LibrumLayout.Rect;
import java.util.Arrays;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FastColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import static dev.luminancy.client.LibrumArt.*;

/** Right-hand Librum page. Only the illustrative icons depend on tool material. */
final class LibrumImbuement {
  private static final int LABEL=0xff673621, HEADER=0xff43263e;
  private static final List<Component> HEADINGS=List.of(label("first"),label("second"),label("later"));
  record Tool(Component name,ItemStack icon){}
  final ItemStack catalyst;
  final List<Tool> tools;
  private final Imbuement ability;
  private final Component description;

  LibrumImbuement(Imbuement ability){
    this.ability=ability;
    catalyst=new ItemStack(ability.catalyst());
    description=ability.description(ItemStack.EMPTY);
    tools=Arrays.stream(Imbuement.Family.values()).filter(f->f.choices.contains(ability))
        .map(f->new Tool(label("tool."+f.path()),new ItemStack(switch(f){
          case PICKAXE -> Items.DIAMOND_PICKAXE;
          case AXE -> Items.DIAMOND_AXE;
          case SHOVEL -> Items.DIAMOND_SHOVEL;
          case HOE -> Items.DIAMOND_HOE;
          case SWORD -> Items.DIAMOND_SWORD;
        }))).toList();
  }

  private static void rule(GuiGraphics g,int x,int y,int width){
    int mid=x+width/2;
    g.fill(x,y,mid-6,y+1,RULE);
    g.fill(mid+6,y,x+width,y+1,RULE);
    for(int i=-3;i<=3;i++){
      int r=3-Math.abs(i);
      g.fill(mid-r,y+i,mid+r+1,y+i+1,LABEL);
    }
    g.fill(mid-1,y,mid+2,y+1,GOLD);
  }

  Component draw(GuiGraphics g,LibrumArt art,Font font,int x,int w,int bottom,int mx,int my){
    Component hint=null;
    var rank=label("rank").copy().withStyle(ChatFormatting.BOLD);
    int rankWidth=Math.min(w/2,Math.round(font.width(rank)*art.textScale(1.55f)));
    art.text(rank,x,109,rankWidth+1,1.55f,LABEL,false);
    art.text(Rank.required(ability).label(),x+rankWidth+9,109,w-rankWidth-9,1.55f,INK,false);
    rule(g,x,126,w);

    int lineHeight=Math.round(12*art.textScale(1.6f));
    var lines=font.split(description,(int)((w-2)/art.textScale(1.6f)));
    int y=141;
    for(var line:lines){
      g.pose().pushPose();
      float scale=art.textScale(1.6f);
      g.pose().translate(art.snap(x),art.snap(y),0);
      g.pose().scale(scale,scale,1);
      g.drawString(font,line,0,0,INK,false);
      g.pose().popPose();
      y+=lineHeight;
    }
    rule(g,x,y+6,w);
    y+=31;
    var reagent=label("catalyst").copy().withStyle(ChatFormatting.BOLD);
    float scale=art.textScale(1.45f);
    int labelWidth=Math.round(font.width(reagent)*scale)+14;
    boolean stacked=font.width(catalyst.getHoverName())*scale>w-labelWidth-30;
    art.text(reagent,x,y,w,1.45f,LABEL,false);
    if(stacked){
      labelWidth=0;
      y+=25;
    }
    art.item(catalyst,x+labelWidth+12,y,24);
    art.text(catalyst.getHoverName(),x+labelWidth+29,y,w-labelWidth-30,1.45f,INK,false);
    if(new Rect(x+labelWidth,y-12,w-labelWidth,24).contains(mx,my))hint=catalyst.getHoverName();

    y+=28;
    int row=Math.min(30,(bottom-y-24-46)/ability.costs.size());
    table(g,art,x,y,w,row);
    if(new Rect(x,y,w,24).contains(mx,my))hint=label("costs");

    y+=24+row*ability.costs.size()+29;
    var applies=label("applies_to").copy().withStyle(ChatFormatting.BOLD);
    int left=x+Math.round(font.width(applies)*scale)+14;
    int step=Math.min(38,(x+w-left)/tools.size());
    art.text(applies,x,y,w,1.45f,LABEL,false);
    for(var tool:tools){
      art.item(tool.icon,left+step/2,y,Math.min(29,step-3));
      if(new Rect(left,y-16,step,32).contains(mx,my))
        hint=tool.name.copy().append(" \u00b7 ").append(ability.description(tool.icon));
      left+=step;
    }
    return hint;
  }

  private void table(GuiGraphics g,LibrumArt art,int x,int y,int w,int row){
    int col=Math.round(w*.18f),first=w-3*col;
    int foot=y+24+row*ability.costs.size();
    g.fill(x,y,x+w,y+24,HEADER);
    art.text(label("su"),x+9,y+12,first-12,1.45f,GOLD,false);
    for(int i=0;i<3;i++)
      art.text(HEADINGS.get(i),x+first+col*i+col/2,y+12,col-4,1.45f,GOLD,true);
    y+=24;
    for(var cost:ability.costs){
      var color=cost.color();
      int cy=y+row/2;
      int ink=FastColor.ARGB32.multiply(0xff000000|color.rgb,0xff9a648d);
      g.fill(x,y,x+w,y+row,0x20000000|color.rgb);
      g.fill(x,y,x+3,y+row,0xff000000|color.rgb);
      art.gem(x+17,cy,Math.min(row-3,21),color.rgb);
      art.text(color.spectrumName(),x+33,cy,first-36,1.5f,ink,false);
      for(int i=0;i<3;i++){
        int left=x+first+i*col;
        art.text(Component.literal(Integer.toString(cost.units(i))),left+col/2,cy,col-4,1.5f,INK,true);
      }
      y+=row;
      g.fill(x,y-1,x+w,y,RULE);
    }
    for(int i=0;i<3;i++){
      int left=x+first+i*col;
      g.fill(left,foot-ability.costs.size()*row,left+1,foot,RULE);
    }
  }
}

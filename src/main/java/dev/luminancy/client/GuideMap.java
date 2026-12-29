package dev.luminancy.client;

import dev.luminancy.client.GuideBook.*;
import dev.luminancy.client.LibrumLayout.Rect;

/** Camera in map units. Only the viewport changes on resize. */
final class GuideMap {
  static final int HALF=23;
  private static final int PAD=HALF+6;
  private final Chapter chapter;
  private final int right,top,bottom;
  private double cx=Double.NaN,cy,zoom=1;
  private double startX,startY,originalX,originalY;
  private Node target;
  private boolean down,moved;
  private Rect view;

  GuideMap(Chapter chapter){
    this.chapter=chapter;
    right=chapter.nodes().stream().mapToInt(Node::x).max().orElseThrow();
    top=chapter.nodes().stream().mapToInt(Node::y).min().orElseThrow();
    bottom=chapter.nodes().stream().mapToInt(Node::y).max().orElseThrow();
  }
  double scale(){return Math.min(view.w()/364.0,view.h()/258.0)*zoom;}
  double x(double world){return view.cx()+(world-cx)*scale();}
  double y(double world){return view.cy()+(world-cy)*scale();}
  double worldX(double x){return cx+(x-view.cx())/scale();}
  double worldY(double y){return cy+(y-view.cy())/scale();}
  private static double clamp(double v,double low,double high,double span){
    if(high-low+2*PAD<=span)return (low+high)/2;
    return Math.max(low-PAD+span/2,Math.min(high+PAD-span/2,v));
  }
  void fit(Rect bounds){
    view=bounds;
    if(Double.isNaN(cx))cx=view.w()/scale()/2-PAD;
    cx=clamp(cx,0,right,view.w()/scale());
    cy=clamp(cy,top,bottom,view.h()/scale());
  }
  Node hit(double x,double y){
    if(!view.contains(x,y))return null;
    for(var n:chapter.nodes())if(Math.abs(worldX(x)-n.x())<=HALF&&Math.abs(worldY(y)-n.y())<=HALF)return n;
    return null;
  }
  void zoom(double x,double y,double delta){
    if(down||!view.contains(x,y))return;
    double u=worldX(x),v=worldY(y);
    zoom=Math.max(.55,Math.min(2.6,zoom*Math.pow(1.19,delta)));
    cx+=u-worldX(x);cy+=v-worldY(y);
    fit(view);
  }
  boolean captured(){return down;}
  boolean dragging(){return moved;}
  void press(double x,double y){
    if(!view.contains(x,y))return;
    down=true;moved=false;target=hit(x,y);
    startX=x;startY=y;originalX=cx;originalY=cy;
  }
  void drag(double x,double y){
    if(!down)return;
    if(!moved&&Math.hypot(x-startX,y-startY)<3)return;
    moved=true;
    cx=originalX+(startX-x)/scale();cy=originalY+(startY-y)/scale();
    fit(view);
  }
  Node release(double x,double y){
    drag(x,y);
    Node clicked=down&&!moved&&target==hit(x,y)?target:null;
    cancel();
    return clicked;
  }
  void cancel(){down=false;moved=false;target=null;}
}

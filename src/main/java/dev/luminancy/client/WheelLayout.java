package dev.luminancy.client;

/** All radii, label anchors and hit regions share the same scaled GUI coordinates. */
record WheelLayout(double x,double y,double radius,boolean captionAbove){
  static final double HUB=.441, TAU=2*Math.PI;
  static final int ENABLE=-2, DISABLE=-3, NONE=-1;
  static WheelLayout fit(int width,int height,int hud){
    double ceiling=height*.036;
    double r=Math.min((height-hud-ceiling)/2,height*.395);
    boolean above=width/2.-r<Math.min(150,.94*r)+12;
    if(above)ceiling=Math.max(ceiling,Math.min(50,height*.17));
    r=Math.max(1,Math.min(Math.min(width*.475,r),(height-ceiling-hud)/2));
    return new WheelLayout(width*.5,ceiling+r,r,above);
  }
  record Rect(double left,double top,double width,double height){
    boolean contains(double mx,double my){return mx>=left && mx<left+width && my>=top && my<top+height;}
  }
  Rect button(boolean enable){
    return new Rect(x-.26*radius,y+(enable?.083:.217)*radius,.52*radius,.117*radius);
  }
  // Check a whole text row, including its closest point to the hub and both spokes.
  boolean fitsRow(int index,int count,double cx,double cy,double halfWidth,double halfHeight){
    double dx=cx-x,dy=cy-y,pad=.026*radius;
    if(Math.hypot(Math.abs(dx)+halfWidth,Math.abs(dy)+halfHeight)>radius-pad
        || Math.hypot(Math.max(0,Math.abs(dx)-halfWidth),Math.max(0,Math.abs(dy)-halfHeight))<HUB*radius+pad)
      return false;
    if(count==1)return true;
    for(int side=-1;side<=1;side+=2){
      double angle=TAU*(index+side*.5)/count;
      double nx=-side*Math.cos(angle),ny=-side*Math.sin(angle);
      if(dx*nx+dy*ny<pad+halfWidth*Math.abs(nx)+halfHeight*Math.abs(ny))return false;
    }
    return true;
  }
  int hit(double mx,double my,int count){
    double dx=mx-x,dy=my-y,dist=dx*dx+dy*dy;
    if(dist>radius*radius || count==0)return NONE;
    if(dist<radius*radius*HUB*HUB){
      if(button(true).contains(mx,my))return ENABLE;
      if(button(false).contains(mx,my))return DISABLE;
      return NONE;
    }
    double angle=Math.atan2(dx,-dy);
    return Math.floorMod((int)Math.floor(angle*count/TAU+.5),count);
  }
}

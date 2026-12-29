package dev.luminancy.client;

import java.util.*;
import static dev.luminancy.client.GuideBook.*;

/** Pure graph, camera and logical layout checks. Does not require a running client. */
public final class GuideMapChecks {
  private static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
  public static void run(){
    check(CHAPTERS.size()==12,"chapter count");
    var ids=new HashSet<String>();
    for(var chapter:CHAPTERS){
      check(ids.add(chapter.id()),"duplicate chapter");
      var nodes=new HashSet<String>();
      var cells=new HashSet<Integer>();
      for(var node:chapter.nodes()){
        check(nodes.add(node.id())&&cells.add(node.column()*100+node.row()),"duplicate node or cell");
        check(node.from().isEmpty()==(node.column()==0),"unreachable node "+node.id());
        for(var id:node.from())check(chapter.find(id).column()<node.column(),"back edge");
        check(chapter.status(node,Set.of(node.topic().milestone()))==Status.COMPLETE,"completion precedence");
        check(chapter.status(node,Set.of())==(node.from().isEmpty()?Status.READY:Status.FUTURE),"initial state");
      }
    }
    var start=CHAPTERS.get(0);
    var shard=start.find("infused_lumite_shard");
    check(start.status(shard,Set.of("lumina_collector","infusing_pedestal"))==Status.READY,"core must not gate infusion");
    check(start.status(start.find("lumina_core"),Set.of("infused_lumite_shard"))==Status.FUTURE,"need empty core");
    for(int[] dims:new int[][]{{640,360,1080},{320,240,720},{480,320,640},{836,471,941},{860,360,1080}}){
      var l=LibrumLayout.fit(dims[0],dims[1],dims[2]);
      var view=l.viewport(false);
      check(l.chapter(11).bottom()<l.height()&&l.chapter(0).right()<l.center()&&l.center()<view.x(),"seam");
      check(l.viewport(true).bottom()<l.takeBook().y()&&view.right()<l.ribbon(0).x(),"book controls");
      var m=new GuideMap(start);
      m.fit(view);
      var first=start.nodes().get(0);
      check(m.hit(m.x(0),m.y(0))==first,"initial hit");
      check(m.hit(view.x()-1,m.y(0))==null,"clipped node");
      double x=m.x(shard.x()),y=m.y(shard.y());
      m.zoom(x,y,4);
      check(Math.abs(m.x(shard.x())-x)<1e-6&&Math.abs(m.y(shard.y())-y)<1e-6,"anchor");
      m.press(x,y);check(m.release(x+1,y)==shard,"jitter");
      m.press(x,y);m.drag(x+10,y+5);check(m.release(x,y)==null,"returned drag");
      m.press(x,y);check(m.release(-1000,-1000)==null&&!m.captured(),"capture");
      var last=start.find("luminance_wand");
      check(m.x(last.x())+GuideMap.HALF*m.scale()<=view.right(),"end reachable");
      m.zoom(view.cx(),view.cy(),-100);
      check(m.x(0)>view.x()&&m.x(last.x())<view.right(),"center short axis");
    }
    System.out.println("Librum Guide route and viewport checks passed.");
  }
}

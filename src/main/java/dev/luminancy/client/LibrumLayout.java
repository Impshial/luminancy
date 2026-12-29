package dev.luminancy.client;

/** Logical book coordinates, shared by painting, pointer input and pagination. */
record LibrumLayout(int width, int height, float scale, int rows) {
  record Rect(int x, int y, int w, int h) {
    int right() { return x + w; }
    int bottom() { return y + h; }
    int cx() { return x + w / 2; }
    int cy() { return y + h / 2; }
    boolean contains(double mx, double my) { return mx >= x && mx < right() && my >= y && my < bottom(); }
  }

  static LibrumLayout fit(int width, int height, int pixelHeight) {
    float scale = Math.min(width / (680f + BOOKMARK_MARGIN), height / 490f);
    int rows = Math.max(6, Math.min(12, Math.min(pixelHeight / 53, height / 21)));
    return new LibrumLayout(Math.round(width / scale)-BOOKMARK_MARGIN, Math.round(height / scale)-20, scale, rows);
  }

  private static final int BOOKMARK_WIDTH=50;
  private static final int BOOKMARK_MARGIN=BOOKMARK_WIDTH-19+8;
  Rect ribbon(int index){return new Rect(width-19,78+index*56,BOOKMARK_WIDTH,43);}
  int center() { return width / 2; }
  int pageWidth() { return center() - 47; }
  int pageX(int page) { return page == 0 ? 35 : center() + 12; }
  int columnWidth() { return Math.min(32, pageWidth() * 53 / 700); }
  int footerY() { return height - 36; }
  Rect takeBook() { return new Rect(pageX(1) + pageWidth()/2 - 74, footerY()-12, 108, 24); }
  int bodyTop(boolean research) { return research ? 101 : 95; }
  Rect tab(boolean research) {
    int w = Math.min(99, (pageWidth() - 120) / 2 - 6);
    return new Rect(center() - 15 - w - (research ? 0 : w + 9), 26, w, 31);
  }
  Rect filter(boolean research) {
    int w = research ? 89 : 50;
    return new Rect(width - 35 - w, 27, w, 29);
  }
  Rect option(int index) {
    Rect box = filter(true);
    return new Rect(box.x, box.bottom() + index * 26, box.w, 26);
  }
  Rect search(boolean research) {
    int start = pageX(1) + 5;
    return new Rect(start, 27, filter(research).x - 9 - start, 29);
  }
  Rect gem(int page, int column) {
    int w = columnWidth();
    return new Rect(pageX(page) + pageWidth() - (7 - column) * w, 65, w, 30);
  }
  Rect row(boolean research, int page, int index) {
    int start = bodyTop(research);
    int space = height - (research ? 60 : 50) - start;
    int y = start + index * space / rows;
    return new Rect(pageX(page), y, pageWidth(), start + (index + 1) * space / rows - y);
  }
  Rect arrow(boolean research, boolean forward) {
    int middle = pageX(0) + pageWidth() / 2;
    int x = research ? middle + (forward ? 39 : -39) : forward ? width - 48 : 48;
    return new Rect(x - 14, footerY() - 14, 28, 28);
  }
  Rect chapter(int index){
    int top=70, space=height-top-42;
    int y=top+space*index/12;
    return new Rect(pageX(0),y,pageWidth(),top+space*(index+1)/12-y);
  }
  Rect viewport(boolean lectern){
    int top=64,bottom=lectern?takeBook().y()-5:height-33;
    return new Rect(pageX(1)+4,top,pageWidth()-6,bottom-top);
  }
  Rect popup(){
    int w=Math.min(478,width-58),h=Math.min(326,height-32);
    return new Rect((width+BOOKMARK_MARGIN-w)/2,(height-h)/2,w,h);
  }
  Rect closePopup(){var r=popup();return new Rect(r.right()-48,r.y()+16,32,32);}

  Rect card(int index) {
    int gap = 9;
    int w = (pageWidth() - gap) / 2;
    int h = (height - 108 - 52 - 2 * gap) / 3;
    return new Rect(pageX(1) + (index % 2) * (w + gap), 108 + (index / 2) * (h + gap), w, h);
  }
}

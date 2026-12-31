package dev.luminancy.client;

import dev.luminancy.LibrumCatalog;
import dev.luminancy.LuminaNetwork;
import dev.luminancy.*;
import dev.luminancy.Optics;
import dev.luminancy.client.LibrumLayout.Rect;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;
import org.lwjgl.glfw.GLFW;
import static dev.luminancy.client.LibrumArt.*;

final class LibrumScreen extends Screen {
  private static final float SEARCH_SCALE = 1.8f;
  private static final int NEUTRAL = 0xff9b9899;
  private final ItemStack book = Luminancy.LIBRUM.get().getDefaultInstance();
  private final List<Material> catalog;
  private final UUID lecternOpening;
  private boolean takeBook;
  private List<Material> materials;
  enum Section {
    GUIDE("guide","",0xff843781,0xff543948),
    CATALOG("catalog","oculus",0xff375b42,0xff47523c),
    IMBUEMENTS("imbuements","formed",0xff72386a,0xff593c50),
    ALCHEMY("alchemy","alchemy_station",0xff985529,0xff604634),
    SPELLS("spells","wand_station",0xff314b86,0xff383f54);
    final String id,milestone;
    final int color,muted;
    Section(String id,String milestone,int color,int muted){
      this.id=id;this.milestone=milestone;this.color=color;this.muted=muted;
    }
    boolean visible(){return this==GUIDE||LibrumClient.done.contains(milestone);}
    boolean details(){return this==IMBUEMENTS||this==ALCHEMY||this==SPELLS;}
  }
  private static final List<Section> RIBBONS=List.of(Section.GUIDE,Section.CATALOG,Section.IMBUEMENTS,Section.ALCHEMY,Section.SPELLS);
  private record Saved(String query,int page,boolean descending,String selected){}
  static final class Position {
    Section section=Section.GUIDE;
    int chapter,spellSort;
    final java.util.Map<String,GuideMap> maps=new java.util.HashMap<>();
    final java.util.Map<Section,Saved> pages=new java.util.EnumMap<>(Section.class);
    Optics.Color color;
  }
  private final Position position=LibrumClient.position();
  private final LibrumGuide guide=new LibrumGuide(position);
  private Section section=Section.GUIDE;
  private record Page(Component title,ItemStack icon,List<Component> lines,LibrumImbuement imbuement,
                      net.minecraft.nbt.CompoundTag reaction,MagicRecipe spell){
    String key(){return spell==null?title.getString():spell.spell().id;}
    Page(Component title,ItemStack icon,List<Component> lines,LibrumImbuement imbuement){this(title,icon,lines,imbuement,null,null);}
    String search(){
      return title.getString()+(reaction==null?"":" "+material(reaction,"Result").getHoverName().getString()
          +" "+reaction.getString("Source")+" "+reaction.getString("Result")+" "+reaction.getString("Rank"));
    }
  }
  private static ItemStack material(net.minecraft.nbt.CompoundTag row,String field){
    var id=net.minecraft.resources.ResourceLocation.tryParse(row.getString(field));
    if(id==null)return ItemStack.EMPTY;
    var item=net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(id);
    return item==null?ItemStack.EMPTY:new ItemStack(item);
  }
  private List<Page> pages=List.of();
  private Page selectedItem;
  private final java.util.Map<Section,ItemStack> bookmarks=java.util.Map.of(
      Section.CATALOG,new ItemStack(Luminancy.OCULUS.get()),Section.IMBUEMENTS,new ItemStack(Items.DIAMOND_PICKAXE),
      Section.ALCHEMY,new ItemStack(Items.POTION),Section.SPELLS,new ItemStack(Luminancy.LUMINANCE_WAND.get()));
  private Optics.Color color;
  private String selectedKey;
  private String catalogQuery = "", detailQuery = "";
  private int spread, detailPage;
  private boolean descending, detail;
  private LibrumLayout layout;
  private EditBox search;
  private Component tooltip;

  private record Material(LibrumCatalog.Discovery discovery, ItemStack stack, String name) {
    static Material resolve(LibrumCatalog.Discovery discovery) {
      String key = discovery.key();
      var id = ResourceLocation.tryParse(key.substring(key.indexOf('/')+1));
      if (id != null && key.startsWith("item/") && ForgeRegistries.ITEMS.containsKey(id)) {
        var stack = ForgeRegistries.ITEMS.getValue(id).getDefaultInstance();
        return new Material(discovery, stack, stack.getHoverName().getString());
      }
      if (id != null && key.startsWith("block/") && ForgeRegistries.BLOCKS.containsKey(id)) {
        var block = ForgeRegistries.BLOCKS.getValue(id);
        var icon = block.asItem() == Items.AIR ? Items.BARRIER : block.asItem();
        return new Material(discovery, icon.getDefaultInstance(), block.getName().getString());
      }
      return new Material(discovery, Items.BARRIER.getDefaultInstance(), key);
    }
  }

  LibrumScreen(List<LibrumCatalog.Discovery> discoveries, UUID lecternOpening) {
    super(Component.translatable("item.luminancy.librum"));
    this.lecternOpening = lecternOpening;
    catalog = new java.util.ArrayList<>(discoveries.stream().map(Material::resolve).toList());
    updateCatalog();
  }

  @Override protected void init() {
    int oldRows = layout == null ? 0 : layout.rows();
    layout = LibrumLayout.fit(width, height, minecraft.getWindow().getHeight());
    if (oldRows > 0) {
      spread = Math.min(spread*oldRows/layout.rows(), lastSpread());
      detailPage = Math.min(detailPage*oldRows/layout.rows(), lastDetailsPage());
    }
    guide.resize(layout,lecternOpening!=null);
    if(oldRows==0)open(position.section.visible()?position.section:Section.GUIDE);
    else initSearch();
  }

  private void remember(){
    position.section=section;
    if(section==Section.GUIDE)return;
    position.color=color;
    position.pages.put(section,new Saved(detail?detailQuery:catalogQuery,detail?detailPage:spread,descending,
        !detail?selectedKey:selectedItem==null?null:selectedItem.key()));
  }
  private void open(Section next){
    section=next;detail=section.details();
    if(section!=Section.GUIDE){
      var saved=position.pages.getOrDefault(next,new Saved("",0,false,null));
      descending=saved.descending;
      if(detail){
        detailQuery=saved.query;
        updateDetails();
        restoreDetails(saved.selected,saved.page);
      }else{
        color=position.color;catalogQuery=saved.query;selectedKey=saved.selected;
        updateCatalog();spread=Math.min(saved.page,lastSpread());
      }
    }
    initSearch();
  }
  private void restoreDetails(String title,int page){
    for(var entry:pages)if(entry.key().equals(title)){selectedItem=entry;break;}
    detailPage=Math.min(page,lastDetailsPage());
  }
  void recipesChanged(){guide.invalidate();refreshNotes();}

  private float searchScale() {
    float pixels=layout.scale()*(float)minecraft.getWindow().getGuiScale();
    return Math.max(1,Math.round(SEARCH_SCALE*pixels))/pixels;
  }
  private void initSearch() {
    if(section==Section.GUIDE){search=null;return;}
    Rect field = layout.search(detail);
    search = new EditBox(font, 0, 0, (int)((field.w()-37)/searchScale()), 12, label("search"));
    search.setBordered(false);
    search.setMaxLength(100);
    search.setTextColor(0xffffff);
    search.setHint(label("search").copy().withStyle(ChatFormatting.GRAY));
    search.setValue(detail ? detailQuery : catalogQuery);
    search.setResponder(value -> {
      if (detail) {
        detailQuery = value;
        updateDetails();
      } else {
        catalogQuery = value;
        updateCatalog();
      }
    });
  }

  void refreshNotes(){
    if(!detail)return;
    String title=selectedItem==null?null:selectedItem.key();
    int page=detailPage;
    updateDetails();restoreDetails(title,page);
  }
  void replaceCatalog(List<LibrumCatalog.Discovery> rows){
    catalog.clear();
    for(var row:rows)catalog.add(Material.resolve(row));
    int page=spread;
    updateCatalog();spread=Math.min(page,lastSpread());
    if(selectedKey!=null&&catalog.stream().noneMatch(m->selectedKey.equals(m.discovery.key())))selectedKey=null;
  }
  void discovered(LibrumCatalog.Discovery row){
    int page=spread;
    catalog.removeIf(m->m.discovery.key().equals(row.key()));
    catalog.add(Material.resolve(row));updateCatalog();spread=Math.min(page,lastSpread());
  }
  private void updateCatalog() {
    materials = LibrumCatalog.browse(catalog, Material::name, Material::discovery, catalogQuery, color, descending);
    spread = 0;
  }

  private void updateDetails(){
    var choices=new java.util.ArrayList<Page>();
    if(section==Section.IMBUEMENTS)for(var ability:Imbuement.LEARNED){
      var detail=new LibrumImbuement(ability);
      choices.add(new Page(ability.title(),detail.catalyst,List.of(),detail));
    }
    if(section==Section.ALCHEMY){
      var notes=MagicClient.notes.getCompound("ALCHEMY");
      for(String key:notes.getAllKeys()){
        var row=notes.getCompound(key);
        var color=Optics.Color.stored(row.getString("Color"));
        var source=material(row,"Source");
        if(color==null||source.isEmpty()||material(row,"Result").isEmpty())continue;
        choices.add(new Page(source.getHoverName().copy().append(" · ").append(color.spectrumName()),source,List.of(),null,row,null));
      }
    }
    if(section==Section.SPELLS)for(var r:MagicRecipe.all(minecraft.level,MagicRecipe.Kind.LEARN)){
      var lines=new java.util.ArrayList<Component>();
      lines.add(r.rank().label().copy().append(" · ").append(r.spell().color.spectrumName()));
      lines.add(MagicClient.text("cast_cost",r.lumina()));
      lines.add(MagicClient.text("cooldown",MagicRecipe.seconds(r.cooldown())));
      lines.add(MagicClient.text("study",r.timing()));
      lines.add(r.spell().description());lines.add(label("cast",Component.keybind("key.luminancy.imbuement_wheel"),Component.keybind("key.use")));
      if(MagicClient.notes.getCompound("LEARN").contains(r.spell().id))lines.add(label("learned"));
      choices.add(new Page(r.spell().title(),SpellIcons.of(r.spell()),lines,null,null,r));
    }
    var order=java.util.Comparator.comparing((Page entry)->entry.title.getString(),String.CASE_INSENSITIVE_ORDER);
    if(section==Section.SPELLS){
      order=order.thenComparing(Page::key);
      if(position.spellSort==2)order=java.util.Comparator.comparing((Page p)->p.spell.rank()).thenComparing(order);
      if(position.spellSort==3)order=java.util.Comparator.comparingInt((Page p)->LibrumCatalog.COLORS.indexOf(p.spell.spell().color)).thenComparing(order);
    }
    pages=choices.stream().filter(p->p.search().toLowerCase(java.util.Locale.ROOT).contains(detailQuery.toLowerCase(java.util.Locale.ROOT)))
        .sorted((section==Section.SPELLS?position.spellSort==1:descending)?order.reversed():order).toList();
    detailPage=0;selectedItem=pages.isEmpty()?null:pages.get(0);
  }

  private int lastSpread() { return LibrumCatalog.lastPage(materials.size(), 2*layout.rows()); }
  private int lastDetailsPage() { return LibrumCatalog.lastPage(pages.size(), layout.rows()); }
  private boolean canTurn(boolean next) {
    int current = detail ? detailPage : spread;
    return next ? current < (detail ? lastDetailsPage() : lastSpread()) : current > 0;
  }

  @Override public boolean isPauseScreen() { return false; }
  @Override public void removed() {
    remember();guide.cancel();
    if (lecternOpening != null && minecraft.getConnection() != null
        && minecraft.getConnection().getConnection().isConnected())
      LuminaNetwork.closeLectern(lecternOpening, takeBook);
    super.removed();
  }
  @Override public void tick() {
    if(!minecraft.isWindowActive())guide.cancel();
    if(search!=null)search.tick();
  }

  @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
    renderBackground(g);
    tooltip = null;
    int mx = (int)(mouseX/layout.scale()), my = (int)(mouseY/layout.scale()-10);
    g.pose().pushPose();
    g.pose().scale(layout.scale(), layout.scale(), 1);
    g.pose().translate(0,10,0);
    var art = new LibrumArt(font, g);
    art.book(layout);
    if(guide.modal()||guide.captured())header(g,art,-1,-1,partialTick);
    else header(g,art,mx,my,partialTick);
    if(section==Section.GUIDE)guide.draw(g,art,font,mx,my);
    else if (detail) drawDetails(g,art,mx,my);
    else drawCatalog(g,art,mx,my);
    if(guide.modal()||guide.captured())footer(art,-1,-1);
    else footer(art,mx,my);
    if(guide.modal()){
      guide.popup(g,art,font,mx,my);
      g.pose().popPose();
      guide.ingredientHint(g,font,mouseX,mouseY);
      return;
    }
    g.pose().popPose();
    if(section==Section.GUIDE)guide.hint(g,font,mouseX,mouseY);
    if (tooltip != null) g.renderTooltip(font, tooltip, mouseX, mouseY);
  }

  private void header(GuiGraphics g, LibrumArt art, int mx, int my, float tick) {
    art.item(book,59,42,44);
    art.text(label(section.id).copy().withStyle(ChatFormatting.BOLD),89,41,layout.pageWidth()-58,2.8f,INK,false);
    for(int i=0;i<RIBBONS.size();i++){
      var tab=RIBBONS.get(i);
      var ribbon=layout.ribbon(i);
      boolean hover=ribbon.contains(mx,my),active=tab==section;
      art.fill(ribbon,0xff381c17);
      g.fill(ribbon.x(),ribbon.y()+2,ribbon.right()-2,ribbon.bottom()-2,tab.visible()?tab.color:tab.muted);
      if(!tab.visible()){
        if(hover)tooltip=Component.translatable("luminancy.guide.locked."+tab.id)
            .withStyle(style->style.withItalic(true).withColor(0xb89bcc));
        continue;
      }
      if(active||hover)g.fill(ribbon.x(),ribbon.y()+2,ribbon.right()-2,ribbon.bottom()-2,0x45ffffbb);
      g.fill(ribbon.x()+5,ribbon.y()+2,ribbon.x()+8,ribbon.bottom()-2,active?GOLD:0x44ffeebb);
      if(tab==Section.GUIDE)LibrumGuide.bookIcon(g,ribbon.cx()+3,ribbon.cy());
      else art.item(bookmarks.get(tab),ribbon.cx()+3,ribbon.cy(),30);
      if(hover)tooltip=label(tab.id);
    }
    if(section==Section.GUIDE)return;
    Rect field = layout.search(detail);
    art.fill(field, search.isFocused() ? 0xffd79626 : 0xff8c8072);
    g.fill(field.x()+2,field.y()+2,field.right()-2,field.bottom()-2,0xff211c20);
    g.fillGradient(field.x()+3,field.y()+4,field.right()-3,field.bottom()-3,0xff363434,0xff494749);
    int x = field.x()+16, y = field.cy()-2;
    int c = 0xffc8c4be;
    g.fill(x-4,y-6,x+4,y-5,c);
    g.fill(x-4,y+5,x+4,y+6,c);
    g.fill(x-6,y-4,x-5,y+4,c);
    g.fill(x+5,y-4,x+6,y+4,c);
    for (int dx : new int[]{-5,4}) for (int dy : new int[]{-5,4}) g.fill(x+dx,y+dy,x+dx+1,y+dy+1,c);
    for (int i=4;i<10;i++) g.fill(x+i,y+i,x+i+2,y+i+2,c);
    g.pose().pushPose();
    g.pose().translate(art.snap(field.x()+31), art.snap(field.cy()-4*searchScale()), 0);
    g.pose().scale(searchScale(),searchScale(),1);
    search.render(g,0,0,tick);
    g.pose().popPose();
    Rect filter = layout.filter(detail);
    art.button(filter,NEUTRAL,filter.contains(mx,my));
    art.text(label(section==Section.SPELLS?switch(position.spellSort){case 1->"descending";case 2->"sort_rank";case 3->"sort_spectra";default->"ascending";}:descending?"descending":"ascending"),filter.cx(),filter.cy(),filter.w()-12,1.6f,INK,true);
  }

  private void drawCatalog(GuiGraphics g, LibrumArt art, int mx, int my) {
    var visible = LibrumCatalog.page(materials,spread,2*layout.rows());
    for (int page=0; page<2; page++) {
      art.text(label("material").copy().withStyle(ChatFormatting.BOLD),layout.pageX(page)+7,80,
          layout.pageWidth()-7*layout.columnWidth()-10,1.8f,INK,false);
      for (int i=0; i<LibrumCatalog.COLORS.size(); i++) {
        var channel = LibrumCatalog.COLORS.get(i);
        Rect header = layout.gem(page,i);
        if (color == channel || header.contains(mx,my)) art.fill(header,GOLD);
        if (color == channel) g.fill(header.x(),header.bottom()-3,header.right(),header.bottom(),0xff633308);
        art.gem(header.cx(),header.cy(),Math.min(18,header.w()-3),channel.rgb);
        if (header.contains(mx,my)) tooltip = channel.spectrumName();
      }
      for (int index=0; index<layout.rows(); index++) {
        Rect r = layout.row(false,page,index);
        int position = page*layout.rows()+index;
        if (position < visible.size()) drawMaterial(art,visible.get(position),page,r,mx,my);
        g.fill(r.x(),r.y(),r.right(),r.y()+1,RULE);
      }
    }
    if (visible.isEmpty()) empty(art,catalog.isEmpty());
  }

  private void drawMaterial(LibrumArt art, Material entry, int page, Rect row, int mx, int my) {
    var data = entry.discovery();
    if (row.contains(mx,my) || data.key().equals(selectedKey)) art.fill(row,GOLD);
    int space = layout.gem(page,0).x()-row.x()-39;
    String name = entry.name();
    int maxWidth = (int)(space/art.textScale(1.6f));
    boolean shortened = font.width(name)>maxWidth;
    if (shortened) name = font.plainSubstrByWidth(name,maxWidth-font.width("..."))+"...";
    if (row.contains(mx,my)) {
      if (shortened) tooltip = Component.literal(entry.name());
      else if (data.mask()==0) tooltip = Component.translatable("luminancy.oculus.empty");
    }
    art.item(entry.stack(),row.x()+18,row.cy(),Math.min(25,row.h()-2));
    art.text(Component.literal(name),row.x()+36,row.cy(),space,1.6f,INK,false);
    for (int i=0;i<LibrumCatalog.COLORS.size();i++) {
      var channel = LibrumCatalog.COLORS.get(i);
      if (!data.has(channel)) continue;
      Rect col = layout.gem(page,i);
      int rgb = channel.rgb;
      int ink = net.minecraft.util.FastColor.ARGB32.multiply(0xff000000 | rgb, 0xffaa84a8);
      art.text(Component.literal(data.cell(channel)),col.cx(),row.cy(),col.w()-3,1.65f,ink,true);
    }
  }

  private void drawDetails(GuiGraphics g,LibrumArt art,int mx,int my){
    if(pages.isEmpty()){
      art.text(label(section==Section.ALCHEMY&&detailQuery.isBlank()?"no_alchemy":"no_results"),layout.pageX(0)+8,103,layout.pageWidth()-12,1.6f,INK,false);return;
    }
    for(int i=0;i<layout.rows();i++){
      int index=detailPage*layout.rows()+i;if(index>=pages.size())break;
      var page=pages.get(index);var rect=layout.row(true,0,i);
      if(selectedItem==page||rect.contains(mx,my))art.fill(rect,GOLD);
      art.item(page.icon,rect.x()+16,rect.cy(),Math.min(25,rect.h()-1));
      art.text(page.title,rect.x()+35,rect.cy(),rect.w()-39,1.7f,INK,false);
      g.fill(rect.x(),rect.bottom()-1,rect.right(),rect.bottom(),RULE);
    }
    int x=layout.pageX(1)+9,w=layout.pageWidth()-18;
    art.text(selectedItem.title.copy().withStyle(ChatFormatting.BOLD),x,83,w,2.1f,INK,false);
    if(selectedItem.reaction!=null){
      var row=selectedItem.reaction;
      var color=Optics.Color.stored(row.getString("Color"));
      int step=Math.min(51,(layout.footerY()-129)/6);
      var stacks=List.of(selectedItem.icon,TransmutationCrystal.of(color),material(row,"Result"));
      for(int i=0;i<3;i++){
        int y=113+step*i;
        var stack=stacks.get(i);
        art.item(stack,x+19,y,Math.min(35,step-3));
        var line=i==1?stack.getHoverName():Component.literal(row.getInt(i==0?"Input":"Output")+" × ").append(stack.getHoverName());
        art.text(line,x+43,y,w-45,1.55f,INK,false);
        if(Math.abs(mx-x-19)<18&&Math.abs(my-y)<step/2)tooltip=stack.getHoverName();
      }
      int y=113+step*3;
      g.fill(x,y-step/2,x+w,y-step/2+1,RULE);
      art.text(label("rank").copy().append(" ").append(Rank.valueOf(row.getString("Rank")).label()),x,y,w,1.65f,INK,false);
      art.text(label("alchemy_fuel",row.getInt("Fluid")),x,y+step,w,1.55f,INK,false);
      art.text(label("alchemy_wear",row.getInt("Wear")),x,y+2*step,w,1.55f,INK,false);
      return;
    }
    if(selectedItem.imbuement!=null){
      var hint=selectedItem.imbuement.draw(g,art,font,x,w,layout.footerY(),mx,my);
      if(hint!=null)tooltip=hint;
      return;
    }
    var rows=new java.util.ArrayList<String>();
    for(var component:selectedItem.lines){
      String left=component.getString();
      while(!left.isBlank()){
        String part=font.plainSubstrByWidth(left,(int)(w/art.textScale(1.6f)));
        if(part.length()<left.length()&&part.lastIndexOf(' ')>0)part=part.substring(0,part.lastIndexOf(' '));
        rows.add(part);left=left.substring(part.length()).stripLeading();
      }
    }
    int step=Math.min(26,(layout.footerY()-138)/Math.max(1,rows.size()));
    for(int i=0;i<rows.size();i++)art.text(Component.literal(rows.get(i)),x,114+i*step,w,1.6f,INK,false);
  }

  private void empty(LibrumArt art, boolean fresh) {
    art.text(label(fresh ? "empty" : "no_results"),layout.pageX(0)+12,121,layout.pageWidth()-24,1.55f,INK,false);
  }

  private void footer(LibrumArt art,int mx,int my){
    if(section!=Section.GUIDE)paging(art,mx,my);
    if(lecternOpening!=null){
      Rect take=layout.takeBook();
      art.button(take,NEUTRAL,take.contains(mx,my));
      art.text(Component.translatable("lectern.take_book"),take.cx(),take.cy(),take.w()-14,1.5f,INK,true);
    }
  }
  private void paging(LibrumArt art, int mx, int my) {
    for (int i=0;i<2;i++) {
      boolean next = i==1;
      Rect arrow = layout.arrow(detail,next);
      art.arrow(arrow,next,canTurn(next),arrow.contains(mx,my));
      if (canTurn(next) && arrow.contains(mx,my)) tooltip = label(next ? "next" : "previous");
      if (!detail) {
        int x = arrow.cx()+(next ? -24 : 24);
        art.text(Component.literal(Integer.toString(spread*2+1+i)),x,layout.footerY(),26,1.75f,INK,true);
        int center = layout.pageX(i)+layout.pageWidth()/2+(next ? -20 : 20);
        if (!next || lecternOpening == null)
          art.text(label("legend"),center,layout.footerY(),layout.pageWidth()-86,1.21f,INK,true);
      }
    }
    if (detail) art.text(Component.literal(Integer.toString(detailPage+1)),layout.pageX(0)+layout.pageWidth()/2,
        layout.footerY(),38,1.85f,INK,true);
  }

  private void press() {
    minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
        net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK,1.0f));
  }

  @Override public boolean mouseClicked(double mouseX, double mouseY, int button) {
    double x = mouseX/layout.scale(), y = mouseY/layout.scale()-10;
    if(guide.modal()||guide.captured())return guide.click(x,y,button);
    for(int i=0;i<RIBBONS.size();i++)if(layout.ribbon(i).contains(x,y)){
      var next=RIBBONS.get(i);
      if(button==0&&next!=section&&next.visible()){press();remember();open(next);}
      return true;
    }
    if(button==0&&lecternOpening!=null&&layout.takeBook().contains(x,y)){
      press();takeBook=true;onClose();return true;
    }
    if(section==Section.GUIDE)return guide.click(x,y,button);
    Rect field = layout.search(detail);
    search.setFocused(field.contains(x,y));
    if (search.isFocused()) {
      if (button == 1) search.setValue("");
      else search.mouseClicked(Math.max(0,(x-field.x()-31)/searchScale()),4,button);
      return true;
    }
    if (button != 0) return false;
    if(layout.filter(detail).contains(x,y)){
      press();
      if(section==Section.SPELLS){
        String selected=selectedItem==null?null:selectedItem.key();
        position.spellSort=(position.spellSort+1)%4;
        updateDetails();restoreDetails(selected,0);
        if(selectedItem!=null)detailPage=pages.indexOf(selectedItem)/layout.rows();
        return true;
      }
      descending=!descending;
      if(detail)updateDetails();else updateCatalog();return true;
    }
    for (int i=0;i<2;i++) {
      boolean next = i==1;
      if (layout.arrow(detail,next).contains(x,y) && canTurn(next)) {
        press();
        if (detail) detailPage += next ? 1 : -1;
        else spread += next ? 1 : -1;
        return true;
      }
    }
    if (detail) {
      for (int i=0;i<layout.rows();i++) {
        int index = detailPage*layout.rows()+i;
        if (index<pages.size() && layout.row(true,0,i).contains(x,y)) {
          press();
          selectedItem = pages.get(index);
          return true;
        }
      }
    } else {
      for (int page=0;page<2;page++) {
        for (int i=0;i<LibrumCatalog.COLORS.size();i++) {
          if (layout.gem(page,i).contains(x,y)) {
            press();
            var channel = LibrumCatalog.COLORS.get(i);
            color = color == channel ? null : channel;
            updateCatalog();
            return true;
          }
        }
        for (int i=0;i<layout.rows();i++) {
          int index = (2*spread+page)*layout.rows()+i;
          if (index<materials.size() && layout.row(false,page,i).contains(x,y)) {
            press();
            selectedKey = materials.get(index).discovery().key();
            return true;
          }
        }
      }
    }
    return false;
  }

  @Override public boolean mouseDragged(double x,double y,int button,double dx,double dy){
    if(guide.modal())return true;
    if(!guide.captured())return super.mouseDragged(x,y,button,dx,dy);
    if(button==0)guide.drag(x/layout.scale(),y/layout.scale()-10);
    return true;
  }
  @Override public boolean mouseReleased(double x,double y,int button){
    if(guide.modal())return true;
    if(!guide.captured())return super.mouseReleased(x,y,button);
    if(button==0)guide.release(x/layout.scale(),y/layout.scale()-10);
    return true;
  }
  @Override public boolean mouseScrolled(double x,double y,double amount){
    return section==Section.GUIDE?guide.scroll(x/layout.scale(),y/layout.scale()-10,amount):super.mouseScrolled(x,y,amount);
  }
  @Override public boolean keyPressed(int key, int scan, int modifiers) {
    if(guide.modal()){
      if(key==GLFW.GLFW_KEY_ESCAPE)guide.dismiss();
      return true;
    }
    if (key == GLFW.GLFW_KEY_ESCAPE) return super.keyPressed(key,scan,modifiers);
    if (search!=null && search.isFocused() && search.keyPressed(key,scan,modifiers)) return true;
    return super.keyPressed(key,scan,modifiers);
  }

  @Override public boolean charTyped(char value, int modifiers) {
    return guide.modal() || search!=null && search.isFocused() && search.charTyped(value, modifiers);
  }
}

package dev.luminancy.client;

import dev.luminancy.LibrumCatalog;
import dev.luminancy.LuminaNetwork;
import dev.luminancy.Luminancy;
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
  private List<ResearchPreview.Entry> examples = ResearchPreview.ITEMS;
  private ResearchPreview.Entry selectedItem = examples.get(0);
  private ResearchPreview.Category category = ResearchPreview.Category.ALL;
  private Optics.Color color;
  private String selectedKey;
  private String catalogQuery = "", researchQuery = "";
  private int spread, researchPage;
  private boolean descending, research, dropdown;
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
    catalog = discoveries.stream().map(Material::resolve).toList();
    updateCatalog();
  }

  @Override protected void init() {
    int oldRows = layout == null ? 0 : layout.rows();
    layout = LibrumLayout.fit(width, height, minecraft.getWindow().getHeight());
    if (oldRows > 0) {
      spread = Math.min(spread*oldRows/layout.rows(), lastSpread());
      researchPage = Math.min(researchPage*oldRows/layout.rows(), lastResearchPage());
    }
    dropdown = false;
    initSearch();
  }

  private float searchScale() {
    float pixels=layout.scale()*(float)minecraft.getWindow().getGuiScale();
    return Math.max(1,Math.round(SEARCH_SCALE*pixels))/pixels;
  }
  private void initSearch() {
    Rect field = layout.search(research);
    search = new EditBox(font, 0, 0, (int)((field.w()-37)/searchScale()), 12, label("search"));
    search.setBordered(false);
    search.setMaxLength(100);
    search.setTextColor(0xffffff);
    search.setHint(label("search").copy().withStyle(ChatFormatting.GRAY));
    search.setValue(research ? researchQuery : catalogQuery);
    search.setResponder(value -> {
      if (research) {
        researchQuery = value;
        updateResearch();
      } else {
        catalogQuery = value;
        updateCatalog();
      }
    });
  }

  private void updateCatalog() {
    materials = LibrumCatalog.browse(catalog, Material::name, Material::discovery, catalogQuery, color, descending);
    spread = 0;
  }

  private void updateResearch() {
    examples = ResearchPreview.matching(researchQuery, category);
    researchPage = 0;
    if (selectedItem == null || !examples.contains(selectedItem)) selectedItem = examples.isEmpty() ? null : examples.get(0);
  }

  private int lastSpread() { return LibrumCatalog.lastPage(materials.size(), 2*layout.rows()); }
  private int sampleRows() { return researchQuery.isBlank() && category == ResearchPreview.Category.ALL ? 12 : examples.size(); }
  private int lastResearchPage() { return LibrumCatalog.lastPage(sampleRows(), layout.rows()); }
  private boolean canTurn(boolean next) {
    int current = research ? researchPage : spread;
    return next ? current < (research ? lastResearchPage() : lastSpread()) : current > 0;
  }

  @Override public boolean isPauseScreen() { return false; }
  @Override public void removed() {
    if (lecternOpening != null && minecraft.getConnection() != null
        && minecraft.getConnection().getConnection().isConnected())
      LuminaNetwork.closeLectern(lecternOpening, takeBook);
    super.removed();
  }
  @Override public void tick() { search.tick(); }

  @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
    renderBackground(g);
    tooltip = null;
    int mx = (int)(mouseX/layout.scale()), my = (int)(mouseY/layout.scale());
    g.pose().pushPose();
    g.pose().scale(layout.scale(), layout.scale(), 1);
    var art = new LibrumArt(font, g);
    art.book(layout);
    header(g,art,mx,my,partialTick);
    if (research) drawResearch(g,art,mx,my);
    else drawCatalog(g,art,mx,my);
    footer(art,mx,my);
    if (dropdown) drawDropdown(g,art,mx,my);
    g.pose().popPose();
    if (!dropdown && tooltip != null) g.renderTooltip(font, tooltip, mouseX, mouseY);
  }

  private void header(GuiGraphics g, LibrumArt art, int mx, int my, float tick) {
    art.item(book,59,42,44);
    art.text(title.copy().withStyle(ChatFormatting.BOLD),89,41,layout.tab(false).x()-96,2.8f,INK,false);
    for (int i=0; i<2; i++) {
      boolean preview = i==1;
      Rect tab = layout.tab(preview);
      int accent = preview == research ? (preview ? 0xff9842de : 0xff24ae42) : NEUTRAL;
      art.button(tab,accent,tab.contains(mx,my));
      art.text(label(preview ? "research" : "catalog"),tab.cx(),tab.cy(),tab.w()-15,1.68f,INK,true);
    }
    Rect field = layout.search(research);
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
    Rect filter = layout.filter(research);
    art.button(filter,NEUTRAL,filter.contains(mx,my));
    Component caption = research ? category.label() : label(descending ? "descending" : "ascending");
    art.text(caption,filter.cx()-(research ? 6 : 0),filter.cy(),filter.w()-(research ? 28 : 12),1.6f,INK,true);
    if (research) for(int i=0;i<5;i++) g.fill(filter.right()-18+i,filter.cy()-2+i,filter.right()-8-i,filter.cy()-1+i,0xff241925);
  }

  private void drawDropdown(GuiGraphics g, LibrumArt art, int mx, int my) {
    g.pose().pushPose();
    g.pose().translate(0,0,350);
    for (var option : ResearchPreview.Category.values()) {
      Rect r = layout.option(option.ordinal());
      art.fill(r,0xff49253c);
      g.fill(r.x()+1,r.y()+1,r.right()-1,r.bottom()-1,r.contains(mx,my) || option == category ? GOLD : 0xfffbedd7);
      art.text(option.label(),r.cx(),r.cy(),r.w()-10,1.5f,INK,true);
    }
    g.pose().popPose();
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

  private void drawResearch(GuiGraphics g, LibrumArt art, int mx, int my) {
    int rows = layout.rows();
    for (int side=0;side<2;side++) art.fill(new Rect(layout.pageX(side),71,layout.pageWidth(),23),0x88f3cd81);
    art.text(label("items").copy().withStyle(ChatFormatting.BOLD),layout.pageX(0)+10,82,layout.pageWidth()-16,1.8f,INK,false);
    for (int i=0; i<rows; i++) {
      int index = researchPage*rows+i;
      if (index >= sampleRows()) break;
      Rect r = layout.row(true,0,i);
      if (index < examples.size()) {
        var entry = examples.get(index);
        if (entry == selectedItem || (!dropdown && r.contains(mx,my))) art.fill(r,GOLD);
        art.item(entry.icon().getDefaultInstance(),r.x()+30,r.cy(),Math.min(24,r.h()-2));
        art.text(entry.label(),r.x()+59,r.cy(),r.w()-65,1.65f,INK,false);
      } else {
        art.text(Component.literal("??????????"),r.x()+15,r.cy(),r.w()-20,1.78f,0x070707,false);
      }
      g.fill(r.x(),r.bottom()-1,r.right(),r.bottom(),RULE);
    }
    if (selectedItem == null) {
      empty(art,false);
      return;
    }
    int center = layout.pageX(1)+layout.pageWidth()/2;
    var title = selectedItem.label().copy().withStyle(ChatFormatting.BOLD);
    int size = Math.min(layout.pageWidth()-40,(int)(font.width(title)*1.85f));
    art.item(selectedItem.icon().getDefaultInstance(),center-size/2-6,82,23);
    art.text(title,center+15,82,size,1.85f,INK,true);
    for (int slot=0;slot<5;slot++){
      var rect=layout.card(slot);
      art.card(rect,selectedItem,slot);
      if(slot<selectedItem.readable().size() && rect.contains(mx,my))tooltip=label("order_cost");
    }
  }

  private void empty(LibrumArt art, boolean fresh) {
    art.text(label(fresh ? "empty" : "no_results"),layout.pageX(0)+12,121,layout.pageWidth()-24,1.55f,INK,false);
  }

  private void footer(LibrumArt art, int mx, int my) {
    for (int i=0;i<2;i++) {
      boolean next = i==1;
      Rect arrow = layout.arrow(research,next);
      art.arrow(arrow,next,canTurn(next),arrow.contains(mx,my));
      if (canTurn(next) && arrow.contains(mx,my)) tooltip = label(next ? "next" : "previous");
      if (!research) {
        int x = arrow.cx()+(next ? -24 : 24);
        art.text(Component.literal(Integer.toString(spread*2+1+i)),x,layout.footerY(),26,1.75f,INK,true);
        int center = layout.pageX(i)+layout.pageWidth()/2+(next ? -20 : 20);
        if (!next || lecternOpening == null)
          art.text(label("legend"),center,layout.footerY(),layout.pageWidth()-86,1.21f,INK,true);
      }
    }
    if (research) art.text(Component.literal(Integer.toString(researchPage+1)),layout.pageX(0)+layout.pageWidth()/2,
        layout.footerY(),38,1.85f,INK,true);
    if (lecternOpening != null) {
      Rect take = layout.takeBook();
      art.button(take,NEUTRAL,take.contains(mx,my));
      art.text(Component.translatable("lectern.take_book"),take.cx(),take.cy(),take.w()-14,1.5f,INK,true);
    }
  }

  private void press() {
    minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
        net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK,1.0f));
  }

  @Override public boolean mouseClicked(double mouseX, double mouseY, int button) {
    double x = mouseX/layout.scale(), y = mouseY/layout.scale();
    if (dropdown && button==0) {
      dropdown = false;
      for (var option : ResearchPreview.Category.values()) {
        if (layout.option(option.ordinal()).contains(x,y)) {
          press();
          category = option;
          updateResearch();
          return true;
        }
      }
      if (layout.filter(true).contains(x,y)) { press(); return true; }
    }
    Rect field = layout.search(research);
    search.setFocused(field.contains(x,y));
    if (search.isFocused()) {
      if (button == 1) search.setValue("");
      else search.mouseClicked(Math.max(0,(x-field.x()-31)/searchScale()),4,button);
      return true;
    }
    if (button != 0) return false;
    if (lecternOpening != null && layout.takeBook().contains(x,y)) {
      press();
      takeBook = true;
      onClose();
      return true;
    }
    if (layout.tab(!research).contains(x,y)) {
      press();
      research = !research;
      initSearch();
      return true;
    }
    if (layout.filter(research).contains(x,y)) {
      press();
      if (research) dropdown = true;
      else {
        descending = !descending;
        updateCatalog();
      }
      return true;
    }
    for (int i=0;i<2;i++) {
      boolean next = i==1;
      if (layout.arrow(research,next).contains(x,y) && canTurn(next)) {
        press();
        if (research) researchPage += next ? 1 : -1;
        else spread += next ? 1 : -1;
        return true;
      }
    }
    if (research) {
      for (int i=0;i<layout.rows();i++) {
        int index = researchPage*layout.rows()+i;
        if (index<examples.size() && layout.row(true,0,i).contains(x,y)) {
          press();
          selectedItem = examples.get(index);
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

  @Override public boolean keyPressed(int key, int scan, int modifiers) {
    if (key == GLFW.GLFW_KEY_ESCAPE) return super.keyPressed(key,scan,modifiers);
    if (search.isFocused() && search.keyPressed(key,scan,modifiers)) return true;
    return super.keyPressed(key,scan,modifiers);
  }

  @Override public boolean charTyped(char value, int modifiers) {
    return search.isFocused() && search.charTyped(value, modifiers);
  }
}

package dev.luminancy.client.jei;

import dev.luminancy.*;
import dev.luminancy.client.*;
import java.util.*;
import mezz.jei.api.*;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.forge.ForgeTypes;
import mezz.jei.api.ingredients.IIngredientRenderer;
import net.minecraftforge.fluids.FluidStack;
import net.minecraft.world.item.TooltipFlag;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.*;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.*;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.RecipesUpdatedEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Only instantiated by JEI. Common registration and machine screens have no JEI references. */
@JeiPlugin
public final class AthanorJei implements IModPlugin {
  private record FuelGauge(int capacity) implements IIngredientRenderer<FluidStack>{
    public int getWidth(){return 18;}
    public int getHeight(){return 54;}
    public void render(GuiGraphics g,FluidStack fluid){
      HearthPanel.gauge(g,0,0,getHeight(),fluid.getAmount(),capacity,null);
    }
    public List<Component> getTooltip(FluidStack fluid,TooltipFlag flag){
      return List.of(Component.translatable("luminancy.storage.fluid",fluid.getDisplayName(),fluid.getAmount(),capacity));
    }
  }

  private static final RecipeType<AthanorRecipe> TYPE =
      RecipeType.create(Luminancy.MOD_ID, "athanor", AthanorRecipe.class);
  private static final RecipeType<ArtisanRecipe> ARTISAN =
      RecipeType.create(Luminancy.MOD_ID,"artisan",ArtisanRecipe.class);
  private static final RecipeType<MagicRecipe> LEARNING=RecipeType.create(Luminancy.MOD_ID,"wand_learn",MagicRecipe.class);
  private List<MagicRecipe> learning=List.of();
  private List<ArtisanRecipe> artisan=List.of();
  private List<AthanorRecipe> loaded=List.of();
  private IJeiRuntime runtime;

  @Override public ResourceLocation getPluginUid() { return Luminancy.id("jei"); }

  @Override public void registerCategories(IRecipeCategoryRegistration registration) {
    var icon=registration.getJeiHelpers().getGuiHelper().createDrawableIngredient(
        VanillaTypes.ITEM_STACK,new ItemStack(Industry.ATHANOR.get()));
    var bench=registration.getJeiHelpers().getGuiHelper().createDrawableIngredient(
        VanillaTypes.ITEM_STACK,new ItemStack(Industry.ARTISAN.get()));
    var wandCrafter=registration.getJeiHelpers().getGuiHelper().createDrawableIngredient(
        VanillaTypes.ITEM_STACK,new ItemStack(Magic.BLOCKS.get(Magic.Kind.WAND_CRAFTER).get()));
    registration.addRecipeCategories(new Category(icon),new Bench(bench),new WandCrafter(wandCrafter));
  }

  @Override public void registerRecipes(IRecipeRegistration registration) {
    var level=Minecraft.getInstance().level;
    if(level==null) return;
    loaded=level.getRecipeManager().getAllRecipesFor(Industry.TYPE.get());
    registration.addRecipes(TYPE,loaded);
    artisan=level.getRecipeManager().getAllRecipesFor(Industry.ARTISAN_TYPE.get());
    registration.addRecipes(ARTISAN,artisan);
    learning=MagicRecipe.all(level,MagicRecipe.Kind.LEARN);
    registration.addRecipes(LEARNING,learning);
  }

  @Override public void onRuntimeAvailable(IJeiRuntime runtime) {
    this.runtime=runtime;
    MinecraftForge.EVENT_BUS.register(this);
  }

  @Override public void onRuntimeUnavailable() {
    MinecraftForge.EVENT_BUS.unregister(this);
    runtime=null;
    learning=List.of();
    artisan=List.of();
    loaded=List.of();
  }

  @SubscribeEvent public void recipesChanged(RecipesUpdatedEvent event) {
    if(runtime==null) return;
    var recipes=event.getRecipeManager().getAllRecipesFor(Industry.TYPE.get());
    var updated=event.getRecipeManager().getAllRecipesFor(Industry.ARTISAN_TYPE.get());
    if(!artisan.equals(updated)){
      runtime.getRecipeManager().hideRecipes(ARTISAN,artisan.stream().filter(r->!updated.contains(r)).toList());
      runtime.getRecipeManager().addRecipes(ARTISAN,updated.stream().filter(r->!artisan.contains(r)).toList());
      artisan=updated;
    }
    var next=event.getRecipeManager().getAllRecipesFor(Magic.TYPE.get()).stream().filter(r->r.kind()==MagicRecipe.Kind.LEARN).toList();
    if(!next.equals(learning)){
      runtime.getRecipeManager().hideRecipes(LEARNING,learning);
      runtime.getRecipeManager().addRecipes(LEARNING,next);learning=next;
    }
    if(loaded.equals(recipes)) return;
    var manager=runtime.getRecipeManager();
    manager.hideRecipes(TYPE,loaded.stream().filter(r -> !recipes.contains(r)).toList());
    manager.addRecipes(TYPE,recipes.stream().filter(r -> !loaded.contains(r)).toList());
    loaded=recipes;
  }

  @Override public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
    registration.addRecipeCatalyst(new ItemStack(Magic.BLOCKS.get(Magic.Kind.WAND_CRAFTER).get()),LEARNING);
    registration.addRecipeCatalyst(new ItemStack(Industry.ATHANOR.get()),TYPE);
    registration.addRecipeCatalyst(new ItemStack(Industry.ARTISAN.get()),ARTISAN,RecipeTypes.CRAFTING);
  }

  @Override public void registerRecipeTransferHandlers(IRecipeTransferRegistration registration) {
    // Neither the shared vial nor the result belongs to the player's 3x3 grid.
    registration.addRecipeTransferHandler(ArtisanMenu.class,Industry.ARTISAN_MENU.get(),RecipeTypes.CRAFTING,1,9,11,36);
    registration.addRecipeTransferHandler(new BenchTransfer());
  }

  // Browser identity is color-only. The transfer candidate set must still respect the exact ranked ingredient.
  private static final class BenchTransfer implements mezz.jei.api.recipe.transfer.IRecipeTransferInfo<ArtisanMenu,ArtisanRecipe>{
    public Class<ArtisanMenu> getContainerClass(){return ArtisanMenu.class;}
    public Optional<net.minecraft.world.inventory.MenuType<ArtisanMenu>> getMenuType(){return Optional.of(Industry.ARTISAN_MENU.get());}
    public RecipeType<ArtisanRecipe> getRecipeType(){return ARTISAN;}
    private boolean compatible(ArtisanRecipe r,net.minecraft.world.inventory.Slot slot){
      var s=slot.getItem();
      return !(s.getItem() instanceof WandParts.Crystal) || r.getIngredients().stream().anyMatch(i->i.test(s));
    }
    public boolean canHandle(ArtisanMenu m,ArtisanRecipe r){
      return getRecipeSlots(m,r).stream().allMatch(slot->compatible(r,slot));
    }
    public List<net.minecraft.world.inventory.Slot> getRecipeSlots(ArtisanMenu m,ArtisanRecipe r){return m.slots.subList(1,10);}
    public List<net.minecraft.world.inventory.Slot> getInventorySlots(ArtisanMenu m,ArtisanRecipe r){
      return m.slots.subList(11,47).stream().filter(slot->compatible(r,slot)).toList();
    }
  }

  @Override public void registerGuiHandlers(IGuiHandlerRegistration registration) {
    registration.addRecipeClickArea(ArtisanScreen.class,204,56,31,18,ARTISAN,RecipeTypes.CRAFTING);
    registration.addRecipeClickArea(AthanorScreen.class,HearthPanel.ARROW_X+86,HearthPanel.ARROW_Y+13,
        HearthPanel.ARROW_W,HearthPanel.ARROW_H,TYPE);
  }

  private record WandCrafter(IDrawable icon) implements IRecipeCategory<MagicRecipe>{
    public RecipeType<MagicRecipe> getRecipeType(){return LEARNING;}
    public Component getTitle(){return Magic.BLOCKS.get(Magic.Kind.WAND_CRAFTER).get().getName();}
    public int getWidth(){return 184;}
    public int getHeight(){return 119;}
    public IDrawable getIcon(){return icon;}
    public void setRecipe(IRecipeLayoutBuilder b,MagicRecipe r,IFocusGroup f){
      var wand=r.rank().apply(new ItemStack(Luminancy.LUMINANCE_WAND.get()));
      b.addSlot(RecipeIngredientRole.INPUT,11,27).setCustomRenderer(ForgeTypes.FLUID_STACK,new FuelGauge(Station.CAPACITY)).addFluidStack(Luminall.SOURCE.get(),r.fluid());
      b.addSlot(RecipeIngredientRole.INPUT,39,37).addItemStack(wand);
      int i=0;
      for(var e:r.items().entrySet()){
        b.addSlot(RecipeIngredientRole.INPUT,74+18*(i%3),28+18*(i/3)).addItemStack(new ItemStack(e.getKey(),e.getValue()));i++;
      }
      b.addSlot(RecipeIngredientRole.OUTPUT,149,37).addItemStack(r.output(wand));
      int x=39;
      for(var e:r.spectra().entrySet())for(int n=e.getValue();n>0;n-=100){
        var vial=new ItemStack(SpectraEquipment.VIAL.get());new SpectraContents(e.getKey(),Math.min(100,n)).set(vial);
        b.addSlot(RecipeIngredientRole.INPUT,x,73).addItemStack(vial);x+=18;
      }
    }
    public void draw(MagicRecipe r,IRecipeSlotsView slots,GuiGraphics g,double x,double y){
      var font=Minecraft.getInstance().font;
      Walnut.panel(g,0,0,getWidth(),getHeight());
      g.drawString(font,r.spell().title().copy().append(" · ").append(r.rank().label()),12,11,Walnut.GOLD);
      Walnut.inset(g,38,36,18,18);Walnut.inset(g,148,36,18,18);
      for(int i=0;i<6;i++)Walnut.inset(g,73+18*(i%3),27+18*(i/3),18,18);
      for(int i=0;i<7;i++)Walnut.inset(g,38+18*i,72,18,18);
      g.drawString(font,r.fluid()+" mB    "+r.ticks()/20f+"s",12,98,Walnut.TEXT);
    }
  }

  private record Bench(IDrawable icon) implements IRecipeCategory<ArtisanRecipe> {
    public RecipeType<ArtisanRecipe> getRecipeType(){return ARTISAN;}
    public Component getTitle(){return Industry.ARTISAN.get().getName();}
    public int getWidth(){return Walnut.WIDTH;}
    public int getHeight(){return 103;}
    public IDrawable getIcon(){return icon;}
    public void setRecipe(IRecipeLayoutBuilder builder,ArtisanRecipe r,IFocusGroup focuses){
      var ingredients=r.getIngredients();
      for(int i=0;i<9;i++){
        int column=i%3,row=i/3,index=row*r.width()+column;
        var slot=builder.addSlot(RecipeIngredientRole.INPUT,38+18*column,26+18*row);
        if(column<r.width() && index<ingredients.size() && !ingredients.get(index).isEmpty())
          slot.addIngredients(ingredients.get(index));
      }
      builder.addSlot(RecipeIngredientRole.CATALYST,11,25).setCustomRenderer(ForgeTypes.FLUID_STACK,new FuelGauge(ArtisanBench.CAPACITY))
          .addFluidStack(Luminall.SOURCE.get(),r.fluid());
      var vial=new ItemStack(SpectraEquipment.VIAL.get());
      new SpectraContents(r.color(),r.units()).set(vial);
      builder.addSlot(RecipeIngredientRole.CATALYST,103,44).addItemStack(vial);
      builder.addSlot(RecipeIngredientRole.OUTPUT,150,44).addItemStack(r.getResultItem(net.minecraft.core.RegistryAccess.EMPTY).copy());
    }
    public void draw(ArtisanRecipe r,IRecipeSlotsView slots,GuiGraphics g,double x,double y){
      var font=Minecraft.getInstance().font;
      Walnut.panel(g,0,0,getWidth(),getHeight());
      var result=r.getResultItem(net.minecraft.core.RegistryAccess.EMPTY);
      var title=getTitle();
      if(result.getItem() instanceof WandParts.Crystal)
        title=Component.translatable("luminancy.crystal.transition",Rank.of(r.getIngredients().get(0).getItems()[0]).label(),Rank.of(result).label());
      g.drawString(font,title,12,10,Walnut.TEXT);
      for(int i=0;i<9;i++)Walnut.inset(g,37+18*(i%3),25+18*(i/3),18,18);
      Walnut.inset(g,102,43,18,18); Walnut.inset(g,145,39,26,26);
      g.drawString(font,Component.translatable("luminancy.artisan.vial"),102,29,Walnut.GOLD);
      g.drawString(font,">",130,48,Walnut.GOLD);
      g.drawString(font,r.fluid()+" mB",12,84,Walnut.TEXT);
      g.drawString(font,Component.translatable("luminancy.athanor.cost",r.units(),r.color().spectrumName()),75,84,Walnut.TEXT);
    }
  }

  private record Category(IDrawable icon) implements IRecipeCategory<AthanorRecipe> {
    @Override public RecipeType<AthanorRecipe> getRecipeType() { return TYPE; }
    @Override public Component getTitle() { return Industry.ATHANOR.get().getName(); }
    @Override public int getWidth() { return Walnut.WIDTH; }
    @Override public int getHeight() { return 103; }
    @Override public IDrawable getIcon() { return icon; }

    @Override public void setRecipe(IRecipeLayoutBuilder builder,AthanorRecipe recipe,IFocusGroup focuses) {
      // Group repeated material requirements from data packs, keeping alternatives together.
      var groups=new LinkedHashMap<String,AthanorRecipe.Cost>();
      for(var cost:recipe.materials()) {
        groups.merge(cost.item().toJson().toString(),cost,
            (a,b) -> new AthanorRecipe.Cost(a.item(),a.count()+b.count()));
      }
      var costs=new ArrayList<>(groups.values());
      for(int i=0;i<Math.min(6,costs.size());i++) {
        var stacks=new ArrayList<ItemStack>();
        for(int j=i;j<costs.size();j+=6) {
          var cost=costs.get(j);
          for(var item:cost.item().getItems()) stacks.add(item.copyWithCount(cost.count()));
        }
        builder.addSlot(RecipeIngredientRole.INPUT,AthanorMenu.slotX(i),AthanorMenu.slotY(i)).addItemStacks(stacks);
      }
      builder.addSlot(RecipeIngredientRole.INPUT,HearthPanel.FLUID,25)
          .setCustomRenderer(ForgeTypes.FLUID_STACK,new FuelGauge(Athanor.MB)).addFluidStack(Luminall.SOURCE.get(),recipe.luminall());
      builder.addSlot(RecipeIngredientRole.OUTPUT,AthanorMenu.slotX(6),AthanorMenu.slotY(6))
          .addItemStack(recipe.getResultItem(net.minecraft.core.RegistryAccess.EMPTY).copy());
    }

    @Override public void draw(AthanorRecipe r,IRecipeSlotsView slots,GuiGraphics g,double x,double y) {
      var mc=Minecraft.getInstance();
      Walnut.panel(g,0,0,getWidth(),getHeight());
      for(int i=0;i<7;i++) {
        int pad=i==6 ? 5 : 1;
        Walnut.inset(g,AthanorMenu.slotX(i)-pad,AthanorMenu.slotY(i)-pad,16+2*pad,16+2*pad);
      }
      HearthPanel.gauge(g,HearthPanel.SPECTRA,r.spectra(),r.spectra(),r.color());
      HearthPanel.progress(g,(int)(mc.level.getGameTime()%r.duration()),r.duration(),r.color());
      var duration=java.math.BigDecimal.valueOf(r.duration()*5L,2).stripTrailingZeros().toPlainString();
      g.drawString(mc.font,getTitle(),12,10,Walnut.TEXT);
      var time=Component.translatable("luminancy.athanor.duration",duration);
      g.drawString(mc.font,time,getWidth()-12-mc.font.width(time),10,Walnut.GOLD);
      g.drawString(mc.font,r.luminall()+" mB",12,84,Walnut.TEXT);
      g.drawString(mc.font,Component.translatable("luminancy.athanor.cost",r.spectra(),r.color().spectrumName()),
          75,84,Walnut.TEXT);
    }
  }
}

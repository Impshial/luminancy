package dev.luminancy.client.jei;

import dev.luminancy.*;
import dev.luminancy.client.*;
import java.util.*;
import mezz.jei.api.*;
import mezz.jei.api.constants.VanillaTypes;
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
  private static final RecipeType<AthanorRecipe> TYPE =
      RecipeType.create(Luminancy.MOD_ID, "athanor", AthanorRecipe.class);
  private List<AthanorRecipe> loaded=List.of();
  private IJeiRuntime runtime;

  @Override public ResourceLocation getPluginUid() { return Luminancy.id("jei"); }

  @Override public void registerCategories(IRecipeCategoryRegistration registration) {
    var icon=registration.getJeiHelpers().getGuiHelper().createDrawableIngredient(
        VanillaTypes.ITEM_STACK,new ItemStack(Industry.ATHANOR.get()));
    registration.addRecipeCategories(new Category(icon));
  }

  @Override public void registerRecipes(IRecipeRegistration registration) {
    var level=Minecraft.getInstance().level;
    if(level==null) return;
    loaded=level.getRecipeManager().getAllRecipesFor(Industry.TYPE.get());
    registration.addRecipes(TYPE,loaded);
  }

  @Override public void onRuntimeAvailable(IJeiRuntime runtime) {
    this.runtime=runtime;
    MinecraftForge.EVENT_BUS.register(this);
  }

  @Override public void onRuntimeUnavailable() {
    MinecraftForge.EVENT_BUS.unregister(this);
    runtime=null;
    loaded=List.of();
  }

  @SubscribeEvent public void recipesChanged(RecipesUpdatedEvent event) {
    if(runtime==null) return;
    var recipes=event.getRecipeManager().getAllRecipesFor(Industry.TYPE.get());
    if(loaded.equals(recipes)) return;
    var manager=runtime.getRecipeManager();
    manager.hideRecipes(TYPE,loaded.stream().filter(r -> !recipes.contains(r)).toList());
    manager.addRecipes(TYPE,recipes.stream().filter(r -> !loaded.contains(r)).toList());
    loaded=recipes;
  }

  @Override public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
    registration.addRecipeCatalyst(new ItemStack(Industry.ATHANOR.get()),TYPE);
  }

  @Override public void registerGuiHandlers(IGuiHandlerRegistration registration) {
    registration.addRecipeClickArea(AthanorScreen.class,HearthPanel.ARROW_X,HearthPanel.ARROW_Y,
        HearthPanel.ARROW_W,HearthPanel.ARROW_H,TYPE);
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
      builder.addSlot(RecipeIngredientRole.INPUT,HearthPanel.FLUID+1,26)
          .setFluidRenderer(recipe.luminall(),false,16,52).addFluidStack(Luminall.SOURCE.get(),recipe.luminall());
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
      Walnut.inset(g,HearthPanel.FLUID,25,18,54);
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

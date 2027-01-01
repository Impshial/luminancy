package dev.luminancy.client;

import dev.luminancy.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.*;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID,value=Dist.CLIENT)
public final class MagicClient {
  static CompoundTag notes=new CompoundTag();
  @Mod.EventBusSubscriber(modid=Luminancy.MOD_ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
  public static final class Setup {
    @SubscribeEvent public static void stationScreens(FMLClientSetupEvent e){
      e.enqueueWork(()->MenuScreens.<StationMenu,net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<StationMenu>>register(Magic.MENU.get(),(menu,inv,title)->menu.kind==Magic.Kind.WAND_CRAFTER
          ?new WandScreen(menu,inv,title):new StationScreen(menu,inv,title)));
    }
    @SubscribeEvent public static void stationRenderers(EntityRenderersEvent.RegisterRenderers e){
      e.registerBlockEntityRenderer(MageLight.TYPE.get(),ctx->new MageLightRenderer());
      e.registerBlockEntityRenderer(Magic.ENTITY.get(),ctx->new StationRenderer());
    }
  }
  @SubscribeEvent public static void guildKey(TickEvent.ClientTickEvent e){
    if(e.phase!=TickEvent.Phase.END)return;
    var mc=Minecraft.getInstance();
    while(LuminancyKeys.GUILD.consumeClick())if(mc.player!=null&&mc.screen==null)LuminaNetwork.guild("open","");
  }
  @SubscribeEvent public static void inventoryShortcut(ScreenEvent.Init.Post e){
    if(e.getScreen() instanceof InventoryScreen screen)
      e.addListener(new Walnut.Control(5,5,45,16,text("guild"),b->LuminaNetwork.guild("open","")));
  }
  static Component text(String key,Object... args){return Component.translatable("luminancy.magic."+key,args);}
  @SubscribeEvent public static void recipes(net.minecraftforge.client.event.RecipesUpdatedEvent e){
    MagicRecipe.invalidate(e.getRecipeManager());
  }
  public static void receive(String kind,CompoundTag data){
    if(kind.equals("soul_fx")){SoulTransfer.receive(data);return;}
    if(kind.equals("spell_fx")){SpellVisuals.receive(data);return;}
    if(kind.equals("spell_cooldowns")){LuminaHud.syncCooldowns(data);return;}
    if(PowerDisplay.receive(kind,data))return;
    if(kind.equals("placed")){PlacedClient.sync(data);return;}
    var mc=Minecraft.getInstance();
    if(kind.equals("guide")){
      LibrumClient.progress(data);
    }else if(kind.equals("notes")){
      Spell.clientAccess(data.getCompound("LEARN").getAllKeys());
      notes=data;
      if(mc.screen instanceof LibrumScreen screen)screen.refreshNotes();
    }else if(kind.equals("alchemy_notes")){
      if(!notes.contains("ALCHEMY"))notes.put("ALCHEMY",new CompoundTag());
      notes.getCompound("ALCHEMY").merge(data.getCompound("Entries"));
      if(data.getBoolean("Last")&&mc.screen instanceof LibrumScreen screen)screen.refreshNotes();
    }else if(kind.equals("discovery")){
      if(mc.screen instanceof LibrumScreen screen){
        var values=new java.util.EnumMap<Optics.Color,Integer>(Optics.Color.class);
        for(var color:LibrumCatalog.COLORS)if(data.contains(color.id()))values.put(color,data.getInt(color.id()));
        screen.discovered(new LibrumCatalog.Discovery(data.getString("Key"),data.getInt("Mask"),values));
      }
    }
    else if(kind.equals("guild")){
      if(mc.screen instanceof Guild guild){guild.data=data;guild.rebuild();}
      else if(data.getBoolean("Open"))mc.setScreen(new Guild(data));
    }else if(mc.player!=null&&mc.player.containerMenu instanceof StationMenu menu)menu.receive(kind,data);
  }
  private static final class Guild extends Screen {
    CompoundTag data;
    EditBox input;
    int scroll;
    Guild(CompoundTag tag){super(text("guild"));data=tag;}
    void rebuild(){scroll=0;rebuildWidgets();}
    boolean member(){return !data.getString("Guild").isBlank();}
    void control(int x,int y,String action){
      addRenderableWidget(new Walnut.Control(x,y,78,18,text(action),b->LuminaNetwork.guild(action,
          switch(action){case "invite","create"->input.getValue().strip();default->data.getString("Invite");})));
    }
    @Override protected void init(){
      int x=width/2-115,y=height/2-83;
      input=addRenderableWidget(new EditBox(font,x+13,y+37,119,16,text(member()?"player":"name")));
      setInitialFocus(input);
      input.setMaxLength(member()?16:24);input.setHint(text(member()?"player":"name"));
      control(x+140,y+36,member()?"invite":"create");
      if(member())control(x+140,y+135,"leave");
      else if(!data.getString("Invite").isBlank()){control(x+13,y+101,"accept");control(x+98,y+101,"decline");}
      addRenderableWidget(new Walnut.Control(x+12,y+135,78,18,Component.translatable("gui.done"),b->onClose()));
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
      // Keep the field focused. The printable space arrives in charTyped, as with other letters.
      if(input.isFocused()&&key==org.lwjgl.glfw.GLFW.GLFW_KEY_SPACE)return true;
      return super.keyPressed(key,scan,mods);
    }
    @Override public boolean mouseScrolled(double mx,double my,double n){
      scroll=Math.max(0,Math.min(data.getList("Members",Tag.TAG_STRING).size()-6,scroll-(int)Math.signum(n)));return true;
    }
    @Override public void render(GuiGraphics g,int mx,int my,float pt){
      renderBackground(g);int x=width/2-115,y=height/2-83;
      Walnut.panel(g,x,y,230,166);Walnut.rule(g,x+10,y+27,210);
      g.drawCenteredString(font,member()?title.copy().append("  "+data.getString("Guild")):title,width/2,y+12,Walnut.GOLD);
      if(member()){
        var members=data.getList("Members",Tag.TAG_STRING);
        for(int i=0;i<6&&i+scroll<members.size();i++)g.drawString(font,members.getString(i+scroll),x+13,y+63+i*11,Walnut.TEXT);
        if(members.size()>6)g.drawString(font,""+(scroll+1)+" / "+members.size(),x+158,y+64,Walnut.GOLD);
      }else if(!data.getString("Invite").isBlank())
        g.drawString(font,text("from",data.getString("From")),x+13,y+78,Walnut.TEXT);
      super.render(g,mx,my,pt);
    }
    @Override public boolean isPauseScreen(){return false;}
  }
}

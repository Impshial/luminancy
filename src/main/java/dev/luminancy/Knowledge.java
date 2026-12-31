package dev.luminancy;

import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.network.chat.Component;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Overworld storage lets loaded machines work for offline players in any dimension. */
@Mod.EventBusSubscriber(modid=Luminancy.MOD_ID)
public final class Knowledge extends SavedData {
  private final CompoundTag data;
  private final Set<UUID> guideDirty=new HashSet<>();
  // Personal history never enters the Guild's scans/notes union or a book stack.
  CompoundTag history(UUID id){return section(person(id),"Guide");}
  void mark(UUID id,String key){
    var history=history(id);
    if(!history.getBoolean(key)){
      history.putBoolean(key,true);
      setDirty();
      guideDirty.add(id);
    }
  }
  void syncGuide(ServerPlayer p,boolean force){
    UUID id=p.getUUID();
    if(!guideDirty.remove(id)&&!force)return;
    if(!data.hasUUID("GuideWorld")){data.putUUID("GuideWorld",UUID.randomUUID());setDirty();}
    var flags=history(id).copy();
    var scans=records(id);
    if(!scans.isEmpty())flags.putBoolean("discovery",true);
    if(scans.getAllKeys().stream().anyMatch(key->scans.getCompound(key).getBoolean("Analyzed")))
      flags.putBoolean("analysis",true);
    if(!notes(id).getCompound("LEARN").isEmpty())flags.putBoolean("learn",true);
    if(!notes(id).getCompound("ALCHEMY").isEmpty())flags.putBoolean("brew",true);
    var packet=new CompoundTag();
    packet.putUUID("World",data.getUUID("GuideWorld"));
    packet.put("Done",flags);
    LuminaNetwork.update(p,"guide",packet);
  }
  private final Map<UUID,List<String>> pending=new HashMap<>();
  private final Map<String,Long> claimed=new HashMap<>();
  private final MinecraftServer server;
  private long serial;
  private boolean loading;
  private Knowledge(MinecraftServer server,CompoundTag data){
    this.server=server;this.data=data;serial=data.getLong("Serial");
  }
  static Knowledge get(MinecraftServer server){
    return server.overworld().getDataStorage().computeIfAbsent(n->new Knowledge(server,n),
        ()->new Knowledge(server,new CompoundTag()),"luminancy_knowledge");
  }
  @Override public CompoundTag save(CompoundTag tag){
    data.putLong("Serial",serial);
    return tag.merge(data);
  }
  static CompoundTag section(CompoundTag tag,String key){
    if(!tag.contains(key,Tag.TAG_COMPOUND))tag.put(key,new CompoundTag());
    return tag.getCompound(key);
  }
  private CompoundTag people(){return section(data,"Players");}
  private CompoundTag groups(){return section(data,"Guilds");}
  private CompoundTag person(UUID id){return section(people(),id.toString());}
  private String group(UUID id){return person(id).getString("Guild");}
  CompoundTag records(UUID id){return section(person(id),"Scans");}
  CompoundTag records(ServerPlayer p){
    var id=p.getUUID();var who=person(id);
    if(!who.getBoolean("Imported")){
      who.putBoolean("Imported",true);
      var legacy=Librum.legacy(p);loading=true;
      // The old compound has no insertion order. Use a stable fallback for that backlog only.
      for(var row:LibrumCatalog.read(legacy).stream().sorted(Comparator.comparing(LibrumCatalog.Discovery::key)).toList()){
        var entry=legacy.getCompound(row.key()).copy();
        entry.putLong("Order",++serial);
        add(id,row.key(),entry);
      }
      loading=false;setDirty();
    }
    return records(id);
  }
  @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent e){
    if(e.getEntity() instanceof ServerPlayer p){
      var k=get(p.server);
      var prior=k.people().contains(p.getUUID().toString());
      if(prior&&!k.person(p.getUUID()).contains("Guide"))k.history(p.getUUID()).putBoolean("legacy",true);
      k.person(p.getUUID()).putString("Name",p.getGameProfile().getName());k.setDirty();
      k.records(p);
      // Upgrade existing guilds too, including members who are currently offline.
      k.merge(k.members(p.getUUID()));
      k.notes(p);
      GuideProgress.join(p,k);
      if(!k.person(p.getUUID()).getString("Invitation").isEmpty())k.notifyInvite(p);
    }
  }
  Set<UUID> members(UUID id){
    var group=group(id);
    if(group.isEmpty())return Set.of(id);
    var ids=new TreeSet<UUID>();
    for(String key:people().getAllKeys())if(people().getCompound(key).getString("Guild").equals(group))ids.add(UUID.fromString(key));
    return ids;
  }
  private void changed(UUID id,String key){
    pending.remove(id);guideDirty.add(id);setDirty();
    var p=server.getPlayerList().getPlayer(id);
    if(p!=null && !loading){
      OculusScan.changed(p);
      var entry=LibrumCatalog.row(records(id),key);
      var tag=new CompoundTag();tag.putString("Key",key);tag.putInt("Mask",entry.mask());
      entry.verified().forEach((color,n)->tag.putInt(color.id(),n));
      LuminaNetwork.update(p,"discovery",tag);
    }
  }
  private void add(UUID id,String key,CompoundTag entry){
    var scans=records(id);
    var old=scans.getCompound(key);
    if(scans.contains(key) && better(old,entry)==old)return;
    var copy=entry.copy();
    if(old.contains("Order"))copy.putLong("Order",old.getLong("Order"));
    scans.put(key,copy);
    if(copy.getBoolean("Analyzed"))section(person(id),"Work").remove(key);
    changed(id,key);
  }
  int discover(ServerPlayer p,String key,Map<Optics.Color,Integer> profile){
    var scans=records(p);
    if(!scans.contains(key)){
      Librum.discover(scans,key,profile);
      var entry=scans.getCompound(key);
      entry.putLong("Order",++serial);
      for(var id:members(p.getUUID())){
        if(id.equals(p.getUUID()))changed(id,key);else add(id,key,entry);
      }
    }
    return Librum.recall(scans,key);
  }
  List<String> queue(UUID id){
    return pending.computeIfAbsent(id,k->{
      var scans=records(id);
      return scans.getAllKeys().stream().filter(s->!scans.getCompound(s).getBoolean("Analyzed"))
          .sorted(Comparator.comparingLong(s->scans.getCompound(s).getLong("Order"))).toList();
    });
  }
  // One tick per material per guild, independent of loaded machine count. No leases on unloaded chunks.
  CompoundTag job(UUID id,String key){
    if(!records(id).contains(key) || records(id).getCompound(key).getBoolean("Analyzed"))return null;
    String g=group(id);
    String claim=(g.isEmpty()?id.toString():g)+"/"+key;
    long tick=server.overworld().getGameTime();
    if(Objects.equals(claimed.put(claim,tick),tick))return null;
    if(claimed.size()>512)claimed.values().removeIf(t->t!=tick);
    // A guild shares the most advanced paid job. Private jobs stay with their original owner on leave.
    CompoundTag job=section(section(person(id),"Work"),key);
    if(!g.isEmpty())for(var other:members(id)){
      var candidate=section(person(other),"Work").getCompound(key);
      if(candidate.getInt("Ticks")>job.getInt("Ticks"))job=candidate;
    }
    return job;
  }
  void release(UUID id,String key){
    String g=group(id);
    claimed.remove((g.isEmpty()?id.toString():g)+"/"+key);
  }
  void complete(UUID id,String key){
    var e=records(id).getCompound(key).copy();
    if(e.isEmpty()||e.getBoolean("Analyzed"))return;
    e.putBoolean("Analyzed",true);
    for(var member:members(id)){
      add(member,key,e);
      person(member).putString("Last",key);
    }
  }
  String last(UUID id){return person(id).getString("Last");}
  private static CompoundTag better(CompoundTag a,CompoundTag b){
    if(a.getBoolean("Analyzed")!=b.getBoolean("Analyzed"))return a.getBoolean("Analyzed")?a:b;
    return a.getCompound("Spectra").size()>=b.getCompound("Spectra").size()?a:b;
  }
  private CompoundTag notes(UUID id){return section(person(id),"Notes");}
  boolean discovered(UUID id,String key){return notes(id).getCompound("ALCHEMY").contains(key);}
  boolean knows(UUID id,MagicRecipe recipe){
    return learned(id).contains(recipe.spell().id);
  }
  Set<String> learned(UUID id){
    return Collections.unmodifiableSet(notes(id).getCompound("LEARN").getAllKeys());
  }
  @SubscribeEvent public static void reload(net.minecraftforge.event.OnDatapackSyncEvent event){
    var players=event.getPlayerList();
    MagicRecipe.invalidate(players.getServer().getRecipeManager());
    if(event.getPlayer()==null)for(var p:players.getPlayers()){
      get(p.server).notes(p);
      Spell.syncCooldowns(p);
    }
  }
  private void merge(Set<UUID> all){
    var union=new LinkedHashMap<String,CompoundTag>();
    var merged=new CompoundTag();
    for(var member:all){
      var scans=records(member);
      for(String key:scans.getAllKeys())union.merge(key,scans.getCompound(key),Knowledge::better);
      var book=notes(member);
      for(String kind:book.getAllKeys()){
        var rows=book.getCompound(kind);
        for(String key:rows.getAllKeys()){
          var note=rows.getCompound(key);
          String canonical=key;
          if(kind.equals("LEARN")){
            // Old Learn notes were keyed by recipe ID and contained the short path.
            var value=note.getString("Spell");
            var spell=Spell.byId(value.isEmpty()?key:value.toLowerCase(Locale.ROOT));
            if(spell==null&&value.isEmpty()&&key.startsWith("luminancy:magic/learn_"))
              spell=Spell.byId(key.substring("luminancy:magic/learn_".length()));
            if(spell==null)continue;
            canonical=spell.id;
            note=note.copy();note.putString("Spell",canonical);
          }
          var entries=section(merged,kind);
          if(!entries.contains(canonical)||entries.getCompound(canonical).size()<note.size())entries.put(canonical,note.copy());
        }
      }
    }
    for(var member:all){
      union.forEach((key,e)->add(member,key,e));
      if(!notes(member).equals(merged)){ person(member).put("Notes",merged.copy());notesChanged(member); }
    }
  }
  private void notesChanged(UUID id){
    setDirty();
    var player=server.getPlayerList().getPlayer(id);if(player!=null)notes(player);
  }
  void learn(UUID id,String kind,String key,CompoundTag recipe){
    learn(id,kind,Map.of(key,recipe));
  }
  void learn(UUID id,String kind,Map<String,CompoundTag> entries){
    for(var member:members(id)){
      var rows=section(notes(member),kind);
      entries.forEach((key,recipe)->{
        if(kind.equals("LEARN"))key=Spell.require(recipe.getString("Spell")).id;
        rows.put(key,recipe.copy());
      });
      if(kind.equals("ALCHEMY")){
        guideDirty.add(member);setDirty();
        var online=server.getPlayerList().getPlayer(member);
        if(online!=null)sendAlchemy(online,entries.keySet());
      }else notesChanged(member);
    }
  }
  // Guild knowledge is a permanent union copied to every member (including offline
  // members). While in a Guild, all such records remain available, even to its last member.
  long revision(UUID id){return data.getCompound("Players").getCompound(id.toString()).getLong("ResearchRevision");}
  void notes(ServerPlayer p){
    guideDirty.add(p.getUUID());
    var book=notes(p.getUUID());
    var packet=new CompoundTag();
    packet.put("LEARN",book.getCompound("LEARN"));
    LuminaNetwork.update(p,"notes",packet);
    sendAlchemy(p,book.getCompound("ALCHEMY").getAllKeys());
  }
  private void sendAlchemy(ServerPlayer p,Set<String> keys){
    var rows=notes(p.getUUID()).getCompound("ALCHEMY");
    var chunk=new CompoundTag();
    int remaining=keys.size();
    for(String key:keys){
      chunk.put(key,rows.getCompound(key));
      remaining--;
      if(chunk.size()==64||remaining==0){
        var msg=new CompoundTag();msg.put("Entries",chunk);msg.putBoolean("Last",remaining==0);
        LuminaNetwork.update(p,"alchemy_notes",msg);
        chunk=new CompoundTag();
      }
    }
  }

  record Reset(int scans,int spells,int alchemy,int jobs,String guild){}
  Reset reset(ServerPlayer player){
    var id=player.getUUID();
    var who=person(id);
    var shared=!group(id).isEmpty();
    var result=new Reset(records(id).size(),notes(id).getCompound("LEARN").size(),
        notes(id).getCompound("ALCHEMY").size(),who.getCompound("Work").size(),shared?groups().getString(group(id)):"");
    who.putLong("ResearchRevision",revision(id)+1);
    who.putBoolean("Imported",true);
    Librum.clearLegacy(player);
    if(!shared){
      who.remove("Scans");
      who.remove("Notes");
    }
    who.remove("Last");
    who.remove("Work");
    pending.remove(id);
    claimed.keySet().removeIf(key->key.startsWith(id+"/"));
    setDirty();
    refresh(player);
    return result;
  }

  // Batch completed discoveries through the same record, sharing and payment cleanup
  // paths as the Orrery. Send one chunked catalog refresh per online member.
  int analyze(ServerPlayer p,Map<net.minecraft.resources.ResourceLocation,String> entries){
    var id=p.getUUID();
    var members=members(id);
    var scans=records(p);
    int count=0;
    loading=true;
    try{
      for(var row:entries.entrySet()){
        var key=row.getValue();
        if(scans.getCompound(key).getBoolean("Analyzed"))continue;
        var profile=SpectraProfiles.profile(row.getKey(),key);
        if(profile.isEmpty())continue;
        var temp=new CompoundTag();
        Librum.discover(temp,key,profile);
        var entry=temp.getCompound(key);
        entry.putBoolean("Analyzed",true);
        entry.putLong("Order",++serial);
        for(var member:members){
          add(member,key,entry);
          person(member).putString("Last",key);
        }
        count++;
      }
    }finally{loading=false;}
    if(count>0)for(var member:members){
      var viewer=server.getPlayerList().getPlayer(member);
      if(viewer!=null)refresh(viewer);
    }
    return count;
  }

  private void refresh(ServerPlayer p){
    notes(p);
    OculusScan.changed(p);
    LuminaNetwork.refreshCatalog(p);
    if(p.containerMenu instanceof StationMenu menu)menu.broadcastChanges();
  }
  private void notifyInvite(ServerPlayer p){
    p.sendSystemMessage(Component.translatable("luminancy.guild.invited",groups().getString(person(p.getUUID()).getString("Invitation")),
        Component.keybind("key.luminancy.guild")));
  }
  void guild(ServerPlayer p,String action,String value){
    UUID id=p.getUUID();var who=person(id);
    var g=group(id);String invite=who.getString("Invitation");
    var notify=new HashSet<>(members(id));
    switch(action){
      case "create" -> {
        var name=value.strip();
        if(g.isEmpty() && name.matches("[\\p{L}\\p{N} _-]{1,24}") &&
            groups().getAllKeys().stream().noneMatch(k->groups().getString(k).equalsIgnoreCase(name))){
          String uid=UUID.randomUUID().toString();groups().putString(uid,name);who.putString("Guild",uid);mark(id,"create");mark(id,"member");who.remove("Invitation");
        }else p.displayClientMessage(Component.translatable("luminancy.guild.invalid"),true);
      }
      case "invite" -> {
        var target=server.getPlayerList().getPlayerByName(value);
        if(!g.isEmpty() && target!=null && group(target.getUUID()).isEmpty()){
          var recipient=person(target.getUUID());
          if(!recipient.contains("Invitation")){
            mark(id,"invite");recipient.putString("Invitation",g);notifyInvite(target);notify.add(target.getUUID());
          }else p.displayClientMessage(Component.translatable("luminancy.guild.pending"),true);
        }else p.displayClientMessage(Component.translatable("luminancy.guild.unavailable"),true);
      }
      case "accept" -> {
        if(g.isEmpty() && groups().contains(invite) && invite.equals(value)){
          who.remove("Invitation");mark(id,"accept");mark(id,"member");who.putString("Guild",invite);
          var all=members(id);notify.addAll(all);
          merge(all);
        }
      }
      case "decline" -> {if(invite.equals(value))who.remove("Invitation");}
      case "leave" -> {
        if(!g.isEmpty()){
          mark(id,"leave");who.remove("Guild");
          if(notify.size()==1){
            groups().remove(g);
            for(String k:people().getAllKeys()){
              var target=people().getCompound(k);
              if(g.equals(target.getString("Invitation"))){target.remove("Invitation");notify.add(UUID.fromString(k));}
            }
          }
        }
      }
      case "open" -> {mark(id,"guild");sendGuild(p,true);return;}
      default -> {return;}
    }
    setDirty();
    for(var member:notify){
      var viewer=server.getPlayerList().getPlayer(member);
      if(viewer!=null)sendGuild(viewer,false);
    }
  }
  private void sendGuild(ServerPlayer p,boolean open){
    var id=p.getUUID();String invite=person(id).getString("Invitation");
    var msg=new CompoundTag();
    msg.putBoolean("Open",open);msg.putString("Guild",groups().getString(group(id)));
    msg.putString("Invite",invite);msg.putString("From",groups().getString(invite));
    var list=new ListTag();
    if(!group(id).isEmpty())for(var m:members(id))list.add(StringTag.valueOf(person(m).getString("Name")));
    msg.put("Members",list);
    LuminaNetwork.update(p,"guild",msg);
  }
}

package dev.luminancy.client;

import java.util.List;
import java.util.Set;

/** Hand-placed routes. Columns run left to right. Rows are relative to the main path.
 * Edges teach a route, never impose recipe or progression constraints. */
final class GuideBook {
  record Topic(String id,String icon,String recipe,String milestone){}
  record Node(Topic topic,int column,int row,boolean any,List<String> from){
    String id(){return topic.id();}
    int x(){return column*74;}
    int y(){return row*70;}
  }
  enum Status { COMPLETE, READY, FUTURE }
  record Chapter(String id,String icon,List<Node> nodes){
    Node find(String id){return nodes.stream().filter(n->n.id().equals(id)).findFirst().orElseThrow();}
    Status status(Node n,Set<String> done){
      if(done.contains(n.topic.milestone))return Status.COMPLETE;
      var parents=n.from.stream().map(key->find(key).topic.milestone);
      return (n.any?parents.anyMatch(done::contains):parents.allMatch(done::contains))?Status.READY:Status.FUTURE;
    }
  }
  private static Node step(Topic topic,int column,int row,String... from){
    return new Node(topic,column,row,false,List.of(from));
  }
  private static Node either(Topic topic,int column,int row,String... from){
    return new Node(topic,column,row,true,List.of(from));
  }

  private static final Topic ORE=new Topic("ore","lumite_ore",null,"ore");
  private static final Topic LUMITE_SHARD=new Topic("lumite_shard","lumite_shard","librum","lumite_shard");
  private static final Topic LUMINA_COLLECTOR=new Topic("lumina_collector","lumina_collector","lumina_collector","lumina_collector");
  private static final Topic INFUSING_PEDESTAL=new Topic("infusing_pedestal","infusing_pedestal","infusing_pedestal","infusing_pedestal");
  private static final Topic EMPTY_CORE=new Topic("empty_core","empty_core","empty_core","empty_core");
  private static final Topic INFUSED_LUMITE_SHARD=new Topic("infused_lumite_shard","infused_lumite_shard",null,"infused_lumite_shard");
  private static final Topic LUMINA_CORE=new Topic("lumina_core","lumina_core","lumina_core","lumina_core");
  private static final Topic LUMINANCE_WAND_HEAD=new Topic("luminance_wand_head","luminance_wand_head","luminance_wand_head","luminance_wand_head");
  private static final Topic LUMINANCE_WAND=new Topic("luminance_wand","luminance_wand","luminance_wand","luminance_wand");
  private static final Topic SOURCES=new Topic("sources","minecraft:oak_sapling",null,"sources");
  private static final Topic ORBS=new Topic("orbs","minecraft:experience_bottle",null,"orbs");
  private static final Topic CHARGE=new Topic("charge","luminance_wand",null,"charge");
  private static final Topic DIRECT=new Topic("direct","luminall_bucket",null,"direct");
  private static final Topic DONOR=new Topic("donor","infusing_pedestal",null,"donor");
  private static final Topic LUMINA_DRAIN=new Topic("lumina_drain","lumina_drain","lumina_drain","lumina_drain");
  private static final Topic PACK=new Topic("pack","luminance_wand",null,"pack");
  private static final Topic OCULUS_LENS=new Topic("oculus_lens","oculus_lens","oculus_lens","oculus_lens");
  private static final Topic OCULUS=new Topic("oculus","oculus","oculus","oculus");
  private static final Topic BLOCK=new Topic("block","minecraft:oak_log",null,"block");
  private static final Topic OFFHAND=new Topic("offhand","minecraft:apple",null,"offhand");
  private static final Topic HAT_LENS=new Topic("hat_lens","hat",null,"hat_lens");
  private static final Topic DISCOVERY=new Topic("discovery","librum",null,"discovery");
  private static final Topic ORRERY=new Topic("orrery","orrery","orrery","orrery");
  private static final Topic ANALYSIS=new Topic("analysis","minecraft:clock",null,"analysis");
  private static final Topic IRON_GEAR=new Topic("iron_gear","iron_gear","iron_gear","iron_gear");
  private static final Topic PLATFORM_SOCKET=new Topic("platform_socket","platform_socket","platform_socket","platform_socket");
  private static final Topic PLATFORM=new Topic("platform","platform","platform","platform");
  private static final Topic WHITE_FOCAL_LENS=new Topic("white_focal_lens","white_focal_lens","white_focal_lens","white_focal_lens");
  private static final Topic RESONATOR=new Topic("resonator","resonator","resonator","resonator");
  private static final Topic SAMPLE=new Topic("sample","minecraft:oak_planks",null,"sample");
  private static final Topic SPECTRA_COLLECTOR=new Topic("spectra_collector","spectra_collector","spectra_collector","spectra_collector");
  private static final Topic PULSE=new Topic("pulse","minecraft:repeater",null,"spectra");
  private static final Topic MIRROR=new Topic("mirror","mirror","mirror","mirror");
  private static final Topic SPLITTER=new Topic("splitter","splitter","splitter","splitter");
  private static final Topic FILTER=new Topic("filter","red_focal_lens","red_focal_lens","filter");
  private static final Topic DAMPENER=new Topic("dampener","dampener","dampener","dampener");
  private static final Topic BINDING_GLASS=new Topic("binding_glass","binding_glass","binding_glass","binding_glass");
  private static final Topic BINDING_GLASS_PANE=new Topic("binding_glass_pane","binding_glass_pane","binding_glass_pane","binding_glass_pane");
  private static final Topic RESERVOIR=new Topic("reservoir","reservoir","reservoir","reservoir");
  private static final Topic TRANSFERENCE_VIAL=new Topic("transference_vial","transference_vial","transference_vial","transference_vial");
  private static final Topic BUCKET=new Topic("bucket","luminall_bucket",null,"luminall_bucket");
  private static final Topic TANK=new Topic("tank","tank","tank","tank");
  private static final Topic LUMINALL_PIPE=new Topic("luminall_pipe","luminall_pipe","luminall_pipe","luminall_pipe");
  private static final Topic SPECTRA_TANK=new Topic("spectra_tank","spectra_tank","spectra_tank","spectra_tank");
  private static final Topic SPECTRA_CONDUIT=new Topic("spectra_conduit","spectra_conduit","spectra_conduit","spectra_conduit");
  private static final Topic FIRST_STEEL=new Topic("first_steel","reservoir",null,"reservoir");
  private static final Topic ATHANOR=new Topic("athanor","athanor","athanor","athanor");
  private static final Topic IGNIS=new Topic("ignis","orange_focal_lens",null,"ignis");
  private static final Topic IGNIS_VIAL=new Topic("ignis_vial","transference_vial",null,"ignis_vial");
  private static final Topic CARBONIZED_IRON=new Topic("carbonized_iron","carbonized_iron","carbonized_iron","carbonized_iron");
  private static final Topic STEEL_INGOT=new Topic("steel_ingot","steel_ingot","steel_ingot_from_smelting","steel_ingot");
  private static final Topic INFUSED_STEEL_INGOT=new Topic("infused_steel_ingot","infused_steel_ingot",null,"infused_steel_ingot");
  private static final Topic ARTISANS_BENCH=new Topic("artisans_bench","artisans_bench","artisans_bench","artisans_bench");
  private static final Topic ARTISAN_USE=new Topic("artisan_use","transference_vial",null,"special");
  private static final Topic VESTMENTS_BENCH=new Topic("vestments_bench","vestments_bench","vestments_bench","vestments_bench");
  private static final Topic WAND_CRAFTER=new Topic("wand_crafter","wand_crafter","wand_crafter","wand_crafter");
  private static final Topic ALCHEMY_TABLE=new Topic("alchemy_table","alchemy_table","alchemy_table","alchemy_table");
  private static final Topic CATALYST_BASE=new Topic("catalyst_base","catalyst_base","catalyst_base","catalyst_base");
  private static final Topic CATALYST=new Topic("catalyst","attraction_catalyst","attraction_catalyst","catalyst");
  private static final Topic WOOL=new Topic("wool","minecraft:purple_wool",null,"wool");
  private static final Topic FABRIC=new Topic("fabric","purple_fabric","purple_fabric","fabric");
  private static final Topic INFUSED_FABRIC=new Topic("infused_fabric","purple_infused_fabric",null,"infused_fabric");
  private static final Topic HAT=new Topic("hat","hat",null,"hat");
  private static final Topic ROBES=new Topic("robes","robes",null,"robes");
  private static final Topic LEGGINGS=new Topic("leggings","leggings",null,"leggings");
  private static final Topic BOOTS=new Topic("boots","boots",null,"boots");
  private static final Topic UPGRADE_CLOTHES=new Topic("upgrade_clothes","infused_thread","infused_thread","upgrade_clothes");
  private static final Topic RITUAL_PLATFORM=new Topic("ritual_platform","ritual_platform","ritual_platform","ritual_platform");
  private static final Topic RITUAL_CORNERSTONE=new Topic("ritual_cornerstone","ritual_cornerstone","ritual_cornerstone","ritual_cornerstone");
  private static final Topic IMBUEMENT_ALTAR=new Topic("imbuement_altar","imbuement_altar","imbuement_altar","imbuement_altar");
  private static final Topic RING_FOUNDATION=new Topic("ring_foundation","ring_foundation","ring_foundation","ring_foundation");
  private static final Topic PYLON=new Topic("pylon","pylon","pylon","pylon");
  private static final Topic FORMED=new Topic("formed","imbuement_altar",null,"formed");
  private static final Topic CHOOSE=new Topic("choose","minecraft:diamond_pickaxe",null,"choose");
  private static final Topic IMBUE=new Topic("imbue","attraction_catalyst",null,"imbue");
  private static final Topic WHEEL=new Topic("wheel","minecraft:diamond_sword",null,"wheel");
  private static final Topic SUPPLY=new Topic("supply","transference_vial",null,"supplied");
  private static final Topic LEARN=new Topic("learn","minecraft:enchanted_book",null,"learn");
  private static final Topic PREPARE=new Topic("prepare","luminance_wand",null,"prepare");
  private static final Topic SELECT=new Topic("select","minecraft:compass",null,"select");
  private static final Topic CAST=new Topic("cast","minecraft:glowstone_dust",null,"cast");
  private static final Topic CRYSTAL=new Topic("wand_crystal","cyan_wand_crystal","wand/cyan_wand_crystal","wand_crystal");
  private static final Topic CUSTOM=new Topic("custom_wand","pronged_housing","wand/pronged_housing","custom_wand");
  private static final Topic UPGRADE_WAND=new Topic("upgrade_wand","cyan_wand_crystal","wand/cyan_wand_crystal_apprentice","upgrade_wand");
  private static final Topic OUTFIT=new Topic("outfit","robes",null,"outfit");
  private static final Topic GEM=new Topic("transmutation","orange_transmutation_crystal","wand/orange_transmutation_crystal","transmutation");
  private static final Topic BREW=new Topic("brew","alchemy_table",null,"brew");
  private static final Topic GUILD=new Topic("guild","minecraft:purple_banner",null,"guild");
  private static final Topic CREATE=new Topic("create","minecraft:writable_book",null,"create");
  private static final Topic INVITE=new Topic("invite","minecraft:paper",null,"invite");
  private static final Topic ACCEPT=new Topic("accept","minecraft:feather",null,"accept");
  private static final Topic MEMBER=new Topic("member","librum",null,"member");
  private static final Topic LEAVE=new Topic("leave","minecraft:oak_door",null,"leave");

  static final List<Chapter> CHAPTERS=List.of(
      new Chapter("start","minecraft:book",List.of(
          step(ORE,0,0),
          step(LUMITE_SHARD,1,0,"ore"),
          step(LUMINA_COLLECTOR,2,-1,"lumite_shard"),
          step(INFUSING_PEDESTAL,2,0,"lumite_shard"),
          step(EMPTY_CORE,2,1,"lumite_shard"),
          step(INFUSED_LUMITE_SHARD,3,0,"lumina_collector","infusing_pedestal"),
          step(LUMINA_CORE,4,0,"infused_lumite_shard","empty_core"),
          step(LUMINANCE_WAND_HEAD,5,0,"lumina_core","infused_lumite_shard"),
          step(LUMINANCE_WAND,6,0,"luminance_wand_head"))),
      new Chapter("lumina","minecraft:amethyst_cluster",List.of(
          step(SOURCES,0,0),
          step(ORBS,1,-1,"sources"),
          step(LUMINA_COLLECTOR,1,1,"sources"),
          step(LUMINANCE_WAND,2,-1,"orbs"),
          step(DIRECT,2,1,"lumina_collector"),
          either(CHARGE,3,0,"luminance_wand","direct"),
          step(DONOR,4,-1,"charge"),
          step(LUMINA_DRAIN,4,1,"charge"),
          step(PACK,4,0,"luminance_wand"))),
      new Chapter("discovery","oculus",List.of(
          step(OCULUS_LENS,0,0),
          step(OCULUS,1,0,"oculus_lens"),
          step(HAT_LENS,1,1,"oculus_lens"),
          either(BLOCK,2,-1,"oculus","hat_lens"),
          either(OFFHAND,2,1,"oculus","hat_lens"),
          either(DISCOVERY,3,0,"block","offhand"),
          step(ORRERY,4,0,"discovery"),
          step(ANALYSIS,5,0,"orrery"))),
      new Chapter("extraction","splitter",List.of(
          step(IRON_GEAR,0,0),
          step(PLATFORM_SOCKET,1,0,"iron_gear"),
          step(PLATFORM,2,0,"platform_socket"),
          step(RESONATOR,3,0,"platform"),
          step(WHITE_FOCAL_LENS,3,-1,"platform"),
          step(SAMPLE,4,0,"resonator","white_focal_lens"),
          step(SPECTRA_COLLECTOR,5,0,"sample"),
          step(PULSE,6,0,"spectra_collector"),
          step(RESERVOIR,7,0,"pulse"),
          step(MIRROR,7,-1,"pulse"),
          step(SPLITTER,7,1,"pulse"),
          step(FILTER,8,0,"splitter"),
          step(DAMPENER,8,1,"splitter"))),
      new Chapter("storage","minecraft:chest",List.of(
          step(BINDING_GLASS,0,0),
          step(RESERVOIR,1,-1,"binding_glass"),
          step(BINDING_GLASS_PANE,1,0,"binding_glass"),
          step(BUCKET,1,1,"binding_glass"),
          step(TRANSFERENCE_VIAL,2,0,"binding_glass_pane"),
          step(SPECTRA_TANK,2,-1,"reservoir","binding_glass_pane"),
          step(TANK,2,1,"bucket"),
          step(SPECTRA_CONDUIT,3,-1,"spectra_tank"),
          step(LUMINALL_PIPE,3,1,"tank"),
          either(PACK,4,0,"luminall_pipe","spectra_conduit"))),
      new Chapter("metallurgy","steel_ingot",List.of(
          step(FIRST_STEEL,0,0),
          step(LUMINA_COLLECTOR,1,0,"first_steel"),
          step(ATHANOR,1,1,"first_steel"),
          step(RESONATOR,1,-1,"first_steel"),
          step(BUCKET,2,0,"lumina_collector"),
          step(IGNIS,3,-1,"bucket","resonator"),
          step(IGNIS_VIAL,4,-1,"ignis"),
          step(CARBONIZED_IRON,5,0,"ignis_vial","bucket","athanor"),
          step(STEEL_INGOT,6,0,"carbonized_iron"),
          step(INFUSED_STEEL_INGOT,7,0,"steel_ingot"))),
      new Chapter("advanced","minecraft:crafting_table",List.of(
          step(ARTISANS_BENCH,0,0),
          step(ARTISAN_USE,1,0,"artisans_bench"),
          step(ORRERY,2,-2,"artisan_use"),
          step(VESTMENTS_BENCH,2,-1,"artisan_use"),
          step(IMBUEMENT_ALTAR,2,0,"artisan_use"),
          step(WAND_CRAFTER,2,1,"artisan_use"),
          step(ALCHEMY_TABLE,2,2,"artisan_use"),
          step(CATALYST_BASE,3,0,"imbuement_altar"),
          step(CATALYST,4,0,"catalyst_base"))),
      new Chapter("vestments","robes",List.of(
          step(WOOL,0,0),
          step(FABRIC,1,0,"wool"),
          step(INFUSED_FABRIC,2,0,"fabric"),
          step(VESTMENTS_BENCH,3,0,"infused_fabric"),
          step(HAT,4,-2,"vestments_bench"),
          step(ROBES,4,-1,"vestments_bench"),
          step(LEGGINGS,4,0,"vestments_bench"),
          step(BOOTS,4,1,"vestments_bench"),
          step(HAT_LENS,5,-2,"hat"),
          either(UPGRADE_CLOTHES,5,0,"hat","robes","leggings","boots"))),
      new Chapter("imbuement","imbuement_altar",List.of(
          step(RITUAL_PLATFORM,0,0),
          step(RITUAL_CORNERSTONE,1,0,"ritual_platform"),
          step(IMBUEMENT_ALTAR,2,0,"ritual_cornerstone"),
          step(RING_FOUNDATION,2,-1,"ritual_cornerstone"),
          step(PYLON,2,1,"ritual_cornerstone"),
          step(FORMED,3,0,"ring_foundation","imbuement_altar","pylon"),
          step(CHOOSE,4,0,"formed"),
          step(CATALYST,4,1,"formed"),
          step(RESERVOIR,4,-1,"formed"),
          step(IMBUE,5,0,"choose","catalyst","reservoir"),
          step(WHEEL,6,0,"imbue"))),
      new Chapter("spells","luminance_wand",List.of(
          step(WAND_CRAFTER,0,0),
          step(SUPPLY,1,0,"wand_crafter"),
          step(LUMINANCE_WAND,1,-1,"wand_crafter"),
          step(LEARN,2,0,"supply","luminance_wand"),
          step(CRYSTAL,2,-1,"luminance_wand"),
          step(UPGRADE_WAND,3,-1,"wand_crystal"),
          step(CUSTOM,4,-1,"luminance_wand"),
          step(PREPARE,3,0,"learn"),
          step(SELECT,4,0,"prepare"),
          step(CAST,5,0,"select"))),
      new Chapter("alchemy","minecraft:potion",List.of(
          step(ALCHEMY_TABLE,0,0),
          step(GEM,1,0,"alchemy_table"),
          step(HAT,1,-2,"alchemy_table"),
          step(ROBES,1,-1,"alchemy_table"),
          step(LEGGINGS,1,1,"alchemy_table"),
          step(BOOTS,1,2,"alchemy_table"),
          step(OUTFIT,2,0,"hat","robes","leggings","boots"),
          step(BREW,3,0,"outfit","transmutation"))),
      new Chapter("guilds","minecraft:purple_banner",List.of(
          step(GUILD,0,0),
          step(CREATE,1,-1,"guild"),
          step(INVITE,2,-1,"create"),
          step(ACCEPT,1,1,"guild"),
          either(MEMBER,3,0,"create","accept"),
          step(LEAVE,4,0,"member"))));
}

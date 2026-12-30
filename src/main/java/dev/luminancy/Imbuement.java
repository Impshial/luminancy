package dev.luminancy;

import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.*;
import net.minecraftforge.common.ToolActions;
import static dev.luminancy.Optics.Color;
import static dev.luminancy.Optics.Color.*;

/** Learned by everyone. Only entries on the tool grant effects or affect prices. */
public enum Imbuement {
  EXCAVATION(Rank.EXPERT,BLUE,()->Industry.Catalyst.EXPANSION,1200,0,0,0,0,2400,0),
  AUTO_SMELT(Rank.ADEPT,ORANGE,()->Industry.Catalyst.COMBUSTION,0,2400,0,0,0,0,0),
  VEIN_MINING(Rank.MASTER,VIOLET,()->Industry.Catalyst.PROPAGATION,0,0,0,0,1440,960,2400),
  MAGNETISM(Rank.APPRENTICE,CYAN,()->Industry.Catalyst.ATTRACTION,800,0,0,0,0,400,0),
  COMPRESSION(Rank.ADEPT,YELLOW,()->Industry.Catalyst.COMPACTION,400,0,1200,0,0,400,0),
  TREE_FELLING(Rank.EXPERT,BLUE,()->Industry.Catalyst.EXPANSION,900,0,0,500,0,2200,0),
  REPLANTING(Rank.APPRENTICE,GREEN,()->Industry.Catalyst.GROWTH,0,0,200,800,200,0,0),
  BARKCRAFT(Rank.NOVICE,VIOLET,()->Industry.Catalyst.SEPARATION,200,0,0,200,0,0,400),
  PATHFINDING(Rank.NOVICE,GREEN,()->Industry.Catalyst.PASSAGE,200,0,0,400,0,200,0),
  SIFTING(Rank.EXPERT,VIOLET,()->Industry.Catalyst.SEPARATION,900,0,0,0,500,0,2200),
  CULTIVATION(Rank.NOVICE,BLUE,()->Industry.Catalyst.EXPANSION,200,0,0,200,0,400,0),
  HARVEST(Rank.APPRENTICE,RED,()->Industry.Catalyst.SWEEP,800,0,0,200,0,200,0),
  RESOWING(Rank.ADEPT,GREEN,()->Industry.Catalyst.GROWTH,0,0,0,1200,400,400,0),
  POLLINATION(Rank.ADEPT,YELLOW,()->Industry.Catalyst.DIFFUSION,0,0,1200,400,0,400,0),
  HEDGE_TRIMMING(Rank.NOVICE,BLUE,()->Industry.Catalyst.EXPANSION,200,0,0,200,0,400,0),
  FLOCK_SHEARING(Rank.APPRENTICE,RED,()->Industry.Catalyst.SWEEP,800,0,0,200,0,200,0),
  UNRAVELING(Rank.APPRENTICE,VIOLET,()->Industry.Catalyst.SEPARATION,0,0,0,200,200,0,800),
  TIDE_SENSE(Rank.NOVICE,YELLOW,()->Industry.Catalyst.PERCEPTION,0,0,400,200,200,0,0),
  HAUL(Rank.APPRENTICE,RED,()->Industry.Catalyst.TRACTION,800,0,0,0,200,200,0),
  HASTE(Rank.NOVICE,RED,()->Industry.Catalyst.ACCELERATION,400,0,200,0,0,200,0),
  REVELATION(Rank.EXPERT,VIOLET,()->Industry.Catalyst.INSIGHT,0,0,900,0,0,500,2200),
  RESTORATION(Rank.MASTER,GREEN,()->Industry.Catalyst.RENEWAL,0,0,1120,2800,0,0,1680),
  EXTINGUISH(Rank.APPRENTICE,GREEN,()->Industry.Catalyst.QUENCHING,0,200,0,800,0,200,0),
  SOULFIRE(Rank.ADEPT,VIOLET,()->Industry.Catalyst.SOUL_BINDING,0,400,0,0,400,0,1200),
  AFTERIMAGE(Rank.MASTER,BLUE,()->Industry.Catalyst.DISPLACEMENT,0,0,1120,0,1680,2800,0),
  SIPHON(Rank.APPRENTICE,GREEN,()->Industry.Catalyst.ABSORPTION,0,0,0,800,200,0,200),
  FROSTBIND(Rank.APPRENTICE,ORANGE,()->Industry.Catalyst.QUENCHING,200,800,0,0,200,0,0),
  CHAIN_LIGHTNING(Rank.MASTER,YELLOW,()->Industry.Catalyst.CONDUCTION,1200,0,3000,0,1800,0,0),
  EXECUTION(Rank.EXPERT,RED,()->Industry.Catalyst.RUPTURE,2200,0,0,0,500,0,900),
  GUIDING_LIGHT(Rank.NOVICE,YELLOW,()->Industry.Catalyst.DIFFUSION,0,200,400,0,0,200,0),
  MULTISHOT(Rank.ADEPT,RED,()->Industry.Catalyst.PROPAGATION,1200,0,0,0,400,400,0),
  HOMING(Rank.EXPERT,VIOLET,()->Industry.Catalyst.INSIGHT,0,0,0,0,900,500,2200),
  ILLUMINATE(Rank.NOVICE,YELLOW,()->Industry.Catalyst.DIFFUSION,200,200,400,0,0,0,0),
  STASIS(Rank.ADEPT,CYAN,()->Industry.Catalyst.TRACTION,400,0,0,0,1200,400,0),
  RICOCHET(Rank.ADEPT,BLUE,()->Industry.Catalyst.DISPLACEMENT,400,0,0,0,400,1200,0),
  UNDERTOW(Rank.APPRENTICE,RED,()->Industry.Catalyst.TRACTION,800,0,0,0,200,200,0),
  SOUNDING(Rank.NOVICE,YELLOW,()->Industry.Catalyst.PERCEPTION,0,0,400,200,0,200,0),
  BREAKWATER(Rank.ADEPT,BLUE,()->Industry.Catalyst.EXPANSION,400,0,0,0,400,1200,0),
  STORM_WAKE(Rank.MASTER,VIOLET,()->Industry.Catalyst.PROPAGATION,0,0,1120,1680,0,0,2800),
  BRACE(Rank.NOVICE,RED,()->Industry.Catalyst.TRACTION,400,0,0,0,200,200,0),
  REPRISAL(Rank.APPRENTICE,ORANGE,()->Industry.Catalyst.COMBUSTION,200,800,200,0,0,0,0),
  INTERCEPTION(Rank.ADEPT,CYAN,()->Industry.Catalyst.ATTRACTION,0,0,0,400,1200,400,0),
  PARRY(Rank.EXPERT,BLUE,()->Industry.Catalyst.DISPLACEMENT,900,0,500,0,0,2200,0),
  LAST_STAND(Rank.MASTER,GREEN,()->Industry.Catalyst.RENEWAL,0,0,0,2800,1120,0,1680),
  WHISTLER(Rank.NOVICE,YELLOW,()->Industry.Catalyst.PERCEPTION,200,0,400,0,200,0,0),
  SNARE(Rank.APPRENTICE,CYAN,()->Industry.Catalyst.TRACTION,200,0,0,200,800,0,0),
  SHATTERPOINT(Rank.ADEPT,RED,()->Industry.Catalyst.RUPTURE,1200,0,400,0,0,400,0),
  WITNESS(Rank.NOVICE,YELLOW,()->Industry.Catalyst.PERCEPTION,0,0,400,0,200,0,200),
  BEACON_SHOT(Rank.APPRENTICE,CYAN,()->Industry.Catalyst.CONDUCTION,0,0,200,0,800,200,0),
  CONTAGION(Rank.ADEPT,VIOLET,()->Industry.Catalyst.DIFFUSION,0,0,400,400,0,0,1200),
  LAMPLIGHTER(Rank.NOVICE,YELLOW,()->Industry.Catalyst.DIFFUSION,0,200,400,0,0,200,0),
  ECHO_SENSE(Rank.APPRENTICE,CYAN,()->Industry.Catalyst.PERCEPTION,200,0,0,0,800,200,0),
  CLARITY(Rank.ADEPT,VIOLET,()->Industry.Catalyst.INSIGHT,0,0,400,400,0,0,1200),
  SURVEYOR(Rank.EXPERT,BLUE,()->Industry.Catalyst.EXPANSION,500,0,900,0,0,2200,0),
  SAFE_KEEPING(Rank.APPRENTICE,CYAN,()->Industry.Catalyst.ATTRACTION,200,0,0,200,800,0,0),
  HEAT_SINK(Rank.ADEPT,ORANGE,()->Industry.Catalyst.ABSORPTION,0,1200,0,400,400,0,0),
  AEGIS(Rank.EXPERT,BLUE,()->Industry.Catalyst.EXPANSION,500,0,0,0,900,2200,0),
  SECOND_WIND(Rank.MASTER,GREEN,()->Industry.Catalyst.RENEWAL,0,0,0,2800,1120,0,1680),
  SURE_STRIDE(Rank.NOVICE,RED,()->Industry.Catalyst.PASSAGE,400,0,0,200,0,200,0),
  TRAILBLAZER(Rank.APPRENTICE,GREEN,()->Industry.Catalyst.PASSAGE,200,0,0,800,0,200,0),
  SIDESTEP(Rank.ADEPT,BLUE,()->Industry.Catalyst.DISPLACEMENT,400,0,0,0,400,1200,0),
  RESERVE(Rank.EXPERT,VIOLET,()->Industry.Catalyst.ABSORPTION,0,0,0,500,900,0,2200),
  HIGH_STEP(Rank.NOVICE,RED,()->Industry.Catalyst.PASSAGE,400,0,0,200,0,200,0),
  SOFT_LANDING(Rank.APPRENTICE,GREEN,()->Industry.Catalyst.QUENCHING,200,0,0,800,0,200,0),
  ANCHOR(Rank.APPRENTICE,CYAN,()->Industry.Catalyst.TRACTION,200,0,0,0,800,200,0),
  AIR_STEP(Rank.EXPERT,BLUE,()->Industry.Catalyst.EXPANSION,900,0,0,500,0,2200,0),
  BACKTRACK(Rank.MASTER,VIOLET,()->Industry.Catalyst.DISPLACEMENT,0,0,0,1680,0,1120,2800),
  WINDSOCK(Rank.NOVICE,YELLOW,()->Industry.Catalyst.PERCEPTION,200,0,400,0,0,200,0),
  AIR_BRAKE(Rank.APPRENTICE,RED,()->Industry.Catalyst.TRACTION,800,0,0,0,200,200,0),
  THERMAL(Rank.ADEPT,ORANGE,()->Industry.Catalyst.ACCELERATION,400,1200,0,0,0,400,0),
  FLARE(Rank.EXPERT,BLUE,()->Industry.Catalyst.DISPLACEMENT,500,0,0,900,0,2200,0),
  AIR_GAUGE(Rank.NOVICE,YELLOW,()->Industry.Catalyst.PERCEPTION,0,0,400,200,0,200,0),
  AIR_SHARE(Rank.ADEPT,CYAN,()->Industry.Catalyst.DIFFUSION,0,0,400,400,1200,0,0),
  DEEP_RENEWAL(Rank.EXPERT,GREEN,()->Industry.Catalyst.RENEWAL,0,0,0,2200,900,0,500),
  REINS(Rank.NOVICE,CYAN,()->Industry.Catalyst.TRACTION,200,0,0,200,400,0,0),
  VAULT(Rank.APPRENTICE,RED,()->Industry.Catalyst.ACCELERATION,800,0,0,200,0,200,0),
  RECOVERY(Rank.ADEPT,GREEN,()->Industry.Catalyst.RENEWAL,0,0,0,1200,400,0,400),
  WATER_STRIDE(Rank.EXPERT,BLUE,()->Industry.Catalyst.PASSAGE,0,0,0,900,500,2200,0),
  BEARING(Rank.NOVICE,YELLOW,()->Industry.Catalyst.PERCEPTION,0,0,400,0,200,200,0),
  WAYMARK(Rank.APPRENTICE,CYAN,()->Industry.Catalyst.CONDUCTION,0,0,200,0,800,200,0),
  TRAIL_MEMORY(Rank.ADEPT,BLUE,()->Industry.Catalyst.PASSAGE,0,0,400,0,0,1200,400),
  CHIME(Rank.NOVICE,YELLOW,()->Industry.Catalyst.PERCEPTION,200,0,400,0,200,0,0),
  FORECAST(Rank.APPRENTICE,GREEN,()->Industry.Catalyst.INSIGHT,0,0,200,800,0,200,0),
  STOPWATCH(Rank.APPRENTICE,RED,()->Industry.Catalyst.ACCELERATION,800,0,0,0,200,200,0),
  RANGEFINDER(Rank.NOVICE,BLUE,()->Industry.Catalyst.PERCEPTION,200,0,200,0,0,400,0),
  APPRAISAL(Rank.APPRENTICE,VIOLET,()->Industry.Catalyst.INSIGHT,0,0,200,200,0,0,800),
  SIGNAL(Rank.ADEPT,CYAN,()->Industry.Catalyst.CONDUCTION,0,0,400,0,1200,400,0),
  NIGHTGLASS(Rank.ADEPT,YELLOW,()->Industry.Catalyst.DIFFUSION,0,400,1200,400,0,0,0),
  SKIMMER(Rank.NOVICE,BLUE,()->Industry.Catalyst.PASSAGE,200,0,200,0,0,400,0),
  TEMPERING(Rank.APPRENTICE,ORANGE,()->Industry.Catalyst.QUENCHING,200,800,0,200,0,0,0),
  DECANT(Rank.ADEPT,CYAN,()->Industry.Catalyst.CONDUCTION,400,0,0,0,1200,400,0),
  CISTERN(Rank.EXPERT,VIOLET,()->Industry.Catalyst.EXPANSION,0,0,900,0,500,0,2200),
  WHISTLE(Rank.APPRENTICE,CYAN,()->Industry.Catalyst.ATTRACTION,200,0,0,200,800,0,0),
  CANTER(Rank.APPRENTICE,RED,()->Industry.Catalyst.ACCELERATION,800,0,0,200,0,200,0),
  SAFE_DISMOUNT(Rank.ADEPT,BLUE,()->Industry.Catalyst.PASSAGE,0,0,400,400,0,1200,0),
  LAST_LIGHT(Rank.NOVICE,YELLOW,()->Industry.Catalyst.PERCEPTION,0,0,400,0,200,200,0),
  SALVAGE(Rank.ADEPT,CYAN,()->Industry.Catalyst.ATTRACTION,0,0,0,0,1200,400,400),
  REMEMBRANCE(Rank.EXPERT,VIOLET,()->Industry.Catalyst.INSIGHT,0,0,0,0,900,500,2200),
  CONTOUR(Rank.NOVICE,YELLOW,()->Industry.Catalyst.PERCEPTION,0,0,400,200,0,200,0),
  LANDMARKS(Rank.APPRENTICE,CYAN,()->Industry.Catalyst.CONDUCTION,0,0,200,0,800,200,0),
  SURVEY_SWEEP(Rank.EXPERT,BLUE,()->Industry.Catalyst.EXPANSION,500,0,900,0,0,2200,0),
  SLACK(Rank.NOVICE,BLUE,()->Industry.Catalyst.EXPANSION,200,0,0,0,200,400,0),
  HERDING(Rank.ADEPT,CYAN,()->Industry.Catalyst.ATTRACTION,400,0,0,400,1200,0,0),
  GENTLE_TUG(Rank.APPRENTICE,GREEN,()->Industry.Catalyst.TRACTION,200,0,0,800,0,200,0),
  CALLSIGN(Rank.NOVICE,YELLOW,()->Industry.Catalyst.PERCEPTION,0,0,400,0,200,0,200),
  HOMEBOUND(Rank.ADEPT,CYAN,()->Industry.Catalyst.PASSAGE,0,0,0,400,1200,400,0),
  PULSE(Rank.APPRENTICE,GREEN,()->Industry.Catalyst.CONDUCTION,0,0,0,800,200,0,200),
  RALLY(Rank.ADEPT,GREEN,()->Industry.Catalyst.RENEWAL,0,0,400,1200,400,0,0),
  SANCTUARY(Rank.EXPERT,BLUE,()->Industry.Catalyst.DISPLACEMENT,900,0,0,0,500,2200,0),
  RECKONING(Rank.MASTER,VIOLET,()->Industry.Catalyst.RUPTURE,1680,0,1120,0,0,0,2800),
  ECHO(Rank.NOVICE,YELLOW,()->Industry.Catalyst.DIFFUSION,0,0,400,0,200,200,0),
  MUSTER(Rank.APPRENTICE,CYAN,()->Industry.Catalyst.ATTRACTION,200,0,0,200,800,0,0),
  SCATTER(Rank.ADEPT,RED,()->Industry.Catalyst.SWEEP,1200,0,400,0,0,400,0),
  SIGNAL_FLARE(Rank.NOVICE,YELLOW,()->Industry.Catalyst.DIFFUSION,0,200,400,0,0,200,0),
  LIFT(Rank.APPRENTICE,RED,()->Industry.Catalyst.ACCELERATION,800,200,0,0,0,200,0),
  STARFALL(Rank.ADEPT,BLUE,()->Industry.Catalyst.EXPANSION,0,0,400,0,0,1200,400),
  INVENTORY_GLANCE(Rank.NOVICE,YELLOW,()->Industry.Catalyst.PERCEPTION,0,0,400,0,200,0,200),
  STACK_SORT(Rank.APPRENTICE,VIOLET,()->Industry.Catalyst.COMPACTION,0,0,0,0,200,200,800),
  INTAKE(Rank.ADEPT,CYAN,()->Industry.Catalyst.ATTRACTION,400,0,0,0,1200,400,0),
  OVERFLOW(Rank.EXPERT,BLUE,()->Industry.Catalyst.DISPLACEMENT,500,0,0,0,900,2200,0),
  RESERVE_STOCK(Rank.APPRENTICE,VIOLET,()->Industry.Catalyst.SEPARATION,0,0,0,200,200,0,800),
  SIEVE(Rank.APPRENTICE,VIOLET,()->Industry.Catalyst.SEPARATION,200,0,0,0,200,0,800),
  QUICK_FEED(Rank.APPRENTICE,RED,()->Industry.Catalyst.ACCELERATION,800,0,0,0,200,200,0),
  STEADY_FLOW(Rank.ADEPT,CYAN,()->Industry.Catalyst.CONDUCTION,400,0,0,0,1200,400,0),
  WIDE_MOUTH(Rank.EXPERT,BLUE,()->Industry.Catalyst.EXPANSION,500,0,0,0,900,2200,0),
  PACKING(Rank.ADEPT,CYAN,()->Industry.Catalyst.ATTRACTION,400,0,0,0,1200,400,0),
  UNPACK(Rank.EXPERT,BLUE,()->Industry.Catalyst.DISPLACEMENT,900,0,0,0,500,2200,0),
  EMERGENCY_CACHE(Rank.MASTER,BLUE,()->Industry.Catalyst.DISPLACEMENT,0,0,0,0,1680,2800,1120),
  MOORING(Rank.NOVICE,CYAN,()->Industry.Catalyst.TRACTION,200,0,0,0,400,200,0),
  WAKE_RIDER(Rank.APPRENTICE,RED,()->Industry.Catalyst.ACCELERATION,800,0,0,200,0,200,0),
  PORTAGE(Rank.ADEPT,BLUE,()->Industry.Catalyst.PASSAGE,400,0,0,400,0,1200,0),
  TRAWL(Rank.ADEPT,BLUE,()->Industry.Catalyst.SWEEP,400,0,400,0,0,1200,0),
  BRAKE(Rank.NOVICE,CYAN,()->Industry.Catalyst.TRACTION,200,0,0,0,400,200,0),
  FLYWHEEL(Rank.APPRENTICE,RED,()->Industry.Catalyst.ACCELERATION,800,0,0,0,200,200,0),
  FREIGHT_STOP(Rank.ADEPT,CYAN,()->Industry.Catalyst.TRACTION,400,0,0,0,1200,400,0),
  QUICKFIRE(Rank.APPRENTICE,RED,()->Industry.Catalyst.ACCELERATION,800,200,0,0,200,0,0),
  MOMENTUM(Rank.EXPERT,CYAN,()->Industry.Catalyst.CONDUCTION,500,900,0,0,2200,0,0),
  BANKED_HEAT(Rank.ADEPT,ORANGE,()->Industry.Catalyst.ABSORPTION,0,1200,0,400,0,0,400),
  BATCH_GAUGE(Rank.NOVICE,YELLOW,()->Industry.Catalyst.PERCEPTION,0,0,400,0,200,0,200),
  RECLAMATION(Rank.MASTER,VIOLET,()->Industry.Catalyst.SEPARATION,1120,0,0,1680,0,0,2800),
  RECIPE_MEMORY(Rank.NOVICE,VIOLET,()->Industry.Catalyst.INSIGHT,0,0,200,0,200,0,400),
  RESTOCK(Rank.APPRENTICE,CYAN,()->Industry.Catalyst.ATTRACTION,200,0,0,0,800,200,0),
  BULK_ORDER(Rank.ADEPT,RED,()->Industry.Catalyst.ACCELERATION,1200,0,0,0,400,400,0),
  SHARED_BENCH(Rank.EXPERT,BLUE,()->Industry.Catalyst.EXPANSION,0,0,0,0,900,2200,500),
  PROOFREAD(Rank.NOVICE,YELLOW,()->Industry.Catalyst.INSIGHT,0,0,400,0,200,0,200),
  FINE_REPAIR(Rank.APPRENTICE,GREEN,()->Industry.Catalyst.RENEWAL,200,0,0,800,0,0,200),
  TEMPER(Rank.ADEPT,ORANGE,()->Industry.Catalyst.QUENCHING,400,1200,0,400,0,0,0),
  REFORGE(Rank.MASTER,VIOLET,()->Industry.Catalyst.SEPARATION,0,0,0,0,1680,1120,2800),
  DOSING(Rank.ADEPT,VIOLET,()->Industry.Catalyst.SEPARATION,0,0,0,0,400,400,1200),
  HEARTY_MEAL(Rank.ADEPT,GREEN,()->Industry.Catalyst.GROWTH,0,0,400,1200,0,0,400),
  READ_AHEAD(Rank.NOVICE,YELLOW,()->Industry.Catalyst.PERCEPTION,200,0,400,0,0,0,200),
  BOOKSHELF_SENSE(Rank.APPRENTICE,CYAN,()->Industry.Catalyst.CONDUCTION,0,0,200,0,800,200,0),
  FULL_DISCLOSURE(Rank.EXPERT,VIOLET,()->Industry.Catalyst.INSIGHT,0,0,900,0,500,0,2200),
  NEW_LEAF(Rank.MASTER,BLUE,()->Industry.Catalyst.DISPLACEMENT,0,0,0,1120,0,2800,1680),
  PATTERN_GUIDE(Rank.NOVICE,YELLOW,()->Industry.Catalyst.PERCEPTION,0,0,400,0,200,0,200),
  TRIM_LIFTER(Rank.APPRENTICE,VIOLET,()->Industry.Catalyst.SEPARATION,200,0,0,200,0,0,800),
  ASSAY(Rank.NOVICE,YELLOW,()->Industry.Catalyst.PERCEPTION,0,0,400,0,200,0,200),
  SALVAGE_EDGE(Rank.ADEPT,GREEN,()->Industry.Catalyst.RENEWAL,400,0,0,1200,0,0,400),
  SELECTIVE_GRINDING(Rank.EXPERT,VIOLET,()->Industry.Catalyst.SEPARATION,0,0,500,0,900,0,2200),
  BLUEPRINT(Rank.NOVICE,VIOLET,()->Industry.Catalyst.INSIGHT,0,0,200,0,200,0,400),
  OFFCUT_RECOVERY(Rank.EXPERT,CYAN,()->Industry.Catalyst.COMPACTION,500,0,0,0,2200,900,0),
  MULCH(Rank.APPRENTICE,GREEN,()->Industry.Catalyst.GROWTH,0,0,200,800,0,0,200),
  TOP_DRESSING(Rank.ADEPT,VIOLET,()->Industry.Catalyst.DIFFUSION,0,0,0,400,0,400,1200),
  MEASURE(Rank.NOVICE,YELLOW,()->Industry.Catalyst.PERCEPTION,0,0,400,0,200,0,200),
  CATCHMENT(Rank.APPRENTICE,BLUE,()->Industry.Catalyst.EXPANSION,0,0,0,200,200,800,0),
  CONDENSE(Rank.ADEPT,ORANGE,()->Industry.Catalyst.QUENCHING,0,1200,0,400,0,400,0),
  SMOKE_SIGNAL(Rank.NOVICE,YELLOW,()->Industry.Catalyst.DIFFUSION,0,0,400,0,200,200,0),
  BOUNDARY(Rank.NOVICE,YELLOW,()->Industry.Catalyst.PERCEPTION,0,0,400,0,200,200,0),
  HARMONICS(Rank.ADEPT,CYAN,()->Industry.Catalyst.CONDUCTION,0,0,400,0,1200,0,400),
  LONG_REACH(Rank.EXPERT,BLUE,()->Industry.Catalyst.EXPANSION,0,0,900,0,0,2200,500),
  RESURGENCE(Rank.MASTER,GREEN,()->Industry.Catalyst.RENEWAL,0,0,0,2800,1680,0,1120),
  DUSK_LIGHT(Rank.NOVICE,YELLOW,()->Industry.Catalyst.PERCEPTION,200,200,400,0,0,0,0),
  WATCHLIGHT(Rank.APPRENTICE,CYAN,()->Industry.Catalyst.CONDUCTION,0,0,200,200,800,0,0),
  FAR_GLOW(Rank.ADEPT,BLUE,()->Industry.Catalyst.DIFFUSION,0,0,400,0,400,1200,0),
  PAIRED_OPENING(Rank.NOVICE,CYAN,()->Industry.Catalyst.CONDUCTION,200,0,0,0,400,200,0),
  SELF_CLOSING(Rank.APPRENTICE,RED,()->Industry.Catalyst.TRACTION,800,0,0,0,200,200,0),
  THRESHOLD(Rank.ADEPT,VIOLET,()->Industry.Catalyst.SOUL_BINDING,0,0,400,0,400,0,1200),
  SOFT_DROP(Rank.ADEPT,GREEN,()->Industry.Catalyst.QUENCHING,400,0,0,1200,0,400,0),
  STOCK_GUARD(Rank.ADEPT,GREEN,()->Industry.Catalyst.PASSAGE,0,0,0,1200,400,0,400),
  NIGHT_WATCH(Rank.NOVICE,YELLOW,()->Industry.Catalyst.PERCEPTION,0,0,400,0,200,0,200),
  RESTFUL_SLEEP(Rank.APPRENTICE,GREEN,()->Industry.Catalyst.RENEWAL,0,0,0,800,200,0,200),
  BEDSIDE_CACHE(Rank.ADEPT,CYAN,()->Industry.Catalyst.ATTRACTION,400,0,0,0,1200,400,0),
  ROLL_CALL(Rank.NOVICE,YELLOW,()->Industry.Catalyst.PERCEPTION,0,0,400,200,200,0,0),
  RALLY_POINT(Rank.APPRENTICE,CYAN,()->Industry.Catalyst.ATTRACTION,0,0,0,200,800,200,0),
  REPULSE(Rank.EXPERT,RED,()->Industry.Catalyst.SWEEP,2200,0,500,0,0,900,0),
  DEPTH_FINDER(Rank.NOVICE,YELLOW,()->Industry.Catalyst.PERCEPTION,0,0,400,200,0,200,0),
  TIDAL_REACH(Rank.EXPERT,BLUE,()->Industry.Catalyst.EXPANSION,0,0,0,900,500,2200,0),
  SHOAL_WARD(Rank.ADEPT,CYAN,()->Industry.Catalyst.TRACTION,400,0,0,400,1200,0,0),
  MENDING_CURRENT(Rank.MASTER,GREEN,()->Industry.Catalyst.RENEWAL,0,0,0,2800,1120,0,1680),
  CHARGE_SIGHT(Rank.NOVICE,YELLOW,()->Industry.Catalyst.PERCEPTION,0,0,400,0,200,0,200),
  REFUEL(Rank.APPRENTICE,CYAN,()->Industry.Catalyst.ATTRACTION,200,200,0,0,800,0,0),
  SAFE_ARRIVAL(Rank.ADEPT,BLUE,()->Industry.Catalyst.PASSAGE,0,0,400,400,0,1200,0),
  TRAIL_SIGN(Rank.NOVICE,YELLOW,()->Industry.Catalyst.PERCEPTION,0,0,400,0,200,200,0),
  RECALL(Rank.APPRENTICE,CYAN,()->Industry.Catalyst.ATTRACTION,200,0,0,0,800,200,0),
  WAX_TIMER(Rank.NOVICE,RED,()->Industry.Catalyst.ACCELERATION,400,0,200,0,200,0,0),
  VIGIL(Rank.APPRENTICE,YELLOW,()->Industry.Catalyst.PERCEPTION,0,0,800,0,200,0,200),
  HEARTH(Rank.ADEPT,GREEN,()->Industry.Catalyst.RENEWAL,0,400,400,1200,0,0,0),
  SEQUENCE(Rank.NOVICE,VIOLET,()->Industry.Catalyst.SEPARATION,200,0,0,0,200,0,400),
  BURST(Rank.APPRENTICE,RED,()->Industry.Catalyst.ACCELERATION,800,200,0,0,200,0,0),
  AIM(Rank.ADEPT,YELLOW,()->Industry.Catalyst.PERCEPTION,0,0,1200,0,400,400,0),
  REARM(Rank.ADEPT,CYAN,()->Industry.Catalyst.ATTRACTION,400,0,0,0,1200,400,0),
  LONG_TOSS(Rank.APPRENTICE,BLUE,()->Industry.Catalyst.DISPLACEMENT,200,0,0,0,200,800,0),
  LOAD_GAUGE(Rank.NOVICE,YELLOW,()->Industry.Catalyst.PERCEPTION,200,0,400,0,200,0,0),
  HEAVY_LIFT(Rank.ADEPT,RED,()->Industry.Catalyst.EXPANSION,1200,0,0,0,400,400,0),
  STROKE_DELAY(Rank.APPRENTICE,CYAN,()->Industry.Catalyst.CONDUCTION,0,0,0,0,800,200,200),
  RELEASE(Rank.ADEPT,VIOLET,()->Industry.Catalyst.SEPARATION,400,0,0,0,0,400,1200),
  PULSE_LENGTH(Rank.NOVICE,RED,()->Industry.Catalyst.CONDUCTION,400,0,0,0,200,200,0),
  STATE_FILTER(Rank.APPRENTICE,VIOLET,()->Industry.Catalyst.SEPARATION,0,0,200,0,200,0,800),
  DISTANT_EYE(Rank.ADEPT,BLUE,()->Industry.Catalyst.EXPANSION,0,0,400,0,400,1200,0),
  RATE_LIMIT(Rank.APPRENTICE,CYAN,()->Industry.Catalyst.TRACTION,200,0,0,0,800,200,0),
  DIMMER(Rank.NOVICE,YELLOW,()->Industry.Catalyst.DIFFUSION,200,0,400,0,200,0,0),
  AFTERGLOW(Rank.APPRENTICE,ORANGE,()->Industry.Catalyst.ABSORPTION,0,800,200,0,0,200,0),
  LIGHT_LINK(Rank.ADEPT,CYAN,()->Industry.Catalyst.CONDUCTION,0,0,400,0,1200,400,0),
  SET_POINT(Rank.NOVICE,YELLOW,()->Industry.Catalyst.PERCEPTION,0,0,400,0,200,0,200),
  DEBOUNCE(Rank.APPRENTICE,CYAN,()->Industry.Catalyst.TRACTION,200,0,200,0,800,0,0),
  SUN_CLOCK(Rank.ADEPT,VIOLET,()->Industry.Catalyst.INSIGHT,0,0,400,0,0,400,1200),
  SELECTIVE_STEP(Rank.APPRENTICE,VIOLET,()->Industry.Catalyst.SEPARATION,0,0,0,200,200,0,800),
  HOLD_TIME(Rank.NOVICE,RED,()->Industry.Catalyst.CONDUCTION,400,0,0,0,200,200,0),
  WIDE_STEP(Rank.ADEPT,BLUE,()->Industry.Catalyst.EXPANSION,400,0,0,0,400,1200,0),
  DOUBLE_TAP(Rank.APPRENTICE,CYAN,()->Industry.Catalyst.TRACTION,0,0,200,0,800,0,200),
  PILOT_LIGHT(Rank.NOVICE,YELLOW,()->Industry.Catalyst.DIFFUSION,200,200,400,0,0,0,0),
  REGULATOR(Rank.APPRENTICE,VIOLET,()->Industry.Catalyst.SEPARATION,0,0,0,0,200,200,800),
  REMOTE_PAIR(Rank.ADEPT,CYAN,()->Industry.Catalyst.CONDUCTION,0,0,400,0,1200,400,0);

  public enum Family {
    PICKAXE("diamond_pickaxe",EXCAVATION,AUTO_SMELT,VEIN_MINING,MAGNETISM,COMPRESSION),
    AXE("diamond_axe",TREE_FELLING,REPLANTING,AUTO_SMELT,BARKCRAFT,MAGNETISM),
    SHOVEL("diamond_shovel",EXCAVATION,PATHFINDING,AUTO_SMELT,MAGNETISM,SIFTING),
    HOE("diamond_hoe",CULTIVATION,HARVEST,RESOWING,POLLINATION,MAGNETISM),
    SHEARS("shears",HEDGE_TRIMMING,FLOCK_SHEARING,UNRAVELING),
    FISHING_ROD("fishing_rod",AUTO_SMELT,TIDE_SENSE,HAUL),
    BRUSH("brush",HASTE,REVELATION,RESTORATION),
    FLINT_AND_STEEL("flint_and_steel",AUTO_SMELT,EXTINGUISH,SOULFIRE),
    SWORD("diamond_sword",AFTERIMAGE,SIPHON,FROSTBIND,CHAIN_LIGHTNING,EXECUTION),
    BOW("bow",GUIDING_LIGHT,FROSTBIND,MULTISHOT,HOMING),
    CROSSBOW("crossbow",ILLUMINATE,FROSTBIND,STASIS,RICOCHET,HOMING),
    TRIDENT("trident",UNDERTOW,FROSTBIND,SOUNDING,BREAKWATER,STORM_WAKE),
    SHIELD("shield",BRACE,REPRISAL,INTERCEPTION,PARRY,LAST_STAND),
    ARROW("arrow",WHISTLER,SNARE,SHATTERPOINT),
    SPECTRAL_ARROW("spectral_arrow",WITNESS,BEACON_SHOT,CONTAGION),
    HELMET("diamond_helmet",LAMPLIGHTER,ECHO_SENSE,CLARITY,SURVEYOR),
    CHESTPLATE("diamond_chestplate",SAFE_KEEPING,HEAT_SINK,AEGIS,SECOND_WIND),
    LEGGINGS("diamond_leggings",SURE_STRIDE,TRAILBLAZER,SIDESTEP,RESERVE),
    BOOTS("diamond_boots",HIGH_STEP,SOFT_LANDING,ANCHOR,AIR_STEP,BACKTRACK),
    ELYTRA("elytra",WINDSOCK,AIR_BRAKE,THERMAL,FLARE),
    TURTLE_SHELL("turtle_helmet",AIR_GAUGE,AIR_SHARE,DEEP_RENEWAL),
    HORSE_ARMOR("diamond_horse_armor",REINS,VAULT,RECOVERY,WATER_STRIDE),
    COMPASS("compass",BEARING,WAYMARK,TRAIL_MEMORY),
    CLOCK("clock",CHIME,FORECAST,STOPWATCH),
    SPYGLASS("spyglass",RANGEFINDER,APPRAISAL,SIGNAL,NIGHTGLASS),
    BUCKET("bucket",SKIMMER,TEMPERING,DECANT,CISTERN),
    SADDLE("saddle",WHISTLE,CANTER,SAFE_DISMOUNT),
    RECOVERY_COMPASS("recovery_compass",LAST_LIGHT,SALVAGE,REMEMBRANCE),
    MAP("map",CONTOUR,LANDMARKS,SURVEY_SWEEP),
    LEAD("lead",SLACK,HERDING,GENTLE_TUG),
    NAME_TAG("name_tag",CALLSIGN,HOMEBOUND,PULSE),
    TOTEM_OF_UNDYING("totem_of_undying",RALLY,SANCTUARY,RECKONING),
    GOAT_HORN("goat_horn",ECHO,MUSTER,SCATTER),
    FIREWORK_ROCKET("firework_rocket",SIGNAL_FLARE,LIFT,STARFALL),
    CHEST("chest",INVENTORY_GLANCE,STACK_SORT,INTAKE,OVERFLOW),
    BARREL("barrel",INVENTORY_GLANCE,RESERVE_STOCK,INTAKE),
    HOPPER("hopper",SIEVE,QUICK_FEED,STEADY_FLOW,WIDE_MOUTH),
    SHULKER_BOX("shulker_box",INVENTORY_GLANCE,STACK_SORT,PACKING,UNPACK),
    ENDER_CHEST("ender_chest",INVENTORY_GLANCE,STACK_SORT,EMERGENCY_CACHE),
    BOAT("oak_boat",MOORING,WAKE_RIDER,PORTAGE),
    BOAT_WITH_CHEST("oak_chest_boat",MOORING,WAKE_RIDER,TRAWL,INVENTORY_GLANCE),
    MINECART("minecart",BRAKE,FLYWHEEL,SAFE_DISMOUNT),
    MINECART_WITH_CHEST("chest_minecart",INVENTORY_GLANCE,FLYWHEEL,FREIGHT_STOP,STACK_SORT),
    MINECART_WITH_HOPPER("hopper_minecart",SIEVE,FLYWHEEL,WIDE_MOUTH,FREIGHT_STOP),
    FURNACE("furnace",QUICKFIRE,MOMENTUM,BANKED_HEAT,BATCH_GAUGE,RECLAMATION),
    CRAFTING_TABLE("crafting_table",RECIPE_MEMORY,RESTOCK,BULK_ORDER,SHARED_BENCH),
    ANVIL("anvil",PROOFREAD,FINE_REPAIR,TEMPER,REFORGE),
    BREWING_STAND("brewing_stand",QUICKFIRE,MOMENTUM,DOSING,BATCH_GAUGE),
    BLAST_FURNACE("blast_furnace",QUICKFIRE,MOMENTUM,BANKED_HEAT,RECLAMATION),
    SMOKER("smoker",QUICKFIRE,MOMENTUM,BANKED_HEAT,HEARTY_MEAL),
    ENCHANTING_TABLE("enchanting_table",READ_AHEAD,BOOKSHELF_SENSE,FULL_DISCLOSURE,NEW_LEAF),
    SMITHING_TABLE("smithing_table",PATTERN_GUIDE,TRIM_LIFTER,RESTOCK),
    GRINDSTONE("grindstone",ASSAY,SALVAGE_EDGE,SELECTIVE_GRINDING),
    STONECUTTER("stonecutter",BLUEPRINT,BULK_ORDER,OFFCUT_RECOVERY),
    COMPOSTER("composter",QUICKFIRE,MOMENTUM,MULCH,TOP_DRESSING),
    CAULDRON("cauldron",MEASURE,CATCHMENT,CONDENSE),
    CAMPFIRE("campfire",QUICKFIRE,MOMENTUM,SMOKE_SIGNAL,HEARTY_MEAL),
    BEACON("beacon",BOUNDARY,HARMONICS,LONG_REACH,RESURGENCE),
    LANTERN("lantern",DUSK_LIGHT,WATCHLIGHT,FAR_GLOW),
    DOOR("oak_door",PAIRED_OPENING,SELF_CLOSING,THRESHOLD),
    TRAPDOOR("oak_trapdoor",PAIRED_OPENING,SELF_CLOSING,SOFT_DROP),
    FENCE_GATE("oak_fence_gate",PAIRED_OPENING,SELF_CLOSING,STOCK_GUARD),
    BED("red_bed",NIGHT_WATCH,RESTFUL_SLEEP,BEDSIDE_CACHE),
    BELL("bell",ROLL_CALL,RALLY_POINT,REPULSE),
    CONDUIT("conduit",DEPTH_FINDER,TIDAL_REACH,SHOAL_WARD,MENDING_CURRENT),
    RESPAWN_ANCHOR("respawn_anchor",CHARGE_SIGHT,REFUEL,SAFE_ARRIVAL),
    TORCH("torch",TRAIL_SIGN,RECALL),
    CANDLE("candle",WAX_TIMER,VIGIL,HEARTH),
    DISPENSER("dispenser",SEQUENCE,BURST,AIM,REARM),
    DROPPER("dropper",SEQUENCE,BURST,LONG_TOSS),
    PISTON("piston",LOAD_GAUGE,HEAVY_LIFT,STROKE_DELAY),
    STICKY_PISTON("sticky_piston",LOAD_GAUGE,HEAVY_LIFT,STROKE_DELAY,RELEASE),
    OBSERVER("observer",PULSE_LENGTH,STATE_FILTER,DISTANT_EYE,RATE_LIMIT),
    REDSTONE_LAMP("redstone_lamp",DIMMER,AFTERGLOW,LIGHT_LINK),
    DAYLIGHT_DETECTOR("daylight_detector",SET_POINT,DEBOUNCE,SUN_CLOCK),
    PRESSURE_PLATE("stone_pressure_plate",SELECTIVE_STEP,HOLD_TIME,WIDE_STEP),
    BUTTON("stone_button",PULSE_LENGTH,DOUBLE_TAP),
    LEVER("lever",PILOT_LIGHT,REGULATOR,REMOTE_PAIR);

    public final List<Imbuement> choices;
    public final String example;
    private static final Map<String,Family> EXACT=new HashMap<>();
    static {for(var family:values())EXACT.put(family.example,family);}
    Family(String example,Imbuement... choices){this.example=example;this.choices=List.of(choices);}
    public String path(){return name().toLowerCase(Locale.ROOT);}
    public Item item(){return net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(ResourceLocation.withDefaultNamespace(example));}
    public boolean batch(){return this==ARROW || this==SPECTRAL_ARROW || this==FIREWORK_ROCKET;}
  }

  public record Cost(Color color,int base,boolean surcharge) {
    public int units(int installed){
      return base+(surcharge && installed>0 ? 100<<Math.min(3,installed-1) : 0);
    }
  }
  public static final List<Imbuement> LEARNED=List.of(values());
  private static final String KEY="luminancy:imbuements";
  private static final String DISABLED="luminancy:disabled_imbuements";
  private static final List<Imbuement> PICK_WHEEL=List.of(EXCAVATION,AUTO_SMELT,MAGNETISM,COMPRESSION,VEIN_MINING);
  public final String path,id;
  public final Color accent;
  public final List<Cost> costs;
  private final java.util.function.Supplier<Industry.Catalyst> reagent;
  public final Rank rank;
  Imbuement(Rank rank,Color accent,java.util.function.Supplier<Industry.Catalyst> reagent,int... amounts){
    this.rank=rank;this.reagent=reagent;
    path=name().toLowerCase(Locale.ROOT);
    id="luminancy:"+path;this.accent=accent;
    int low=-1;
    for(int i=0;i<amounts.length;i++)if(amounts[i]>0 && (low<0||amounts[i]<amounts[low]))low=i;
    var prices=new ArrayList<Cost>();
    for(int i=0;i<amounts.length;i++)if(amounts[i]>0)prices.add(new Cost(Color.values()[i+1],amounts[i],i==low));
    costs=List.copyOf(prices);
  }
  public Component title(){return Component.translatable("imbuement.luminancy."+path);}
  public Component description(ItemStack stack){
    var family=family(stack);
    return description(family==null || !family.choices.contains(this)?null:family);
  }
  public Component description(Family family){
    return Component.translatable("imbuement.luminancy."+path+"."+(family==null?"description":family.path()));
  }
  public Item catalyst(){return reagent.get().item.get();}
  public Item ingredient(){return reagent.get().ingredient;}
  public static Imbuement find(String id){
    return INDEX.get(id);
  }
  private static final Map<String,Imbuement> INDEX=new HashMap<>();
  static {for(var ability:LEARNED)INDEX.put(ability.id,ability);}
  public static Family family(ItemStack stack){
    if(stack.isEmpty())return null;
    var item=stack.getItem();
    var key=net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(item);
    // Forge returns the fluid owner's item when an imbued empty bucket is filled.
    // Keep those powers through the transition without enrolling every modded container.
    if(item instanceof BucketItem && !(item instanceof MobBucketItem)
        && (item==Luminall.BUCKET.get() || data(stack)!=null))return Family.BUCKET;
    if(key!=null && key.getNamespace().equals("minecraft")){
      String n=key.getPath();
      var family=Family.EXACT.get(n);
      if(family!=null)return family;
      if(n.endsWith("_helmet"))return Family.HELMET;
      if(n.endsWith("_chestplate"))return Family.CHESTPLATE;
      if(n.endsWith("_leggings"))return Family.LEGGINGS;
      if(n.endsWith("_boots"))return Family.BOOTS;
      if(n.endsWith("_horse_armor"))return Family.HORSE_ARMOR;
      if(n.endsWith("_bucket"))return Family.BUCKET;
      if(n.equals("filled_map"))return Family.MAP;
      if(n.equals("tipped_arrow"))return Family.ARROW;
      if(n.equals("trapped_chest"))return Family.CHEST;
      if(n.endsWith("_shulker_box"))return Family.SHULKER_BOX;
      if(n.endsWith("_chest_boat") || n.endsWith("_chest_raft"))return Family.BOAT_WITH_CHEST;
      if(n.endsWith("_boat") || n.endsWith("_raft"))return Family.BOAT;
      if(n.endsWith("_anvil"))return Family.ANVIL;
      if(n.equals("soul_campfire"))return Family.CAMPFIRE;
      if(n.equals("soul_lantern"))return Family.LANTERN;
      if(n.endsWith("_door"))return Family.DOOR;
      if(n.endsWith("_trapdoor"))return Family.TRAPDOOR;
      if(n.endsWith("_fence_gate"))return Family.FENCE_GATE;
      if(n.endsWith("_bed"))return Family.BED;
      if(n.equals("soul_torch"))return Family.TORCH;
      if(n.endsWith("_candle"))return Family.CANDLE;
      if(n.endsWith("_pressure_plate"))return Family.PRESSURE_PLATE;
      if(n.endsWith("_button"))return Family.BUTTON;
    }
    if(item instanceof PickaxeItem || stack.is(ItemTags.PICKAXES))return Family.PICKAXE;
    if(item instanceof AxeItem || stack.is(ItemTags.AXES))return Family.AXE;
    if(item instanceof ShovelItem || stack.is(ItemTags.SHOVELS))return Family.SHOVEL;
    if(item instanceof HoeItem || stack.is(ItemTags.HOES))return Family.HOE;
    if(item instanceof SwordItem || stack.is(ItemTags.SWORDS))return Family.SWORD;
    if(stack.canPerformAction(ToolActions.PICKAXE_DIG))return Family.PICKAXE;
    if(stack.canPerformAction(ToolActions.AXE_DIG))return Family.AXE;
    if(stack.canPerformAction(ToolActions.SHOVEL_DIG))return Family.SHOVEL;
    if(stack.canPerformAction(ToolActions.HOE_DIG))return Family.HOE;
    if(stack.canPerformAction(ToolActions.SWORD_DIG) || stack.canPerformAction(ToolActions.SWORD_SWEEP))return Family.SWORD;
    return null;
  }
  public static List<Imbuement> choices(ItemStack stack){
    var family=family(stack);
    return family==null?List.of():family.choices;
  }
  public static boolean eligible(ItemStack stack){return family(stack)!=null;}
  public boolean applies(ItemStack stack){return choices(stack).contains(this);}
  private static Tag data(ItemStack stack){return stack.hasTag()?stack.getTag().get(KEY):null;}
  static boolean valid(ItemStack stack){
    if(stack.isEmpty() || stack.getCount()>stack.getMaxStackSize() || !eligible(stack))return false;
    for(String key:List.of(KEY,DISABLED)){
      Tag tag=stack.hasTag()?stack.getTag().get(key):null;
      if(tag!=null && !(tag instanceof ListTag list && (list.isEmpty() || list.getElementType()==Tag.TAG_STRING)))return false;
    }
    return true;
  }
  public boolean installed(ItemStack stack){
    return data(stack) instanceof ListTag list && list.contains(StringTag.valueOf(id)) && applies(stack);
  }
  public boolean enabled(ItemStack stack){
    return installed(stack) && !(stack.getTag().get(DISABLED) instanceof ListTag off && off.contains(StringTag.valueOf(id)));
  }
  public static List<Imbuement> wheel(ItemStack stack){
    if(data(stack)==null || !valid(stack))return List.of();
    return wheelOrder(family(stack),installedOn(stack));
  }
  static List<Imbuement> wheelOrder(Family family,Set<Imbuement> installed){
    var order=family==Family.PICKAXE?PICK_WHEEL:family.choices;
    return order.stream().filter(installed::contains).toList();
  }
  // Masks are local to a single validated family, never global enum ordinals.
  public int bit(Family family){
    int index=family.choices.indexOf(this);
    if(index<0)throw new IllegalArgumentException(id);
    return 1<<index;
  }
  public static int installedMask(ItemStack stack){
    int bits=0;
    for(var power:installedOn(stack))bits|=power.bit(family(stack));
    return bits;
  }
  public static int disabledMask(ItemStack stack){
    int bits=0;
    for(var power:installedOn(stack))if(!power.enabled(stack))bits|=power.bit(family(stack));
    return bits;
  }
  public static boolean setDisabled(ItemStack stack,int bits){
    if(!valid(stack) || data(stack)==null)return false;
    int installed=installedMask(stack);
    if(installed==0 || (bits & ~installed)!=0)return false;
    var list=new ListTag();
    var family=family(stack);
    if(stack.getTag().get(DISABLED) instanceof ListTag previous)
      for(Tag t:previous)if(find(t.getAsString())==null)list.add(t.copy());
    for(var power:family.choices)if((bits & power.bit(family))!=0)list.add(StringTag.valueOf(power.id));
    if(list.isEmpty())stack.removeTagKey(DISABLED);
    else stack.getOrCreateTag().put(DISABLED,list);
    return true;
  }
  public static int count(ItemStack stack){
    return installedOn(stack).size();
  }
  public static Set<Imbuement> installedOn(ItemStack stack){
    Set<Imbuement> result=new LinkedHashSet<>();
    if(data(stack) instanceof ListTag list)for(Tag entry:list){
      var ability=find(entry.getAsString());
      if(ability!=null && ability.applies(stack))result.add(ability);
    }
    return result;
  }
  public static Imbuement lastInstalled(ItemStack stack){
    if(!(data(stack) instanceof ListTag list) || list.isEmpty())return null;
    return find(list.getString(list.size()-1));
  }
  void remove(ItemStack stack){
    if(!installed(stack))return;
    stack.removeTagKey(id);
    var tag=stack.getTag();
    var circuit=tag.getCompound("luminancy:circuit");
    List<String> fields=switch(this){
      case REGULATOR->List.of("Level");
      case REMOTE_PAIR->List.of("Mate");
      case DOUBLE_TAP->List.of("Tap");
      case PULSE_LENGTH->List.of("Pulse","Until","Begin","End");
      case RATE_LIMIT->List.of("Rate","Ready");
      case STATE_FILTER->List.of("Filter");
      case STROKE_DELAY->List.of("Delay","Due");
      case LIGHT_LINK->List.of("Links");
      case AFTERGLOW->List.of("Lit","Max");
      case HOLD_TIME->List.of("Seen","Last","Hold");
      case SELECTIVE_STEP->List.of("Type");
      case SUN_CLOCK->List.of("Time","Day","Alarm");
      case SET_POINT->List.of("Threshold");
      case DEBOUNCE->List.of("Start","Candidate");
      case WAX_TIMER->List.of("Wax","Signal");
      case WATCHLIGHT->List.of("Signal");
      case SEQUENCE->List.of("Next");
      case BURST->List.of("Left");
      default->List.of();
    };
    fields.forEach(circuit::remove);
    var process=tag.getCompound("luminancy:process");
    if(this==MOMENTUM){
      process.remove("Runs");
      for(int slot=0;slot<4;slot++)process.remove("Runs"+slot);
    }
    if(this==MULCH)process.remove("Missed");
    for(String key:List.of(KEY,DISABLED)){
      if(tag.get(key) instanceof ListTag list){
        list.removeIf(StringTag.valueOf(id)::equals);
        if(list.isEmpty())stack.removeTagKey(key);
      }
    }
    if(!tag.contains(KEY)){
      for(var key:List.of("circuit","process","placer","location","facing","passage","bell"))
        stack.removeTagKey("luminancy:"+key);
    }
  }
  void append(ItemStack stack){
    if(!valid(stack) || !applies(stack) || installed(stack))throw new IllegalArgumentException(id);
    var tag=stack.getOrCreateTag();
    var list=tag.getList(KEY,Tag.TAG_STRING);
    list.add(StringTag.valueOf(id));tag.put(KEY,list);
    // A stale preference for a previously absent ability must not disable a new installation.
    if(tag.get(DISABLED) instanceof ListTag off){
      off.removeIf(StringTag.valueOf(id)::equals);
      if(off.isEmpty())tag.remove(DISABLED);
    }
  }
}

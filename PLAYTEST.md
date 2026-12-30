# Luminancy 0.10.4 playtest

## Setup

Use a disposable 1.20.1 Forge 47.4.10 world. Select the named target and run `/luminancy imbue <id>` with the ID in each row. For blocks, place the item after adding the ability or aim at the placed block with an empty main hand. For vehicles and ammo, apply the ability before placing or firing. Equip wearables. Check each row in isolation, then hold V, disable the ability and repeat. Enable it, add the other choices with `/luminancy imbue all`, then repeat. Compare with `/luminancy unimbue all` and check the inlays on each change.

For an ordinary ritual use a Wand and Altar at the required rank, the finished Catalyst and the SU displayed in the Librum. Try one SU short, then the full amount. Verify one Catalyst and one quote per impact, including a stack of identical arrows or rockets. Save, reload and recheck the disabled set and all unaffected tags.

## Wand spells

- Attune ten spells including Mass Levitation, Mass Lightning and Conjure Bridge. Hold V and change the active spell. Check that every name and status stays inside its slice at different GUI scales.
- Pick up a block with Float Block. Aim at a floor and then a wall. Place the block in each position and check that it fills the indicated cube. Aim into the sky to check that the outline disappears. Switch spells while carrying a block to check that it returns to its original position.
- Cast Meteor over dirt near a mob. With `/gamerule mobGriefing false`, check that the mob takes damage and the dirt stays intact. Repeat with the rule enabled and check for a crater. Change the rule during a cast to check that the value at impact applies.

## Wand cooldown

Cast Feather Fall with a charged wand. Check that only the HUD wand turns gray and regains color from cap to tip over ten seconds. The purple bar should keep showing charge without numbers. Hover over the wand in inventory to check the current and maximum Lumina. Switch to a ready spell and back during the cooldown. Check that the first timer continues and a rejected cast does not reset it. Repeat in both corners and both orientations. As an operator, use `/luminancy cooldown clear` to restore full color immediately.

## Coverage

- The [Forge gameplay suite](src/test/gameplay.md) checks one scenario per pairing in three modes. It runs 825 server cases and 12 client cases, plus 42 redstone timing checks, nine boat movement checks and six bucket interaction checks. The standard build checks definitions, costs, disabled choices, wheel subsets and inlay assets.
- The rows below are manual gameplay checks. Their presence here does not imply that the effect or every interaction has passed.
- Playtest defaults include three string per wool for Unraveling, 20% for Restoration, a three-second Stasis field and ten seconds for guide lights. Configuration values are in FieldTools and ProjectilePowers.
- A control on an edge means the side face. Workstation shortcuts use the number row while the menu is open. The V wheel controls a placed block with an empty main hand.

## 1. Tools

Check tool durability, drops and the sneak override.

### 01 Pickaxe

| ID | Trigger and expected result |
| --- | --- |
| `excavation` | Mine a 3×3 plane aligned to the face struck. Strike the top or bottom for a horizontal plane, or a side for a vertical one. |
| `auto_smelt` | Smelt eligible drops as they are mined. |
| `vein_mining` | Outline the targeted vein in white and mine connected blocks of the same ore. Decide the vein limit and interaction with Excavation. |
| `magnetism` | Draw loose items and experience within eight blocks toward the player. If the inventory is full, excess items land at the player’s feet. |
| `compression` | Combine collected materials into their storage blocks. Confirm eligible storage recipes. Keep tip pixels clear of AutoSmelt. |

### 02 Axe

| ID | Trigger and expected result |
| --- | --- |
| `tree_felling` | Fell a tree by breaking its base. |
| `replanting` | Use a matching sapling to replant a felled tree. |
| `auto_smelt` | Turn harvested logs into charcoal. |
| `barkcraft` | Strip connected logs in place with one interaction. |
| `magnetism` | Attract items and experience within eight blocks. |

### 03 Shovel

| ID | Trigger and expected result |
| --- | --- |
| `excavation` | Dig a face-aligned 3×3 plane using the same orientation rules as the Pickaxe. |
| `pathfinding` | Create a path up to seven blocks long for one durability. |
| `auto_smelt` | Turn sand into glass and clay balls into bricks. |
| `magnetism` | Attract items and experience within eight blocks. |
| `sifting` | Occasionally uncover valuables while digging. Decide eligible blocks, loot, chances and interaction with Excavation. |

### 04 Hoe

| ID | Trigger and expected result |
| --- | --- |
| `cultivation` | Till a 3×3 patch of soil. |
| `harvest` | Harvest mature crops in a 3×3 area and leave immature crops in place. |
| `resowing` | Plant a 3×3 patch or replant harvested crops using available seeds or planting items. Includes Sowing in the same slot. |
| `pollination` | Distribute one bone meal application across neighboring crops (3x3 area). |
| `magnetism` | Attract items and experience within eight blocks. |

### 05 Shears

| ID | Trigger and expected result |
| --- | --- |
| `hedge_trimming` | Trim a face-aligned 3×3 patch of matching leaves or wool. |
| `flock_shearing` | Shear up to five eligible sheep near the selected sheep. |
| `unraveling` | Convert harvested wool directly into string. Decide the string yield. |

### 06 Fishing Rod

| ID | Trigger and expected result |
| --- | --- |
| `auto_smelt` | Cook eligible fish as you reel them in. |
| `tide_sense` | A ring around the bobber shrinks as a bite approaches. Does not change bite timing or loot odds. |
| `haul` | On land, reel any hooked mob all the way to you in a single pull. Includes hostile mobs and bosses. Stop at solid obstacles. |

### 07 Brush

| ID | Trigger and expected result |
| --- | --- |
| `haste` | Reduce brushing time from about five seconds to one second. Brush equivalent of Efficiency. |
| `revelation` | Reveal the buried item’s identity before brushing begins. |
| `restoration` | Give each completed excavation a chance to yield one additional artifact. Brush equivalent of Fortune. Bonus chance remains open. |

### 08 Flint and Steel

| ID | Trigger and expected result |
| --- | --- |
| `auto_smelt` | Turn placed sand into glass or a clay block into terracotta. |
| `extinguish` | Sneak and right-click to put out fires within an eight-block radius. |
| `soulfire` | Light soul fire on ordinary solid blocks. |

## 2. Weapons and defense

Fire, then switch hands before impact. Check damage, ammo and allies.

### 09 Sword

| ID | Trigger and expected result |
| --- | --- |
| `afterimage` | A hit creates a duplicate of you behind the struck mob. It walks away from you, drawing the mob after it. Mobs cannot see you for 3 seconds. Master tier confirmed. Other players can still see you. |
| `siphon` | Recover some health when you kill a hostile mob. Apprentice tier confirmed. |
| `frostbind` | Draw heat from a struck enemy to slow it briefly. Apprentice tier confirmed. |
| `chain_lightning` | Each hit has a chance to release magical lightning that jumps between nearby hostile mobs. |
| `execution` | Instantly kill a non-boss enemy when you strike it below 15% health. Expert tier confirmed. |

### 10 Bow

| ID | Trigger and expected result |
| --- | --- |
| `guiding_light` | Create a temporary light where the arrow lands. |
| `frostbind` | Temporarily slow enemies struck by arrows. |
| `multishot` | Fire three arrows while consuming only one. |
| `homing` | Arrows adjust their flight toward the targeted enemy. |

### 11 Crossbow

| ID | Trigger and expected result |
| --- | --- |
| `illuminate` | Place a torch where the bolt lands. |
| `frostbind` | Temporarily slow enemies struck by arrows. |
| `stasis` | Create a short-lived field at the impact point that slows nearby hostile mobs. |
| `ricochet` | Arrows bounce between nearby hostile targets. |
| `homing` | Arrows adjust their flight toward the targeted enemy. |

### 12 Trident

| ID | Trigger and expected result |
| --- | --- |
| `undertow` | Pull the first mob struck by a throw up to 4 blocks toward you. Stop at walls. Bosses and players resist the pull. |
| `frostbind` | Chill the first enemy hit by a thrust or throw, briefly slowing it. Use the Sword's slow and refresh it on a repeat hit. |
| `sounding` | A trident striking a block underwater outlines nearby air pockets for 5 seconds. Show openings within 8 blocks to the thrower. |
| `breakwater` | A fully charged throw that hits water sends a wave 5 blocks forward, pushing hostile mobs aside. Trigger once per throw. Leave water blocks in place. |
| `storm_wake` | After a thrown hit in water, an echo strikes up to three other submerged hostiles within 6 blocks. Half damage per echo. One wave every 12 seconds. Echoes cannot trigger more echoes. |

### 13 Shield

| ID | Trigger and expected result |
| --- | --- |
| `brace` | Blocking a frontal hit while crouched holds your footing against its knockback. Only works on a successful block. |
| `reprisal` | A blocked melee strike ignites the attacker for 2 seconds. One ignition every 5 seconds. |
| `interception` | Draw incoming arrows within 2 blocks of either side into the front of your raised shield. Each arrow costs normal shield durability. Leave shots from behind alone. |
| `parry` | Raise the shield just before impact to send a projectile back along its path. Four-tick window. Redirect the original projectile once. No explosive shots. |
| `last_stand` | Blocking below three hearts gives nearby allies two absorption hearts for 8 seconds. Includes the bearer. Radius 5 blocks. One activation per minute. |

### 14 Arrow

| ID | Trigger and expected result |
| --- | --- |
| `whistler` | An impact on a block makes a sharp sound and leaves a visible spark for 5 seconds. Apply per stack of up to 64. A hit produces one marker. |
| `snare` | A hit pins a mob to a 2-block radius around the impact for 3 seconds. Up to 64 per ritual. Exclude bosses and players. |
| `shatterpoint` | A direct hit sends three fragments toward other hostiles within 3 blocks. Up to 64 per ritual. Each fragment deals 2 damage and drops no item. |

### 15 Spectral Arrow

| ID | Trigger and expected result |
| --- | --- |
| `witness` | Show the shooter the marked target's remaining health while it glows. Apply to a stack of up to 64. |
| `beacon_shot` | A glowing target leaves a trail of sparks for the shooter to follow for 10 seconds. Up to 64 per ritual. The trail fades from oldest to newest. |
| `contagion` | Spread Glowing to up to four hostile mobs within 5 blocks of a direct hit for 6 seconds. Up to 64 per ritual. Secondary marks cannot spread. |

## 3. Armor and wearables

Unequip and check that bonuses end.

### 16 Helmet

| ID | Trigger and expected result |
| --- | --- |
| `lamplighter` | Cast a small pool of light on the surface you face within 5 blocks. Clear the previous light as soon as you look away. |
| `echo_sense` | When a hostile mob makes a sound within 10 blocks, briefly show its direction. Use a 1-second edge marker for audible mobs only. |
| `clarity` | Crouch for 2 seconds to clear Blindness or Darkness once. 30-second cooldown. Nearby sources can apply the effect again. |
| `surveyor` | Focus on an exposed ore for 2 seconds to outline matching exposed ore within 12 blocks. Only mark faces bordering open air or water. Hidden veins stay hidden. |

### 17 Chestplate

| ID | Trigger and expected result |
| --- | --- |
| `safe_keeping` | Catch a held item knocked loose by an enemy and return it to a free slot. Intentional drops and death drops stay untouched. |
| `heat_sink` | After you catch fire, absorb the flames and extinguish yourself and nearby allies. 3-block radius. Recharges after 30 seconds out of fire. |
| `aegis` | Stand still and crouch for 2 seconds to raise a forward barrier that intercepts up to six arrows. Lasts 5 seconds or until you move. Recharges in 25 seconds. |
| `second_wind` | Dropping below three hearts restores four hearts over 8 seconds. One activation every 90 seconds. A lethal hit still kills. |

### 18 Leggings

| ID | Trigger and expected result |
| --- | --- |
| `sure_stride` | Keep walking speed on soul sand and honey blocks while moving forward. Use ordinary walking speed as the ceiling. |
| `trailblazer` | Pass through berry bushes without slowing down or taking thorn damage. Berries stay on the bush. |
| `sidestep` | Double-tap left or right. Double-tap left or right to dodge 2 blocks sideways along the ground. Check the whole path for collisions. Recharges in 5 seconds. |
| `reserve` | Bank up to three surplus hunger points from meals and release them as hunger falls. Store only food that would have overflowed a full hunger bar. |

### 19 Boots

| ID | Trigger and expected result |
| --- | --- |
| `high_step` | Walk up a one-block ledge without jumping. Crouch to use normal step height. |
| `soft_landing` | Land on farmland, turtle eggs and dripleaves without disturbing them. Applies on contact with the block. |
| `anchor` | Crouch to hold position against water currents and bubble columns. Release crouch to drift again. |
| `air_step` | Press Jump again in midair. Jump once more in midair before landing. Refresh on solid ground. Keep accumulated fall distance. |
| `backtrack` | If you fall into the void, return to your last safe foothold in the same dimension. Use a loaded, clear landing within 30 seconds of leaving it. Five-minute cooldown. |

### 20 Elytra

| ID | Trigger and expected result |
| --- | --- |
| `windsock` | Show a landing marker where your current glide will meet terrain. Estimate up to 48 blocks ahead while gliding. |
| `air_brake` | Hold crouch while gliding to bleed off speed for a tighter landing. Release to resume normal flight. |
| `thermal` | Gliding over a lit campfire or lava lifts you up to 6 blocks. Pass within 5 blocks above the heat. Recharges in 8 seconds. |
| `flare` | Just before a head-on collision, turn part of your forward speed into a short climb. Requires 3 blocks of clear headroom. Recharges in 15 seconds. |

### 21 Turtle Shell

| ID | Trigger and expected result |
| --- | --- |
| `air_gauge` | Show the direction and distance to the nearest breathable pocket within 12 blocks underwater. Require two clear blocks of air. |
| `air_share` | While submerged, share up to 5 seconds of your remaining air with a nearby drowning ally. One ally within 3 blocks. Keep at least 5 seconds for yourself. |
| `deep_renewal` | Rest in a bubble column for 5 seconds to store one emergency breath of 15 seconds. Spend it automatically when your air runs out. |

### 22 Horse Armor

| ID | Trigger and expected result |
| --- | --- |
| `reins` | After dismounting, your horse waits within 4 blocks of the dismount point. Ends when ridden or led away. |
| `vault` | Keep a fully charged jump ready for 3 seconds after releasing the key while stationary. Trigger when the mount starts forward. |
| `recovery` | When your injured horse stands on grass for 10 seconds, it grazes to recover one heart. One heart per graze. Only while out of combat. |
| `water_stride` | Carry a rider across up to 12 consecutive water blocks without dismounting. Recharges on dry ground. Leaves the water unchanged. |

## 4. Utility and exploration

Change hands and check saved state and ownership.

### 23 Compass

| ID | Trigger and expected result |
| --- | --- |
| `bearing` | Show the distance and height difference to the current compass target. Hide readings when the needle spins. |
| `waymark` | Sneak-use on a block to save a private waypoint and toggle between it and the normal bearing. One saved point per compass. Preserve any lodestone binding. |
| `trail_memory` | Sneak-use in air to start or stop retracing. Record the last 16 turns of your route and guide you back through them in reverse. Store turns at least 8 blocks apart in the same dimension. |

### 24 Clock

| ID | Trigger and expected result |
| --- | --- |
| `chime` | Reset a stopped stopwatch before cycling the chime. Ring at a selected time each Minecraft day. Sneak-use to cycle dawn, noon, dusk and midnight. |
| `forecast` | Show how long until the next scheduled change in rain or thunder. Read natural Overworld weather only. |
| `stopwatch` | Use to start and stop an elapsed-time counter measured in game ticks. Sneak while stopped to reset. Keep the normal clock face. |

### 25 Spyglass

| ID | Trigger and expected result |
| --- | --- |
| `rangefinder` | Display distance to the block or creature under the crosshair. Read the first visible surface within 128 blocks. |
| `appraisal` | Focus on a creature to read its health, armor and active effects. Hold focus for one second. |
| `signal` | Use while crouching to mark the sighted position for nearby teammates for 15 seconds. Share with allies within 48 blocks. One marker per user. |
| `nightglass` | Brighten the magnified view of dark terrain while looking through the lens. The effect ends when the scope lowers. |

### 26 Bucket

| ID | Trigger and expected result |
| --- | --- |
| `skimmer` | Collect a visible source block up to 5 blocks away through flowing fluid of the same type. Stop at the first solid block. |
| `tempering` | Use a water bucket on a lit campfire or candle cluster to extinguish it without flooding the area. Spend the water. Leave the Imbuement on the empty bucket. |
| `decant` | Sneak-use to transfer one bucket directly between the bucket and a compatible tank. Require a full 1,000 mB transfer. Keep contents if either side refuses. |
| `cistern` | Hold up to four buckets of one fluid and pour one at a time. Keep filled buckets unstackable. Exclude captured creatures. Preserve all doses on item changes. |

### 27 Saddle

| ID | Trigger and expected result |
| --- | --- |
| `whistle` | Sneak-use empty air with an empty main hand. Sneak and use an empty hand to call your last saddled mount from within 24 blocks. The mount must be unridden and able to walk to you. |
| `canter` | After 4 seconds of uninterrupted riding, gain 15% speed on level ground. Lose the bonus when stopping or taking damage. |
| `safe_dismount` | Prefer a clear, dry landing within 4 blocks when the rider dismounts. Avoid fire, lava and falls. Use normal dismount rules if none is safe. |

### 28 Recovery Compass

| ID | Trigger and expected result |
| --- | --- |
| `last_light` | Project a visible column above your last death point when within 32 blocks. Visible only to the holder in the correct dimension. |
| `salvage` | At the death site, pull your own dropped items from within 12 blocks into free slots. Respect pickup delay and ownership. Leave excess items in place. |
| `remembrance` | Retain the previous two death sites as well as the latest one. Sneak-use to cycle recorded sites. No recovery of despawned items. |

### 29 Map

| ID | Trigger and expected result |
| --- | --- |
| `contour` | While held, shade explored terrain in bands of eight blocks of elevation. Keep the map's original colors when put away. |
| `landmarks` | Use the map on a named block to pin its name and position. Toggle a pin by using the same block again. Limit eight per map. |
| `survey_sweep` | Double the terrain sampling radius while actively mapping. Read loaded terrain only and keep the map scale. |

### 30 Lead

| ID | Trigger and expected result |
| --- | --- |
| `slack` | Give a leashed animal 6 extra blocks of slack before the lead breaks. Retain the normal walking distance. |
| `herding` | Up to three nearby animals of the same species follow your leashed animal. Followers peel off beyond 10 blocks. They are never attached or claimed. |
| `gentle_tug` | Slow a leashed animal's fall when it drops below the holder. Only while the lead remains connected. |

### 31 Name Tag

| ID | Trigger and expected result |
| --- | --- |
| `callsign` | Show the named creature's label through foliage within 16 blocks. Transfer the mark to the creature when naming it. |
| `homebound` | Bind a home by naming the creature there. It walks home at dusk if within 32 blocks. Only idle, unmounted passive creatures. Keep existing ownership. |
| `pulse` | Notify the player who named the creature when it falls below one-quarter health. One alert per injury until it heals above half health. |

### 32 Totem of Undying

| ID | Trigger and expected result |
| --- | --- |
| `rally` | When the totem triggers, restore two hearts to allies within 5 blocks. Consume the totem normally. Cannot revive dead allies. |
| `sanctuary` | After activation, move the survivor to the nearest safe footing within 8 blocks. Require a clear landing in the same dimension. |
| `reckoning` | On activation, stun nearby hostile mobs for 4 seconds and interrupt their attacks. Radius 6 blocks. Bosses and players are immune. One pulse per consumed totem. |

### 33 Goat Horn

| ID | Trigger and expected result |
| --- | --- |
| `echo` | Leave a visible ring over the caller for 5 seconds after a blast. Visible to nearby players within 48 blocks. |
| `muster` | Call up to eight of your standing tamed animals toward you from within 24 blocks. Seated pets stay put. Use normal pathfinding. |
| `scatter` | Blast nearby hostile mobs back in a cone extending 6 blocks in front of you. Once per ordinary horn cooldown. Exclude bosses. |

### 34 Firework Rocket

| ID | Trigger and expected result |
| --- | --- |
| `signal_flare` | Leave a bright beacon at the burst point for 15 seconds. Up to 64 matching rockets per ritual. Only rockets launched into the sky. |
| `lift` | Gain a short upward impulse at the start of an Elytra boost. Up to 64 matching rockets per ritual. Consume one rocket per launch. |
| `starfall` | A sky burst scatters five lights across a 12-block area for 20 seconds. Up to 64 matching rockets per ritual. Decorative lights cause no damage or fire. |

## 5. Storage and transportation

Repeat with a full destination. Count items before and after.

### 35 Chest

| ID | Trigger and expected result |
| --- | --- |
| `inventory_glance` | Look at the container while crouching to see its three most plentiful items and counts. Requires permission to open it. |
| `stack_sort` | Sneak-use with an empty hand to sort. Merge identical stacks and group the rest by item type. Keep custom data separate. Treat a double chest as one inventory. |
| `intake` | Collect nearby loose items that match a stack already inside. Radius 3 blocks. Respect pickup delay, stack limits and available space. |
| `overflow` | Send excess incoming items to an adjacent container when this one cannot accept them. Try one hop per insertion. Respect side filters and prevent loops. |

### 36 Barrel

| ID | Trigger and expected result |
| --- | --- |
| `inventory_glance` | Look at the container while crouching to see its three most plentiful items and counts. Requires permission to open it. |
| `reserve_stock` | Keep the last item of each type when automation extracts from the barrel. Manual removal stays available. |
| `intake` | Collect nearby loose items that match a stack already inside. Radius 3 blocks. Respect pickup delay and free space. |

### 37 Hopper

| ID | Trigger and expected result |
| --- | --- |
| `sieve` | Sneak-use a sample to toggle its filter. An empty hand clears all five. Set up to five item samples as an allowlist for pickup and insertion. Samples are filters. Changing a filter never creates an item. |
| `quick_feed` | Reduce the transfer interval from 8 to 6 game ticks. A successful cycle moves the normal quantity. Respect redstone locks. |
| `steady_flow` | After four successful transfers in a row, shorten the interval by 2 more game ticks. Alone 8 to 6 ticks. With Quick Feed 6 to 4. Reset on a blocked cycle or redstone lock. |
| `wide_mouth` | Collect dropped items in a 3×3 area one block above the hopper. Apply Sieve first. Never pull through solid blocks. |

### 38 Shulker Box

| ID | Trigger and expected result |
| --- | --- |
| `inventory_glance` | Look at the container while crouching to see its three most plentiful items and counts. Also show the same summary on the carried box. |
| `stack_sort` | Sneak-use with an empty hand to sort. Merge identical stacks and group the rest by item type. Respect component data and the ban on nested boxes. |
| `packing` | With the box in your offhand, route pickups matching its contents into the box first. Excess follows normal pickup rules. Exclude other shulker boxes. |
| `unpack` | Sneak-use the box on the receiving container. Sneak-use on a container to move matching stacks directly from the carried box into it. Only fill types already in the destination. Respect access and space. |

### 39 Ender Chest

| ID | Trigger and expected result |
| --- | --- |
| `inventory_glance` | Look at the container while crouching to see your three most plentiful items and counts. Read only the viewer's personal storage. |
| `stack_sort` | Sneak-use with an empty hand to sort. Merge identical stacks and group the rest by item type. Affects only the current player's Ender inventory. |
| `emergency_cache` | Sneak-use with an item to bind the chest. Bind at this chest to send your selected hotbar item to Ender storage on death. Move one stack only if it fits. Skip vanishing items and deaths that keep inventory. |

### 40 Boat

| ID | Trigger and expected result |
| --- | --- |
| `mooring` | An empty boat holds its position against drift and currents. Release when boarded or towed. |
| `wake_rider` | After 3 seconds of straight rowing, gain 20% speed on water. Sharp turns or collisions end the bonus. |
| `portage` | Ride up a one-block bank when approaching shore under oar power. Require clear space for the hull and riders. |

### 41 Boat with Chest

| ID | Trigger and expected result |
| --- | --- |
| `mooring` | An empty boat holds its position against drift and currents. Release when boarded or towed. |
| `wake_rider` | After 3 seconds of straight rowing, gain 20% speed on water. Sharp turns or collisions end the bonus. |
| `trawl` | Sweep floating item drops within 3 blocks of the moving boat into its chest. Keep excess afloat. Ignore fresh player drops during their pickup delay. |
| `inventory_glance` | Look at the container while crouching to see its three most plentiful items and counts. Requires permission to open it. |

### 42 Minecart

| ID | Trigger and expected result |
| --- | --- |
| `brake` | Hold the back movement key to bring a ridden cart to a controlled stop. Release to roll freely again. |
| `flywheel` | Carry speed twice as far along straight, level, unpowered track. Preserve the speed cap and normal braking rails. |
| `safe_dismount` | Prefer a clear, dry landing within 4 blocks when the rider dismounts. Avoid fire, lava and falls. Use normal dismount rules if none is safe. |

### 43 Minecart with Chest

| ID | Trigger and expected result |
| --- | --- |
| `inventory_glance` | Look at the container while crouching to see its three most plentiful items and counts. Requires permission to open it. |
| `flywheel` | Carry speed twice as far along straight, level, unpowered track. Preserve the speed cap and normal braking rails. |
| `freight_stop` | Stop over a hopper while cargo is transferring and resume in the original direction afterward. Wait for 20 idle ticks before release. Require a new arrival to stop again. |
| `stack_sort` | Sneak-use with an empty hand to sort. Merge identical stacks and group the rest by item type. Sort only this cart's cargo. |

### 44 Minecart with Hopper

| ID | Trigger and expected result |
| --- | --- |
| `sieve` | Sneak-use a sample to toggle its filter. An empty hand clears all five. Set up to five item samples as an allowlist for pickup and insertion. Check samples before each pickup, including while moving. |
| `flywheel` | Carry speed twice as far along straight, level, unpowered track. Preserve the speed cap and normal braking rails. |
| `wide_mouth` | Collect loose items in a 3×3 area above the cart as it passes. Respect collection locks, collision and free space. |
| `freight_stop` | Stop over a hopper while cargo is transferring and resume in the original direction afterward. Wait for 20 idle ticks before release. Require a new arrival to stop again. |

## 6. Workstations and processing

Interrupt the job and compare inputs, fuel and output.

### 45 Furnace

| ID | Trigger and expected result |
| --- | --- |
| `quickfire` | Cut smelting time by 20%. A 200-tick recipe takes 160 ticks. Stacks additively with Momentum to a 100-tick floor for this recipe. Fuel still burns per tick. |
| `momentum` | After three consecutive smelts, cut base cycle time by 30%. A 200-tick smelt takes 140 ticks, or 100 with Quickfire. Reset on an idle tick, blocked output or lost heat. Normal burn rate. Minimum 50% of base time. |
| `banked_heat` | Pause the remaining fuel burn when there is nothing to smelt or the output is full. Keep only the unused burn time. A pause still resets Momentum. |
| `batch_gauge` | Show how many queued items the current fuel supply can finish. Include remaining burn time and active speed bonuses. Recalculate on changes. |
| `reclamation` | Recover one matching metal ingot for every six raw iron or raw gold smelts. Count iron and gold separately. Hold a bonus until it can exit. Exclude recycled metal. |

### 46 Crafting Table

| ID | Trigger and expected result |
| --- | --- |
| `recipe_memory` | Press Alt+3 with an empty grid to clear. Keep a ghost pattern of the last recipe you crafted at this table. Store the pattern alone. Clear it with an empty grid. |
| `restock` | After crafting, refill depleted grid slots from matching stacks in your inventory. Stop when any ingredient runs out. Preserve containers and returned items. |
| `bulk_order` | Alt+1 changes the quantity. Alt+2 crafts. Set a quantity and craft up to 16 repetitions of the selected recipe in one action. Pay every ingredient per craft. Stop before overflow or a change of output. |
| `shared_bench` | Press Alt+4 to fetch the last pattern. Pull missing ingredients for a selected recipe from adjacent accessible storage. Reserve the exact ingredients before crafting. Respect extraction filters. |

### 47 Anvil

| ID | Trigger and expected result |
| --- | --- |
| `proofread` | Preview the final name, durability and enchantments when either input changes. Show any conflict and the normal level cost. |
| `fine_repair` | A repair material restores an extra 10% of maximum durability. Cap at full durability. Charge only for materials used. |
| `temper` | Every third completed repair prevents the anvil's wear roll. Count repairs on this anvil. Renaming alone cannot advance it. |
| `reforge` | Add a book and press Alt plus the enchantment number. Spend 10 levels and a book to move one selected enchantment from a tool onto the book. Remove that enchantment from the tool. Exclude curses and Imbuements. |

### 48 Brewing Stand

| ID | Trigger and expected result |
| --- | --- |
| `quickfire` | Cut brewing time by 20%, from 400 to 320 game ticks per batch. With Momentum the minimum is 200 ticks. Spend one normal fuel charge per batch. |
| `momentum` | After three consecutive batches, brew in 280 ticks, or 200 with Quickfire. Reset if the next batch cannot start on the next tick. Same ingredient and fuel cost per batch. |
| `dosing` | Sneak-use with an empty hand to cycle slots. Select which bottle positions receive the next brewing ingredient. Require at least one valid bottle. Spend the normal ingredient and fuel. |
| `batch_gauge` | Show the result and remaining brew time for each selected bottle. Refresh the preview when a bottle or ingredient changes. |

### 49 Blast Furnace

| ID | Trigger and expected result |
| --- | --- |
| `quickfire` | Cut blasting time by 20%. A 100-tick recipe takes 80 ticks. Stacks additively with Momentum to a 50-tick floor for this recipe. Fuel still burns per tick. |
| `momentum` | After three consecutive blasts, cut base cycle time by 30%. A 100-tick blast takes 70 ticks, or 50 with Quickfire. Reset on an idle tick, blocked output or lost heat. Normal burn rate. Minimum 50% of base time. |
| `banked_heat` | Pause the remaining fuel burn when there is nothing to blast or the output is full. Keep only unused burn time. A pause still resets Momentum. |
| `reclamation` | Recover one matching metal ingot for every four eligible raw metal smelts. Iron and gold count separately. Require a matching nugget. Exclude recycled metal and hold unpaid bonuses if full. |

### 50 Smoker

| ID | Trigger and expected result |
| --- | --- |
| `quickfire` | Cut smoking time by 20%. A 100-tick recipe takes 80 ticks. Stacks additively with Momentum to a 50-tick floor for this recipe. Fuel still burns per tick. |
| `momentum` | After three consecutive cooks, cut base cycle time by 30%. A 100-tick cook takes 70 ticks, or 50 with Quickfire. Reset on an idle tick, blocked output or lost heat. Normal burn rate. Minimum 50% of base time. |
| `banked_heat` | Pause the remaining fuel burn when there is nothing to cook or the output is full. Keep only unused burn time. A pause still resets Momentum. |
| `hearty_meal` | Food cooked here restores one extra point of saturation when eaten. Tag the food once. Reprocessing cannot stack the bonus. |

### 51 Enchanting Table

| ID | Trigger and expected result |
| --- | --- |
| `read_ahead` | Show the exact level and lapis cost of each offer before the player inserts lapis. Keep the same offers when lapis changes. |
| `bookshelf_sense` | Highlight active bookshelves and show which gaps are blocking others. Check the normal enchanting range and power limit. |
| `full_disclosure` | Reveal every enchantment included in each current offer. Keep curse rules, costs and the enchantment seed unchanged. |
| `new_leaf` | Press Alt+1 with the item and lapis in place. Spend 3 lapis and 3 levels to draw a new set of offers without enchanting the item. Advance the player's seed once per paid refresh. No free rerolls on reopening. |

### 52 Smithing Table

| ID | Trigger and expected result |
| --- | --- |
| `pattern_guide` | Show a preview of compatible materials when a template and base item are inserted. Display only valid recipes. |
| `trim_lifter` | Carry shears and press Alt+1. Use shears to remove a decorative trim while retaining the armor's other properties. Spend one shears durability. Return no trim material or template. |
| `restock` | Refill matching template, base and addition slots after a completed smithing operation. Take exact replacements from the player's inventory. Never bypass template costs. |

### 53 Grindstone

| ID | Trigger and expected result |
| --- | --- |
| `assay` | List the enchantments that will be lost and the range of possible XP before grinding. Clearly identify retained curses and Imbuements. |
| `salvage_edge` | Combining matching damaged tools adds 15% of maximum durability instead of the usual repair bonus. Cap at full durability and consume both inputs normally. |
| `selective_grinding` | Press Alt plus the enchantment number. Choose a single non-curse enchantment to grind away while leaving the others intact. Award XP only for the removed enchantment. Never remove an Imbuement. |

### 54 Stonecutter

| ID | Trigger and expected result |
| --- | --- |
| `blueprint` | Remember the last selected output for each input material. Restore the selection only when that recipe still exists. |
| `bulk_order` | Alt+1 changes the quantity. Alt+2 crafts. Set a quantity and cut up to 16 repetitions of the chosen recipe at once. Spend the proper input per cut and honor recipe yields. |
| `offcut_recovery` | Put two matching slabs in the input and press Alt+3. Rejoin two matching slabs into their full block. Require a reversible two-slab recipe. Accept no mixed slabs or special data. |

### 55 Composter

| ID | Trigger and expected result |
| --- | --- |
| `quickfire` | Cut the final compost maturation delay by 20%, from 20 to 16 game ticks. With Momentum the minimum is 10 ticks. Filling odds and input consumption are unchanged. |
| `momentum` | After three full batches, mature compost in 14 ticks, or 10 with Quickfire. Keep the streak if a new fill starts within 10 seconds of readiness. Reset after that. No extra input. |
| `mulch` | Every third failed composting attempt adds one level of compost. Count only consumed compostable items. Clear the count on a successful fill. |
| `top_dressing` | Use the finished bone meal to fertilize a valid crop within 4 blocks. If no crop can grow, retain the bone meal for normal collection. |

### 56 Cauldron

| ID | Trigger and expected result |
| --- | --- |
| `measure` | Show the contents and number of remaining bottle portions when looking at the cauldron. Display full buckets separately for lava and powder snow. |
| `catchment` | Collect rain from a 3×3 footprint, doubling the normal rain-fill chance. Still require open sky, rain and spare room. No effect on lava. |
| `condense` | Melt one full cauldron of powder snow into one full cauldron of water over a lit campfire in 20 seconds. Pause when heat is lost. Do not create water in the Nether. |

### 57 Campfire

| ID | Trigger and expected result |
| --- | --- |
| `quickfire` | Cut cooking time by 20% in each occupied position. A 600-tick recipe takes 480 ticks. With Momentum the minimum is 300 ticks. No fuel or ingredient surcharge. |
| `momentum` | After three consecutive cooks in a position, its 600-tick recipe takes 420 ticks, or 300 with Quickfire. Track each slot separately. Reset after 5 seconds empty or when extinguished. No extra fuel. |
| `smoke_signal` | Sneak-use a dye. Tint the smoke with a dye and make the plume visible from farther away. Use one dye to set the color. Keep the hay bale height bonus. |
| `hearty_meal` | Food cooked here restores one extra point of saturation when eaten. Tag the food once. Reprocessing cannot stack the bonus. |

## 7. Functional and environmental blocks

Break and replace the block. Check range and cleanup.

### 58 Beacon

| ID | Trigger and expected result |
| --- | --- |
| `boundary` | While crouching near the beacon, see a temporary outline of its active range. Show the current pyramid's range to the inspecting player for 8 seconds. |
| `harmonics` | Use a redstone signal to switch between two saved beacon power selections. Pay for each configuration when saved. Recheck the pyramid when switching. |
| `long_reach` | Extend the horizontal effect radius by 25% while the beam is clear. Round down to whole blocks. Preserve the pyramid's power requirements. |
| `resurgence` | After 10 seconds in the beam's area without taking damage, clear one harmful status effect. Requires a full pyramid. Once per player per minute. Exclude raid effects. |

### 59 Lantern

| ID | Trigger and expected result |
| --- | --- |
| `dusk_light` | Automatically light at dusk and go dark after sunrise. Use the local sky brightness. Stay lit in dimensions without daylight. |
| `watchlight` | Send a redstone signal when a hostile mob enters an 8-block radius. Signal stays on until the area is clear. Ignore mobs behind solid walls. |
| `far_glow` | Light four additional open points 4 blocks away in the cardinal directions. Clear the extra light when dimmed, moved or broken. Stop at walls. |

### 60 Door

| ID | Trigger and expected result |
| --- | --- |
| `paired_opening` | Open and close adjacent double doors together from either side. Match opposite hinges. Keep iron doors subject to redstone. |
| `self_closing` | Close 3 seconds after the last entity leaves the doorway. Wait while powered or obstructed. |
| `threshold` | Allow only the owner and trusted teammates to operate the door by hand. Keep ordinary redstone and block-breaking permissions. |

### 61 Trapdoor

| ID | Trigger and expected result |
| --- | --- |
| `paired_opening` | Toggle a matched pair of adjacent trapdoors together. Link at most two panels. Respect iron trapdoor power rules. |
| `self_closing` | Close 3 seconds after the opening is clear. Wait while powered or obstructed. |
| `soft_drop` | Opening the trapdoor grants a falling player directly above it 3 seconds of Slow Falling. Once per player every 10 seconds. |

### 62 Fence Gate

| ID | Trigger and expected result |
| --- | --- |
| `paired_opening` | Toggle two adjacent aligned gates together. Limit to one matched pair per use. |
| `self_closing` | Close 3 seconds after the passage clears. Wait for riders, mounts and leads to clear. Hold open under power. |
| `stock_guard` | Keep unled livestock inside while an open gate lets players and ridden mounts pass. Leashed animals can pass with their handler. |

### 63 Bed

| ID | Trigger and expected result |
| --- | --- |
| `night_watch` | When monsters prevent sleep, indicate the direction of the nearest one for 5 seconds. Check only mobs actually blocking sleep. |
| `restful_sleep` | After sleeping through the night, restore two hearts and clear Weakness. Requires a successful night skip. One benefit per dawn. |
| `bedside_cache` | Sneak-use the bed with an empty hand beside a chest. On respawn here, equip a spare set of armor from a linked adjacent chest. Use accessible matching slots only. Never replace gear already worn. |

### 64 Bell

| ID | Trigger and expected result |
| --- | --- |
| `roll_call` | When rung, show how many villagers within 32 blocks are outside shelter. Count loaded villagers with open sky above them. |
| `rally_point` | A second ring within 2 seconds calls nearby idle villagers to the bell. Within 24 blocks. Shelter and raid behavior take priority. |
| `repulse` | A ring pushes raiders within 8 blocks away from the bell and briefly interrupts attacks. One pulse per 20 seconds. Exclude villagers, golems and players. |

### 65 Conduit

| ID | Trigger and expected result |
| --- | --- |
| `depth_finder` | Reveal the range boundary and missing frame positions to a nearby inspecting swimmer. Crouch within 6 blocks to inspect the frame. |
| `tidal_reach` | Add 16 blocks of effective range to a fully framed conduit. Keep normal water and sky requirements for receiving power. |
| `shoal_ward` | Periodically push hostile aquatic mobs away from swimmers near the conduit. One pulse every 5 seconds within 8 blocks of a full conduit. |
| `mending_current` | Restore one heart every 5 seconds to submerged allies within 16 blocks of a full conduit. Require 10 seconds out of combat. Overlapping currents cannot stack. |

### 66 Respawn Anchor

| ID | Trigger and expected result |
| --- | --- |
| `charge_sight` | Show bound players how many charges remain when they enter the Nether. Read only the player's own loaded anchor. |
| `refuel` | After a respawn, draw one glowstone block from an adjacent accessible container to replace the spent charge. Only in the Nether. Stop at four charges. |
| `safe_arrival` | Search up to 4 blocks for a safe respawn tile if the normal positions are blocked. Require a clear landing and a valid Nether anchor. Spend one charge on success. |

### 67 Torch

| ID | Trigger and expected result |
| --- | --- |
| `trail_sign` | Mark the direction you faced when placing the torch with a small glowing arrow. Keep the direction fixed after placement. |
| `recall` | Sneak-use an empty hand on your torch to recover up to eight of your matching torches within 6 blocks. Require break permission for each and space for the returned items. |

### 68 Candle

| ID | Trigger and expected result |
| --- | --- |
| `wax_timer` | Emit a short redstone pulse after 15 seconds of burning per candle in the cluster. Extinguish after the pulse. Relight to restart. |
| `vigil` | Flicker when an invisible creature moves within 6 blocks. Signal presence without revealing an exact position. |
| `hearth` | Four lit matching candles shorten nearby players' remaining poison duration by an extra second every 2 seconds. Radius 4 blocks. Multiple clusters cannot stack. |

## 8. Redstone and automation

Toggle power twice, then unload and reload the chunk. Check stale signals.

### 69 Dispenser

| ID | Trigger and expected result |
| --- | --- |
| `sequence` | Cycle through occupied slots in order instead of choosing randomly. Keep the next slot index between pulses and skip empty positions. |
| `burst` | Dispense up to three times from one rising edge, 4 game ticks apart. Spend one item or normal tool durability per action. Ignore pulses during a burst. |
| `aim` | Aim arrows and snowballs at the nearest visible hostile within a 30-degree cone and 12 blocks. Fire straight if no target is visible. Keep projectile speed unchanged. |
| `rearm` | After firing, refill the spent slot with a matching item from the container behind. Respect extraction filters and item data. Never take more than was used. |

### 70 Dropper

| ID | Trigger and expected result |
| --- | --- |
| `sequence` | Cycle through occupied slots in order instead of choosing randomly. Remember the next slot after each successful transfer. |
| `burst` | Perform up to three drops or transfers per rising edge, 4 game ticks apart. Stop if a destination refuses the stack. Ignore pulses during a burst. |
| `long_toss` | Launch ejected items up to 6 blocks straight ahead with minimal scatter. Use normal direct insertion when a container is adjacent. |

### 71 Piston

| ID | Trigger and expected result |
| --- | --- |
| `load_gauge` | Crouch and look at the piston to see the number of blocks it would move and the first obstruction. Preview the current push limit and slime or honey branches. |
| `heavy_lift` | Raise the maximum push load from 12 to 16 movable blocks. Keep normal immovable blocks and adhesion rules. Count all branches together. |
| `stroke_delay` | Sneak-use with an empty hand to change delay. Sneak-use to select a 2, 4 or 8 game-tick delay before extension. Cancel if power ends before extension. Retraction stays normal. |

### 72 Sticky Piston

| ID | Trigger and expected result |
| --- | --- |
| `load_gauge` | Crouch and look at the piston to see the load and first obstruction for its next stroke. Include the pull path when extended. |
| `heavy_lift` | Raise the load limit from 12 to 16 movable blocks on extension and retraction. Preserve immovable blocks and adhesion rules. Count all branches together. |
| `stroke_delay` | Sneak-use with an empty hand to change delay. Sneak-use to select a 2, 4 or 8 game-tick delay before extension. Cancel if power ends before extension. Retraction stays normal. |
| `release` | Use the right side facing along the stroke, or east on a vertical piston. Use a powered side input to retract without pulling the front block back. Sample the side input on retraction. Reserve that face for release control. |

### 73 Observer

| ID | Trigger and expected result |
| --- | --- |
| `pulse_length` | Sneak-use the side with an empty hand. Sneak-use the edge to choose an output pulse of 2, 4, 8 or 16 game ticks. Merge overlapping triggers into one continuous pulse. |
| `state_filter` | Sneak-use the front with an empty hand. Sample the watched block's current state and fire only when it returns to that state. Sneak-use the face to resample. Ignore changes to unrelated states. |
| `distant_eye` | Watch the first non-air block up to 4 blocks in front of the observer. Retarget when the line changes. Never watch through a solid block. |
| `rate_limit` | Sneak-use the back with an empty hand. Ignore repeat triggers for a selected 10, 20 or 40 game ticks after firing. Count from the accepted edge. Do not queue suppressed changes. |

### 74 Redstone Lamp

| ID | Trigger and expected result |
| --- | --- |
| `dimmer` | Match emitted light level to the strongest incoming redstone signal, from 0 to 15. Recalculate when the strength changes, even while powered. |
| `afterglow` | Fade to darkness over 3 seconds after losing power. Restore the requested brightness as soon as power returns. |
| `light_link` | Sneak-use redstone dust on the source, then the target. Mirror this lamp's brightness on up to four linked lamps within 12 blocks. Loaded lamps only. Mirrored light cannot trigger another link. |

### 75 Daylight Detector

| ID | Trigger and expected result |
| --- | --- |
| `set_point` | Sneak-use the top with an empty hand. Sample the current light reading as a threshold and emit 15 only when the reading meets or exceeds it. Use the inverted reading in night mode. |
| `debounce` | Hold a changed reading for 5 seconds before switching the output. A return to the prior value cancels the pending change. |
| `sun_clock` | Sneak-use the side with an empty hand. Emit a 10-tick pulse at one selected time each day regardless of weather. Select dawn, noon, dusk or midnight. Check Set Point when the alarm is due. Debounce delays an accepted alarm by 5 seconds. |

### 76 Pressure Plate

| ID | Trigger and expected result |
| --- | --- |
| `selective_step` | Sneak-use the top with an empty hand. Restrict activation to players, hostile mobs, passive mobs or dropped items. Choose among entities the base plate can detect. Preserve weighted output. |
| `hold_time` | Sneak-use the side with an empty hand. Keep the last signal for 10, 20 or 40 game ticks after the plate clears. A new step cancels the release timer. |
| `wide_step` | Sense eligible entities in a 3×3 area centered on the plate at floor level. Count each entity once. Respect filters and the weighted signal cap. |

### 77 Button

| ID | Trigger and expected result |
| --- | --- |
| `pulse_length` | Sneak-use the side with an empty hand. Sneak-use the edge to choose an output pulse of 2, 4, 8 or 16 game ticks. A held arrow on a wooden button keeps the normal physical override. |
| `double_tap` | Require two presses within 10 game ticks to generate a pulse. The first press arms the button without powering it. Reset on timeout. |

### 78 Lever

| ID | Trigger and expected result |
| --- | --- |
| `pilot_light` | Light the lever tip when its output is on so it can be read in darkness. Indicator only. Avoid changing nearby light sensors. |
| `regulator` | Sneak-use with an empty hand to set strength. Sneak-use the base to set the on-state signal strength from 1 to 15. The off state always emits zero. |
| `remote_pair` | Sneak-use redstone dust on both levers. Link two levers within 16 blocks so toggling either synchronizes their on and off states. Each keeps its own signal strength. Ignore reflected updates and unloaded partners. |

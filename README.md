# Luminancy

Luminancy 0.14.2 is a standalone mod for Minecraft Java Edition 1.20.1 and Forge 47.4.10. [Luminancy Automatons](https://github.com/Impshial/luminancy-automatons) 0.24.0 adds workers, machines and a GuideME handbook. [Luminancy Deco](https://github.com/Impshial/luminancy-deco) and [Luminancy Chimera](https://github.com/Impshial/luminancy_chimera) are separate add-ons. All three are optional and require Luminancy on both client and server.

## Getting started

1. Mine Lumite in the Overworld with a stone pickaxe or better. Stone Lumite is most common at Y 16 and Deepslate Lumite at Y −32. Both drop raw Lumite Shards. Use the first uncharged shard and a regular Book in any two crafting slots for the Librum. Keep eight more shards for the first Wand route.
2. Craft an Infusing Pedestal and a Lumina Collector. The Collector recipe uses stone in the four corners, an empty Reservoir in the center and one uncharged Lumite Shard each above and below it. Leave the middle left and right slots empty.
3. Place the Collector near vegetation and the pedestal within eight blocks of the Collector. Let the Collector gather 250 mB of Luminall. Right-click the pedestal corners with five raw shards, in batches of up to four. Each costs 50 mB. No wand is needed.
4. Surround another uncharged shard with four glass blocks to make an Empty Core. Surround that core with four infused shards to make a Lumina Core. Use the fifth infused shard and the core to make the Wand Head, then assemble the [Luminance Wand](#luminance-wand). It starts empty.

## Binder and Soul Cradle

Right-click a living mob with an empty Binder. A stack holds 16 empty Binders. Free an inventory slot before using a stack. A filled Binder holds one creature in suspension. Hold Shift to preview it. Right-click a block to release it on the selected face. Leave enough room for the whole creature.

Right-click a Soul Cradle with a Binder to place it above the stepped obsidian platform. Jade shows the contents when you look at the stand or floating Binder. Retrieve it with an empty hand. A rising redstone signal releases the creature above the stand and leaves the Binder in place. If the space is blocked, clear it and pulse again. Comparators read 0 with no Binder, 1 with an empty Binder and 15 with an occupied Binder.

Both recipes use a 3×3 Crafting Table or Artisan's Bench. Use quartz, ender pearl, quartz across both the top and bottom of the Binder recipe. Put a finished Lumina Core between two obsidian blocks in the middle. For a Cradle, put gold nuggets in the top corners, two more on either side of an Infused Steel Ingot, and redstone dust between two Polished Crying Obsidian blocks across the bottom. Leave the top center empty.

Keep the overworld's `data/luminancy_souls.dat` with the world. A filled Binder references a single-use record shared across dimensions. A copied item cannot release a second creature. Destroying the item forfeits the creature. Unclaimed records stay in the save because a Binder may be in offline storage. Add unsupported or boss entity IDs to the `luminancy:soul_vessel_excluded` entity type tag.

### Display integration

Depend on `dev.luminancy:luminancy:0.14.2` from local Maven. Use `dev.luminancy.SoulVessel.isVessel(ItemStack)` and `SoulVessel.isOccupied(ItemStack)` on either side. Both return booleans.

On the client, call `dev.luminancy.client.SoulVesselRenderer.render(ItemStack stack, AABB bounds, PoseStack pose, MultiBufferSource buffers, int light, int overlay)` once per slot. Bounds are in the caller's local space. The method centers the shell or preview using the smallest extent and leaves buffer flushing to the caller. Draw the stand separately. No server-side rendering calls or additional keys are needed.

## Shared materials

Craft one Mortar and Pestle at a crafting table. Use ordinary stone and two sticks in this orientation.

| Left | Center | Right |
| --- | --- | --- |
| | | Stick |
| Stone | Stick | Stone |
| | Stone | |

Combine the tool with one completely uncharged Lumite Shard in either crafting grid for **2 Lumite Dust**. The mortar lasts 256 batches (512 dust). Place it on a solid surface for decoration. Picking it back up preserves its wear and name.

Craft one full, unwaxed Oxidized Copper block into **9 Oxidized Copper Ingots**. Cut pieces, stairs and slabs cannot be used. The ingots are separate from ordinary copper.

Add-ons can reference `luminancy:lumite_dust` and `luminancy:oxidized_copper_ingot` directly.

## Infusing Pedestal recipes

| Input | Output | Lumina or mB of Luminall |
| --- | --- | ---: |
| Fabric (any color) | Infused Fabric of the same color | 10 |
| Glowstone Dust | Infused Glowstone Dust | 10 |
| Glowstone | Infused Glowstone | 40 |
| Obsidian | Crying Obsidian | 400 |
| Lumite Shard | Infused Lumite Shard | 50 |
| Steel Ingot (forge:ingots/steel) | Infused Steel Ingot | 50 |

All four corners share the transfer rate. Right-click a corner with an empty hand to retrieve its item. Removing an unfinished item resets its charge. Wrench pickup returns an empty Infuser and drops its corner contents. Hoppers and pipes can insert unfinished inputs and extract completed products on any face. Automated inputs draw from authorized nearby Luminall supplies. A finished item can also be collected into a matching stack with room. Finished items consume no power. On the pedestal, Glowstone and Glowstone Dust fill with the infused texture from bottom to top as they charge.

To craft a Lumina Lantern, surround an infused shard with eight iron nuggets. Craft four Infused Glowstone Dust in a 2 × 2 square for one Infused Glowstone. Silk Touch recovers the block. Other tools yield infused dust, with Fortune capped at four. Craft four Crying Obsidian in a 2 × 2 square for four Polished Crying Obsidian, or use a stonecutter for a one-to-one conversion. Mine the polished block with a diamond or netherite pickaxe. Crying Obsidian and Polished Crying Obsidian both emit zero block light.

## Extraction devices

Craft an Iron Gear, then craft a Mechanical Socket with an iron nugget, an uncharged Lumite Shard and the gear down the center column. Use the socket, five polished deepslate, two gold nuggets and a Lumina Core to craft an octagonal Platform with a beveled rim. Right-click its top or socket with an optical device to mount it. Right-click a free top with an item to display one Sample. Use an empty hand to retrieve it.

Point a hopper into a Platform or connect a Forge item pipe to any of its six faces. A hopper directly above can feed the sample into the beam. All six connections are input-only. The Platform holds one item and accepts the next sample when the extraction cycle ends.

Hold Shift and scroll over a mounted device to rotate it. All four optics turn clockwise in 22.5-degree steps from 0 through 360. The turn takes 0.8 seconds and eases through the first and last tenth. Scrolling stops at either endpoint. Shift-right-click with an empty hand to detach equipment. Use the Luminance Wand in Wrench mode to pack a device. Mirrors and empty devices stack to 64 and face north when placed again. A Resonator carrying Luminall or a focal lens, a Splitter carrying a lens or Dampener, and a Collector holding any Spectra each occupy one slot and keep their contents and facing.

Install a White Focal Lens inside the Resonator. Craft it with eight uncharged Lumite Shards surrounding a glass pane. Supply Luminall by container or pipe. **Simulate** toggles a free white alignment guide four pixels above the tabletop. The guide turns with the nozzle. A spinning white ghost cube marks the first empty sample platform reached along the guide, including after a mirror bounce. Place a sample there to replace the cube. The guide resumes on the far side for downstream alignment. A rising strength-15 redstone signal at the Resonator or its supporting Platform starts an extraction on a clear route for 100 mB and one eligible Sample. Put a repeater at the receiver if a dust line arrives below 15. Release power before triggering again. The white top indicator shows the fitted lens. The chamber turns violet when it contains Luminall and deepens to dark purple at capacity. Mixed beams carry a separate twisting strand for each color. Single-color beams make a broader, slower turn. The animated Spectra material flows along each strand. White spikes pulse around the sample, and brief white arcs trace the active beams. On a successful start, all branches run for 160 server ticks. The sample stays visible throughout the beam and disintegrates just after it goes out. Breaking the route cancels pending collection. The default Resonator capacity is 4,000 mB and its range is 48 cells.

If extraction paths cross or share a stretch of beam, the attempted network flashes for half a second. Red sparks mark each conflict as the Resonator shuts down. The Resonator uses 5 mB of Luminall for that startup attempt. The Sample stays on the Platform. An extraction already running keeps going. Use Simulate to inspect the route, adjust the optics, then pulse the Resonator again. White alignment guides can cross any beam.

The white extraction beam deals 8 HP on contact once per living entity per cycle. Colored beams deal damage on contact and can hit again every 20 ticks while touched. A mixed beam deals 4 HP and a pure beam deals 2 HP before armor and enchantments. If an entity touches two legs at a device junction, the strongest contact applies for that tick. Creative and Spectator players are exempt. The alignment preview and the white burst around the sample are harmless.

A Mirror reflects each strand at full width from its silver face. The Splitter has a translucent, pale-blue glass prism with a brighter rim. A Splitter sends the strongest Spectra left and the remaining Spectra right. A fitted colored lens sends only its matching Spectra left, even for a pure beam. All other Spectra travel right. Craft each colored lens with one White Focal Lens and the matching dye (Purple Dye for Essentia). A Dampener absorbs the right output. A Spectra Collector accepts a pure beam matching its stored color or any pure beam when empty. The beam dissolves inside a receiving Collector. Mixed beams and beams a Collector cannot accept pass through to the next block or device. Jade displays the incoming SU during extraction. A wand-packed Collector shows its stored Spectra in its chamber. Hover over the item in inventory or look at the mounted Collector with Jade to see the Spectra name and stored SU.

Right-click the Collector with a Reservoir to draw committed Spectra. A Collector holds at least 2,000 SU and a Reservoir holds 1,000 SU by default. Use an empty Transference Vial on a placed Reservoir to draw up to 100 SU. Use a filled vial to deposit into an empty or matching Reservoir. Look at a placed Reservoir with Jade to see its Spectra name, stored SU and capacity. You can also inspect it with an empty hand. Wrench pickup preserves stored SU.

## Luminancy Vestments

Craft two rolls of Fabric with wool in the center and three String in each of the top and bottom rows. The Infuser converts one roll for 10 Lumina or 10 mB of Luminall. All 16 wool colors carry through. Existing plain Infused Fabric counts as green. A saved Infuser with wool in progress keeps its payment and finishes in the wool's color.

Craft one Vestments Bench at the Artisan's Bench with 100 mB Luminall and 25 SU Vita. Place it with two spaces free. The roll and runner keep the color of the Infused Fabric, including after pickup.

| Left | Center | Right |
| --- | --- | --- |
| String | Infused Fabric | Shears |
| Dark Oak Planks | Crafting Table | Dark Oak Planks |
| Dark Oak Planks | Empty | Dark Oak Planks |

Use either half. Select a garment and put the functional materials in either order. Choose a separate stack of Infused Fabric for each row. Drag the preview to rotate it. **Craft!** makes one piece. Changing the selection returns unspent materials. Closing the bench also returns any completed garment.

| Garment | Functionality | Infused Fabric by region |
| --- | --- | --- |
| Hat | Mechanical Socket, Gold Ingot | Crown 4, Brim 2 |
| Robes | Lumina Core, Gold Ingot | Torso 3, Shoulder Mantle 2, Sleeves 2, Lower Robes 2 |
| Leggings | 2 Leather, Gold Ingot | Legs 4, Waistband 2 |
| Boots | 2 Leather | Body 2, Cuffs 2 |

A full set costs 25 Infused Fabric, 4 Leather, 3 Gold Ingots, 1 Mechanical Socket and 1 Lumina Core. Each piece can be worn separately. Existing and newly crafted pieces start at Novice, with their original appearance.

Hold the Hat in your main hand and an Oculus Lens in your offhand. Sneak and right-click in the air to install the lens. Sneak and use the held Hat again to remove it. The Mechanical Socket keeps its original item ID, `luminancy:platform_socket`.

Equip the Hat and press **I** to lower the lens from above. Press **I** again to lift it out of view. Change the binding under Controls → Key Binds → Luminancy → Toggle Oculus Lens. The Hat tracks the block you look at, or your offhand item when you look into open air. Both hands remain usable. The Hat and handheld Oculus share the same two-second scan time and Librum discoveries.

## Oculus and Librum

With the Oculus in your main hand, hold Use to raise the lens. It follows your aim continuously until you release Use. Moving to a new target starts its scan automatically. A block within reach takes priority over the item in your offhand. Aim into open air to examine the offhand item. With no subject, the lens stays clear and no scan starts. The name of the subject appears above the center of the glass during the scan and remains visible with the result. Keep the same subject in focus for two seconds. The matching circles on the rim brighten and show the names of the Spectra you discovered. Later scans of the same material show the result immediately, including when switching between a placed block and its item form. Discoveries belong to the player and survive rejoining. Scanning leaves the material intact and costs no Lumina.

### Guide and bookmarks

The first uncharged Lumite Shard unlocks the Librum recipe. Craft one Book and one uncharged shard in either grid to make one Librum before you have an Infuser. Partly charged and infused shards are ineligible. Right-click any copy to read it. Crafting your own copy unlocks Open Librum (K by default). Existing copies and previously earned shortcuts continue to work.

The violet Guide ribbon opens twelve chapter maps. Choose a chapter, drag the map, and scroll over it to zoom. Green checks mark completed steps, gold marks ready steps and gray marks later steps. Click any step to read its instructions. Escape closes the detail first. Reading position is local to this client session, world and reader.

| Bookmark | Personal milestone |
| --- | --- |
| Catalog | Craft the handheld Oculus |
| Imbuements | Complete a valid Imbuement Altar, including all seventeen components |
| Alchemy | Place an Alchemy Table |
| Spells | Place a Wand Crafter |

Guide history is stored per player in the overworld knowledge file. Equipment removal, death and the knowledge reset command leave construction milestones in place. Guilds share records as before. They grant no construction credit. The Catalog's gem filters select Spectra. A question mark shows presence until analysis measures SU. The Alchemy bookmark lists successful reactions, including those shared by Guild members.

On upgrade, the server checks personal crafting and mining statistics, existing records and current equipment. Returning readers can open a working station or use a formed Altar with a valid tool to recover missing construction history. If there is no reliable record, repeat the action. For example, craft an Oculus if the crafting statistic is missing. Carrying a station or visiting a base grants no bookmark.

Right-click an empty lectern with a Librum to place it. Right-click again to read your own discoveries, even with an empty hand. Closing the screen leaves the book in place. Select Take Book to retrieve it. Reading a shared copy does not unlock the K shortcut.

The Resonator uses the Spectra Catalog bundled in the mod. One Oak Planks sample yields 2 Vita SU. One Diamond yields 40 Impetus, 50 Nexus and 10 Essentia SU. Route each Spectra color to its own Spectra Collector.

To update the built-in yields, download the data pack from the Spectra Catalog, replace `src/main/catalog/luminancy-spectra.zip`, and run `.\gradlew.bat clean build`. Gradle expands the profiles into the JAR. Worlds can add or override individual profiles under `data/luminancy/spectra/items/<namespace>/<path>.json` or `data/luminancy/spectra/blocks/<namespace>/<path>.json` in a data pack. Each object maps lowercase color names to positive whole SU. An item definition takes precedence over its block definition. The seven Spectra in tie order are Impetus (red), Ignis (orange), Lux (yellow), Vita (green), Nexus (cyan), Spatium (blue) and Essentia (violet). White is the source beam.

Carrying a light-emitting block or a container of luminous fluid in either hand lights nearby terrain and entities. Dropped items use the same emission. The client reads the block state or Forge fluid level, including for modded items. Mods can supply stack-specific emission for other items through the Forge client event `CarriedLightEvent`. Moving light affects rendering. Placed sources use Minecraft’s gameplay light levels.

Single-color Spectra beams are one texture pixel narrower than the white source beam. A thin black circle around a black dot marks the splitter input. Each output leaves the glass at its full diameter, and mixed strands keep their relative positions. Colored beams tint nearby surfaces out to 5.5 blocks. The standard Forge terrain renderer applies and removes this light on the same frame as the beam. The white beam dissolves into the sample beneath a compact, pulsing white flare.

## Orrery and Guilds

Use matching 0.10.4 builds on client and server. Back up the world before upgrading. The server stores personal discoveries, analysis jobs, Guilds and notes in the overworld's `data/luminancy_knowledge.dat`. Keep this file with the world. On first login, old Oculus records retain their discoveries. Only an explicit completed analysis unlocks the recorded amounts. Older scans lack timestamps, so their initial backlog uses registry key order. New scans use discovery order.

Craft the Orrery at the Artisan's Bench using 100 mB Luminall and 25 SU Essentia. Use an empty Fluid Tank.

| Left | Middle | Right |
|---|---|---|
| Copper Ingot | Oculus Lens | Copper Ingot |
| Copper Ingot | Lumina Core | Copper Ingot |
| Dark Oak Planks | Empty Fluid Tank | Dark Oak Planks |

Allow two blocks across and two high for the Orrery, Alchemy Table and Wand Crafter. Either side accesses the same inventory. The Artisan's Bench needs one block across and two high. Older cabinets extend to the right once both spaces are free. Existing workstations under a ceiling keep their contents and function. The fittings appear when the space above is clear. Insert any Librum and supply Luminall through a pipe or compatible container. The Orrery measures the inserter's unverified discoveries in order. The book stays in the slot. The machine works while its chunk ticks, including while the player is offline. Removing the book pauses the job. Reinsert a Librum to resume paid work. Additional machines coordinate the same job.

Press **G** or use **Guild** in the inventory to create a Guild, invite a player or respond to an invitation. Members share material discoveries and completed analyses, including prior knowledge when they join. Leaving retains everything already learned. Guild members share learned spells and Alchemy records as well. Shared spells can be prepared without another Learn payment. Each Wand retains its own rank, charge, prepared slots and selection.

## Magical progression

Use the Artisan's Bench to upgrade an Altar with its predecessor in the center. The current Altar and the actual initiating Wand each need the ability's minimum rank. Existing installed Imbuements keep working.

| Rank | New abilities | Prepared spells | Thread for clothing |
|---|---|---:|---|
| Novice | Barkcraft, Pathfinding, Cultivation | 3 | Base craft |
| Apprentice | Magnetism, Replanting, Harvest, Siphon, Frostbind | 5 | Infused |
| Adept | Auto Smelt, Compression, Resowing, Pollination | 6 | Gilded |
| Expert | Tree Felling, Excavation, Sifting, Execution | 9 | Prismatic |
| Master | Vein Mining, Afterimage, Chain Lightning | 10 | Celestial |

Craft thread at the Artisan's Bench. Select the up arrow at the Vestments Bench and supply a garment, the next thread and Lumina Cores. The Hat costs 3 thread and 1 core, Robes 5 and 2, Leggings 2 and 1, Boots 2 and 1. A full step costs 12 thread and 5 cores. Colors, names and an installed lens carry over.

The Alchemy Table and Wand Crafter each accept 2,000 mB of Luminall by pipe or container. Only the Wand Crafter uses seven 100 SU mini-tanks. Click one with a Transference Vial to deposit or recover Spectra. Duplicate colors combine for payments.

**Alchemy Table** — In an Athanor, combine one Diamond, Amethyst Shard or Emerald with Sugar, Gunpowder, 100 mB of Luminall and 10 SU of a single Spectra. In five seconds you get its Transmutation Crystal with 256 durability. Each has its own cut. The Ignis crystal is the flame in the mist.

Change equipment in the four slots left of the Alchemy Table inventory. Shift-click a Vestment to equip it in an empty slot. Changing equipment during a reaction cancels it without spending ingredients. Wear all four Vestments. Your lowest piece sets the maximum reaction rank. Insert one material stack in Source and one Transmutation Crystal in the mist. Hover over Transmute for requirements. Click Transmute for one batch. A success records that direction under Alchemy for you and your Guild. Discover the reverse separately.

Click the lock beside Transmute to keep processing while the table is open, including new Source items. Processing pauses when Output is full or a requirement is missing and resumes when ready. Click the lock again to finish just the current batch. Stop cancels the current batch and unlocks. Closing the table also stops automatic processing.

| Minimum rank | Luminall (mB) | Crystal wear |
|---|---:|---:|
| Novice | 10 | 1 |
| Apprentice | 25 | 2 |
| Adept | 50 | 4 |
| Expert | 100 | 8 |
| Master | 200 | 16 |

A batch takes 30 ticks before bonuses. The Hat shortens this time, Robes save Luminall, Leggings reduce wear and Boots reduce fracture risk. Time and fluid round up. Fractional wear stays on the crystal. Normal exhaustion still produces the result. A fracture destroys the crystal and spends the batch and fluid without a result or discovery. Base risk is 0.25% per batch, reduced to 0.20% by Master Boots at default settings.

**Wand Crafter** — Craft assembles a crystal, housing, handle and cap. Alternatively, insert an existing wand on the left and supply only the replacements. Drag the preview to rotate it. Apply Changes returns each displaced part to your inventory. Leave enough room for all returns. Switching tabs or closing cancels pending changes.

The Infused Lumite Shard is the basic crystal. In the Athanor, use 100 mB of Luminall and 10 SU of one Spectra to color a loose shard in five seconds. Upgrade a colored crystal one rank at a time at the Artisan's Bench with the listed materials, Luminall and a Spatium vial. Fit the upgraded crystal directly, or swap in a spare shard first to free the crystal you want to upgrade. Only the installed crystal determines rank. Housing, handle, cap and color are cosmetic. Lowering rank caps the charge and leaves unavailable assignments dormant until the crystal supports them again.

**Learn** shows eligible spells and their costs. Insert the ingredients, supply Spectra and Luminall, select Learn and take the finished wand. **Attune** assigns a learned spell to a slot. Clear Slot removes that assignment. Hold **V** to see every attuned spell by name. Click once to toggle a spell in the rotation. Click the same spell again to enable and select it. **Enable All** and **Disable All** keep the slot assignments. Release **V** and right-click to cast. Sneak and scroll retains Luminancy Automatons mode selection.

Tap **V** to cycle forward in slot order or **Shift + V** to go back. Gold marks the active spell, lilac marks enabled spells, and grey marks disabled spells. The active name appears above the wand bar. Turn on `wandHud.skipCoolingSpells` in the client config to skip spells on cooldown when cycling. The Librum spell list also sorts by Rank and Spectra.

When upgrading from an older version, re-attune any previously assigned numeric slots. The wand keeps its rank, parts, name and Lumina.

### Costs and timing

The Athanor makes one Flux from two Amethyst Shards, two Glowstone Dust, 200 mB Luminall and 25 SU Essentia in 10 seconds. Combine one Prismatic Thread, one Nether Star and one Flux at the Artisan's Bench with 500 mB Luminall and 80 SU Essentia for four Celestial Thread.

Each rank adds ten spells. The 50 Learn recipes in `data/luminancy/recipes/magic` define ingredients, learning time, casting cost and cooldown in ticks. Each spell has its own cooldown. Hold V with an empty Wand to see its unprepared state.

Orrery analysis takes 0.3 seconds plus 0.2 seconds per SU up to 25 SU. Above 25 SU add the square root of total SU to 0.3 seconds. The limit is 60 seconds. Fuel is 1 mB plus the whole part of half the square root of total SU, paid during analysis. Existing paid jobs retain their quote. Each garment rank above Novice adds 5 percentage points to its Alchemy benefit by default.

## Artisan's Bench

Craft the Bench at a crafting table. Place an empty Transference Vial between two Copper Ingots in the top row, a Crafting Table between Dark Oak Planks in the middle, and an empty Fluid Tank between Dark Oak Planks in the bottom row.

The Bench supports ordinary 3×3 crafting without a cost. Each player has a separate grid. The installed vial and 1,000 mB Luminall supply are shared. Use a container or a pipe on any face to supply Luminall. Taking a special result spends the listed resources and leaves the vial installed.

| Result | Ingredients | Luminall | Spectra |
|---|---|---:|---|
| Wand Crafter | Wand Head between Gold Ingots, Lumina Core between Copper Ingots, empty Fluid Tank between Dark Oak Planks | 250 mB | 25 SU Spatium |
| Alchemy Table | Brewing Stand between Copper Ingots, Lumina Core between empty Transference Vials, empty Fluid Tank between Dark Oak Planks | 250 mB | 25 SU Nexus |
| Imbuement Altar | Infused Glowstone between two Infused Steel Ingots, Lumina Core between two Diamonds, three Polished Crying Obsidian on the bottom | 250 mB | 25 SU Essentia |
| Attraction Catalyst | Catalyst Base and Block of Iron | 25 mB | 10 SU Nexus |
| Expansion Catalyst | Catalyst Base and TNT | 25 mB | 10 SU Spatium |
| Combustion Catalyst | Catalyst Base and Fire Charge | 25 mB | 10 SU Ignis |
| Propagation Catalyst | Catalyst Base and Repeater | 25 mB | 10 SU Essentia |
| Compaction Catalyst | Catalyst Base and Piston | 25 mB | 10 SU Lux |
| Growth Catalyst | Catalyst Base and Bone Meal | 25 mB | 10 SU Vita |
| Separation Catalyst | Catalyst Base and Iron Bars | 25 mB | 10 SU Essentia |
| Passage Catalyst | Catalyst Base and Leather | 25 mB | 10 SU Vita |
| Sweep Catalyst | Catalyst Base and Feather | 25 mB | 10 SU Impetus |
| Diffusion Catalyst | Catalyst Base and Honeycomb | 25 mB | 10 SU Lux |
| Perception Catalyst | Catalyst Base and Prismarine Crystals | 25 mB | 10 SU Lux |
| Traction Catalyst | Catalyst Base and Lead | 25 mB | 10 SU Impetus |
| Acceleration Catalyst | Catalyst Base and Sugar | 25 mB | 10 SU Impetus |
| Insight Catalyst | Catalyst Base and Spyglass | 25 mB | 10 SU Essentia |
| Renewal Catalyst | Catalyst Base and Golden Apple | 25 mB | 10 SU Vita |
| Quenching Catalyst | Catalyst Base and Snowball | 25 mB | 10 SU Vita |
| Soul Binding Catalyst | Catalyst Base and Soul Sand | 25 mB | 10 SU Essentia |
| Displacement Catalyst | Catalyst Base and Ender Pearl | 25 mB | 10 SU Spatium |
| Absorption Catalyst | Catalyst Base and Ghast Tear | 25 mB | 10 SU Vita |
| Conduction Catalyst | Catalyst Base and Lightning Rod | 25 mB | 10 SU Lux |
| Rupture Catalyst | Catalyst Base and Pointed Dripstone | 25 mB | 10 SU Impetus |

Make each Catalyst Base in the Athanor with four Sugar, four Clay Balls, one brewed potion, 250 mB Luminall and 25 SU Essentia. The 15-second cycle returns one Glass Bottle. Water Bottles do not work.

## Ritual setup

Craft 11 batches of Ritual Platform Bricks (eight Stone Bricks around Infused Glowstone Dust per batch) for 99 bricks. Place 57 directly. Craft 30 into 20 Ritual Platform Stairs in five batches. Combine four more in a cross around one Infused Lumite Shard for four Ritual Cornerstones. Eight bricks remain.

1. Place the four Cornerstones at the corners of a level 9×9 square, with seven spaces between each pair. The fourth starts the floor guide.
2. Fill the inner 7×7 with bricks. Count each edge from 1 to 9, including both Cornerstones. Put full bricks at 3 and 7. Put straight, bottom-half stairs at 2, 4, 5, 6 and 8. The low step faces out and the high step faces the center. **For an existing flat platform, replace just these 20 edge bricks with stairs.** Leave the equipment and supplies in place.
3. Once the floor matches, the guide shows the equipment. Put an Imbuement Altar of any rank in the center, eight Ring Foundations around it and one Pylon on each full edge brick. You can build in any order.

White previews show missing blocks. Red marks a wrong block or stair orientation. Green briefly confirms a correction. Hold any platform block, Cornerstone, Altar, Ring Foundation, Pylon or Luminance Wand in either hand to recall the guide. When all 98 blocks match, the glyphs and stair edges light up, a white ring expands once and three dim purple rings appear. No supplies are needed to form the structure.

Place a compatible item or block on the Altar. Right-click the Altar with an empty hand, choose a tab and click **Select**. Installed tabs still show their details. To retrieve an item, right-click the floating item or Shift-right-click the Altar with an empty hand. Shift-right-click a Pylon with an empty hand to retrieve its attachment.

Mount Reservoirs and one matching finished Catalyst on the Pylons. Keep three blocks above the Altar and two above each attachment clear. Spectra Ducts can refill mounted Reservoirs while idle. Right-click a Reservoir with another to pour into it. An empty held Reservoir draws instead. Shift-right-click to place a Reservoir without transferring SU. Transfers stop at capacity and never mix Spectra. Active rituals lock their supplies.

Mounted Catalysts float and rotate above the Pylon. Aim at the Catalyst to identify it in Jade. Aim at the Pylon to see its attachment and any stored Spectra. Shift-right-click the floating Catalyst with an empty hand to retrieve it.

The [playtest checklist](PLAYTEST.md) lists the 279 combinations, their commands and controls across 78 families. The original five families are listed below.

| Item | Available Imbuements |
| --- | --- |
| Pickaxe | Excavation, Auto Smelt, Vein Mining, Magnetism, Compression |
| Axe | Tree Felling, Replanting, Auto Smelt, Barkcraft, Magnetism |
| Shovel | Excavation, Pathfinding, Auto Smelt, Magnetism, Sifting |
| Hoe | Cultivation, Harvest, Resowing, Pollination, Magnetism |
| Sword | Afterimage, Siphon, Frostbind, Chain Lightning, Execution |

The Altar shows two to five choices for the current target. Each installation requires a Wand and Altar of the listed rank or higher and one matching finished Catalyst. For installations one through five, add 0, 100, 200, 400 or 800 SU to the smallest positive base amount. Break ties in the order Impetus, Ignis, Lux, Vita, Nexus, Spatium, Essentia. Disabled abilities count. Split larger amounts across multiple Reservoirs. A stack of identical arrows, spectral arrows or firework rockets takes one payment for up to 64. Other targets take one unit per ritual. Amber rings indicate missing requirements. The selected name rotates above the item. When the rings turn white, right-click the Altar once with a Luminance Wand without sneaking.

### Luminancy Wheel

Hold **V** with the imbued item selected. For a placed block, empty your main hand and aim directly at it. Hover for a description and left-click a sector to switch that ability on or off. **Enable All** and **Disable All** affect only this target. Release the key or press Escape to close. You can change or clear the binding under Options → Controls → Key Binds → Luminancy.

The item keeps its settings when dropped, traded or stored. Disabled abilities stay installed and still count toward ritual costs. New Imbuements start enabled. Each enabled ability adds a small solid-color inlay on supported models.

Pathfinding clears low plants, flowers, grass and bushes from grass blocks along the path. Aim at the plant or the ground. Solid obstacles and protected plants stop the path. Sneak to flatten just one block.

Sneak to mine, dig, fell, strip, make a path, till, harvest, plant or apply bone meal to a single target. Sneaking leaves saved settings and colors unchanged. Vein Mining joins face-connected ore to the Excavation plane. Silk Touch skips Sifting and Auto Smelt. A Sifting find replaces the ordinary drops. Hold the pickaxe to compress collected materials when both crafting directions match. Cut a trunk at the base to fell a tree and carry matching saplings to replant. Use the Hoe with seeds in your offhand for Resowing or bone meal in your offhand for Pollination.

Chain Lightning has a 20% chance to arc to up to three additional hostiles on a direct sword hit. Each jump deals 4 magic damage within six blocks. The bolts briefly light nearby surfaces and produce one crack per chain.

The ritual lasts 12 seconds. The Pylons crank as they rise and lower. A rushing sound follows the Spectra around all three rings. At 9.5 seconds the Catalyst strikes the spinning outer ring with a flash, quiet thunder and a slight camera shake nearby. The Altar consumes the required Spectra and Catalyst on impact. An interruption before the burst costs nothing. After the burst the result and payment are permanent. The rings spin for another second and then settle. Repeat with a new selection for each additional Imbuement.

## Extraction Platform

Point a hopper into the side of a Platform or connect a Forge item pipe to its side or underside. Leave the block above it clear for the sample and beam. The Platform accepts one item, keeps it on display, and can accept the next sample when the extraction cycle ends.

## Luminance Wand

Craft the Novice Wand Head with an Infused Lumite Shard above a Lumina Core and one iron ingot on either side of the core. Put the head at the upper right, a stick in the center, leather at the middle right and an iron ingot at the lower left. The empty Novice wand starts with the shard, Pronged Housing, Wrapped Handle and Flat Cap.

Sneak and right-click a Platform, Reservoir, Infusing Pedestal, Fluid Tank, Collector, Drain or Lantern to pack it. A click confirms pickup. The item goes into your inventory or drops at the block if your inventory is full. Fluid, Collector stand items and infusion progress travel with the equipment. The Creative Luminall Tank requires Creative mode. Wrench actions are free even when the wand is empty.

Wand capacity rises from 100 Lumina at Novice to 250 at Apprentice, 500 at Adept, 1,000 at Expert and 2,000 at Master. Upgrades preserve the charge without filling the new space. Charge travels with the item, including through chests and player handoffs. Death follows the normal inventory rules. Old character balances are ignored. Existing wands without charge data start empty.

Harvest natural logs, mature crops or other eligible plants. Orbs seek the nearest eligible player within eight blocks, filling the selected wand first and then other hotbar wands in slot order. You can keep using your axe. Offhand and backpack wands cannot collect. If no player can accept the orb, a nearby Lumina Collector can convert it to Luminall. Authorized automated mature crop breaks within Collector range also release orbs. Unclaimed orbs expire after ten seconds at normal tick speed.

Only the selected wand can supply an Infusing Pedestal within the donor range (four blocks by default). A pedestal can also draw from authorized loaded Fluid Tanks or Collectors within eight blocks. Right-click a Fluid Tank containing Luminall with the selected wand to charge it immediately. Right-click a Lumina Collector with a wand to place it on the stand. It charges as Luminall becomes available. Right-click again to retrieve it at any time. Each whole mB supplies one Lumina. No other wand receives the charge.

The HUD shows the selected wand and a purple Lumina bar. During a spell cooldown, the wand turns gray and regains color from cap to tip. Switching spells shows the cooldown of the selected spell. Hover over the wand in your inventory to see current and maximum Lumina. In the client config, under `[wandHud]`, set `position` to `BOTTOM_LEFT` (default) or `BOTTOM_RIGHT`. Set `orientation` independently to `HORIZONTAL` (default) or `VERTICAL`.

Wrench is the standalone wand's only mode. Sneak-scroll moves through the hotbar. With Luminancy Automatons 0.24.0 installed, sneak-scroll selects Assign, Protect, Revoke or Wrench.

## Collecting and storing Luminall

One mB of Luminall equals one Lumina. Place a Lumina Drain over a Fluid Tank and stand on it with a wand selected to deposit up to 10 whole Lumina per second. Fractional charge stays in the wand. A Fluid Tank holds 8,000 mB. Sneak and right-click it with both hands empty to pack it for transport. The inventory icon shows the stored fluid and fill level. Breaking a Fluid Tank discards its contents. Luminall leaves no puddle.

Craft a Lumina Collector with four stone, two uncharged shards and an empty Reservoir. Sneak with both hands empty while looking at it to see its range. Collectors share nearby sources. Finite plants and crops eventually die. A Collector holds 4,000 mB. Place a Fluid Tank on top or use an empty bucket on the Collector once it holds at least 1,000 mB.

## First steel and the Athanor

With JEI installed, click the Athanor progress arrow to view loaded recipes, quantities and processing times. JEI is optional. The Athanor, Resonator, Splitter and Vestments Bench share walnut and copper controls.

Use empty Reservoirs in the Lumina Collector, Resonator, Spectra Collector and both Reservoir positions of the Athanor. Even 1 SU prevents crafting. A Fluid Tank is unnecessary for the first batch. Right-click the Lumina Collector with an empty iron bucket at 1,000 mB. Use the filled bucket on the Resonator. Refill the returned bucket with another 1,000 mB and use it on the Athanor. Extract Ignis with a Resonator and Spectra Collector. Use a Transference Vial to move Ignis from storage into the Athanor. Use an empty vial to retrieve unused Spectra.

The Athanor holds 4,000 mB of Luminall and 1,000 SU of a single type. Put one iron ingot and four coal in any of its six input slots. After 300 ticks it consumes the ingredients, 250 mB and 25 SU of Ignis, and outputs one Carbonized Iron. Smelt or blast it for a Steel Ingot. Four batches use one bucket of Luminall, 100 SU, four iron and sixteen coal. The machine repeats while supplied and stops when the output is blocked. Hoppers and handlers can supply ingredients and extract finished products. Every face accepts Luminall and none dispenses it.

Craft each coal or charcoal into eight matching pieces. Recombine eight of one kind to recover the parent. Each piece burns for one eighth of the parent fuel time. The Athanor recipe requires full coal.

## Connected tanks and transport

Fluid Tanks have black frames and hold 8,000 mB each by default. Spectra Tanks have thin gold frames and hold 16,000 SU each. Compatible neighbors share capacity. Contents fall, then spread sideways. An inlet fills locally, then upward, then into remaining group space. A wet outlet draws from the highest continuously filled cell above it first. A dry upper outlet cannot draw from below.

Right-click with an empty Reservoir or Transference Vial to draw Spectra, or a filled one to deposit it. Hold Shift to bypass the transfer. You can place a Reservoir against another while keeping each one's contents. Pack a Fluid Tank to keep its local fluid. Pack a Spectra Tank or mine it with a pickaxe to keep its local SU.

Filled Spectra Tanks, Creative Spectra Tanks, placed Reservoirs and active Spectra Ducts emit level 6 light in the color they contain. Idle ducts stay dark. Fluid Tanks use the fluid's own light level, including 15 for lava and 0 for water.

Use the Luminance Wand in Wrench mode on either system.

- Right-click the body to change the connected run. Spectra Ducts cycle from white Off through Impetus, Ignis, Lux, Vita, Nexus, Spatium, Essentia and Any Spectra. A fixed color can seed an empty receiver. Spectra Collectors only supply.
- Any Spectra can fill empty Spectra Tanks and Reservoirs with any available color. Colors without a destination get priority. When several colors are available, each pump starts at most one empty tank group or Reservoir so other colors can use the rest. Each group or Reservoir keeps its color until completely empty. An Athanor still needs matching contents.
- Fluid Pipes start white and Off. Click to enable purple Flow. They carry one compatible Forge fluid per batch, including water, lava and Luminall. Machines that require Luminall still accept only Luminall. Existing pipes start in Flow after upgrading.
- Click near a seam to separate just that joint. Aim anywhere along a missing arm with the Wrench to preview it. Right-click to reconnect matching runs. Click a device end to cycle Flow-through (receive), Pull (extract) and Blocked. Click the missing arm to restore Flow-through. Off preserves these settings. Shift-right-click with the Wrench to recover one neutral segment.
- Each Pull has its own limit. Two active Pulls can double throughput when there is enough supply and space. Extra receiving contacts share the available amount.

| Transport | Per Pull every 5 ticks | Per Pull at 20 TPS |
| --- | ---: | ---: |
| Spectra Duct | 100 SU | 400 SU/s |
| Fluid Pipe | 100 mB | 400 mB/s |

## Upgrading from 0.3

Luminancy runs on its own. For worker villages, install Luminancy Automatons 0.24.0 and Luminancy 0.14.1 or later on the server and all clients. Start a new world for this add-on. The registry namespace changed to `luminancy_automatons`. The add-on supplies the Luminall Bottle. Luminancy supplies Coal Pieces and Charcoal Pieces.

## Operator testing commands

Use `/luminancy` as a player with operator level 2 or higher. A single-player world owner needs cheats enabled. Survival and Creative both work. Item commands use the selected hotbar slot. Tank commands use the block under the crosshair. Tab shows choices from loaded recipes and registries.

| Command after `/luminancy` | Result |
| --- | --- |
| `imbue <id or all>` | Add one or all missing compatible Imbuements to the selected item. With an empty main hand, aim at a placed block within reach. Existing disabled settings are preserved. Hover over a target icon in the Librum to read its controls. |
| `unimbue <id or all>` | Remove installed Imbuements, including disabled ones. |
| `rank <rank>` | Set a Wand, Vestment or Altar rank. Lowering a Wand's rank caps its charge and restricts prepared spells. |
| `charge <amount, full or empty>` | Set whole Lumina on the Wand. |
| `learn <spell or all>` | Learn eligible spells without preparing them. Guild members share the results. |
| `prepare <spell> <slot>` | Assign a learned spell to a slot from 1 to the wand's limit (10 at Master). |
| `cooldown clear` | Clear the player's active spell timers. |
| `spectra <type> <amount>` | Set total SU in a connected Spectra Tank group. |
| `fluid <type> <amount>` | Set total mB in a connected Fluid Tank group. Empty the group before changing type. |
| `analyze <id or all>` | Complete analysis in the Librum for the player and their Guild. |
| `inspect` | Read the targeted machine's state or the selected item's details. |
| `reset knowledge` | Clear personal research and pending work. Guild members retain shared discoveries and spells. |

For example, use `/luminancy fluid lava 30500` on four connected Fluid Tanks. Use `/luminancy inspect` to compare the targeted Fluid Tank with the group and each member. Use `/luminancy fluid lava 0` to empty the group.

The dedicated-server integration checks in `src/test/java/dev/luminancy/CommandChecks.java` change player inventories, knowledge and blocks. Run them only in a disposable Forge world. On the server thread, call `new CommandChecks(operator, other, pos).runAll()` with two fresh players, one operator and one non-operator in Creative, and a clear test area. Place the operator at the center of the block three blocks south of `pos`, facing north. Provide a solid floor one block below `pos` extending at least four blocks in each direction. The checks leave a group of four Fluid Tanks with 31,500 mB of lava and an isolated Spectra Tank with 1,742 SU three blocks west for reload checks.

## Build and run

Install a JDK 17 and run these commands from the repository root. The first build downloads Forge and the official Minecraft mappings.

```powershell
.\gradlew.bat clean build
.\gradlew.bat runClient
```

The production JAR is `build/libs/luminancy-<version>.jar`. On macOS or Linux, use `./gradlew`. Development client data goes in `run/client`. To test a dedicated server, run `runServer` with the same wrapper. Its data and Minecraft EULA file go in `run/server`.

### Add-on compatibility

For every Luminancy update, keep the four checkouts side by side as `Luminancy`, `LuminancyAutomatons`, `LuminancyDeco` and `LuminancyChimera`. From the Luminancy root, run

```powershell
.\gradlew.bat checkAddons
```

This builds Luminancy, publishes its current version to local Maven and builds all three add-ons against it. A fresh Forge server under `run/addons/` runs Luminancy Automatons bottle and tank checks, Deco's GameTests including crafting with Luminancy items, and Chimera's dependency and registry checks together. Luminancy Automatons supplies the GuideME runtime. Test Luminancy separately without add-ons as well.

Standalone builds need only the Luminancy checkout. Install each mod's production JAR separately from its own `build/libs/` directory. The JARs under `run/addons/` contain test code and are only for the development server.

Add-ons importing the former fluid Reservoir classes must rebuild against LuminallTankBlockEntity, LuminallTankBlock and LuminallTankItem. Existing tank and Lumina Collector registry IDs and saved fluid data are preserved.

Automated checks use a separate Forge instance with disposable worlds under `run/`. Run dedicated-server checks in the background with `runServer` (configured with `--nogui`). Run graphical checks in an isolated background desktop session.

## Install in CurseForge

On Windows, the installer requires Python 3.11 or newer to read Forge's TOML metadata. To deliver a tested build to both Rackworks Tester and Luminancy, supply the SHA-256 recorded during testing.

```powershell
.\tools\install_release.ps1 -TestedHash $testedHash
```

Both instances must already exist under `%USERPROFILE%\curseforge\minecraft\Instances`. Closed profiles update immediately. A running profile gets a separate background installer that waits for the game to exit and logs its result under `run/`. Each installer backs up older copies to `.luminancy-backups` inside its profile, then checks the installed mod count and SHA-256.

For one profile, run `.\tools\install_test_instance.ps1 -InstanceDirectory 'C:\path\to\instance' -TestedHash $testedHash`. Use the instance root containing the `mods` directory. This command waits for that profile to close.

If the instance includes Luminancy Automatons, update it to 0.24.0 or later before launching.

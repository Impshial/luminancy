# Luminancy 0.15.0

- Moved animated axe felling and the shared timber API into Luminancy. The Tree Felling imbuement still harvests logs directly. Use Automatons 0.24.1 or newer for worker integration.
- Added Wisps, Lumirays, Nests and their Brood, Lumideer, White Widows, Nethermares, Ender Jellies and Ender Cubes.
- Added reusable Sample Jars for capturing Wisps and extracting 250 SU on a Platform.
- Added venison, antlers, Infused Apples and Antlers, membranes, Nest Hearts, Nether Silk and Webs, Ender Gel and teleporting Gel Blocks.

# Luminancy 0.14.7

- Added optional Binder reservations, settlement recovery and shared ritual rendering for add-ons.

# Luminancy 0.14.6

- Added a read-only Binder check so add-ons can verify live captures without releasing creatures or reading private records.

# Luminancy 0.14.5

- Rebuilt the 9×9 Imbuement Altar floor with 57 full bricks, four Cornerstones and 20 inward-facing stairs. On a flat platform, replace edge positions 2, 4, 5, 6 and 8 on every side, counting each corner as 1. Existing equipment and supplies stay in place.
- Added a two-stage guide for construction and repairs. Place the fourth Cornerstone to start it. Hold any building component or a Luminance Wand to recall it.
- Completing all 98 blocks lights the glyphs and stair edges and sends out one white ring. Updated the Librum layout and material counts. Clients and servers need the same updated guide protocol.

# Luminancy 0.14.4

- Fixed flickering placement highlights on the Imbuement Altar guide and shared the renderer with Chimera.
- Fixed the screen bounds reported to JEI by the Wand Crafter, Orrery and Alchemy Table. Scaled add-on screens can use the same layout.

# Luminancy 0.14.3

- Added Ritual Platform Stairs. Six Ritual Platform Bricks craft four stairs. The Imbuement Altar still needs its full 9×9 floor.
- Added server-side access to Soul Cradle inventories and a cancellable redstone release event for add-ons.

# Luminancy 0.14.2

- Renamed the portable creature container to Binder. Existing items and creatures keep their original data.
- Added the cube model, floating Soul Cradle display and Jade contents line. Cradles accept Binders from either hand while sneaking.
- Added a whoosh on capture and release. Binder health now shows current and maximum HP without an icon.

# Luminancy 0.14.1

- Updated spell targeting, Binder exclusions and add-on checks for Luminancy Automatons 0.24.0 and its new registry ID.

# Luminancy 0.14.0

- Added Binders and Soul Cradles. Both recipes work at a Crafting Table and the Artisan's Bench.
- Hold Shift to preview the creatures in filled Binders. Power a Cradle to release its creature above the stand.
- Update clients and servers together. Back up the world's `data/luminancy_souls.dat` alongside player and chunk data.

# Luminancy 0.13.1

- Luggage joins both chest halves at the latch and restores the pair centered under the companion.
- Mimic accepts grass blocks and opens a hinged mouth with teeth inside.
- Fixed duplicate spell ticks so timed effects last their intended duration.
- Singularity pulls and spins more slowly. The core deals 2 damage every 3 seconds. The implosion still occurs after 10 seconds.
- Gravity affects a 12-block radius and skips players and vehicles carrying players.
- Launch protects mobs from distance-based despawning during flight.

# Luminancy 0.13.0

- Added 25 wand spells and their Learn recipes. Each rank now has ten spells. Wand slot and charge limits stay the same.
- Hold V for the spell wheel. Click once to toggle a spell or twice to select it. Tap V to cycle forward and Shift + V to cycle backward.
- Added per-wand rotations, cooldown countdowns, the active spell name above the wand bar, and Rank and Spectra sorting in the Librum.
- Updated Guild sharing, Wand Crafter, server commands and cooldowns to use namespaced spell IDs. Old numeric assignments need to be attuned again. Update clients and servers together.

# Luminancy 0.12.4

- Added the Mortar and Pestle. Each uncharged Lumite Shard yields 2 Lumite Dust in either crafting grid. The tool lasts 256 uses and keeps its wear and name when placed and recovered.
- One full unwaxed Oxidized Copper block crafts into 9 Oxidized Copper Ingots.

# Luminancy 0.12.3

- Narrowed the Athanor screen to the width of the player inventory.
- Renamed Astral Flux to Flux and replaced the old model with an amethyst and glowstone dust sprite.
- Ritual Cornerstones show the rune only on top. The sides and bottom match Ritual Platform Bricks, even when lit.

# Luminancy 0.12.2

- Darkened Ritual Platform bricks and the matching masonry on both states of the Ritual Cornerstone.
- Genesis grows one or two trees at random suitable sites when space permits.
- Sanctuary shows its stationary protective boundary as a translucent purple shell.
- Spectra Tanks, including creative tanks, placed Reservoirs and flowing Spectra Ducts cast a faint light in their current color. Fluid Tanks emit the stored fluid's own light level.
- Lock Transmute to repeat batches while the Alchemy Table is open. Full output or missing requirements pause the next batch. Stop cancels and unlocks.
- Any Spectra ducts can fill empty Spectra Tanks and Reservoirs automatically. Colors without a destination get priority. Partly filled storage still accepts only its current Spectra.
- With the Wrench, aim anywhere along a blocked or disconnected arm to preview and reconnect it. Normal selection and collision stay clear.

# Luminancy 0.12.1

- Equip, replace or remove worn gear in the Alchemy Table. Shift-click Vestments to equip empty slots. The table checks your outfit before spending ingredients.
- Updated the Ritual Pylon and its inventory icon with a stepped base, fluted shaft, gold trim and an inset lifting plate.

# Luminancy 0.12.0

- Spectra Ducts and Fluid Pipes move up to 100 SU or 100 mB per Pull every five ticks. Any Spectra routes to matching storage. Fluid Pipes support compatible Forge fluids.
- Use the Wrench to separate joints, block individual contacts or change the connected run. Jade shows the mode, contact and moving material.
- Existing pipes retain Flow. New pipes start Off. Registry IDs, recipes and saved contents are unchanged.
- Connected tanks use their last units of space. Fixed bottom rim flicker and Fluid Tank stacking sounds. Darkened Luminall to lavender.
- Shift bypasses Spectra transfers so Reservoirs can be stacked. Updated the Librum and README.

# Luminancy 0.11.1

- Each Spectra Conduit Pull contact moves up to 100 SU every five ticks. Changing color keeps all stored Spectra intact.
- Transfer Spectra between Tanks and Reservoirs or Transference Vials. Use an empty container to draw, a filled one to deposit, or sneak-use to top up. Creative Tanks accept matching returns and stay full.
- Staggered the seven Spectra animations. Both Tank frames show through the glass and keep their inside corners when connected.
- Corrected the Artisan's Bench grid, Wand Crafter cloth and worktop seam. Updated the Librum storage guide.

# Luminancy 0.11.0

- Seven colored Wand Crystals now keep their rank on the stack. Upgrade loose crystals at the Artisan's Bench and swap them at the Wand Crafter. Old rank-specific crystal IDs are removed without migration.
- The Athanor makes seven distinct Transmutation Crystals. The Alchemy Table uses a single source stack, one crystal and Luminall. The table has 4,613 directed reactions. Successful batches add entries to the Librum and share them within the Guild.
- Leggings reduce crystal wear. Boots reduce fracture risk. The Guide explains preparation, payment, discovery and both crystal families.
- Simplified wand part shading and aligned tool grip inlays. Updated JEI pages for public crystal recipes.

# Luminancy 0.10.4

- Float Block outlines the full destination cell while carrying a block.
- Wheel labels fit within their slices, including all ten spells on a fully attuned wand.
- Meteor keeps its blast damage to entities but leaves blocks intact when `mobGriefing` is false.

# Luminancy 0.10.3

- The HUD wand turns gray during the selected spell's cooldown. Color returns from the cap to the tip as the spell becomes ready.
- The HUD keeps the Lumina bar. Hover over the wand in inventory for the exact charge and capacity.
- Use matching 0.10.3 builds on client and server for cooldown updates.

# Luminancy 0.10.2

- Binding Glass uses the regular glass cube model. Binding Glass Panes use the regular pane item model. Both keep the active glass texture's clear center and highlights, with a flat iridescent color on each edge.
- The crafting recipes and uses of both materials are unchanged.

# Luminancy 0.10.1

- Overflow now routes items from hoppers, droppers and Forge insertion helpers past full chests. Sieve also filters items pulled into a hopper.
- Wake Rider applies its speed boost to the player steering the boat. Portage clears a one-block bank and Trawl checks actual chest boat travel.
- Flywheel now accounts for the weight of chest and hopper minecarts.
- Decant works with Luminall. Tank transfers preserve bucket imbuements and disabled settings, and a Cistern transfers one dose per pour. Skimmer preserves bucket settings on ordinary pickups.
- A tank transfer or Tempering click no longer triggers a second bucket action.
- Use matching 0.10.1 builds on client and server.

# Luminancy 0.10.0

- Craft a Novice wand using iron. Customize the crystal, housing, handle and cap in the Wand Crafter. The Lumina gauge shows the selected wand.
- Color an Infused Lumite Shard in the Athanor. Upgrade the loose crystal at the Artisan's Bench with Luminall, Spatium and materials for the next rank.
- Use Learn to study spells and Attune to assign them. Novice through Master have 3, 5, 6, 9 and 10 slots. Lower ranks cap charge and suspend assignments that exceed the current rank.
- Old wands keep their rank and spell data. Existing higher ranks use Essentia for their default crystal. Interrupted complete-wand upgrades stop with inputs still in the station.
- Added 254 Imbuement combinations across tools, combat, wearables, exploration, storage, workstations, environmental blocks and redstone. See [playtest cases and controls](PLAYTEST.md).
- Use the V wheel on a selected item or with an empty main hand aimed at an imbued block. Saved IDs stay compatible with older items.
- Each installation adds 0, 100, 200, 400 or 800 SU to the lowest positive base cost. Identical arrows and rockets can be imbued by the stack.
- Operators can use `/luminancy imbue all` and `/luminancy unimbue all` or replace `all` with one compatible ID. Adding missing abilities preserves disabled settings.
- Use matching 0.10.0 clients and servers. Back up existing worlds before updating.

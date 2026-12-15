# Luminancy

Luminancy 0.3.5 is a standalone mod for Minecraft Java Edition 1.20.1 and Forge 47.4.10. Use it in new worlds. Automatons 0.23.0 is an optional add-on with workers, machines and a GuideME handbook. It requires Luminancy on both client and server.

## Getting started

1. Mine Lumite in the Overworld with a stone pickaxe or better. Stone Lumite is most common at Y 16 and Deepslate Lumite at Y −32. Both drop raw Lumite Shards.
2. Harvest natural vegetation or mature crops and collect the orbs. The Lumina bar tracks your balance, including thirds of a point.
3. Craft an Infusing Pedestal. Right-click each corner with one input from the table below. Stay within four blocks to donate Lumina, or supply Luminall from a loaded Tank or Collector within eight blocks. All four corners share the transfer rate.
4. Surround an uncharged shard with four glass blocks to make an Empty Core. Surround that core with four infused shards to make a Lumina Core. To craft a Lumina Lantern, surround an infused shard with eight iron nuggets.

## Infusing Pedestal recipes

| Input | Output | Lumina or mB of Luminall |
| --- | --- | ---: |
| Glowstone Dust | Infused Glowstone Dust | 10 |
| Glowstone | Infused Glowstone | 40 |
| Obsidian | Crying Obsidian | 400 |
| Lumite Shard | Infused Lumite Shard | 50 |

Right-click a corner with an empty hand to retrieve its item. An interrupted item keeps its charge when reinserted. A finished item can also be collected into a matching stack with room. Finished items consume no power. On the pedestal, Glowstone and Glowstone Dust fill with the infused texture from bottom to top as they charge.

Craft four Infused Glowstone Dust in a 2 × 2 square for one Infused Glowstone. Silk Touch recovers the block. Other tools yield infused dust, with Fortune capped at four. Craft four Crying Obsidian in a 2 × 2 square for four Polished Crying Obsidian, or use a stonecutter for a one-to-one conversion. Mine the polished block with a diamond or netherite pickaxe. Crying Obsidian and Polished Crying Obsidian both emit zero block light.

## Extraction devices

Place a Platform, then place a Resonator, Splitter, Mirror or Spectra Collector on top. Hold Shift and scroll over the device to turn it in 45° steps. Shift-right-click with an empty hand to detach it and drop its parts. Use the Luminance Wand in Wrench mode to pack a device with its parts, rotation and fluid.

Open a Resonator to install a White Focal Lens and toggle the alignment beam. Craft the lens from a glass pane surrounded by eight Lumite Shards. The Resonator accepts Luminall through fluid containers and pipes. The preview travels four pixels above the Platform and reflects off the silver face of a Mirror. It uses no Luminall. The default tank capacity is 4,000 mB and the preview range is 48 cells. Both are in the server configuration under `optics`.

Open a Splitter to install a colored Focal Lens or a Dampener. The screen shows the selected left output and whether the right outlet is capped. All seven colored lenses are available in the creative tab. Extraction, colored beam splitting and Spectra collection are reserved for a later release.

## Ritual setup

Craft eight Stone Bricks around Infused Glowstone Dust to make nine Ritual Platforms. Build a flat 9×9 square. White ghosts mark missing components, red marks an obstruction, and green briefly marks a successful placement. Hold an Altar, Ring Foundation, Pylon or Luminance Wand to see the guide again.

Before placing components, Shift-right-click the top of a floor tile with the Wand to move the center. Shift-right-click the side of a tile in Wrench mode to remove it. Place the Imbuement Altar in the center, eight Ring Foundations around it, and two Pylons along each edge at the marked positions. The Altar, Foundations and Pylons are available in the Luminancy creative tab.

Right-click the Altar to deposit one item or block. Use an empty hand to retrieve it. Once the three white rings appear, right-click with the Wand to run the eight-second simulation. The Altar returns the deposited stack with its original name, enchantments and durability.

## Luminancy Pedestal

The Luminancy Pedestal is an empty, round platform. Get it from the Luminancy creative tab or with `/give @s luminancy:pedestal`. Use a pickaxe to recover it. Material infusion uses the separate Infusing Pedestal.

## Luminance Wand

Craft a Luminance Wand Head using an Infused Lumite Shard, a Lumina Core, two gold ingots and three gold nuggets. In the crafting table, put the head at the upper right, a stick in the center, leather at the middle right and a gold ingot at the lower left.

Sneak and right-click a Luminancy Pedestal, Infusing Pedestal, Tank, Collector, Drain or Lantern to pack it. The item goes into your inventory or drops at the block if your inventory is full. Fluid, bottles and infusion progress travel with the equipment. The Creative Luminall Tank requires Creative mode. The wand is reusable and consumes no Lumina.

Wrench is the standalone wand's only mode. Sneak-scroll moves through the hotbar. With Automatons 0.23.0 installed, sneak-scroll selects Assign, Protect, Revoke or Wrench.

## Collecting and storing Luminall

One mB of Luminall equals one Lumina. Place a Lumina Drain over a Tank and stand on it to deposit your balance. An ordinary Tank holds 8,000 mB. Sneak and right-click it with both hands empty to pack it for transport. Breaking a Tank spills its contents.

Craft a Lumina Collector with four stone, two infused shards and an empty Tank. Sneak with both hands empty while looking at it to see its range. Collectors share nearby sources. Finite plants and crops eventually die. A Collector holds 4,000 mB. Place a Tank on top or use a glass bottle on the Collector to fill a 250 mB serving.

## Build and run

Install a JDK 17 and run these commands from the repository root. The first build downloads Forge and the official Minecraft mappings.

```powershell
.\gradlew.bat clean build
.\gradlew.bat runClient
```

The production JAR is `build/libs/luminancy-0.3.5.jar`. On macOS or Linux, use `./gradlew`. Development client data goes in `run/client`. To test a dedicated server, run `runServer` with the same wrapper. Its data and Minecraft EULA file go in `run/server`.

To build Automatons against this release, first run `.\gradlew.bat build publishToMavenLocal` here. This publishes `dev.luminancy:luminancy:0.3.5`. In the Automatons checkout, run `.\gradlew.bat build -Pluminancy_version=0.3.5`. Install the two JARs separately.

Automated checks use a separate Forge instance with disposable worlds under `run/`. Run dedicated-server checks in the background with `runServer` (configured with `--nogui`). Run graphical checks in an isolated background desktop session.

## Install in Rackworks Tester

On Windows, the installer requires Python 3.11 or newer to read Forge's TOML metadata. Run it after the build.

```powershell
.\tools\install_test_instance.ps1
```

It targets the existing CurseForge instance `%USERPROFILE%\curseforge\minecraft\Instances\Rackworks Tester`. Use `-InstanceDirectory 'C:\path\to\instance'` for another instance with the same Minecraft and Forge versions. The installer waits for the game to exit. It identifies older copies by mod ID, moves them to `.luminancy-backups` inside the instance, and verifies the installed JAR's SHA-256 against the build.

If the instance includes Automatons, replace older standalone versions with 0.23.0 before launching.

# Luminancy

Luminancy 0.3.0 is a standalone mod for Minecraft Java Edition 1.20.1 and Forge 47.4.10. Use it in new worlds. Automatons 0.23.0 is an optional add-on with workers, machines and a GuideME handbook. It requires Luminancy on both client and server.

## Getting started

1. Mine Lumite in the Overworld with a stone pickaxe or better. Stone Lumite is most common at Y 16 and Deepslate Lumite at Y −32. Both drop raw Lumite Shards.
2. Harvest natural vegetation or mature crops and collect the orbs. The Lumina bar tracks your balance, including thirds of a point.
3. Craft an Infusing Pedestal. Place one raw shard on each corner you want to use. Stay within four blocks to donate your Lumina. Loaded Tanks and Collectors within eight blocks can supply Luminall. Each shard costs 50 Lumina. Right-click its corner to retrieve it. Partial charge stays on the shard.
4. Surround an uncharged shard with four glass blocks to make an Empty Core. Surround that core with four infused shards to make a Lumina Core. To craft a Lumina Lantern, surround an infused shard with eight iron nuggets.

## Luminancy Pedestal

The Luminancy Pedestal is an empty, round platform. Get it from the Luminancy creative tab or with `/give @s luminancy:pedestal`. Use a pickaxe to recover it. Shard infusion uses the separate Infusing Pedestal.

## Luminance Wand

Craft a Luminance Wand Head using an Infused Lumite Shard, a Lumina Core, two gold ingots and three gold nuggets. In the crafting table, put the head at the upper right, a stick in the center, leather at the middle right and a gold ingot at the lower left.

Sneak and right-click a Luminancy Pedestal, Infusing Pedestal, Tank, Collector, Drain or Lantern to pack it. The item goes into your inventory or drops at the block if your inventory is full. Fluid, bottles and shard progress travel with the equipment. The Creative Luminall Tank requires Creative mode. The wand is reusable and consumes no Lumina.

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

The production JAR is `build/libs/luminancy-0.3.0.jar`. On macOS or Linux, use `./gradlew`. Development client data goes in `run/client`. To test a dedicated server, run `runServer` with the same wrapper. Its data and Minecraft EULA file go in `run/server`.

To build Automatons against this release, first run `.\gradlew.bat build publishToMavenLocal` here. This publishes `dev.luminancy:luminancy:0.3.0`. In the Automatons checkout, run `.\gradlew.bat build -Pluminancy_version=0.3.0`. Install the two JARs separately.

## Install and verify

On Windows, the installer requires Python 3.11 or newer to read Forge's TOML metadata. Run it after the build.

```powershell
.\tools\install_test_instance.ps1
```

It targets the existing CurseForge instance `%USERPROFILE%\curseforge\minecraft\Instances\Rackworks Tester`. Use `-InstanceDirectory 'C:\path\to\instance'` for another instance with the same Minecraft and Forge versions. The installer waits for the game to exit. It identifies older copies by mod ID, moves them to `.luminancy-backups` inside the instance, and verifies the installed JAR's SHA-256 against the build.

If the instance includes Automatons, replace older standalone versions with 0.23.0 before launching. At the main menu, open **Mods** and search for **Luminancy**. Check that one entry reports **0.3.0** and that the instance's fresh `logs/latest.log` contains `Loaded Luminancy (luminancy) 0.3.0`.

# Luminancy

Luminancy 0.1.0 is a Forge mod shell for Minecraft Java Edition 1.20.1 and Forge 47.4.10. It logs its version at startup. The package `dev.luminancy.client.lighting` is reserved for future client lighting work.

## Build and run

Install a JDK 17 and run these commands from the repository root. The first build downloads Forge and the official Minecraft mappings.

```powershell
.\gradlew.bat clean build
.\gradlew.bat runClient
```

The production JAR is `build/libs/luminancy-0.1.0.jar`. On macOS or Linux, use `./gradlew`. Development client data goes in `run/client`. To test a dedicated server, run `runServer` with the same wrapper. Its data and Minecraft EULA file go in `run/server`.

## Install and verify

On Windows, the installer requires Python 3.11 or newer to read Forge's TOML metadata. Run it after the build.

```powershell
.\tools\install_test_instance.ps1
```

It targets the existing CurseForge instance `%USERPROFILE%\curseforge\minecraft\Instances\Rackworks Tester`. Use `-InstanceDirectory 'C:\path\to\instance'` for another instance with the same Minecraft and Forge versions. The installer waits for the game to exit. It identifies older copies by mod ID, moves them to `.luminancy-backups` inside the instance, and verifies the installed JAR's SHA-256 against the build.

Launch the instance from CurseForge. At the main menu, open **Mods** and search for **Luminancy**. Check that one entry reports version **0.1.0** and that the instance's fresh `logs/latest.log` contains `Loaded Luminancy (luminancy) 0.1.0`.

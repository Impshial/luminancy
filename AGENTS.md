# Versioning

Luminancy, Luminancy Deco, Luminancy Automatons and Luminancy Chimera have independent versions. Give each changed mod a new version, including small fixes and changes limited to models, textures, recipes or text. Before building, increment that mod's `mod_version` in `gradle.properties` by one patch unless the user specifies a higher version. Record Luminancy changes in `CHANGELOG.md` under the new version.

Once a build is delivered or pushed, use a new version for any further mod change. Keep unchanged mods at their current versions when rebuilding for compatibility tests.

# Git workflow

Always commit and push completed changes in every repository touched by the task. Verify that each remote branch matches the local commit before reporting completion. If a push fails, report which changes remain local.

# Minecraft testing

Run gameplay checks in disposable Forge instances in the background. Reserve Rackworks Tester and Luminancy for delivering builds to the user.

Before launching any background Minecraft client, set `soundCategory_music:0.0` in that instance's `options.txt`. Apply this to every client in multiplayer tests and to reused test profiles.

## Release compatibility

For every Luminancy update, run `./gradlew checkAddons` (`.\gradlew.bat checkAddons` on Windows) before delivery. This builds and publishes Luminancy to local Maven, builds all three add-ons against that exact version from `../LuminancyAutomatons`, `../LuminancyDeco` and `../LuminancyChimera`, and runs their compatibility GameTests together in a disposable Forge instance.

Test Luminancy on its own as well as with all four mods loaded. Verify Luminancy Automatons integration, Deco recipes that use Luminancy items, and Chimera's required parent dependency and registry access. Exercise any add-on features affected by the update. Fix incompatibilities in the appropriate repository and rerun the checks. All three add-ons require Luminancy. Luminancy must work without any add-ons.

## CurseForge delivery

After each tested Luminancy release, install it in both `Rackworks Tester` and `Luminancy` under `%USERPROFILE%\curseforge\minecraft\Instances` unless the user specifies otherwise. Record the tested JAR's SHA-256 and run `tools/install_release.ps1 -TestedHash <sha256>`. For a single requested profile, pass its instance root to `tools/install_test_instance.ps1 -InstanceDirectory <path> -TestedHash <sha256>`.

Handle the profiles independently. Run `tools/install_test_instance.ps1` immediately for each closed profile. For a running profile, launch that installer with `Start-Process -FilePath (Get-Process -Id $PID).Path -WindowStyle Hidden` and separate output and error logs under `run/` for each release and profile. The installer saves a copy, waits for that game to exit, backs up the previous JAR, installs the update and verifies it. Confirm the queued SHA-256 and report that profile as pending until its log confirms installation. Verify exactly one Luminancy JAR with the tested SHA-256 per profile. Never close the game for an update.

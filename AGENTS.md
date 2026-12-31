# Minecraft testing

Run gameplay checks in disposable Forge instances in the background. Reserve Rackworks Tester and Luminancy for delivering builds to the user.

Before launching any background Minecraft client, set `soundCategory_music:0.0` in that instance's `options.txt`. Apply this to every client in multiplayer tests and to reused test profiles.

## Release compatibility

For every new Luminancy version, publish the build to local Maven and build both add-ons against that exact version from the sibling checkouts `../Automatons` and `../LuminancyDeco`. Test Luminancy on its own and with all three mods loaded together in disposable Forge instances. Verify that both add-ons work, including Luminancy Deco recipes that use Luminancy items. Make any compatibility fixes in the appropriate repository. Automatons and Luminancy Deco each require Luminancy. Luminancy must remain usable without either add-on.

## CurseForge delivery

After each tested Luminancy release, install it in both `Rackworks Tester` and `Luminancy` under `%USERPROFILE%\curseforge\minecraft\Instances` unless the user specifies otherwise. Record the tested JAR's SHA-256 and run `tools/install_release.ps1 -TestedHash <sha256>`. For a single requested profile, pass its instance root to `tools/install_test_instance.ps1 -InstanceDirectory <path> -TestedHash <sha256>`.

Handle the profiles independently. Run `tools/install_test_instance.ps1` immediately for each closed profile. For a running profile, launch that installer with `Start-Process -FilePath (Get-Process -Id $PID).Path -WindowStyle Hidden` and separate output and error logs under `run/` for each release and profile. The installer saves a copy, waits for that game to exit, backs up the previous JAR, installs the update and verifies it. Confirm the queued SHA-256 and report that profile as pending until its log confirms installation. Verify exactly one Luminancy JAR with the tested SHA-256 per profile. Never close the game for an update.

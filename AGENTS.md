# Minecraft testing

Run gameplay checks in disposable Forge instances in the background. Reserve Rackworks Tester for delivering builds to the user.

Before launching any background Minecraft client, set `soundCategory_music:0.0` in that instance's `options.txt`. Apply this to every client in multiplayer tests and to reused test profiles.

## Release compatibility

Keep Automatons compatible with the latest Luminancy release. Publish the Luminancy build to local Maven, build the separate Automatons checkout against it, and check both mods together in the disposable Forge environment. If a compatibility change is needed, make it in the appropriate repository. Keep Luminancy usable without Automatons.

## Rackworks Tester delivery

After each tested Luminancy release, install it in Rackworks Tester automatically unless the user asks to skip installation. Record the tested JAR's SHA-256. When the game is closed, run `tools/install_test_instance.ps1` immediately and verify that exactly one Luminancy JAR is installed and its SHA-256 matches the tested build.

If Rackworks Tester is running, start the same installer in a separate hidden process using the current PowerShell executable with `Start-Process -FilePath (Get-Process -Id $PID).Path -WindowStyle Hidden`. Redirect output and errors to release-specific logs under `run/`. The installer saves a copy of the JAR, waits for that instance to exit, then backs up the previous JAR, installs the update and verifies it. Confirm the queued hash matches the tested build. Report a queued install as pending until the log confirms the installed hash. Never close the game for an update.

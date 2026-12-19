# Minecraft testing

Run gameplay checks in disposable Forge instances in the background. Reserve Rackworks Tester for delivering builds to the user.

Before launching any background Minecraft client, set `soundCategory_music:0.0` in that instance's `options.txt`. Apply this to every client in multiplayer tests and to reused test profiles.

## Release compatibility

Keep Automatons compatible with the latest Luminancy release. Publish the Luminancy build to local Maven, build the separate Automatons checkout against it, and check both mods together in the disposable Forge environment. If a compatibility change is needed, make it in the appropriate repository. Keep Luminancy usable without Automatons.

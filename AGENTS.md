# Minecraft testing

Run gameplay checks in disposable Forge instances in the background. Reserve Rackworks Tester for delivering builds to the user.

Before launching any background Minecraft client, set `soundCategory_music:0.0` in that instance's `options.txt`. Apply this to every client in multiplayer tests and to reused test profiles.

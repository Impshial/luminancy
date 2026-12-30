# Forge gameplay checks

These fixtures change inventories, blocks, weather and entities. Run them only in new, disposable flat worlds with a dedicated server bound to 127.0.0.1. Keep all clients in the background and set `soundCategory_music:0.0` in each test profile's `options.txt` before launch. Keep the two delivery profiles separate.

1. Run `gradlew testClasses` with Java 17. Use the project's ForgeGradle development launches for Minecraft 1.20.1. In each test launch, include the compiled test classes alongside the main Luminancy classes and resources in the same mod. For example, append `luminancy%%<absolute path to build/classes/java/test>` to `MOD_CLASSES` with the platform path separator. Keep all fixtures out of the release JAR.
2. Start a dedicated test server with the JVM argument `-Dluminancy.gameplay=All` and normal difficulty. The server creates survival players with in-memory packet listeners and exercises game objects, Forge events and effect handlers. After `TEST_DONE 825` it saves and exits. Copy `results.tsv` from its working directory into a fresh report directory as `server.tsv`.
3. Use a second disposable server with `-Dluminancy.gameplay=Live`. This measures observers, pistons and lamps over live server ticks. After `TEST_DONE 42`, copy its `results.tsv` as `live.tsv`.
4. Start a fresh loopback server without either argument. Join it with a muted test client running with `-Dluminancy.clientChecks=true`. Stand on flat ground. After 60 in-world client ticks, the client tests Lamplighter, Nightglass, Contour and Callsign, plus boat movement and bucket clicks. Copy `client.tsv`, `boats.tsv` and `buckets.tsv` from the client working directory. Stop the test client and server.
5. From the repository root run `python tools/check_gameplay.py <report directory>`. It checks the catalog for every expected result, rejects missing or duplicate rows and writes the combined `results.tsv`. A nonzero exit indicates a failed or incomplete run.

Each pairing runs with the effect installed but disabled, alone and enabled, and with every compatible effect enabled on that target. The checks inspect outcomes such as drops, health, movement and lighting values. Some directly invoke handlers or provide deterministic game state. They do not cover every material, intermediate subset, mod combination or on-screen appearance.

For a focused server rerun, add a Java regular expression such as `-Dluminancy.filter=BUCKET[.]decant`. A filtered report is incomplete by design.

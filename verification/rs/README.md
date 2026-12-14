# RS crafting grid verification

Use an isolated Forge 1.12.2 client with More Refined Storage 2.3.2, JEI 4.16.1.1013 and its normal dependencies. The local fixture used for these checks is `build/runtime-rs-e2e`, with a `game/mods` directory, `runtime-classpath.txt`, and a launcher that accepts a CE QoL artifact. The fixture launcher must use the fixture's `game` directory as the game directory.

```powershell
.\verification\rs\compile-e2e.ps1 -FixtureRoot .\build\runtime-rs-e2e
.\build\runtime-rs-e2e\launch.ps1 -Artifact (Resolve-Path .\dist\ceqol-1.4.7.jar).Path -KeepConfig
```

The harness opens a fresh flat world on the integrated server and constructs a real RS controller, drive, disk and crafting grid. It uses the chest recipe in the actual JEI recipe screen and calls its mouse click handler at the center of the enabled 「＋」 button. The server processes the normal transfer message, with a test-only timer around the handler. At the end of that server tick, the harness sends a test acknowledgement so that requests with no matching ingredients also have an observable end. The outer timer stops at the client render boundary after the acknowledgement and the expected crafting matrix are observed. This includes local packet delivery, server tick scheduling and client rendering cadence. It excludes opening the recipe page, preparing the disk and waiting for physical mouse input.

Each combination of 500, 5,000 and 50,000 distinct warehouse entries and four cases uses eight warmups and 20 measured clicks. The cases are ordinary materials available, quality materials available amid incompatible variants, only incompatible variants, and no items of the requested type. The harness checks the client slots, exact qualities and counts, material conservation, and incompatible variant counts. `RS_E2E_RESULT` reports P50 and P95 in milliseconds for the outer interval and the server handler. A complete run prints `RS_E2E_COMPLETE`, saves its temporary world in the fixture and exits. Run artifacts in separate client sessions under the same settings, with other benchmarks stopped.

See [local fallback verification](local/README.md) for the smaller benchmark that isolates CE QoL's candidate selection. Both harness JARs are for verification only and live in the fixture.

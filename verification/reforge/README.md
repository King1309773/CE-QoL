# Reforge candidate regression

Use `-ExpectReforgeTargetProtection` to click twice before the first server update, then repeat after explicit confirmation. Add `-DisableTargetNotice` for a separate run without the saved-target highlight. Use a fresh label for each run. `-ExpectFishingSummary` also checks mouse button 4 via Forge's event bus.

`ReforgeSmoke.java` is a test-only Forge mod. It starts a new flat integrated world in its launch directory, places a real QualityTools station, and opens the station through its block activation. It takes PNGs from the rendered framebuffer while the actual JEI or HEI overlay is installed, then shuts down the test client. Run it in a disposable instance.

Run from the CE QoL repository using the locally prepared stock Forge dependencies.

```powershell
& 'verification/reforge/run-stock.ps1' -Artifact 'dist/ceqol-1.4.14.jar' -Label 'candidate-en' -ExpectOdds
& 'verification/reforge/run-stock.ps1' -Artifact 'dist/ceqol-1.4.14.jar' -Label 'candidate-zh' -Language zh_cn -AllowUnknownItems -ExpectOdds
& 'verification/reforge/run-stock.ps1' -Artifact 'dist/ceqol-1.4.15.jar' -Label 'odds-help' -ExpectOddsHelp
& 'verification/reforge/run-stock.ps1' -Artifact 'dist/ceqol-1.4.17.jar' -Label 'selection' -ExpectOddsHelp -ExpectSelectionMemory -ExpectTemperatureFallback
```

The launcher copies the v涛.3.3 QualityTools mod and configurations into `build/runtime-reforge-<label>/game`. The Chinese run also copies the pack's Chinese localization and verifies the translated name of its first custom quality. Stock Forge lacks some registry IDs referenced in the pack's trinket blacklist. The optional switch changes the copied QualityTools general setting to allow those absent IDs and requires the trinket check to run. It keeps the configured candidate entries intact.

The generated `reforgesmoke-test.jar` can also be placed in the `mods` directory of a disposable full-pack instance. Set `-Dsmoke.captures=<existing absolute directory>` on the Java command line. With Debris Client auto-reforge enabled, `-Dsmoke.expectDebris=true` requires the actual Debris button and checks its position. `-Dsmoke.expectTrinkets=true` requires the emerald ring check.

The v涛.4 run uses `-Dsmoke.expectOdds=true -Dsmoke.expectReforgeLuck=true`. It checks the real Luckified slot-click record and effective weights, changes the player's luck while the preview is open, and then removes and reinserts the tool to verify that a new record updates the displayed odds. The stock runner's `-ExpectOdds` checks the same pool without Luckified, including the original weights and total probability.

Add `-Dsmoke.expectReforgeOddsHelp=true` in the v涛.4 fixture to check the cumulative probability and capture the reinsert cue before and after updating the record. `-ExpectOddsHelp` enables the cumulative probability check in stock Forge. The 1.4.14 stock baseline fails with `Cumulative odds and recorded luck help missing` after confirming the original probabilities.

The runner uses a separate Windows desktop and mutes the client before launch. `-PrepareOnly` prepares the fixture and writes `launch-stock.json` without starting the client. `-ExpectSelectionMemory` checks that the selection and list offset survive closing and reopening the panel and a real reforge. It verifies the new current quality and the reset when switching from tools to bows in the same station. For a full-pack fixture, pass `-Dsmoke.expectSelectionMemory=true` to check retained selection and refreshed odds after updating the Luckified stamp. `-ExpectTemperatureFallback` additionally injects a missing client-side temperature modifier and checks body temperature, the critical cold warning, the analysis status and recovery.

`-ExpectReforgeNamedTargets` checks two named sets for the iron pickaxe, duplicate name feedback, active target checks for the notice and protection, and automatic loading when opening a new station. Use a fresh label so previous runs do not preload the fixture's named sets. `-ExpectReforgeTargetProtection -ExpectReforgeTargetNotice` separately sends the original action and checks the server response and cancellation of the confirmation screen.

`-MeasurePreviewLayout` is for a test JAR with two private `long` timing fields on `QualityCandidatePreview`. In that JAR, time only the layout constructor in `draw` and store its duration in `benchmarkDrawLayoutNanos`. Record the entire `draw` call in `benchmarkDrawNanos`. The fixture records the frame at opening, warms for 12 frames, then gathers 60 samples each while idle, scrolling the list, and typing or deleting one search character. The desktop run writes `preview-layout.csv` next to `stdout.log` with all durations in nanoseconds.

The test checks the original 38-slot container on both sides. It compares the candidate names, colors, order and effects against the loaded QualityTools pools for an iron pickaxe, a bow and, when available, an emerald ring. It clicks to select the second candidate, uses Down to reach the final entry, and verifies that the selected details render and the list scrolls. It also checks that the modal close button stays above JEI or HEI, the covered reforge button cannot consume materials, Escape and the close button return to the station, and neither the client nor server slots or carried stacks change. Finally, it uses the original reforge action on the pickaxe and verifies that one ingot is consumed and its quality changes.

Successful runs report `REFORGE_PREVIEW_PASS` for each available pool, `REFORGE_ORIGINAL_ACTION_PASS`, and `REFORGE_SMOKE_COMPLETE` in `stdout.log`. CE QoL 1.4.10 reaches `REFORGE_STATION_READY` and fails with `Candidates action missing`. The first 1.4.11 build, with the modal drawn beneath the JEI item overlay, fails the close-button framebuffer check.

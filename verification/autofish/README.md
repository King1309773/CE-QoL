# AutoFish real-handler regression

Manual rod use cancels any unsent reel or recast. The suite covers a delayed splash from the old hook, a manual cast before the next automatic cast, and mouse toggles followed by unrelated keyboard input.

The regression suite executes `AutoFishHandler` from the selected reobfuscated JAR. Boundary stubs run in a separate test JVM.

```powershell
.\verification\autofish\run-tests.ps1 -ModJar .\dist\ceqol-1.4.24.jar -JavaHome <JDK8-directory>
```

Checks cover bite sounds, hook acknowledgments, repeated cycles, rod changes, protection thresholds and the session summary. The suite also tests the first bite of a freshly recast hook when it arrives before the next player tick. For HUD cues, it checks that a cast waits for the new bobber, a bite appears when AutoFish requests a reel, and repeated sounds do not extend the cue. The original cases come from the local AutoFish stablefix2 patch for NorthWestWind's AutoFish 1.0.4.

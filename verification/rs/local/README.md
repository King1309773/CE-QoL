# RS quality fallback local benchmark

Run from the repository root:

```powershell
./verification/rs/local/run-local.ps1 -Artifact ./dist/ceqol-1.4.7.jar
```

This compiles a separate test mod and starts a muted Forge 1.12.2 client on an isolated desktop in `build/runtime-rs-local-run`. Set `-Label` to choose another fixture. It uses the installed More Refined Storage 2.3.2 `StackListItem`, Minecraft item/NBT handling and `CraftingManager`, and an in-memory client world. The grid, network, storage-cache facade and tracker are proxies. Extraction delegates to `StackListItem.remove` and checks the exact damage/NBT flags.

Pass `-VerifySwitch` with CE QoL 1.4.26 or later to check that disabling the fallback skips storage reads and that re-enabling it fills the missing slots.

The benchmark times only `QualityRecipeTransfer.fillMissing`, including its eight missing-slot loop. It does **not** measure a GUI click, network transmission, server scheduling or client synchronization, and is not a dedicated server benchmark.

There are 500, 5,000 and 50,000 distinct entries in each warehouse. Cases use unrelated paper, plank stacks with additional incompatible NBT, the same mismatches plus eight valid quality planks, and many different valid qualities. The recipe is the vanilla eight-plank chest. Each case runs eight warmups followed by 20 measured iterations. Inventory and warehouse resets and result assertions are outside the timer. Outputs give median and nearest-rank P95 microseconds. Do not run alongside another game/benchmark or Gradle build when comparing timings.

Every iteration checks filled-slot counts, one-item stack counts, total warehouse consumption, storage tracker calls, quality retention and restored warehouse size. Regressions cover limited stock plus player inventory fallback, mismatched NBT and metadata, explicit or malformed sample quality, empty quality and empty root tags, tagged alternatives after untagged ones, capability compatibility, and the transformed permission guard. Two fixture recipes use a single nether star to verify that extraction cannot change the selected recipe.

Wait for `RS_LOCAL_COMPLETE` and normal process exit; `RS_LOCAL_FAILED` means the run is invalid. The client shuts itself down after the suite, and never creates or opens a saved world. The test JAR stays in the fixture and must not be packaged or installed with CE QoL.

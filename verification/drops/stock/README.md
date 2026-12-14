# Mob drops with stock JEI 4.16.1.1013

From the repository root, start the isolated Forge 14.23.5.2860 client with a bundled CE QoL release or candidate.

```powershell
& ./verification/drops/stock/run-stock.ps1 -Artifact ./build/ceqol-1.4.8-candidate.jar
```

The runner uses the local JDK 8, Forge mappings, and launch assets already used by `build/runtime-v3-jei-1.4.6-223348`. Each artifact gets its own game directory at `build/runtime-drops-stock-<artifact-name>`. The fixture uses an offline profile and a one-file CraftTweaker script.

In that directory, `stdout.log` records five lookups at 4×4, then 1×1, then 4×4 again. The harness supplies an inventory hover, invokes the live JEI key handler, and walks the recipe pages and their output slots. It checks R on scripted brick and clay drops, U on zombie, creeper and skeleton spawn eggs, and the quantities, probabilities and player-kill condition on the duplicate brick rules. A passing run ends with `STOCK_DROPS_COMPLETE`.

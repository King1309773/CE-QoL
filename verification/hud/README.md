# Isolated Forge HUD integration harness

`TooltipSmoke.java` is a test-only Forge mod, excluded from the normal Gradle source sets and production JAR. It extends the existing tooltip/config/preset integration checks with actual unified editor input, failed-save retry, scoped persistence, cache and restart checks. Do not install this test mod into a real pack instance: it deliberately writes sentinel configurations and automatically exits the isolated client.

Compile the normal project first, then run `compile-harness.ps1` with JDK 8, a fresh fixture directory, mapped Forge 1.12.2-14.23.5.2860, the actual runtime classpath, generated MCP-to-SRG mappings and SpecialSource 1.8.3. Launch that fixture using the normal Forge launch wrapper with an offline identity, asset/native paths, CE QoL, SimpleDifficulty, QualityTools, Refined Storage and their required libraries. The bundled JER requires JEI or HEI. Do not copy accounts, real saves or real user options into the fixture.

The fixture baseline uses temperature Scale 1.25/BackgroundAlpha 173, hydration tooltip=true/HUD=false/details=false and fishing reserve=10. Its test consumption rules provide apple=1, melon=3, bread=0, carrot=-3 and potato=40. The initial language is selected through the isolated `options.txt`. Supply `-Dsmoke.captures=<existing absolute folder>` for PNG evidence.

Successful full runs finish with:

```
SMOKE_PRESET_DIFF_PASS
SMOKE_PRESET_FIELD_UNDO_PASS
SMOKE_HUD_NAMED_SELECTION_PASS
SMOKE_HUD_CANCEL_RESIZE_PASS
SMOKE_HUD_SAVE_PASS
SMOKE_HUD_CACHE_PASS
SMOKE_HUD_LIFECYCLE_PASS
SMOKE_HUD_UNDO_PASS
SMOKE_COMPLETE HUD undo and existing client integration
```

The preset undo check applies an all-module preset, then saves two colors in the temperature settings screen. The preset changed one of those colors and left the other alone. The check verifies that cancel keeps every setting, undo restores the eligible values while preserving both later colors, and redo reapplies only the values that undo restored. It checks the localized field count, reads the saved files and repeats the state comparison after Forge sync.

Before applying, the preset check verifies localized field names and old/new values for temperature scale, tooltip visibility and rod durability reserve. It checks that a matching setting is absent, exercises both page buttons at a reduced window height, cancels and reopens the preview, then confirms it and verifies the saved settings. It also checks that a newly imported preset opens the same preview without automatically changing settings.

The HUD keyboard check clicks each localized selector at the editor's minimum size and on three overlapping panels. It verifies the arrows move only the selected panel by one GUI pixel without snapping, stop at the existing layout boundaries, and leave the on-disk and live settings intact until Save.

The layout undo check saves a combined layout after dragging and nudging the panels, edits the rod protection threshold in its own screen, and verifies cancel, undo and redo through the presets screen. Run a second full client process with the same isolated settings plus `-Dsmoke.restartCheck=true`. It compares every captured preset setting against `hud-expected.json`, checks both manually saved colors and finishes with `SMOKE_HUD_RESTART_PASS exactAllSettings=true`. Repeat full and restart runs separately for `en_us` and `zh_cn`.

Add `-Dsmoke.expectKeyProfiles=true` to both runs to exercise the key profile library. The full check saves and exports live bindings, imports a profile with a missing function, and compares live bindings and `options.txt` before and after cancelling its preview. It then checks a confirmed conflict, a Ctrl combination, batch undo, and switching back to a saved profile. Look for `SMOKE_KEY_PROFILES_PASS` in the full run and `SMOKE_KEY_PROFILES_RESTART_PASS` after restart.

The intentional blocked save logs an error before retry; the success markers and absence of `SMOKE_FAILED` distinguish it from an unexpected failure. Neither these checks nor cached presentation identity assertions measure pack FPS or exercise real-world continuous fishing.

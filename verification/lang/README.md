# Simplified Chinese client regression

`LanguageSmoke.java` runs inside a disposable Forge client. It opens the real First Aid 1.6.22 health screen in a flat integrated world and checks its initialized buttons and the loaded Minecraft language table.

From the repository, use a fresh label for each run.

```powershell
& 'verification/lang/run-stock.ps1' -Artifact 'dist/ceqol-1.4.12.jar' -Label 'lang-pack' -Mode pack
& 'verification/lang/run-stock.ps1' -Artifact 'dist/ceqol-1.4.12.jar' -Label 'lang-off' -Mode off
& 'verification/lang/run-stock.ps1' -Artifact 'dist/ceqol-1.4.12.jar' -Label 'lang-custom' -Mode custom
& 'verification/lang/run-stock.ps1' -Artifact 'dist/ceqol-1.4.12.jar' -Label 'lang-en' -Mode english
```

- `pack` keeps the original v涛.4 translation ZIP. The First Aid button reads `头部`, the shared key still reads `头颅编辑`, and the ZIP's Quality Tools translations have priority.
- `off` uses no user resource packs. The First Aid button retains its native `头`, and Quality Tools uses the bundled translations.
- `custom` adds a higher-priority user translation and checks that the custom labels survive.
- `english` checks the original English First Aid and Quality Tools names.

The stock runner writes `build/runtime-lang-<label>/stdout.log`, the screenshot and `game/mods/languagesmoke-test.jar`. A passing run ends with `LANGUAGE_SMOKE_COMPLETE`. On 1.4.11, `pack` fails at the First Aid label, and `off` fails at the Quality Tools station title. The three Chinese modes also check the new HEI, More Refined Storage and Elemental End language keys.

To exercise the complete v涛.4 pack, place the generated test JAR and the candidate into a disposable copy of that pack. Launch the copy in Chinese using `-Dsmoke.languageMode=pack -Dsmoke.v4=true -Dsmoke.captures=../captures`, with a `captures` directory next to the fixture game directory. The full mode also checks the real Elemental End item display name.

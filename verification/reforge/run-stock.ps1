param(
    [Parameter(Mandatory=$true)][string]$Artifact,
    [Parameter(Mandatory=$true)][string]$Label,
    [ValidateSet('en_us','zh_cn')][string]$Language='en_us',
    [switch]$AllowUnknownItems,
    [switch]$ExpectOdds,
    [switch]$ExpectOddsHelp,
    [switch]$ExpectReforgeAttempts,
    [switch]$ExpectReforgeSearch,
    [switch]$ExpectReforgeTargets,
    [switch]$ExpectReforgeSavedTargets,
    [switch]$ExpectReforgeNamedTargets,
    [switch]$ExpectReforgeTargetNotice,
    [switch]$ExpectReforgeTargetProtection,
    [switch]$DisableTargetNotice,
    [switch]$MeasurePreviewLayout,
    [switch]$CheckSavedTargetsRestart,
    [switch]$ExpectSelectionMemory,
    [switch]$ExpectTemperatureFallback,
    [switch]$ExpectFishingSummary,
    [switch]$ExpectHudAreas,
    [switch]$ExpectClientTools,
    [switch]$CheckAutoRoll,
    [switch]$PrepareOnly
)
$ErrorActionPreference='Stop'
if ($Label -notmatch '^[a-zA-Z0-9.-]+$') { throw 'Label may contain only letters, digits, periods and dashes.' }
$repo=[IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../..'))
$fixture=Join-Path $repo ("build/runtime-reforge-" + $Label)
$runtime=Join-Path $repo 'build/runtime-rs-e2e'
$versions='E:/PCL/.minecraft/versions'
$pack=Join-Path $versions 'Rlcraft-CEAddons v涛.3.3'
$javaHome=Join-Path $versions 'RLCMJ V4.0 BETA3/world-backup-mod/.toolchains/jdk8/jdk8u504-b01'
$cache=Join-Path $env:USERPROFILE '.gradle/caches/forge_gradle'
$forge=Join-Path $cache 'minecraft_user_repo/net/minecraftforge/forge/1.12.2-14.23.5.2860_mapped_stable_39-1.12/forge-1.12.2-14.23.5.2860_mapped_stable_39-1.12.jar'
$specialSource=Join-Path $cache 'maven_downloader/net/md-5/SpecialSource/1.8.3/SpecialSource-1.8.3-shaded.jar'
$qt=Join-Path $pack 'mods/QualityTools-1.0.7_for_1.12.2.jar'
New-Item -ItemType Directory -Force -Path "$fixture/game/mods","$fixture/game/config","$fixture/classes","$fixture/captures" | Out-Null
Copy-Item -LiteralPath "$runtime/runtime-classpath.txt" -Destination $fixture
foreach ($mod in 'Baubles-1.12-1.5.2.jar','jei_1.12.2-4.16.1.1013.jar','PotionCore-1.9_for_1.12.2.jar','SimpleDifficulty-1.12.2-0.3.9.jar') {
    Copy-Item -LiteralPath "$runtime/game/mods/$mod" -Destination "$fixture/game/mods"
}
Copy-Item -LiteralPath $qt -Destination "$fixture/game/mods"
if ($ExpectHudAreas) {
    foreach ($mod in 'xaerolib-forge-1.12.2-1.7.3.jar','xaerominimap-forge-1.12.2-26.6.0.jar') {
        Copy-Item -LiteralPath "$repo/libs/$mod" -Destination "$fixture/game/mods"
    }
}
Copy-Item -LiteralPath "$pack/config/qualitytools" -Destination "$fixture/game/config" -Recurse -Force
if ($AllowUnknownItems) {
    $general=Join-Path $fixture 'game/config/qualitytools/general.cfg'
    (Get-Content -LiteralPath $general -Raw).Replace('B:"ignore unknown items"=false','B:"ignore unknown items"=true') |
        Set-Content -LiteralPath $general -Encoding ASCII
}
$options=@('guiScale:2',"lang:$Language",'pauseOnLostFocus:false','maxFps:60','enableVsync:false','renderDistance:2','soundCategory_master:0.0')
if ($Language -eq 'zh_cn') {
    New-Item -ItemType Directory -Force -Path "$fixture/game/resourcepacks" | Out-Null
    Copy-Item -LiteralPath "$pack/resourcepacks/Rlcraft CE汉化材质包.zip" -Destination "$fixture/game/resourcepacks/v33-localization.zip"
    $options+='resourcePacks:["v33-localization.zip"]'
}
$options | Set-Content -LiteralPath "$fixture/game/options.txt" -Encoding ASCII
$runtimeCp=(Get-Content -LiteralPath "$fixture/runtime-classpath.txt" -Raw).Trim()
$cp=@($forge,$qt,(Resolve-Path -LiteralPath $Artifact).Path,
    (Join-Path $fixture 'game/mods/SimpleDifficulty-1.12.2-0.3.9.jar'),$runtimeCp) -join ';'
& "$javaHome/bin/javac.exe" -encoding UTF-8 -cp $cp -d "$fixture/classes" "$PSScriptRoot/ReforgeSmoke.java"
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& "$javaHome/bin/jar.exe" cf "$fixture/harness-dev.jar" -C "$fixture/classes" .
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& "$javaHome/bin/java.exe" -cp ($specialSource+';'+$cp) net.md_5.specialsource.SpecialSource --in-jar "$fixture/harness-dev.jar" --out-jar "$fixture/game/mods/reforgesmoke-test.jar" --srg-in "$repo/build/createMcpToSrg/output.tsrg" --live
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
Copy-Item -LiteralPath ([IO.Path]::GetFullPath($Artifact)) -Destination "$fixture/game/mods/ceqol.jar"
$game=Join-Path $fixture 'game'
$native=Join-Path $versions 'Rlcraft-CEAddons v涛.3/Rlcraft-CEAddons v涛.3-natives'
$captureDir=Join-Path $fixture 'captures'
$javaArgs=@(
    '-Xms256M','-Xmx1536M',
    ('-Djava.library.path="'+$native+'"'),
    ('-Dsmoke.captures="'+$captureDir+'"'),
    '-Dfml.disableVersionCheck=true','-Dlog4j2.formatMsgNoLookups=true',
    '-cp',('"'+$runtimeCp+'"'),'net.minecraft.launchwrapper.Launch',
    '--username','ReforgeSmoke','--version','isolated-reforge-smoke','--gameDir',('"'+$game+'"'),
    '--assetsDir','"E:/PCL/.minecraft/assets"','--assetIndex','1.12',
    '--uuid','00000000000000000000000000000001','--accessToken','0',
    '--userType','legacy','--versionType','Forge','--tweakClass','net.minecraftforge.fml.common.launcher.FMLTweaker',
    '--width','1024','--height','640'
)
if ($AllowUnknownItems) { $javaArgs=@('-Dsmoke.expectTrinkets=true')+$javaArgs }
if ($ExpectReforgeSearch) {
    $ExpectReforgeAttempts = $true
    $javaArgs = @('-Dsmoke.expectReforgeSearch=true') + $javaArgs
}
if ($CheckSavedTargetsRestart) {
    $ExpectReforgeSavedTargets = $true
    $javaArgs = @('-Dsmoke.checkReforgeSavedTargetsRestart=true') + $javaArgs
}
if ($ExpectReforgeNamedTargets) {
    $ExpectReforgeSavedTargets = $true
    $javaArgs = @('-Dsmoke.expectReforgeNamedTargets=true') + $javaArgs
}
if ($ExpectReforgeSavedTargets) {
    $ExpectReforgeTargets = $true
    $javaArgs = @('-Dsmoke.expectReforgeSavedTargets=true') + $javaArgs
}
if ($ExpectReforgeTargetNotice) { $javaArgs = @('-Dsmoke.expectReforgeTargetNotice=true') + $javaArgs }
if ($ExpectReforgeTargetProtection) {
    $featureFile=Join-Path $fixture 'game/config/ceqol-features.cfg'
    $notice = if ($DisableTargetNotice) { 'false' } else { 'true' }
    if ($DisableTargetNotice) { $javaArgs = @('-Dsmoke.disableTargetNotice=true') + $javaArgs }
    @('features {','    B:qualityTargetProtection=true',"    B:qualityTargetNotice=$notice",'}') |
        Set-Content -LiteralPath $featureFile -Encoding ASCII
    $javaArgs = @('-Dsmoke.expectReforgeTargetProtection=true') + $javaArgs
}
if ($ExpectReforgeTargets) {
    $ExpectReforgeAttempts = $true
    $ExpectSelectionMemory = $true
    $javaArgs = @('-Dsmoke.expectReforgeTargets=true') + $javaArgs
}
if ($ExpectOdds -or $ExpectOddsHelp -or $ExpectReforgeAttempts) { $javaArgs=@('-Dsmoke.expectOdds=true')+$javaArgs }
if ($ExpectOddsHelp -or $ExpectReforgeAttempts) { $javaArgs=@('-Dsmoke.expectReforgeOddsHelp=true')+$javaArgs }
if ($ExpectReforgeAttempts) { $javaArgs=@('-Dsmoke.expectReforgeAttempts=true')+$javaArgs }
if ($ExpectSelectionMemory) { $javaArgs=@('-Dsmoke.expectSelectionMemory=true')+$javaArgs }
if ($ExpectTemperatureFallback) { $javaArgs=@('-Dsmoke.expectTemperatureFallback=true')+$javaArgs }
if ($ExpectFishingSummary) { $javaArgs=@('-Dsmoke.expectFishingSummary=true')+$javaArgs }
if ($ExpectHudAreas) { $javaArgs=@('-Dsmoke.expectHudAreas=true')+$javaArgs }
if ($ExpectClientTools) {
    $javaArgs=@('-Dsmoke.clientTools=true')+$javaArgs
    @('containers {','    B:enabled=true','    I:opacity=85','}',
      'anvil {','    B:showCost=true','}',
      'sounds {','    B:enabled=true','    B:anvil=true',
      '    S:presets <','        THUNDER','        VILLAGER','        WATER','        PORTAL','     >',
      '    S:rules <','        minecraft:entity.experience_orb.pickup','     >','}') |
        Set-Content -LiteralPath "$fixture/game/config/ceqol-tools.cfg" -Encoding ASCII
}
if ($CheckAutoRoll) {
    $javaArgs=@('-Dsmoke.autoRoll=true')+$javaArgs
    @('actions {','    B:AUTO=true','    I:attempts=2','}') |
        Set-Content -LiteralPath "$fixture/game/config/ceqol-tools.cfg" -Encoding ASCII
}
if ($MeasurePreviewLayout) { $javaArgs=@('-Dsmoke.measurePreviewLayout=true')+$javaArgs }
if ($Language -eq 'zh_cn') { $javaArgs=@('-Dsmoke.expectZhTranslations=true')+$javaArgs }
@{ FilePath="$javaHome/bin/java.exe"; Arguments=$javaArgs -join ' '; WorkingDirectory=$game } |
    ConvertTo-Json | Set-Content -LiteralPath "$fixture/launch-stock.json" -Encoding UTF8
if ($PrepareOnly) {
    Write-Output "Prepared isolated reforge smoke at $fixture."
    return
}
& python -B "$repo/verification/windows/run-isolated.py" $fixture
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
if ($ExpectClientTools) {
    foreach ($test in 'RECENTS','SOUND','CHEST','WORLD') {
        if (!(Select-String -LiteralPath "$fixture/stdout.log" -Quiet -Pattern "TOOLS_${test}_PASS")) {
            throw "Tool check failed: $test"
        }
    }
    return
}
$results = Select-String -LiteralPath "$fixture/stdout.log" -Pattern 'REFORGE_|TEMPERATURE_FALLBACK_|FISHING_SUMMARY_|FISHING_MOUSE_' | ForEach-Object Line
$results
if (-not ($results -match 'REFORGE_SMOKE_COMPLETE')) { exit 1 }
if ($ExpectReforgeTargets -and -not ($results -match 'REFORGE_TARGETS_PASS')) { exit 1 }
if ($ExpectReforgeSavedTargets -and -not ($results -match 'REFORGE_SAVED_TARGETS_PASS')) { exit 1 }
if ($ExpectReforgeNamedTargets -and -not ($results -match 'REFORGE_NAMED_TARGETS_PASS')) { exit 1 }
if ($ExpectReforgeTargetNotice -and -not ($results -match 'REFORGE_TARGET_NOTICE_PASS')) { exit 1 }
if ($ExpectReforgeTargetProtection -and -not ($results -match 'REFORGE_TARGET_PROTECTION_PASS')) { exit 1 }
if ($ExpectFishingSummary -and -not ($results -match 'FISHING_SUMMARY_CLIENT_PASS')) { exit 1 }
if ($ExpectFishingSummary -and -not ($results -match 'FISHING_MOUSE_CLIENT_PASS')) { exit 1 }
if ($MeasurePreviewLayout -and -not ($results -match 'REFORGE_LAYOUT_COMPLETE')) { exit 1 }

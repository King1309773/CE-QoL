param(
    [Parameter(Mandatory=$true)][string]$PackRoot,
    [Parameter(Mandatory=$true)][string]$Artifact,
    [ValidatePattern('^[a-zA-Z0-9][a-zA-Z0-9_.-]*$')][string]$RunName='drops-cleanroom',
    [string]$Java8Home='E:/PCL/.minecraft/versions/RLCMJ V4.0 BETA3/world-backup-mod/.toolchains/jdk8/jdk8u504-b01',
    [string]$Java25Home=(Join-Path $env:USERPROFILE '.cleanroom/java/azul_zulu-25/zulu25.28.85-ca-jdk25.0.0-win_x64'),
    [string]$CleanroomRoot=(Join-Path $env:USERPROFILE '.cleanroom/relauncher'),
    [string]$CleanroomVersion='0.5.17-alpha',
    [string]$MinecraftRoot='E:/PCL/.minecraft',
    [string]$GradleCache=(Join-Path $env:USERPROFILE '.gradle/caches/forge_gradle'),
    [switch]$SmallGrid,
    [switch]$DisableSupplements,
    [switch]$CheckNewFeatures,
    [switch]$CheckLookupFeedback,
    [switch]$CheckTargetVariant,
    [switch]$CheckRecentQueries,
    [switch]$CheckFavorites,
    [switch]$CheckJerFonts,
    [switch]$CheckSharedSettings,
    [switch]$CheckSharedSettingsUndo,
    [switch]$CheckBackupOnboarding,
    [switch]$CheckFreeCam,
    [switch]$CheckMobHighlights,
    [ValidateSet('memory','control','frames','parts','soak','soak-control','focus','drops')][string]$ProfileHighlights,
    [switch]$CleanProfile,
    [switch]$ScanBench,
    [switch]$CompareScans,
    [switch]$CheckActions,
    [switch]$CheckClientTools,
    [switch]$CheckTradesAndPack,
    [switch]$CheckShortcutConflicts,
    [switch]$CheckExtras,
    [switch]$CheckHelpers,
    [switch]$WithoutHelpers,
    [switch]$WithoutDebris,
    [switch]$WithoutHech,
    [switch]$PrepareOnly
)
$ErrorActionPreference='Stop'
if ($CleanProfile -and (!$ProfileHighlights -or $PrepareOnly)) { throw 'Cleanup is for completed highlight profiles only' }
if ($ProfileHighlights) {
    $WithoutHelpers=$ProfileHighlights -ne "focus"
    if ($PSBoundParameters.Keys | Where-Object { $_ -match '^(Check|ScanBench|CompareScans)' }) {
        throw 'Run one profile at a time without other scenarios'
    }
}
if ($CompareScans) { $ScanBench=$true }
if ($ScanBench) { $CheckMobHighlights=$true; $WithoutHelpers=$true }
if ($CheckSharedSettingsUndo -or $CheckBackupOnboarding) { $CheckSharedSettings=$true }
$repo=[IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../..'))
$fixture=Join-Path $repo "build/$RunName"
if ($ProfileHighlights -and ($RunName -notmatch '^profile-162-[a-zA-Z0-9-]+$' -or (Test-Path -LiteralPath $fixture))) {
    throw 'Use a fresh profile-162-... fixture'
}
$game=Join-Path $fixture 'game'
$captures=Join-Path $fixture 'captures'
$classes=Join-Path $fixture 'classes'
$pack=(Resolve-Path -LiteralPath $PackRoot).Path
$mod=(Resolve-Path -LiteralPath $Artifact).Path
$packPrefix=$pack.TrimEnd('\','/')+[IO.Path]::DirectorySeparatorChar
$fixturePrefix=$fixture.TrimEnd('\','/')+[IO.Path]::DirectorySeparatorChar
if ($packPrefix.StartsWith($fixturePrefix, [StringComparison]::OrdinalIgnoreCase) -or
        $fixturePrefix.StartsWith($packPrefix, [StringComparison]::OrdinalIgnoreCase)) {
    throw 'The source pack and fixture directories must be separate.'
}
if ($CheckFavorites -and ($DisableSupplements -or (Test-Path -LiteralPath $fixture))) {
    throw 'The favorites check needs a fresh fixture with the normal drop pages.'
}
if ($CheckSharedSettings -and ($CheckFavorites -or (Test-Path -LiteralPath $fixture))) {
    throw 'The shared settings check needs its own fresh fixture.'
}
New-Item -ItemType Directory -Path $game,$classes,$captures -Force | Out-Null
$packName=Split-Path -Leaf $pack
$excludedFiles=@('ceqol*.jar','*.log',"$packName.jar","$packName.json")
if ($WithoutHelpers) { $excludedFiles+=@('bluesclient*.jar','debrisclient*.jar','great-scrollable-tooltips*.jar') }
if ($WithoutDebris) { $excludedFiles+='debrisclient*.jar' }
if ($WithoutHech) { $excludedFiles+='hecharacters*.jar' }
if ($CheckFavorites) { $excludedFiles+=@('ceqol-mob-favorites.cfg','ceqol-mob-favorites.cfg.bak') }
& robocopy $pack $game /E /XJ /R:1 /W:1 /NFL /NDL /NP /XD saves logs PCL mod-backups backups screenshots '*-natives' /XF @excludedFiles
if ($LASTEXITCODE -ge 8) { throw "Could not copy the pack ($LASTEXITCODE)." }

$runtimeLibraries=@((Join-Path $CleanroomRoot 'libraries'),(Join-Path $MinecraftRoot 'libraries'))
$libraries=foreach ($name in 'net.minecraftforge.json','org.lwjgl3.json') {
    $manifest=Get-Content -LiteralPath (Join-Path $CleanroomRoot "$CleanroomVersion/$name") -Raw | ConvertFrom-Json
    foreach ($library in $manifest.libraries) {
        if ($library.rules -and -not ($library.rules | Where-Object {
            $_.action -eq 'allow' -and (-not $_.os -or $_.os.name -eq 'windows')
        })) { continue }
        $parts=$library.name.Split(':')
        if ($parts.Length -eq 4 -and $parts[3].StartsWith('natives-') -and $parts[3] -ne 'natives-windows') { continue }
        $path=$library.downloads.artifact.path
        if (-not $path) {
            $path=$parts[0].Replace('.','/')+'/'+$parts[1]+'/'+$parts[2]+'/'+$parts[1]+'-'+$parts[2]
            if ($parts.Length -eq 4) { $path+='-'+$parts[3] }
            $path+='.jar'
        }
        $file=$runtimeLibraries | ForEach-Object { Join-Path $_ $path } |
            Where-Object { Test-Path -LiteralPath $_ -PathType Leaf } | Select-Object -First 1
        if (-not $file) { throw "Missing runtime library $($library.name)." }
        $file.Replace('\','/')
    }
}
$libraries+=(Join-Path $CleanroomRoot 'libraries/com/mojang/minecraft/1.12.2/minecraft-1.12.2.jar').Replace('\','/')
$runtimeCp=($libraries | Select-Object -Unique) -join ';'

$forge=Join-Path $GradleCache 'minecraft_user_repo/net/minecraftforge/forge/1.12.2-14.23.5.2860_mapped_stable_39-1.12/forge-1.12.2-14.23.5.2860_mapped_stable_39-1.12.jar'
$specialSource=Join-Path $GradleCache 'maven_downloader/net/md-5/SpecialSource/1.8.3/SpecialSource-1.8.3-shaded.jar'
$hei=Join-Path $game 'mods/HadEnoughItems_1.12.2-4.37.2.jar'
$ct=Join-Path $game 'mods/CraftTweaker2-1.12-4.1.20.703.jar'
# Cleanroom provides this legacy keyboard API at run time; javac uses the Forge 1.12.2 version.
$legacyLwjgl=Join-Path $MinecraftRoot 'libraries/org/lwjgl/lwjgl/lwjgl/2.9.4-nightly-20150209/lwjgl-2.9.4-nightly-20150209.jar'
$cp=(@($forge,$hei,$ct,$mod,$legacyLwjgl)+$libraries) -join ';'
$devJar=Join-Path $fixture 'harness-dev.jar'
if ($ProfileHighlights -eq 'parts') {
    & python -B (Join-Path $repo 'verification/performance/highlight_variants.py') $fixture
    if($LASTEXITCODE){throw 'Cannot prepare isolated comparison sources'}
    $variants=@('ProfileCategoryScreen.java','PreviousMobs.java','SortedMobs.java','PreviousMenu.java','PreviousButton.java') | ForEach-Object { Join-Path $fixture $_ }
    $devCp=(Join-Path $repo 'build/classes/java/main')+';'+$cp
    & (Join-Path $Java8Home 'bin/javac.exe') -encoding UTF-8 -cp $devCp -d $classes @variants
    if($LASTEXITCODE){throw 'Cannot compile isolated comparison sources'}
}
if ($CompareScans) {
    # Recompile the unmodified hot paths of the previous release under separate class names.
    $legacy=@()
    foreach($source in 'tools/MobHighlights','tools/SpawnerAlerts','CategoryScreen') {
        $name=Split-Path -Leaf $source
        $body=git -C $repo show "v1.6.1:src/main/java/dev/rlcraftceaddons/ceqol/client/$source.java"
        if ($LASTEXITCODE -ne 0) { throw 'Missing v1.6.1 reference source' }
        $file=Join-Path $fixture "Baseline$name.java"
        [IO.File]::WriteAllText($file,(($body -join [Environment]::NewLine).Replace($name,"Baseline$name")),[Text.UTF8Encoding]::new($false))
        $legacy+=$file
    }
    $devCp=(Join-Path $repo 'build/classes/java/main')+';'+$cp
    & (Join-Path $Java8Home 'bin/javac.exe') -encoding UTF-8 -cp $devCp -d $classes @legacy
    if($LASTEXITCODE -ne 0){throw 'Could not build scan baselines'}
}
& (Join-Path $Java8Home 'bin/javac.exe') -encoding UTF-8 -cp $cp -d $classes `
    (Join-Path $PSScriptRoot 'DropsSmoke.java') (Join-Path $PSScriptRoot 'SharedSettingsSmoke.java') `
    (Join-Path $PSScriptRoot 'FreeCamSmoke.java') (Join-Path $PSScriptRoot 'MobHighlightsSmoke.java') (Join-Path $PSScriptRoot 'ScanBench.java') (Join-Path $repo 'verification/performance/HighlightBench.java') (Join-Path $repo 'verification/performance/ImportantDropBench.java') (Join-Path $repo 'verification/performance/HighlightFrames.java') (Join-Path $repo 'verification/performance/HighlightParts.java') (Join-Path $PSScriptRoot 'ActionsSmoke.java') (Join-Path $PSScriptRoot 'HelpersSmoke.java')
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& (Join-Path $Java8Home 'bin/jar.exe') cf $devJar -C $classes .
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& (Join-Path $Java8Home 'bin/java.exe') -cp "$specialSource;$cp" net.md_5.specialsource.SpecialSource `
    --in-jar $devJar --out-jar (Join-Path $game 'mods/dropssmoke-test.jar') `
    --srg-in (Join-Path $repo 'build/createMcpToSrg/output.tsrg') --live
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
Copy-Item -LiteralPath $mod -Destination (Join-Path $game 'mods/ceqol.jar') -Force
Copy-Item -LiteralPath (Join-Path $PSScriptRoot 'zz_ceqol_drops_smoke.zs') -Destination (Join-Path $game 'scripts') -Force
if ($SmallGrid) {
    $jerConfig=Join-Path $game 'config/jeresources/jeresources.cfg'
    $config=Get-Content -LiteralPath $jerConfig -Raw
    $config=$config -replace '(I:itemsPerColumn=)\d+','${1}2' -replace '(I:itemsPerRow=)\d+','${1}2'
    Set-Content -LiteralPath $jerConfig -Value $config -Encoding UTF8
}

$launch=@('-Xms1024M','-Xmx6144M','--enable-native-access=ALL-UNNAMED','-Dfile.encoding=UTF-8',
    '-Ddrops.captures=../captures','-Dfml.disableVersionCheck=true',
    '-cp',$runtimeCp,'top.outlands.foundation.boot.Foundation',
    '--username','DropsSmoke','--version','isolated-cleanroom-check','--gameDir','.',
    '--assetsDir',(Join-Path $MinecraftRoot 'assets').Replace('\','/'),'--assetIndex','1.12',
    '--uuid','00000000000000000000000000000001','--accessToken','0','--userType','legacy',
    '--versionType','Cleanroom','--tweakClass','net.minecraftforge.fml.common.launcher.FMLTweaker',
    '--width','1024','--height','640')
if ($CheckHelpers) {
    @('features {','    B:baubleRefill=true','    B:baubleReroll=true','    B:warnWither=true','    B:warnGorgon=true','    B:warnElder=true','    B:scrollTooltips=true','    B:rsQualityTransfer=false','}') |
        Set-Content -LiteralPath (Join-Path $game 'config/ceqol-features.cfg') -Encoding ascii
    $launch = @('-Ddrops.helpers=true',"-Ddrops.withoutHelpers=$WithoutHelpers") + $launch
}
if ($CheckExtras) {
    @('features {','    B:heiPinyin=true','    B:heiComments=true','    B:settingsPinyin=true','    B:settingsComments=true','    B:hideNausea=true','    B:hideBlindness=true','    B:showInvisibleMobs=true','    B:xaeroBiomes=true','    B:extraTooltips=true','}') |
        Set-Content -LiteralPath (Join-Path $game 'config/ceqol-features.cfg') -Encoding ascii
    $launch = @('-Ddrops.checkExtras=true',"-Ddrops.noDebris=$WithoutDebris","-Ddrops.noHech=$WithoutHech") + $launch
    $jeiCfg=Join-Path $game 'config/jei/jei.cfg'
    $raw=Get-Content -LiteralPath $jeiCfg -Raw
    Set-Content -LiteralPath $jeiCfg -Value ($raw -replace 'S:tooltipSearchMode=ENABLED','S:tooltipSearchMode=DISABLED') -Encoding ascii
}
if ($DisableSupplements) {
    @('features {','    B:scriptedDrops=false','    B:lycanitesDrops=false','    B:lootTableDrops=false','}') |
        Set-Content -LiteralPath (Join-Path $game 'config/ceqol-features.cfg') -Encoding ascii
    $launch = @('-Ddrops.supplementsDisabled=true') + $launch
}
if ($CheckNewFeatures -or $CheckLookupFeedback -or $CheckTargetVariant -or $CheckRecentQueries -or $CheckFavorites) {
    $launch = @('-Ddrops.checkNewFeatures=true') + $launch
}
if ($CheckLookupFeedback) { $launch = @('-Ddrops.checkLookupFeedback=true') + $launch }
if ($CheckTargetVariant) { $launch = @('-Ddrops.checkTargetVariant=true') + $launch }
if ($CheckRecentQueries -or $CheckFavorites) { $launch = @('-Ddrops.checkRecentQueries=true') + $launch }
if ($CheckJerFonts) { $launch = @('-Ddrops.checkJerFonts=true') + $launch }
if ($CheckSharedSettings) { $launch = @('-Dceqol.helperSettingsDirectory=../helper-library') + $launch }
if ($CheckSharedSettingsUndo) { $launch = @('-Ddrops.checkSharedSettingsUndo=true') + $launch }
if ($CheckBackupOnboarding) { $launch = @('-Ddrops.checkBackupOnboarding=true') + $launch }
if ($CheckFreeCam) { $launch = @('-Ddrops.checkFreeCam=true') + $launch }
if ($CheckActions) {
    $launch = @('-Ddrops.actions=true') + $launch
    @('actions {','    B:PLAN=true','    B:PREVIEW=true','    B:CAMERA=true','    B:POINT=true','    B:AUTO=true','    I:attempts=2','}') |
        Set-Content -LiteralPath "$game/config/ceqol-tools.cfg" -Encoding ascii
}
if ($ScanBench) {
    $launch=@('-Ddrops.scanBench=true',"-Ddrops.compareScans=$CompareScans") + $launch
    @('features {',' B:warnWither=true',' B:warnGorgon=true',' B:warnElder=true','}') | Set-Content -LiteralPath "$game/config/ceqol-features.cfg" -Encoding ascii
}
if ($ProfileHighlights) {
    $launch=@("-Ddrops.profile=$ProfileHighlights") + $launch
    if ($ProfileHighlights -eq "focus") {
        @('actions {','    B:POINT=true','}','mobs {','    B:rare=true','    B:blight=true','}') |
            Set-Content -LiteralPath "$game/config/ceqol-tools.cfg" -Encoding ascii
    }
    $warnings=($ProfileHighlights -notin 'control','soak-control').ToString().ToLowerInvariant()
    @('features {'," B:warnWither=$warnings"," B:warnGorgon=$warnings"," B:warnElder=$warnings",'}') | Set-Content -LiteralPath "$game/config/ceqol-features.cfg" -Encoding ascii
    $opts=Join-Path $game 'options.txt'
    $lines=[IO.File]::ReadAllLines($opts) | Where-Object {$_ -notmatch '^(renderDistance|enableVsync|maxFps|pauseOnLostFocus|fullscreen|soundCategory_master):'}
    [IO.File]::WriteAllLines($opts, [string[]]($lines+@('renderDistance:6',$(if($ProfileHighlights -like 'soak*' -or $ProfileHighlights -in @('focus','drops')){'maxFps:40'}else{'maxFps:260'}),'enableVsync:false','pauseOnLostFocus:false','fullscreen:false','soundCategory_master:0.0')),[Text.UTF8Encoding]::new($false))
}
if ($CheckMobHighlights) {
    $launch = @('-Ddrops.checkMobHighlights=true') + $launch
}
if ($CheckMobHighlights -or $ProfileHighlights -eq 'frames') {
    # At the 1024x640 fixture resolution this profile's minimap covers the test mobs.
    $mapProfile=Join-Path $game 'config/xaero/minimap/profiles/default.cfg'
    if (Test-Path -LiteralPath $mapProfile) {
        $profileText=[IO.File]::ReadAllText($mapProfile).Replace('display_minimap = true','display_minimap = false')
        [IO.File]::WriteAllText($mapProfile,$profileText,[Text.UTF8Encoding]::new($false))
    }
}
if ($CheckClientTools) { $launch = @('-Ddrops.checkSoundPresets=true','-Ddrops.checkClientTools=true') + $launch }
if ($CheckTradesAndPack) { $launch = @('-Ddrops.checkTradesAndPack=true') + $launch }
if ($CheckShortcutConflicts) { $launch = @('-Ddrops.checkShortcutConflicts=true') + $launch }
$argsFile=Join-Path $fixture 'java.args'
function Write-LaunchArguments([string[]]$arguments) {
    [IO.File]::WriteAllLines($argsFile,[string[]]($arguments | ForEach-Object { '"'+$_+'"' }),[Text.UTF8Encoding]::new($false))
}
$initialLaunch=if ($CheckSharedSettings) { @('-Ddrops.checkSharedSettings=queue') + $launch }
    elseif ($CheckFavorites) { @('-Ddrops.checkFavorites=true') + $launch }
    else { $launch }
Write-LaunchArguments $initialLaunch
if ($PrepareOnly) {
    "Prepared isolated game directory at $game"
    exit 0
}
$stdout=Join-Path $fixture 'stdout.log'
function Invoke-DropsSmoke([string]$required) {
    & python -B (Join-Path $repo 'verification/windows/run-isolated.py') --timeout $(if ($ProfileHighlights -like "soak*") { 3500 } elseif ($ProfileHighlights) { 1500 } else { 480 }) (Join-Path $Java25Home 'bin/java.exe') $fixture
    if ($LASTEXITCODE -ne 0) { throw "The isolated drops check exited with status $LASTEXITCODE." }
    $result=Select-String -LiteralPath $stdout -Pattern 'DROPS_SMOKE_' | ForEach-Object { $_.Line }
    $result
    if (-not ($result -match 'DROPS_SMOKE_COMPLETE') -or ($required -and -not ($result -match $required))) {
        throw "The drops check did not finish successfully. See $stdout."
    }
    if ($CheckClientTools -and !(Select-String -LiteralPath $stdout -Quiet -Pattern 'SOUND_CATALOG_PASS')) {
        throw "The sound catalog check did not finish successfully."
    }
    if ($CheckTradesAndPack -and (
        !($result -match 'DROPS_SMOKE_PASS librarian trades') -or
        !($result -match 'DROPS_SMOKE_PASS VintageFix language paths') -or
        (Select-String -LiteralPath $stdout -Quiet -Pattern 'Failed loading villager librarian|Cannot list resources from pack CE QoL Chinese supplements'))) {
        throw "Trade or language pack compatibility check failed. See $stdout."
    }
    if ($CheckBackupOnboarding -and $required -eq 'DROPS_SMOKE_SHARED_SETTINGS_QUEUE_PASS' -and
            -not ($result -match 'DROPS_SMOKE_BACKUP_ONBOARDING_PASS')) {
        throw "The backup onboarding check did not finish successfully. See $stdout."
    }
}
if ($CheckHelpers) {
    Invoke-DropsSmoke 'DROPS_SMOKE_PASS Helpers'
    exit 0
}
if ($CheckExtras) {
    Invoke-DropsSmoke 'DROPS_SMOKE_PASS Client extras'
    exit 0
}
if ($CheckShortcutConflicts) {
    Invoke-DropsSmoke 'DROPS_SMOKE_PASS Tab shortcut conflict review'
    exit 0
}
if ($CheckClientTools) {
    Invoke-DropsSmoke 'DROPS_SMOKE_PASS CE QoL tool import and live client precedence'
    exit 0
}
if ($CheckActions) {
    Invoke-DropsSmoke 'DROPS_SMOKE_ACTIONS_PASS'
    exit 0
}
if ($ProfileHighlights) {
    $monitor=$null
    if ($ProfileHighlights -eq 'frames') {
        $scriptPath=Join-Path $repo 'verification/performance/sample-engine.ps1'
        $monitor=Start-Job -ScriptBlock { param($tool,$folder) & $tool -Fixture $folder } -ArgumentList $scriptPath,$fixture
    }
    try { Invoke-DropsSmoke 'DROPS_SMOKE_PROFILE_PASS' }
    finally {
        if ($monitor) {
            Wait-Job -Job $monitor -Timeout 4 | Out-Null
            if ($monitor.State -eq 'Running') { Stop-Job -Job $monitor }
            Receive-Job -Job $monitor -ErrorAction Continue
            Remove-Job -Job $monitor
        }
    }
    if ($CleanProfile) { & (Join-Path $repo 'verification/performance/clear-profile-copy.ps1') -RunName $RunName }
    exit 0
}
if ($CheckMobHighlights) {
    Invoke-DropsSmoke 'DROPS_SMOKE_MOBS_PASS'
    exit 0
}
if ($CheckFreeCam) {
    Invoke-DropsSmoke 'DROPS_SMOKE_FREECAM_PASS'
    exit 0
}
if (!$CheckFavorites -and !$CheckSharedSettings) {
    Invoke-DropsSmoke
    exit 0
}
if ($CheckSharedSettings) {
    Invoke-DropsSmoke 'DROPS_SMOKE_SHARED_SETTINGS_QUEUE_PASS'
} else {
    Invoke-DropsSmoke 'DROPS_SMOKE_FAVORITES_SAVE_PASS'
}
foreach ($name in 'stdout','stderr','desktop-probe') {
    Copy-Item -LiteralPath (Join-Path $fixture "$name.log") -Destination (Join-Path $fixture "$name-saved.log")
}
if ($CheckSharedSettings) {
    Write-LaunchArguments (@('-Ddrops.checkSharedSettings=applied') + $launch)
    if ($CheckSharedSettingsUndo) {
        Invoke-DropsSmoke 'DROPS_SMOKE_SHARED_SETTINGS_UNDO_QUEUE_PASS'
        foreach ($name in 'stdout','stderr','desktop-probe') {
            Copy-Item -LiteralPath (Join-Path $fixture "$name.log") -Destination (Join-Path $fixture "$name-applied.log")
        }
        # Simulate a settings edit after the undo confirmation, with the fixture stopped.
        $receipt=[IO.File]::ReadAllText((Join-Path $fixture 'shared-settings-smoke.properties'))
        $previous=[regex]::Match($receipt, '(?m)^xaero\.after=(-?\d+)(?=\r?$)')
        $manual=[regex]::Match($receipt, '(?m)^xaero\.manual=(-?\d+)(?=\r?$)')
        $mapConfig=Join-Path $game 'config/xaerohud.txt'
        $current=[IO.File]::ReadAllText($mapConfig)
        $positions=[regex]::Matches($current, '(?m)^module;(?=[^\r\n]*\bid=xaerominimap:minimap;)[^\r\n]*?\bx=(-?\d+)(?=;)')
        if (!$previous.Success -or !$manual.Success -or $positions.Count -ne 1 -or
                $positions[0].Groups[1].Value -ne $previous.Groups[1].Value -or
                $previous.Groups[1].Value -eq $manual.Groups[1].Value) {
            throw 'Cannot stage the late Xaero edit for the isolated undo check.'
        }
        $position=$positions[0].Groups[1]
        $edited=$current.Substring(0, $position.Index) + $manual.Groups[1].Value +
            $current.Substring($position.Index + $position.Length)
        [IO.File]::WriteAllText($mapConfig, $edited, [Text.UTF8Encoding]::new($false))
        Write-LaunchArguments (@('-Ddrops.checkSharedSettings=undone') + $launch)
        Invoke-DropsSmoke 'DROPS_SMOKE_SHARED_SETTINGS_UNDO_RESTART_PASS'
    } else {
        Invoke-DropsSmoke 'DROPS_SMOKE_SHARED_SETTINGS_RESTART_PASS'
    }
} else {
    Write-LaunchArguments (@('-Ddrops.checkFavoritesRestart=true') + $launch)
    Invoke-DropsSmoke 'DROPS_SMOKE_FAVORITES_RESTART_PASS'
}

param(
    [Parameter(Mandatory=$true)][string]$SourceFixture,
    [Parameter(Mandatory=$true)][string]$RunName,
    [ValidateSet('hud','hei')][string]$Suite = 'hud',
    [switch]$Pilot,
    [switch]$ReusePrepared,
    [ValidateSet('off','on','optimized')][string]$OnlyCondition,
    [ValidateRange(1, 10)][int]$HeiRounds = 5,
    [switch]$ColdProfile,
    [switch]$SplitCold,
    [switch]$SmoothFontComparison,
    [switch]$SmoothFontAllModes,
    [string]$Artifact,
    [string]$Java8Home = 'E:/PCL/.minecraft/versions/RLCMJ V4.0 BETA3/world-backup-mod/.toolchains/jdk8/jdk8u504-b01',
    [string]$Java25Home = (Join-Path $env:USERPROFILE '.cleanroom/java/azul_zulu-25/zulu25.28.85-ca-jdk25.0.0-win_x64')
)
$ErrorActionPreference = 'Stop'
if ($RunName -notmatch '^[a-zA-Z0-9][a-zA-Z0-9.-]*$') { throw 'Invalid benchmark directory name' }
if (($ColdProfile -or $SplitCold) -and $Suite -ne 'hei') { throw 'Cold profiling requires the HEI suite' }
if ($SmoothFontComparison -and ($Suite -ne 'hei' -or !$SplitCold)) {
    throw 'SmoothFont comparison requires -Suite hei -SplitCold'
}
if (($SmoothFontAllModes -and !$SmoothFontComparison) -or
        ($OnlyCondition -eq 'optimized' -and !$SmoothFontAllModes)) {
    throw 'Use -SmoothFontComparison -SmoothFontAllModes for optimization-only measurements'
}
$repo = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../..'))
$fixture = Join-Path $repo "build/$RunName"
$game = Join-Path $fixture 'game'
$source = (Resolve-Path -LiteralPath $SourceFixture).Path
if ($source -eq $fixture -or $fixture.StartsWith($source + '\', [StringComparison]::OrdinalIgnoreCase)) {
    throw 'The benchmark needs a disposable sibling fixture'
}
$argsPath = Join-Path $fixture 'java.args'
$options = Join-Path $game 'options.txt'
$features = Join-Path $game 'config/ceqol-features.cfg'
$template = Join-Path $fixture 'features-original.cfg'
$java25 = Join-Path $Java25Home 'bin/java.exe'
if (!$ReusePrepared) {
    if (Test-Path -LiteralPath $fixture) { throw 'Use a fresh benchmark directory' }
    New-Item -ItemType Directory -Path $game,(Join-Path $fixture 'classes') -Force | Out-Null
    & robocopy (Join-Path $source 'game') $game /E /XJ /R:1 /W:1 /NFL /NDL /NP /XD saves logs /XF '*smoke-test.jar' 'zz_ceqol_drops_smoke.zs' '*.log' '*.bak' | Out-Null
    if ($LASTEXITCODE -ge 8) { throw "Fixture copy failed ($LASTEXITCODE)" }
    if (Test-Path -LiteralPath $features) {
        Copy-Item -LiteralPath $features -Destination $template
    } else {
        @('features {','}') | Set-Content -LiteralPath $template -Encoding ascii
    }
}
if ($Artifact) {
    Copy-Item -LiteralPath (Resolve-Path -LiteralPath $Artifact).Path -Destination (Join-Path $game 'mods/ceqol.jar')
}

$hei = Join-Path $game 'mods/HadEnoughItems_1.12.2-4.37.2.jar'
$original = Join-Path $fixture 'hei-original.jar'
if (Test-Path -LiteralPath $original -PathType Leaf) {
    Copy-Item -LiteralPath $original -Destination $hei
}

$launchArgs = Get-Content -LiteralPath (Join-Path $source 'java.args') -Encoding utf8
$launchArgs = @($launchArgs | Where-Object { $_ -notmatch '^"-D(drops|framebench)\.' })
$runtime = $launchArgs[([array]::IndexOf($launchArgs, '"-cp"') + 1)].Trim('"')
$forgeCache = Join-Path $env:USERPROFILE '.gradle/caches/forge_gradle'
$forge = Join-Path $forgeCache 'minecraft_user_repo/net/minecraftforge/forge/1.12.2-14.23.5.2860_mapped_stable_39-1.12/forge-1.12.2-14.23.5.2860_mapped_stable_39-1.12.jar'
$special = Join-Path $forgeCache 'maven_downloader/net/md-5/SpecialSource/1.8.3/SpecialSource-1.8.3-shaded.jar'
$lwjgl = 'E:/PCL/.minecraft/libraries/org/lwjgl/lwjgl/lwjgl/2.9.4-nightly-20150209/lwjgl-2.9.4-nightly-20150209.jar'
$modFiles = (Get-ChildItem -LiteralPath (Join-Path $game 'mods') -Filter '*.jar' |
    Where-Object { $_.Name -match '^(HadEnoughItems|SimpleDifficulty|ceqol\.)' }).FullName
$cp = (@($forge,$lwjgl) + $modFiles + @($runtime)) -join ';'
$classes = Join-Path $fixture 'classes'
$devJar = Join-Path $fixture 'harness-dev.jar'
& (Join-Path $Java8Home 'bin/javac.exe') -proc:none -encoding UTF-8 -cp $cp -d $classes (Join-Path $PSScriptRoot 'FrameBench.java')
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& (Join-Path $Java8Home 'bin/jar.exe') cf $devJar -C $classes .
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& (Join-Path $Java8Home 'bin/java.exe') -cp "$special;$cp" net.md_5.specialsource.SpecialSource --in-jar $devJar --out-jar (Join-Path $game 'mods/ceqolframebench-test.jar') --srg-in (Join-Path $repo 'build/createMcpToSrg/output.tsrg') --live
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

if ($SplitCold) {
    $instrumented = Join-Path $fixture 'hei-instrumented.jar'
    if (!(Test-Path -LiteralPath $original)) {
        Copy-Item -LiteralPath $hei -Destination $original
    }
    if ((Get-FileHash -LiteralPath $original).Hash -ne 'E95DDB0B3A31DE59477E9617792D2E18BE623F901892BF1B361DE449DA899347') {
        throw 'Split profiling expects the HEI 4.37.2 JAR from v涛.4.'
    }
    $asm = @('asm','asm-tree' | ForEach-Object {
        $path = Join-Path $env:USERPROFILE ".gradle/caches/modules-2/files-2.1/org.ow2.asm/$_/6.2"
        (Get-ChildItem -LiteralPath $path -Filter "$_-6.2.jar" -Recurse | Select-Object -First 1).FullName
    }) -join ';'
    $tool = Join-Path $fixture 'hei-patch-tool'
    New-Item -ItemType Directory -Path $tool -Force | Out-Null
    & (Join-Path $Java8Home 'bin/javac.exe') -encoding UTF-8 -cp $asm -d $tool (Join-Path $PSScriptRoot 'PatchHeiPhases.java')
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
    & (Join-Path $Java8Home 'bin/java.exe') -cp "$tool;$asm" PatchHeiPhases $original $instrumented
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
}

if ($SmoothFontComparison) {
    $fontConfig = Join-Path $game 'config/smoothfont/smoothfont.cfg'
    $fontOriginal = [IO.File]::ReadAllBytes($fontConfig)
    $fontText = [IO.File]::ReadAllText($fontConfig)
    $modeLine = [regex]'(?m)^([ \t]*I:runMode=)[012](?=\r?$)'
    if ($modeLine.Matches($fontText).Count -ne 1) { throw 'Expected exactly one SmoothFont runMode' }
    $fontModes = @{ on = '0'; off = '1'; optimized = '2' }
}

$rounds = if ($Pilot) { 1 } elseif ($Suite -eq 'hei') { $HeiRounds } else { 5 }
$warmup = if ($Pilot) { 2 } else { 15 }
$seconds = if ($Pilot) { 4 } else { 30 }
$timeout = if ($Suite -eq 'hud' -and !$Pilot) { 1500 } else { 300 }
$featureKeys = 'scriptedDrops','lycanitesDrops','lootTableDrops'
$gameOptions = Get-Content -LiteralPath $options -Encoding utf8
$gameOptions = @($gameOptions | Where-Object { $_ -notmatch '^(pauseOnLostFocus|enableVsync|fullscreen):' })
$gameOptions += @('pauseOnLostFocus:false','enableVsync:false','fullscreen:false')
[IO.File]::WriteAllLines($options, [string[]]$gameOptions, [Text.UTF8Encoding]::new($false))

function Invoke-Arm($round, $condition) {
    $key = if ($Suite -eq 'hud') { 'hud' } else { "hei-$round-$condition" }
    $enabled = $SmoothFontComparison -or $condition -eq 'on'
    if ($SmoothFontComparison) {
        $key = "smoothfont-$round-$condition"
        $mode = $fontModes[$condition]
        [IO.File]::WriteAllText($fontConfig, $modeLine.Replace($fontText, ('${1}' + $mode)), [Text.UTF8Encoding]::new($false))
        Write-Output "SmoothFont round=$round mode=$mode condition=$condition"
    }
    if ($Suite -eq 'hei') {
        $config = Get-Content -LiteralPath $template -Raw
        foreach ($setting in $featureKeys) {
            $config = [regex]::Replace($config, "(?m)^\s*B:$setting=.*\r?\n", '')
        }
        $value = $enabled.ToString().ToLowerInvariant()
        $newline = [Environment]::NewLine
        $overrides = [string]::Join($newline, ($featureKeys | ForEach-Object { "    B:$_=$value" }))
        $config = $config.Replace('features {', ('features {' + $newline + $overrides + $newline))
        [IO.File]::WriteAllText($features, $config, [Text.UTF8Encoding]::new($false))
    }
    $switches = @(
        "-Dframebench.suite=$Suite", "-Dframebench.round=$round", "-Dframebench.enabled=$($enabled.ToString().ToLowerInvariant())",
        "-Dframebench.warmup=$warmup", "-Dframebench.seconds=$seconds", "-Dframebench.rounds=$rounds",
        "-Dframebench.output=../measurements/$key"
    ) | ForEach-Object { '"' + $_ + '"' }
    if ($SplitCold) {
        $switches = @('"-Dframebench.splitCold=true"','"-Dframebench.coldOnly=true"') + $switches
    }
    if ($SmoothFontComparison) { $switches = @('"-Dframebench.measureEntry=true"') + $switches }
    if ($ColdProfile) {
        $recording = '"-XX:StartFlightRecording=filename=../{0}.jfr,settings=profile,dumponexit=true,maxsize=128m,jdk.ExecutionSample#period=5ms"' -f $key
        $switches = @('"-Dframebench.coldOnly=true"','"-XX:FlightRecorderOptions=stackdepth=128"',
                $recording) + $switches
    }
    [IO.File]::WriteAllLines($argsPath, [string[]](@($switches) + $launchArgs), [Text.UTF8Encoding]::new($false))
    python -B (Join-Path $repo 'verification/windows/run-isolated.py') $java25 $fixture --timeout $timeout
    $status = $LASTEXITCODE
    foreach ($name in 'stdout','stderr','desktop-probe') {
        $log = Join-Path $fixture "$name.log"
        if (Test-Path -LiteralPath $log) { Copy-Item -LiteralPath $log -Destination (Join-Path $fixture "$key-$name.log") }
    }
    $log = Join-Path $fixture 'stdout.log'
    $complete = Select-String -LiteralPath $log -SimpleMatch 'FRAMEBENCH_COMPLETE'
    $failed = Select-String -LiteralPath $log -SimpleMatch 'FRAMEBENCH_FAILED'
    if ($status -ne 0 -or !$complete -or $failed) { throw "Benchmark arm $key did not finish ($status)" }
    Select-String -LiteralPath $log -Pattern 'FRAMEBENCH_(WORLD_ENTRY|READY|PASS|COMPLETE)' | ForEach-Object Line
}

try {
    if ($SplitCold) { Copy-Item -LiteralPath $instrumented -Destination $hei }
    if ($Suite -eq 'hud') {
        Invoke-Arm 1 'on'
    } else {
        for ($round = 1; $round -le $rounds; $round++) {
            $order = if ($SmoothFontAllModes) {
                $cycle = 'optimized','off','on'
                foreach ($offset in 0..2) { $cycle[($round - 1 + $offset) % 3] }
            } elseif ($round % 2 -eq 1) { 'off','on' } else { 'on','off' }
            foreach ($condition in $order) {
                if (!$OnlyCondition -or $condition -eq $OnlyCondition) { Invoke-Arm $round $condition }
            }
        }
    }
} finally {
    if ($SmoothFontComparison) { [IO.File]::WriteAllBytes($fontConfig, $fontOriginal) }
    if ($SplitCold) { Copy-Item -LiteralPath $original -Destination $hei }
}

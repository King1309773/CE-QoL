param(
    [Parameter(Mandatory=$true)][string]$SourceFixture,
    [Parameter(Mandatory=$true)][string]$Artifact,
    [string]$Baseline='dist/ceqol-1.4.34.jar',
    [ValidatePattern('^[a-zA-Z0-9][a-zA-Z0-9_.-]*$')][string]$RunName='runtime-key-profile-oracle-v4',
    [string]$Java8Home='E:/PCL/.minecraft/versions/RLCMJ V4.0 BETA3/world-backup-mod/.toolchains/jdk8/jdk8u504-b01',
    [string]$Java25Home=(Join-Path $env:USERPROFILE '.cleanroom/java/azul_zulu-25/zulu25.28.85-ca-jdk25.0.0-win_x64'),
    [string]$GradleCache=(Join-Path $env:USERPROFILE '.gradle/caches/forge_gradle'),
    [switch]$PrepareOnly,
    [switch]$ReusePrepared
)
$ErrorActionPreference='Stop'
$repo=[IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../..'))
$fixture=Join-Path $repo "build/$RunName"
$source=(Resolve-Path -LiteralPath $SourceFixture).Path
$fixturePrefix=$fixture.TrimEnd('\','/')+[IO.Path]::DirectorySeparatorChar
$sourcePrefix=$source.TrimEnd('\','/')+[IO.Path]::DirectorySeparatorChar
if ($sourcePrefix.StartsWith($fixturePrefix, [StringComparison]::OrdinalIgnoreCase) -or
        $fixturePrefix.StartsWith($sourcePrefix, [StringComparison]::OrdinalIgnoreCase)) {
    throw 'Use a separate, disposable fixture'
}

$game=Join-Path $fixture 'game'
$mods=Join-Path $game 'mods'
$mod=(Resolve-Path -LiteralPath $Artifact).Path
$published=(Resolve-Path -LiteralPath $Baseline).Path
$testJar=Join-Path $mods 'key-profile-oracle-test.jar'
if (!$ReusePrepared) {
    if (Test-Path -LiteralPath $fixture) { throw 'Choose a fresh fixture or use -ReusePrepared' }
    $classes=Join-Path $fixture 'classes'
    New-Item -ItemType Directory -Path $game,$classes -Force | Out-Null
    & robocopy (Join-Path $source 'game') $game /E /XJ /R:1 /W:1 /NFL /NDL /NP /XD saves logs /XF 'ceqol*.jar' '*smoke*.jar' '*-test.jar' '*.log' 'zz_ceqol_drops_smoke.zs' | Out-Null
    if ($LASTEXITCODE -ge 8) { throw "Fixture copy failed ($LASTEXITCODE)" }

    $launchArgs=@(Get-Content -LiteralPath (Join-Path $source 'java.args') -Encoding UTF8)
    $cpIndex=[array]::IndexOf($launchArgs, '"-cp"')
    if ($cpIndex -lt 0 -or $cpIndex + 1 -ge $launchArgs.Length) { throw 'Missing Cleanroom runtime classpath' }
    $runtime=$launchArgs[$cpIndex + 1].Trim('"')
    $forge=Join-Path $GradleCache 'minecraft_user_repo/net/minecraftforge/forge/1.12.2-14.23.5.2860_mapped_stable_39-1.12/forge-1.12.2-14.23.5.2860_mapped_stable_39-1.12.jar'
    $special=Join-Path $GradleCache 'maven_downloader/net/md-5/SpecialSource/1.8.3/SpecialSource-1.8.3-shaded.jar'
    $lwjgl='E:/PCL/.minecraft/libraries/org/lwjgl/lwjgl/lwjgl/2.9.4-nightly-20150209/lwjgl-2.9.4-nightly-20150209.jar'
    $classpath=@($forge,$mod,$lwjgl,$runtime) -join ';'
    $jdk8=Join-Path $Java8Home 'bin'
    $dev=Join-Path $fixture 'harness-dev.jar'
    & "$jdk8/javac.exe" -proc:none -encoding UTF-8 -cp $classpath -d $classes (Join-Path $PSScriptRoot 'KeyProfileOracle.java')
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
    & "$jdk8/jar.exe" cf $dev -C $classes .
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
    $remap=@('--in-jar',$dev,'--out-jar',$testJar,'--srg-in',(Join-Path $repo 'build/createMcpToSrg/output.tsrg'),'--live')
    & "$jdk8/java.exe" -cp "$special;$classpath" net.md_5.specialsource.SpecialSource @remap
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

    $launchArgs=@($launchArgs | Where-Object { $_ -notmatch '^"-D(drops|framebench|smoke)\.' })
    [IO.File]::WriteAllLines((Join-Path $fixture 'java.args'), [string[]]$launchArgs, [Text.UTF8Encoding]::new($false))
} elseif (!(Test-Path -LiteralPath $testJar -PathType Leaf)) {
    throw 'No prepared key profile harness in this fixture'
}

Copy-Item -LiteralPath $mod -Destination (Join-Path $mods 'ceqol.jar') -Force
Copy-Item -LiteralPath $published -Destination (Join-Path $fixture 'legacy-ceqol.jar') -Force
Get-FileHash -LiteralPath $mod,$published | Select-Object Hash,Path
if ($PrepareOnly) {
    "Prepared $fixture"
    exit 0
}

& python -B (Join-Path $repo 'verification/windows/run-isolated.py') (Join-Path $Java25Home 'bin/java.exe') $fixture --timeout 360
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
$log=Join-Path $fixture 'stdout.log'
$results=Select-String -LiteralPath $log -Pattern 'KEY_PROFILE_ORACLE_' | ForEach-Object Line
$results
if (!($results -match 'KEY_PROFILE_ORACLE_COMPLETE') -or ($results -match 'KEY_PROFILE_ORACLE_FAILED')) { exit 1 }

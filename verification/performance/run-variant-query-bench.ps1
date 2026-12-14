param(
    [Parameter(Mandatory=$true)][string]$SourceFixture,
    [Parameter(Mandatory=$true)][string]$Artifact,
    [ValidatePattern('^[a-zA-Z0-9][a-zA-Z0-9_.-]*$')][string]$RunName='runtime-drops-live-variant-bench',
    [switch]$ReusePrepared,
    [string]$Java8Home='E:/PCL/.minecraft/versions/RLCMJ V4.0 BETA3/world-backup-mod/.toolchains/jdk8/jdk8u504-b01',
    [string]$Java25Home=(Join-Path $env:USERPROFILE '.cleanroom/java/azul_zulu-25/zulu25.28.85-ca-jdk25.0.0-win_x64'),
    [string]$MinecraftRoot='E:/PCL/.minecraft',
    [string]$GradleCache=(Join-Path $env:USERPROFILE '.gradle/caches/forge_gradle')
)
$ErrorActionPreference='Stop'
$repo=[IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../..'))
$source=(Resolve-Path -LiteralPath $SourceFixture).Path
$fixture=Join-Path $repo "build/$RunName"
$game=Join-Path $fixture 'game'
$classes=Join-Path $fixture 'bench-classes'
$artifactPath=(Resolve-Path -LiteralPath $Artifact).Path
if ($source.Equals($fixture, [StringComparison]::OrdinalIgnoreCase) -or
        ($fixture + '\').StartsWith($source + '\', [StringComparison]::OrdinalIgnoreCase) -or
        ($source + '\').StartsWith($fixture + '\', [StringComparison]::OrdinalIgnoreCase)) {
    throw 'Use a separate benchmark fixture.'
}
if (!$ReusePrepared) {
    if (Test-Path -LiteralPath $fixture) { throw 'Use a fresh benchmark directory.' }
    New-Item -ItemType Directory -Path $game -Force | Out-Null
    & robocopy (Join-Path $source 'game') $game /E /XJ /R:1 /W:1 /NFL /NDL /NP /XD saves logs /XF 'ceqol.jar' '*smoke-test.jar' '*.log' | Out-Null
    if ($LASTEXITCODE -ge 8) { throw "Fixture copy failed ($LASTEXITCODE)." }
}
if (!(Test-Path -LiteralPath (Join-Path $game 'mods') -PathType Container)) { throw 'Benchmark fixture is missing mods.' }
New-Item -ItemType Directory -Path $classes -Force | Out-Null

$argFile=Join-Path $source 'java.args'
$launchArgs=@(Get-Content -LiteralPath $argFile -Encoding utf8 | Where-Object { $_ -notmatch '^"-D(drops|framebench)\.' })
$runtimeCp=$launchArgs[([array]::IndexOf($launchArgs, '"-cp"') + 1)].Trim('"')
$forge=Join-Path $GradleCache 'minecraft_user_repo/net/minecraftforge/forge/1.12.2-14.23.5.2860_mapped_stable_39-1.12/forge-1.12.2-14.23.5.2860_mapped_stable_39-1.12.jar'
$special=Join-Path $GradleCache 'maven_downloader/net/md-5/SpecialSource/1.8.3/SpecialSource-1.8.3-shaded.jar'
$hei=Join-Path $game 'mods/HadEnoughItems_1.12.2-4.37.2.jar'
$lwjgl=Join-Path $MinecraftRoot 'libraries/org/lwjgl/lwjgl/lwjgl/2.9.4-nightly-20150209/lwjgl-2.9.4-nightly-20150209.jar'
$cp=(@($forge,$hei,$artifactPath,$lwjgl,$runtimeCp) -join ';')

# Instrument only the disposable copy. The production class has no timing checks.
$profileSrc=Join-Path $fixture 'TargetedMobDrops.java'
$profile=Get-Content -Raw -Encoding utf8 -LiteralPath (Join-Path $repo 'src/main/java/dev/rlcraftceaddons/ceqol/compat/drops/TargetedMobDrops.java')
$classStart='final class TargetedMobDrops {'
$timedCall='IFocus<?> focus = variantFocus(registry, id, entity, egg, speciesFocus);'
if (!$profile.Contains($classStart) -or !$profile.Contains($timedCall)) { throw 'Could not find the variant profiling points.' }
$profile=$profile.Replace($classStart, "$classStart`n    private static long benchmarkVariantPreparationNanos;")
$profile=$profile.Replace($timedCall, "long startPreparation = System.nanoTime();`n            $timedCall`n            benchmarkVariantPreparationNanos = System.nanoTime() - startPreparation;")
[IO.File]::WriteAllText($profileSrc, $profile, [Text.UTF8Encoding]::new($false))

$devJar=Join-Path $fixture 'benchmark-dev.jar'
$srgJar=Join-Path $fixture 'benchmark-srg.jar'
& (Join-Path $Java8Home 'bin/javac.exe') -proc:none -encoding UTF-8 -cp $cp -d $classes $profileSrc (Join-Path $PSScriptRoot 'VariantQueryBench.java')
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& (Join-Path $Java8Home 'bin/jar.exe') cf $devJar -C $classes .
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& (Join-Path $Java8Home 'bin/java.exe') -cp "$special;$cp" net.md_5.specialsource.SpecialSource `
    --in-jar $devJar --out-jar $srgJar --srg-in (Join-Path $repo 'build/createMcpToSrg/output.tsrg') --live
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
@'
from pathlib import Path
import sys
from zipfile import ZipFile, ZIP_DEFLATED

patch, base, mods = map(Path, sys.argv[1:])
prefix = "dev/rlcraftceaddons/ceqol/compat/drops/TargetedMobDrops"
with ZipFile(patch) as remapped, ZipFile(base) as original:
    replacements = {name: remapped.read(name) for name in remapped.namelist()
                    if name.startswith(prefix) and name.endswith(".class")}
    assert replacements and set(replacements) <= set(original.namelist())
    with ZipFile(mods / "ceqol.jar", "w", ZIP_DEFLATED) as instrumented:
        for name in original.namelist():
            instrumented.writestr(name, replacements[name] if name in replacements else original.read(name))
    with ZipFile(mods / "ceqolvariantbench-test.jar", "w", ZIP_DEFLATED) as benchmark:
        for name in remapped.namelist():
            if name.startswith("smoke/") and name.endswith(".class"):
                benchmark.writestr(name, remapped.read(name))
'@ | python -B - $srgJar $artifactPath (Join-Path $game 'mods')
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

[IO.File]::WriteAllLines((Join-Path $fixture 'java.args'), [string[]]$launchArgs, [Text.UTF8Encoding]::new($false))
& python -B (Join-Path $repo 'verification/windows/run-isolated.py') (Join-Path $Java25Home 'bin/java.exe') $fixture --timeout 330
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
$stdout=Join-Path $fixture 'stdout.log'
rg -n 'VARIANT_BENCH_(READY|COMPLETE|FAILED)' $stdout
if (!(Select-String -LiteralPath $stdout -SimpleMatch 'VARIANT_BENCH_COMPLETE') -or
    (Select-String -LiteralPath $stdout -SimpleMatch 'VARIANT_BENCH_FAILED')) { exit 1 }

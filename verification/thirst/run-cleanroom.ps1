param(
    [Parameter(Mandatory=$true)][string]$Artifact,
    [ValidatePattern('^[a-zA-Z0-9][a-zA-Z0-9_.-]*$')][string]$RunName='skill-thirst-v4',
    [switch]$WithoutSkillScript
)
$ErrorActionPreference='Stop'
$repo=[IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../..'))
$fixture=Join-Path $repo "build/$RunName"
if (Test-Path -LiteralPath $fixture) { throw "Choose a new RunName: $fixture exists." }
$game=Join-Path $fixture 'game'
$jdk='E:/PCL/.minecraft/versions/RLCMJ V4.0 BETA3/world-backup-mod/.toolchains/jdk8/jdk8u504-b01'
$java25=Join-Path $env:USERPROFILE '.cleanroom/java/azul_zulu-25/zulu25.28.85-ca-jdk25.0.0-win_x64/bin/java.exe'
$pack='E:/PCL/.minecraft/versions/Rlcraft-CEAddons v涛.4'
$cache=Join-Path $env:USERPROFILE '.gradle/caches/forge_gradle'
$forge=Join-Path $cache 'minecraft_user_repo/net/minecraftforge/forge/1.12.2-14.23.5.2860_mapped_stable_39-1.12/forge-1.12.2-14.23.5.2860_mapped_stable_39-1.12.jar'
$special=Join-Path $cache 'maven_downloader/net/md-5/SpecialSource/1.8.3/SpecialSource-1.8.3-shaded.jar'
$mod=(Resolve-Path -LiteralPath $Artifact).Path

# Reuse the isolated pack preparation and its Cleanroom classpath.
& (Join-Path $repo 'verification/drops/run-cleanroom.ps1') -PackRoot $pack -Artifact $mod -RunName $RunName -PrepareOnly
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
Move-Item -LiteralPath (Join-Path $game 'mods/dropssmoke-test.jar') -Destination $fixture
Move-Item -LiteralPath (Join-Path $game 'scripts/zz_ceqol_drops_smoke.zs') -Destination $fixture
$options=Join-Path $game 'options.txt'
$settings=[IO.File]::ReadAllLines($options) | Where-Object {$_ -notmatch '^soundCategory_master:'}
[IO.File]::WriteAllLines($options,[string[]](@($settings)+'soundCategory_master:0.0'),[Text.UTF8Encoding]::new($false))
$argsFile=Join-Path $fixture 'java.args'
$launch=[IO.File]::ReadAllLines($argsFile)
$cpIndex=[array]::IndexOf($launch,'"-cp"')+1
$simpleDifficulty=Join-Path $game 'mods/SimpleDifficulty-1.12.2-0.3.9.jar'
$reskillable=Join-Path $game 'mods/Reskillable-1.12.2-1.13.0.jar'
$classpath=(@($forge,$simpleDifficulty,$reskillable,$mod,$launch[$cpIndex].Trim('"')) -join ';')
if ($WithoutSkillScript) {
    Move-Item -LiteralPath (Join-Path $game 'scripts/custom_skills.zs') -Destination $fixture
    $launch=@('"-DskillThirst.scriptAbsent=true"')+$launch
}
$launch=$launch -replace '^"DropsSmoke"$','"SkillThirstSmoke"'
[IO.File]::WriteAllLines($argsFile,[string[]]$launch,[Text.UTF8Encoding]::new($false))

$classes=Join-Path $fixture 'skill-classes'
New-Item -ItemType Directory -Path $classes | Out-Null
$devJar=Join-Path $fixture 'skill-dev.jar'
& "$jdk/bin/javac.exe" -encoding UTF-8 -cp $classpath -d $classes (Join-Path $PSScriptRoot 'SkillThirstSmoke.java')
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& "$jdk/bin/jar.exe" cf $devJar -C $classes .
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& "$jdk/bin/java.exe" -cp "$special;$classpath" net.md_5.specialsource.SpecialSource --in-jar $devJar `
    --out-jar (Join-Path $game 'mods/skillthirstsmoke-test.jar') `
    --srg-in (Join-Path $repo 'build/createMcpToSrg/output.tsrg') --live
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
$stdout=Join-Path $fixture 'stdout.log'
$process=Start-Process -FilePath $java25 -ArgumentList ('"@'+$argsFile+'"') -WorkingDirectory $game `
    -WindowStyle Hidden -PassThru -RedirectStandardOutput $stdout -RedirectStandardError (Join-Path $fixture 'stderr.log')
"Started isolated skill thirst smoke PID $($process.Id). Log: $stdout"
if (-not $process.WaitForExit(480000)) {
    $process.Kill()
    throw "The fixture timed out. See $stdout."
}
$results=Select-String -LiteralPath $stdout -Pattern 'SKILL_THIRST_' | ForEach-Object { $_.Line }
$results
if ($process.ExitCode -ne 0 -or -not ($results -match 'SKILL_THIRST_SMOKE_COMPLETE')) { exit 1 }

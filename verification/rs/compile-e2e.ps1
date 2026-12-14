param([Parameter(Mandatory=$true)][string]$FixtureRoot)
$ErrorActionPreference='Stop'
$repo=[IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..\..'))
$fixture=[IO.Path]::GetFullPath($FixtureRoot)
$jdk='E:/PCL/.minecraft/versions/RLCMJ V4.0 BETA3/world-backup-mod/.toolchains/jdk8/jdk8u504-b01'
$forge=Join-Path $env:USERPROFILE '.gradle/caches/forge_gradle/minecraft_user_repo/net/minecraftforge/forge/1.12.2-14.23.5.2860_mapped_stable_39-1.12/forge-1.12.2-14.23.5.2860_mapped_stable_39-1.12.jar'
$rs=Join-Path $repo 'libs/morerefinedstorage-2.3.2.jar'
$ss=Join-Path $env:USERPROFILE '.gradle/caches/forge_gradle/maven_downloader/net/md-5/SpecialSource/1.8.3/SpecialSource-1.8.3-shaded.jar'
$cp=$forge+';'+$rs+';'+(Get-Content -LiteralPath (Join-Path $fixture 'runtime-classpath.txt') -Raw).Trim()
$classes=Join-Path $fixture 'classes'
New-Item -ItemType Directory -Path $classes -Force | Out-Null
& "$jdk/bin/javac.exe" -encoding UTF-8 -cp $cp -d $classes (Join-Path $PSScriptRoot 'RsE2eSmoke.java') (Join-Path $PSScriptRoot 'RsE2eCore.java') (Join-Path $PSScriptRoot 'RsTimingTransformer.java')
if($LASTEXITCODE -ne 0){exit $LASTEXITCODE}
$manifest=Join-Path $fixture 'harness-manifest.mf'
[IO.File]::WriteAllText($manifest,"Manifest-Version: 1.0`nFMLCorePlugin: smoke.RsE2eCore`nFMLCorePluginContainsFMLMod: true`n`n",[Text.Encoding]::ASCII)
$devJar=Join-Path $fixture 'harness-dev.jar'
& "$jdk/bin/jar.exe" cfm $devJar $manifest -C $classes .
if($LASTEXITCODE -ne 0){exit $LASTEXITCODE}
& "$jdk/bin/java.exe" -cp ($ss+';'+$cp) net.md_5.specialsource.SpecialSource --in-jar $devJar --out-jar (Join-Path $fixture 'game/mods/rs-e2e-test.jar') --srg-in (Join-Path $repo 'build/createMcpToSrg/output.tsrg') --live
exit $LASTEXITCODE

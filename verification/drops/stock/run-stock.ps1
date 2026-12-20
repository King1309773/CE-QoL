param([Parameter(Mandatory=$true)][string]$Artifact)
$ErrorActionPreference='Stop'
$repo=[IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../../..'))
$artifactPath=(Resolve-Path -LiteralPath $Artifact).Path
$fixture=Join-Path $repo ('build/runtime-drops-stock-'+[IO.Path]::GetFileNameWithoutExtension($artifactPath))
$source=Join-Path $repo 'build/runtime-v3-jei-1.4.6-223348'
$game=Join-Path $fixture 'game'
$mods=Join-Path $game 'mods'
$classes=Join-Path $fixture 'classes'
New-Item -ItemType Directory -Force -Path $mods,$classes,"$game/config/jeresources","$game/scripts","$fixture/captures" | Out-Null
Copy-Item -LiteralPath "$source/runtime-classpath.txt" -Destination $fixture
$forgeConfig=(Get-Content -LiteralPath "$source/game/config/forge.cfg" -Raw).Replace('B:disableVersionCheck=false','B:disableVersionCheck=true')
$forgeConfig | Set-Content -LiteralPath "$game/config/forge.cfg" -Encoding ASCII
$jei='jei_1.12.2-4.16.1.1013.jar'
$craftTweaker='CraftTweaker2-1.12-4.1.20.703.jar'
Copy-Item -LiteralPath "$source/game/mods/$jei","$repo/libs/$craftTweaker" -Destination $mods
@('SimpleDifficulty-1.12.2-0.3.9.jar','QualityTools-1.0.7_for_1.12.2.jar','Baubles-1.12-1.5.2.jar','PotionCore-1.9_for_1.12.2.jar') |
    ForEach-Object { Copy-Item -LiteralPath "$source/game/mods/$_" -Destination $mods }
Copy-Item -LiteralPath "$PSScriptRoot/additive-drops.zs" -Destination "$game/scripts"
@('guiScale:2','lang:en_us','pauseOnLostFocus:false','maxFps:60','enableVsync:false','renderDistance:2','realmsNotifications:false') |
    Set-Content -LiteralPath "$game/options.txt" -Encoding ASCII
@('general {','    B:diyData=false','    I:itemsPerColumn=4','    I:itemsPerRow=4','}') |
    Set-Content -LiteralPath "$game/config/jeresources/jeresources.cfg" -Encoding ASCII
$jdk='E:/PCL/.minecraft/versions/RLCMJ V4.0 BETA3/world-backup-mod/.toolchains/jdk8/jdk8u504-b01'
$cache=Join-Path $env:USERPROFILE '.gradle/caches/forge_gradle'
$mapped=Join-Path $cache 'minecraft_user_repo/net/minecraftforge/forge/1.12.2-14.23.5.2860_mapped_stable_39-1.12/forge-1.12.2-14.23.5.2860_mapped_stable_39-1.12.jar'
$specialSource=Join-Path $cache 'maven_downloader/net/md-5/SpecialSource/1.8.3/SpecialSource-1.8.3-shaded.jar'
$runtimeCp=(Get-Content -LiteralPath "$fixture/runtime-classpath.txt" -Raw).Trim()
$cp="$mapped;$mods/$jei;$mods/$craftTweaker;$artifactPath;$runtimeCp"
& "$jdk/bin/javac.exe" -encoding UTF-8 -cp $cp -d $classes "$PSScriptRoot/StockDropSmoke.java"
if($LASTEXITCODE -ne 0){exit $LASTEXITCODE}
$devJar=Join-Path $fixture 'harness-dev.jar'
& "$jdk/bin/jar.exe" cf $devJar -C $classes .
if($LASTEXITCODE -ne 0){exit $LASTEXITCODE}
& "$jdk/bin/java.exe" -cp "$specialSource;$cp" net.md_5.specialsource.SpecialSource --in-jar $devJar --out-jar "$mods/stockdropsmoke-test.jar" --srg-in "$repo/build/createMcpToSrg/output.tsrg" --live
if($LASTEXITCODE -ne 0){exit $LASTEXITCODE}
Copy-Item -LiteralPath $artifactPath -Destination "$mods/ceqol.jar" -Force
$native='E:/PCL/.minecraft/versions/Rlcraft-CEAddons v涛.3/Rlcraft-CEAddons v涛.3-natives'
$launch=@('-Xms256M','-Xmx1536M',('-Djava.library.path="'+$native+'"'),'-Dsmoke.captures=../captures',
    '-Dfml.disableVersionCheck=true','-Dhttp.proxyHost=127.0.0.1','-Dhttp.proxyPort=1','-Dhttps.proxyHost=127.0.0.1','-Dhttps.proxyPort=1',
    '-cp',('"'+$runtimeCp+'"'),'net.minecraft.launchwrapper.Launch','--username','DropsSmoke',
    '--version','isolated-stock-drops','--gameDir','.', '--assetsDir','"E:/PCL/.minecraft/assets"',
    '--assetIndex','1.12','--uuid','00000000000000000000000000000001','--accessToken','0',
    '--userType','legacy','--versionType','Forge','--tweakClass','net.minecraftforge.fml.common.launcher.FMLTweaker',
    '--width','1024','--height','640')
@{FilePath="$jdk/bin/java.exe"; Arguments=$launch -join ' '; WorkingDirectory=$game} |
    ConvertTo-Json | Set-Content -LiteralPath "$fixture/launch-stock.json" -Encoding UTF8
& python -B "$repo/verification/windows/run-isolated.py" $fixture
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
if (!(Select-String -LiteralPath "$fixture/stdout.log" -SimpleMatch 'STOCK_DROPS_COMPLETE' -Quiet)) {
    throw 'Stock drop checks did not complete.'
}

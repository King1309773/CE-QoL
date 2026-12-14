param([Parameter(Mandatory=$true)][string]$Artifact,[switch]$VerifySwitch,
      [ValidatePattern('^[a-zA-Z0-9.-]+$')][string]$Label='run')
$ErrorActionPreference='Stop'
$repo=[IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../../..'))
$fixture=Join-Path $repo "build/runtime-rs-local-$Label"
$source=Join-Path $repo 'build/runtime-v3-jei-1.4.6-223348'
New-Item -ItemType Directory -Force -Path "$fixture/game/mods","$fixture/game/config","$fixture/classes","$fixture/captures" | Out-Null
Copy-Item -LiteralPath "$source/runtime-classpath.txt" -Destination $fixture
Get-ChildItem -LiteralPath "$source/game/mods" -File | Where-Object Name -notin @('ceqol.jar','jerbundlesmoke-test.jar') | Copy-Item -Destination "$fixture/game/mods"
'guiScale:2','lang:en_us','pauseOnLostFocus:false','maxFps:120','enableVsync:false','renderDistance:2','soundCategory_master:0.0' | Set-Content -LiteralPath "$fixture/game/options.txt" -Encoding ASCII
$j='E:/PCL/.minecraft/versions/RLCMJ V4.0 BETA3/world-backup-mod/.toolchains/jdk8/jdk8u504-b01'
$c=Join-Path $env:USERPROFILE '.gradle/caches/forge_gradle'
$m=Join-Path $c 'minecraft_user_repo/net/minecraftforge/forge/1.12.2-14.23.5.2860_mapped_stable_39-1.12/forge-1.12.2-14.23.5.2860_mapped_stable_39-1.12.jar'
$s=Join-Path $c 'maven_downloader/net/md-5/SpecialSource/1.8.3/SpecialSource-1.8.3-shaded.jar'
$game=Join-Path $fixture 'game'
$runtimeCp=(Get-Content -LiteralPath "$fixture/runtime-classpath.txt" -Raw).Trim()
$resolved=(Resolve-Path -LiteralPath $Artifact).Path
$cp=$m+';'+(Join-Path $repo 'libs/morerefinedstorage-2.3.2.jar')+';'+$resolved+';'+$runtimeCp
& "$j/bin/javac.exe" -encoding UTF-8 -cp $cp -d "$fixture/classes" (Join-Path $PSScriptRoot 'RsLocalSmoke.java')
if($LASTEXITCODE -ne 0){exit $LASTEXITCODE}
& "$j/bin/jar.exe" cf "$fixture/harness-dev.jar" -C "$fixture/classes" .
if($LASTEXITCODE -ne 0){exit $LASTEXITCODE}
& "$j/bin/java.exe" -cp ($s+';'+$cp) net.md_5.specialsource.SpecialSource --in-jar "$fixture/harness-dev.jar" --out-jar "$fixture/game/mods/rslocalsmoke-test.jar" --srg-in (Join-Path $repo 'build/createMcpToSrg/output.tsrg') --live
if($LASTEXITCODE -ne 0){exit $LASTEXITCODE}
Copy-Item -LiteralPath $resolved -Destination "$game/mods/ceqol.jar"
$native='E:/PCL/.minecraft/versions/Rlcraft-CEAddons v涛.3/Rlcraft-CEAddons v涛.3-natives'
$argsList=@('-Xms256M','-Xmx1536M',('-Djava.library.path="'+$native+'"'),'-Dfml.disableVersionCheck=true',
    '-cp',('"'+$runtimeCp+'"'),'net.minecraft.launchwrapper.Launch','--username','RSLocalSmoke',
    '--version','isolated-rs-local','--gameDir','.', '--assetsDir','"E:/PCL/.minecraft/assets"','--assetIndex','1.12',
    '--uuid','00000000000000000000000000000001','--accessToken','0','--userType','legacy',
    '--versionType','Forge','--tweakClass','net.minecraftforge.fml.common.launcher.FMLTweaker','--width','1024','--height','640')
if ($VerifySwitch) { $argsList=@('-Dsmoke.rsFeatureSwitch=true')+$argsList }
@{ FilePath="$j/bin/java.exe"; Arguments=$argsList -join ' '; WorkingDirectory=$game } |
    ConvertTo-Json | Set-Content -LiteralPath "$fixture/launch-stock.json" -Encoding UTF8
python -B "$repo/verification/windows/run-isolated.py" $fixture
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
$markers=Select-String -LiteralPath "$fixture/stdout.log" -Pattern 'RS_LOCAL_'
$markers | ForEach-Object Line
if (-not ($markers -match 'RS_LOCAL_COMPLETE')) { exit 1 }

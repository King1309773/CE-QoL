param(
    [Parameter(Mandatory=$true)][string]$Artifact,
    [Parameter(Mandatory=$true)][ValidatePattern('^[a-zA-Z0-9-]+$')][string]$Label,
    [ValidateSet('zh_cn','en_us')][string]$Language='zh_cn',
    [string]$MinecraftRoot='E:/PCL/.minecraft',
    [string]$Version='Rlcraft-CEAddons v涛.3'
)
$ErrorActionPreference='Stop'
$repo=(Resolve-Path -LiteralPath "$PSScriptRoot/../..").Path
$fixture=Join-Path $repo "build/tools-ui-$Label"
if (Test-Path -LiteralPath $fixture) { throw 'Use a fresh label' }
$game=Join-Path $fixture 'game'
$mods=Join-Path $game 'mods'
$pack=Join-Path $MinecraftRoot "versions/$Version"
$jdk=Join-Path $MinecraftRoot 'versions/RLCMJ V4.0 BETA3/world-backup-mod/.toolchains/jdk8/jdk8u504-b01'
$cache=Join-Path $env:USERPROFILE '.gradle/caches/forge_gradle'
$forge=Join-Path $cache 'minecraft_user_repo/net/minecraftforge/forge/1.12.2-14.23.5.2860_mapped_stable_39-1.12/forge-1.12.2-14.23.5.2860_mapped_stable_39-1.12.jar'
$specialSource=Join-Path $cache 'maven_downloader/net/md-5/SpecialSource/1.8.3/SpecialSource-1.8.3-shaded.jar'
New-Item -ItemType Directory -Path $mods,"$fixture/captures" | Out-Null
foreach ($jar in 'Baubles-1.12-1.5.2.jar','PotionCore-1.9_for_1.12.2.jar','SimpleDifficulty-1.12.2-0.3.9.jar','QualityTools-1.0.7_for_1.12.2.jar','jei_1.12.2-4.16.1.1013.jar','morerefinedstorage-2.3.2.jar') {
    Copy-Item -LiteralPath "$pack/mods/$jar" -Destination $mods
}
Copy-Item -LiteralPath $Artifact -Destination "$mods/ceqol.jar"
$meta=Get-Content -LiteralPath "$pack/$Version.json" -Raw -Encoding UTF8 | ConvertFrom-Json
$libs=foreach($lib in $meta.libraries) {
    $a=$lib.name.Split(':')
    if($lib.natives -or $a[2] -in '2.9.2-nightly-20140822','2.8.1') {continue}
    $jar=Join-Path $MinecraftRoot ('libraries/'+$a[0].Replace('.','/')+'/'+$a[1]+'/'+$a[2]+'/'+$a[1]+'-'+$a[2]+'.jar')
    if(Test-Path -LiteralPath $jar) { $jar }
}
$cp=(($libs+"$pack/$Version.jar")|Select-Object -Unique) -join ';'
$cpFile=Join-Path $fixture 'runtime-classpath.txt'
$cp | Set-Content -LiteralPath $cpFile -Encoding utf8NoBOM
& "$PSScriptRoot/compile-harness.ps1" -FixtureRoot $fixture -JavaHome $jdk -MappedForgeJar $forge -RuntimeClasspathFile $cpFile -Mappings "$repo/build/createMcpToSrg/output.tsrg" -SpecialSourceJar $specialSource
if($LASTEXITCODE){throw 'compile failed'}
@("lang:$Language",'guiScale:2','maxFps:40','pauseOnLostFocus:false','fullscreen:false','soundCategory_master:0.0') | Set-Content -LiteralPath "$game/options.txt" -Encoding ascii
$launch=@('-Xms256M','-Xmx1536M',('-Djava.library.path="'+$pack+'/'+$Version+'-natives"'),'-Dsmoke.captures=../captures',
    '-Dsmoke.checkToolsOnly=true','-Dfml.disableVersionCheck=true','-Dlog4j2.formatMsgNoLookups=true','-Dfile.encoding=UTF-8',
    '-cp',('"'+$cp+'"'),'net.minecraft.launchwrapper.Launch','--username','TooltipSmoke','--version','isolated-tools-smoke','--gameDir','.',
    '--assetsDir',('"'+$MinecraftRoot+'/assets"'),'--assetIndex','1.12','--uuid','00000000000000000000000000000001','--accessToken','0',
    '--userType','legacy','--versionType','Forge','--tweakClass','net.minecraftforge.fml.common.launcher.FMLTweaker','--width','1024','--height','640')
@{FilePath="$jdk/bin/java.exe"; Arguments=$launch -join ' '; WorkingDirectory=$game} |
    ConvertTo-Json | Set-Content -LiteralPath "$fixture/launch-stock.json" -Encoding UTF8
python -B "$repo/verification/windows/run-isolated.py" $fixture
if($LASTEXITCODE -or !(Select-String -LiteralPath "$fixture/stdout.log" -SimpleMatch 'SMOKE_COMPLETE type settings' -Quiet)){throw 'tool screen check failed'}

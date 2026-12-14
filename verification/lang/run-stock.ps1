param(
    [Parameter(Mandatory=$true)][string]$Artifact,
    [Parameter(Mandatory=$true)][ValidatePattern('^[a-zA-Z0-9.-]+$')][string]$Label,
    [ValidateSet('pack','off','custom','english','supplements-disabled')][string]$Mode='pack'
)
$ErrorActionPreference='Stop'
$repo=[IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../..'))
$artifact=(Resolve-Path -LiteralPath $Artifact).Path
$fixture=Join-Path $repo "build/runtime-lang-$Label"
$game=Join-Path $fixture 'game'
$mods=Join-Path $game 'mods'
$packs=Join-Path $game 'resourcepacks'
$captures=Join-Path $fixture 'captures'
$classes=Join-Path $fixture 'classes'
$versions='E:/PCL/.minecraft/versions'
$pack=Join-Path $versions 'Rlcraft-CEAddons v涛.4'
$stock=Join-Path $repo 'build/runtime-rs-e2e'
$javaHome=Join-Path $versions 'RLCMJ V4.0 BETA3/world-backup-mod/.toolchains/jdk8/jdk8u504-b01'
$cache=Join-Path $env:USERPROFILE '.gradle/caches/forge_gradle'
$forge=Join-Path $cache 'minecraft_user_repo/net/minecraftforge/forge/1.12.2-14.23.5.2860_mapped_stable_39-1.12/forge-1.12.2-14.23.5.2860_mapped_stable_39-1.12.jar'
$specialSource=Join-Path $cache 'maven_downloader/net/md-5/SpecialSource/1.8.3/SpecialSource-1.8.3-shaded.jar'
$firstAid=Join-Path $pack 'mods/firstaid-1.6.22.jar'
if (Test-Path -LiteralPath $fixture) { throw 'Choose a fresh fixture label.' }
New-Item -ItemType Directory -Path $mods,$packs,$captures,$classes | Out-Null
if ($Mode -eq 'supplements-disabled') {
    $config=New-Item -ItemType Directory -Path (Join-Path $game 'config')
    @('features {', '    B:chineseTranslations=false', '}') | Set-Content -LiteralPath (Join-Path $config 'ceqol-features.cfg') -Encoding ascii
}
foreach ($jar in 'Baubles-1.12-1.5.2.jar','PotionCore-1.9_for_1.12.2.jar','SimpleDifficulty-1.12.2-0.3.9.jar') {
    Copy-Item -LiteralPath "$stock/game/mods/$jar" -Destination $mods
}
Copy-Item -LiteralPath $firstAid,(Join-Path $pack 'mods/QualityTools-1.0.7_for_1.12.2.jar'),(Join-Path $stock 'game/mods/jei_1.12.2-4.16.1.1013.jar') -Destination $mods
Copy-Item -LiteralPath $artifact -Destination (Join-Path $mods 'ceqol.jar')

$language='zh_cn'
$enabled=@()
if ($Mode -eq 'english') { $language='en_us' }
if ($Mode -in 'pack','custom','supplements-disabled') {
    Copy-Item -LiteralPath (Join-Path $pack 'resourcepacks/Rlcraft CE汉化材质包.zip') -Destination "$packs/v4-localization.zip"
    $enabled+= '"v4-localization.zip"'
}
if ($Mode -eq 'custom') {
    $custom=Join-Path $fixture 'custom'
    New-Item -ItemType Directory -Path "$custom/assets/infinityeditor/lang","$custom/assets/qualitytools/lang" | Out-Null
    '{"pack":{"pack_format":3,"description":"Localization priority test"}}' | Set-Content -LiteralPath "$custom/pack.mcmeta" -Encoding ascii
    'gui.head=自定义头部' | Set-Content -LiteralPath "$custom/assets/infinityeditor/lang/zh_cn.lang" -Encoding utf8
    'container.reforging_station=自定义重铸台' | Set-Content -LiteralPath "$custom/assets/qualitytools/lang/zh_cn.lang" -Encoding utf8
    [IO.Compression.ZipFile]::CreateFromDirectory($custom, "$packs/custom.zip")
    $enabled+= '"custom.zip"'
}
@("lang:$language",('resourcePacks:['+($enabled -join ',')+']'),'guiScale:2','pauseOnLostFocus:false',
    'maxFps:60','enableVsync:false','renderDistance:2','soundCategory_master:0.0') | Set-Content -LiteralPath "$game/options.txt" -Encoding ascii

$runtimeCp=(Get-Content -LiteralPath "$stock/runtime-classpath.txt" -Raw).Trim()
$cp="$forge;$firstAid;$runtimeCp"
& "$javaHome/bin/javac.exe" -encoding UTF-8 -cp $cp -d $classes "$PSScriptRoot/LanguageSmoke.java"
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
$dev=Join-Path $fixture 'harness-dev.jar'
& "$javaHome/bin/jar.exe" cf $dev -C $classes .
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& "$javaHome/bin/java.exe" -cp "$specialSource;$cp" net.md_5.specialsource.SpecialSource `
    --in-jar $dev --out-jar "$mods/languagesmoke-test.jar" --srg-in "$repo/build/createMcpToSrg/output.tsrg" --live
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

$native=Join-Path $versions 'Rlcraft-CEAddons v涛.3/Rlcraft-CEAddons v涛.3-natives'
$argsList=@('-Xms256M','-Xmx1536M',('-Djava.library.path="'+$native+'"'),'-Dsmoke.captures=../captures','-Dfile.encoding=UTF-8',
    "-Dsmoke.languageMode=$Mode",'-Dfml.disableVersionCheck=true','-Dlog4j2.formatMsgNoLookups=true',
    '-cp',('"'+$runtimeCp+'"'),'net.minecraft.launchwrapper.Launch','--username','LanguageSmoke',
    '--version','isolated-language-smoke','--gameDir','.', '--assetsDir','"E:/PCL/.minecraft/assets"',
    '--assetIndex','1.12','--uuid','00000000000000000000000000000001','--accessToken','0',
    '--userType','legacy','--versionType','Forge','--tweakClass','net.minecraftforge.fml.common.launcher.FMLTweaker',
    '--width','1024','--height','640')
@{ FilePath="$javaHome/bin/java.exe"; Arguments=$argsList -join ' '; WorkingDirectory=$game } |
    ConvertTo-Json | Set-Content -LiteralPath "$fixture/launch-stock.json" -Encoding UTF8
python -B "$repo/verification/windows/run-isolated.py" $fixture
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
$markers = Select-String -Pattern 'LANGUAGE_' -LiteralPath "$fixture/stdout.log"
$markers | ForEach-Object Line
if (-not ($markers -match 'LANGUAGE_SMOKE_COMPLETE')) { exit 1 }

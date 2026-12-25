# Only disposable profile worlds created by run-cleanroom.ps1. Keep logs, crash reports, captures and CSV data.
param([Parameter(Mandatory)][ValidatePattern('^profile-162-[a-zA-Z0-9-]+$')][string]$RunName)
$ErrorActionPreference='Stop'
$repo=(Resolve-Path -LiteralPath "$PSScriptRoot/../..").Path
$root=Join-Path $repo 'build'
$fixture=Join-Path $root $RunName
$game=Join-Path $fixture 'game'
foreach($dir in $root,$fixture,$game) {
    $item=Get-Item -LiteralPath $dir -Force
    if(!$item.PSIsContainer -or ($item.Attributes -band [IO.FileAttributes]::ReparsePoint) -or
        (Resolve-Path -LiteralPath $dir).Path -ne $dir){ throw 'Expected local test directory' }
}
if(!(Select-String -LiteralPath "$fixture/java.args" -Pattern '^"-Ddrops\.profile=(memory|control|frames|parts|soak|soak-control|focus|drops)"$' -Quiet) -or
   !(Select-String -LiteralPath "$fixture/desktop-probe.log" -Pattern '^Attached desktop=CEQoL-' -Quiet) -or
   !(Select-String -LiteralPath "$fixture/stdout.log" -Pattern 'DROPS_SMOKE_(COMPLETE|FAILED)' -Quiet) -or
   !(Test-Path -LiteralPath "$game/mods/dropssmoke-test.jar" -PathType Leaf)){ throw 'Not a completed profiling session' }
if(Get-CimInstance Win32_Process -Filter "Name='java.exe' OR Name='javaw.exe'" | Where-Object {
    !$_.CommandLine -or $_.CommandLine.Contains($fixture)
}){throw 'Cannot confirm that the profile JVM has exited'}
$items=Get-ChildItem -LiteralPath $game -Recurse -Force
if($items|Where-Object {($_.Attributes -band [IO.FileAttributes]::ReparsePoint) -or
    !$_.FullName.StartsWith($game+'\',[StringComparison]::OrdinalIgnoreCase)}){throw 'Unexpected path'}
if(Get-ChildItem -LiteralPath "$game/saves" -Force|Where-Object {$_.Name -notmatch '^ceqol-profile-[0-9]+$'}){throw 'Unrecognized save'}
$targets=$items|Where-Object {!$_.PSIsContainer -and $_.Extension -ne '.log' -and
    $_.FullName -notmatch '\\(logs|crash-reports|screenshots|captures)\\'}
$bytes=($targets|Measure-Object Length -Sum).Sum
foreach($f in $targets){ Remove-Item -LiteralPath $f.FullName -ErrorAction Stop }
foreach($dir in $items|Where-Object PSIsContainer|Sort-Object {$_.FullName.Length} -Descending){
    if(![IO.Directory]::EnumerateFileSystemEntries($dir.FullName).GetEnumerator().MoveNext()){
        Remove-Item -LiteralPath $dir.FullName -ErrorAction Stop
    }
}
"PROFILE_CLEAN $RunName removed=$bytes"

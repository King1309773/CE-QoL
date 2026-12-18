param([Parameter(Mandatory)][string]$Fixture)
$ErrorActionPreference='Stop'
$dir=(Resolve-Path -LiteralPath $Fixture).Path
$prefix=(Resolve-Path -LiteralPath "$PSScriptRoot/../../build").Path+'\profile-162-'
if(-not $dir.StartsWith($prefix,[StringComparison]::OrdinalIgnoreCase)){ throw "Unexpected fixture" }
# Match only the test JVM, never total system load. The busiest 3D engine is sampled per second.
$deadline=[datetime]::UtcNow.AddMinutes(9)
$log=Join-Path $dir 'stdout.log'
while([datetime]::UtcNow -lt $deadline) {
    if((Test-Path -LiteralPath $log) -and (Select-String -LiteralPath $log -SimpleMatch 'PROFILE_BEGIN' -Quiet)){break}
    Start-Sleep -Seconds 2
}
$client=@(Get-CimInstance Win32_Process -Filter "Name='java.exe'" | Where-Object {$_.CommandLine.Contains((Join-Path $dir 'java.args'))})
if($client.Count -ne 1){throw 'Cannot identify the test process'}
$idTest=$client[0].ProcessId
$csv=Join-Path $dir 'engine.csv'
'ms_end,engine,percent'|Set-Content -LiteralPath $csv -Encoding ascii
try {
    Get-Counter -Counter "\GPU Engine(pid_$($idTest)_*engtype_3D)\Utilization Percentage" -SampleInterval 1 -MaxSamples 900 |
        ForEach-Object {
            if(!(Get-Process -Id $idTest -ErrorAction SilentlyContinue)){throw 'Finished'}
            $max=$_.CounterSamples|Where-Object {$_.Status -in 0,1} |Sort-Object CookedValue -Descending|Select-Object -First 1
            if($null -ne $max) {
                $end=[DateTimeOffset]::new($_.Timestamp).ToUnixTimeMilliseconds()
                $value=$max.CookedValue.ToString('F4',[Globalization.CultureInfo]::InvariantCulture)
                "$end,$($max.InstanceName),$value"|Add-Content -LiteralPath $csv -Encoding ascii
            }
        }
} catch { if(Get-Process -Id $idTest -ErrorAction SilentlyContinue){throw} }

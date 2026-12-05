$ErrorActionPreference='Stop'
$projectRoot=Split-Path $PSScriptRoot -Parent
$registry=Join-Path $projectRoot '.local-runtime\processes.json'
if(-not (Test-Path -LiteralPath $registry)) {Write-Host 'No script-owned processes are recorded.';exit}
$remaining=@()
foreach($entry in @(Get-Content -LiteralPath $registry -Raw | ConvertFrom-Json)) {
 $process=Get-Process -Id $entry.Id -ErrorAction SilentlyContinue
 if(-not $process) {continue}
 if($process.StartTime.ToUniversalTime().ToString('o') -ne $entry.Started) {Write-Warning "PID $($entry.Id) was reused; leaving it untouched.";continue}
 & taskkill.exe /PID $entry.Id /T /F | Out-Null
 if($LASTEXITCODE -ne 0) {$remaining+=$entry;Write-Warning "Could not stop $($entry.Name)."} else {Write-Host "Stopped $($entry.Name) and its child processes."}
}
ConvertTo-Json -InputObject @($remaining) | Set-Content -LiteralPath $registry

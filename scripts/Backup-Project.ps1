param([Parameter(Mandatory=$true)][string]$Database,[string]$DatabaseUser='root',[Parameter(Mandatory=$true)][string]$DocumentDirectory,[switch]$MaintenanceConfirmed)
$ErrorActionPreference='Stop'
if(-not $MaintenanceConfirmed) {throw 'Stop application writers before backup, then specify -MaintenanceConfirmed to keep database and document snapshots consistent.'}
if($Database -notmatch '^[a-zA-Z0-9_]+$' -or $DatabaseUser -notmatch '^[a-zA-Z0-9_]+$') {throw 'Invalid database/user name.'}
$projectRoot=Split-Path $PSScriptRoot -Parent
$destination=Join-Path $projectRoot ('.local-backups\'+(Get-Date -Format 'yyyyMMdd-HHmmss'))
New-Item -ItemType Directory -Path $destination | Out-Null
$dump=Join-Path $destination 'database.sql'
& mysqldump.exe --user=$DatabaseUser -p --single-transaction --routines --triggers --hex-blob --no-tablespaces --result-file=$dump $Database
if($LASTEXITCODE -ne 0) {throw 'Database backup failed. The output must not be considered a valid backup.'}
$source=(Resolve-Path -LiteralPath $DocumentDirectory).Path
Copy-Item -LiteralPath $source -Destination (Join-Path $destination 'documents') -Recurse
@{Database=$Database;Created=(Get-Date).ToUniversalTime().ToString('o');DatabaseSha256=(Get-FileHash -LiteralPath $dump -Algorithm SHA256).Hash;RestoreTested=$false} | ConvertTo-Json | Set-Content -LiteralPath (Join-Path $destination 'manifest.json')
Write-Host "Backup written to $destination . Keep it private; test a separate restore before relying on it."

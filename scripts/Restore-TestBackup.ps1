param([Parameter(Mandatory=$true)][string]$BackupDirectory,[Parameter(Mandatory=$true)][string]$TestDatabase,[Parameter(Mandatory=$true)][string]$RestoredDocumentDirectory,[string]$DatabaseUser='root')
$ErrorActionPreference='Stop'
if($TestDatabase -notmatch '^arogya_restore_[a-zA-Z0-9_]+$') {throw 'Use a NEW database named arogya_restore_<unique suffix>. Existing databases are never overwritten.'}
if($DatabaseUser -notmatch '^[a-zA-Z0-9_]+$') {throw 'Invalid database user.'}
$backup=(Resolve-Path -LiteralPath $BackupDirectory).Path
$manifest=Get-Content -LiteralPath (Join-Path $backup 'manifest.json') -Raw | ConvertFrom-Json
if($manifest.Database -eq $TestDatabase) {throw 'Restore target must differ from the source database.'}
$dump=Join-Path $backup 'database.sql'
if((Get-FileHash -LiteralPath $dump -Algorithm SHA256).Hash -ne $manifest.DatabaseSha256) {throw 'Backup hash mismatch. Restore aborted.'}
if(Test-Path -LiteralPath $RestoredDocumentDirectory) {throw 'Choose a new document destination; existing data will not be overwritten.'}
& mysql.exe --user=$DatabaseUser -p --execute="CREATE DATABASE $TestDatabase CHARACTER SET utf8mb4"
if($LASTEXITCODE -ne 0) {throw 'Could not create a NEW restore database. No existing database was overwritten.'}
Push-Location -LiteralPath $backup
try { & mysql.exe --user=$DatabaseUser -p $TestDatabase --execute='source database.sql'; if($LASTEXITCODE -ne 0) {throw 'Import failed. Inspect the isolated restore database; do not use it for production.'} }
finally {Pop-Location}
Copy-Item -LiteralPath (Join-Path $backup 'documents') -Destination $RestoredDocumentDirectory -Recurse
Write-Host "Restored to isolated database $TestDatabase and $RestoredDocumentDirectory. Validate counts, logins and document access before treating this as a tested backup. Original data is unchanged."

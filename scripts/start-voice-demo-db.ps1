param([string]$MySqlBin = 'C:\Program Files\MySQL\MySQL Server 8.0\bin')
$ErrorActionPreference = 'Stop'
$projectRoot = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..'))
$runtime = Join-Path $projectRoot '.local-runtime'
$dataPath = [IO.Path]::GetFullPath((Join-Path $runtime 'voice-mysql'))
if (-not $dataPath.StartsWith($projectRoot + [IO.Path]::DirectorySeparatorChar, [StringComparison]::OrdinalIgnoreCase)) { throw 'Unsafe data path' }
$server = Join-Path $MySqlBin 'mysqld.exe'
$client = Join-Path $MySqlBin 'mysql.exe'
if (-not (Test-Path -LiteralPath $server) -or -not (Test-Path -LiteralPath $client)) { throw 'Install MySQL 8 or supply its bin directory.' }
New-Item -ItemType Directory -Path $runtime -Force | Out-Null
if (-not (Test-Path -LiteralPath (Join-Path $dataPath 'mysql'))) {
    if (Test-Path -LiteralPath $dataPath) { throw 'Existing incomplete data directory; inspect manually. Nothing was deleted.' }
    & $server --no-defaults --initialize-insecure "--datadir=$dataPath"
    if ($LASTEXITCODE -ne 0) { throw 'MySQL initialization failed' }
}
# Verify any listener before reusing it. Never fall back to the normal MySQL service.
$connection = New-Object Net.Sockets.TcpClient
try { $connection.Connect('127.0.0.1',13307); $running = $true } catch { $running = $false } finally { $connection.Dispose() }
if (-not $running) {
    $arguments = @('--no-defaults', ('--datadir="' + $dataPath + '"'), '--port=13307', '--bind-address=127.0.0.1', '--mysqlx=OFF')
    $process = Start-Process -FilePath $server -ArgumentList $arguments -WindowStyle Hidden -PassThru
    $process.Id | Set-Content (Join-Path $runtime 'voice-mysql.pid')
    for ($i=0; $i -lt 20; $i++) {
        Start-Sleep -Seconds 1
        & $client --protocol=TCP --host=127.0.0.1 --port=13307 --user=root --batch --skip-column-names -e 'SELECT 1' 2>$null | Out-Null
        if ($LASTEXITCODE -eq 0) { break }
    }
}
$actual = & $client --protocol=TCP --host=127.0.0.1 --port=13307 --user=root --batch --skip-column-names -e 'SELECT @@datadir'
if ($LASTEXITCODE -ne 0 -or [IO.Path]::GetFullPath($actual.Trim()).TrimEnd('\','/') -ne $dataPath.TrimEnd('\','/')) { throw 'Port 13307 is not the expected isolated database.' }
& $client --protocol=TCP --host=127.0.0.1 --port=13307 --user=root -e 'CREATE DATABASE IF NOT EXISTS voice_agent_demo; CREATE DATABASE IF NOT EXISTS voice_agent_test; CREATE DATABASE IF NOT EXISTS voice_agent_concurrency_test; CREATE DATABASE IF NOT EXISTS voice_agent_migration_test;'
if ($LASTEXITCODE -ne 0) { throw 'Synthetic schema creation failed' }
Write-Output 'Synthetic MySQL ready on 127.0.0.1:13307. No working database was modified.'

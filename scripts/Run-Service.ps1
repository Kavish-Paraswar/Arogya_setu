param([ValidateSet('backend','frontend','ai')][string]$Service)
$ErrorActionPreference='Stop'
$projectRoot=Split-Path $PSScriptRoot -Parent
if(-not $env:JAVA_HOME -and (Test-Path -LiteralPath 'C:\Program Files\Java\jdk-21')) {$env:JAVA_HOME='C:\Program Files\Java\jdk-21'}
switch($Service) {
 'backend' { Set-Location -LiteralPath (Join-Path $projectRoot 'backend-springboot'); & (Join-Path $projectRoot 'apache-maven-3.9.11\bin\mvn.cmd') spring-boot:run '-Dspring-boot.run.profiles=local' '-Dspring-boot.run.jvmArguments=-Duser.timezone=Asia/Kolkata'; exit $LASTEXITCODE }
 'frontend' { Set-Location -LiteralPath (Join-Path $projectRoot 'frontend'); & npm.cmd run dev -- --host 127.0.0.1 --strictPort; exit $LASTEXITCODE }
 'ai' {Set-Location -LiteralPath (Join-Path $projectRoot 'ai-service'); & (Join-Path $projectRoot 'ai-service\.venv-win\Scripts\python.exe') -m uvicorn app.main:app --host 127.0.0.1 --port 8000; exit $LASTEXITCODE}
}

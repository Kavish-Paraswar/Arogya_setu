# Default is connection-only. Explicit live switch still requires database control off.
param([switch]$PrepareLiveTest, [string]$TestRecipient='', [ValidateRange(1,7)][int]$AuthorizedDailyLimit=1)
$ErrorActionPreference='Stop'
$taskRoot=[IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..'))
$taskFile=Join-Path $taskRoot '.local-runtime\twilio-trial.env'
$taskValues=@{}
Get-Content -LiteralPath $taskFile | ForEach-Object {
    if ($_ -match '^([A-Z_]+)=(.*)$') { $taskValues[$matches[1]]=$matches[2].Trim().Trim('"').Trim("'") }
}
if ($taskValues['VOICE_CALLING_ENABLED'] -ne 'false') { throw 'This connection-only launcher requires calling disabled.' }
if ($taskValues['TWILIO_ACCOUNT_SID'] -notmatch '^AC[0-9a-fA-F]{32}$' -or !$taskValues['TWILIO_AUTH_TOKEN']) { throw 'Missing valid local Twilio credentials.' }
if ($taskValues['PUBLIC_BASE_URL'] -notmatch '^https://[a-zA-Z0-9.-]+$') { throw 'Start the HTTPS tunnel first.' }
$taskClient='C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe'
$taskActual=& $taskClient --protocol=TCP --host=127.0.0.1 --port=13307 --user=root --batch --skip-column-names -e 'SELECT @@datadir'
if ($LASTEXITCODE -ne 0 -or [IO.Path]::GetFullPath($taskActual.Trim()).TrimEnd('\','/') -ne (Join-Path $taskRoot '.local-runtime\voice-mysql')) { throw 'Refusing unexpected database instance.' }
$taskConnection=New-Object Net.Sockets.TcpClient
try { $taskConnection.Connect('127.0.0.1',5003); $taskOccupied=$true } catch { $taskOccupied=$false } finally { $taskConnection.Dispose() }
if ($taskOccupied) { throw 'Port 5003 is occupied; inspect the existing process.' }
if ($PrepareLiveTest) {
    if ($TestRecipient -notmatch '^\+91[0-9]{10}$') { throw 'Supply the explicitly authorized test recipient.' }
    $taskDisabled=& $taskClient --protocol=TCP --host=127.0.0.1 --port=13307 --user=root --batch --skip-column-names voice_agent_demo -e 'SELECT COUNT(*) FROM voice_control WHERE id=1 AND enabled=0'
    if ($LASTEXITCODE -ne 0 -or "$taskDisabled" -ne '1') { throw 'Disable the database calling control before preparing a live test.' }
    $taskActive=& $taskClient --protocol=TCP --host=127.0.0.1 --port=13307 --user=root --batch --skip-column-names voice_agent_demo -e "SELECT COUNT(*) FROM voice_jobs WHERE state IN ('PENDING','RETRY_SCHEDULED','CLAIMED','DISPATCHING','IN_PROGRESS','DISPATCH_UNKNOWN')"
    if ($LASTEXITCODE -ne 0 -or "$taskActive" -ne '0') { throw 'Resolve existing active jobs before preparing a live test.' }
}
# Set only the provider values needed by Spring; do not pass ngrok's token to Java.
foreach ($taskKey in @('TWILIO_ACCOUNT_SID','TWILIO_AUTH_TOKEN','TWILIO_FROM_NUMBER','PUBLIC_BASE_URL')) {
    [Environment]::SetEnvironmentVariable($taskKey,$taskValues[$taskKey],'Process')
}
$taskBytes=New-Object byte[] 48
$taskRandom=[Security.Cryptography.RandomNumberGenerator]::Create()
$taskRandom.GetBytes($taskBytes)
$taskRandom.Dispose()
$taskSettings=@{
    'spring.profiles.active'='voice-trial-connection'
    'spring.datasource.url'='jdbc:mysql://127.0.0.1:13307/voice_agent_demo?serverTimezone=UTC'
    'spring.datasource.username'='root'
    'spring.datasource.password'=''
    'spring.jpa.hibernate.ddl-auto'='validate'
    'server.port'=5003
    'server.address'='127.0.0.1'
    'app.locations.import-csv'=''
    'app.cors.allowed-origins'='http://127.0.0.1:5176,http://localhost:5176'
    'jwt.secret'=[Convert]::ToBase64String($taskBytes)
    'voice.provider'='twilio'
    'voice.trial-minimal-request'=$true
    'voice.trial-unsigned-webhooks'=$true
    'voice.provider-diagnostics-enabled'=$true
    'voice.deployment'='production'
    'voice.simulation-enabled'=$false
    'voice.calling-enabled'=[bool]$PrepareLiveTest
    'voice.test-recipient'=$(if ($PrepareLiveTest) { $TestRecipient } else { '' })
    'voice.interaction-mode'='structured'
    'voice.max-attempts'=1
    'voice.max-concurrent-calls'=1
    'voice.max-duration-seconds'=180
    'voice.daily-call-limit'=$AuthorizedDailyLimit
    'voice.patient-daily-limit'=$AuthorizedDailyLimit
    'logging.level.root'='INFO'
    'logging.level.org.springframework'='INFO'
    'logging.level.org.springframework.web'='INFO'
    'logging.level.org.hibernate.SQL'='OFF'
    'logging.level.org.hibernate.orm.jdbc.bind'='OFF'
    'spring.mvc.log-request-details'=$false
    'debug'=$false
}
$env:SPRING_APPLICATION_JSON=$taskSettings | ConvertTo-Json -Compress
$env:JAVA_HOME='C:\Program Files\Java\jdk-21'
Set-Location -LiteralPath (Join-Path $taskRoot 'backend-springboot')
Write-Output 'Starting isolated backend on loopback 5003. Live preparation requires the database calling control to remain off until authorization.'
& (Join-Path $taskRoot 'apache-maven-3.9.11\bin\mvn.cmd') spring-boot:run '-Dspring-boot.run.jvmArguments=-Duser.timezone=Asia/Kolkata'
exit $LASTEXITCODE

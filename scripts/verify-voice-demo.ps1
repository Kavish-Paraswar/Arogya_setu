param([string]$BaseUrl = 'http://127.0.0.1:5002')
$ErrorActionPreference = 'Stop'
if ($BaseUrl -ne 'http://127.0.0.1:5002') { throw 'This script is restricted to the isolated synthetic demo.' }
function Login-Demo([string]$Role) {
    $body = @{ email = "voice.$Role@example.test"; password = 'VoiceDemo2026!' } | ConvertTo-Json
    $result = Invoke-RestMethod -Uri "$BaseUrl/api/auth/login" -Method Post -ContentType 'application/json' -Body $body
    return @{ Authorization = 'Bearer ' + $result.token }
}
$patientHeaders = Login-Demo 'patient'
$doctorHeaders = Login-Demo 'doctor'
$overview = Invoke-RestMethod -Uri "$BaseUrl/api/voice" -Headers $patientHeaders
if ($overview.mode -ne 'mock' -or -not $overview.simulationAllowed) { throw 'Refusing non-mock environment.' }
# Finish any earlier synthetic calls so they do not occupy the two-call limit.
foreach ($job in $overview.jobs) {
    foreach ($existing in $job.attempts) {
        if (-not $existing.endedAt -and $job.state -eq 'IN_PROGRESS') {
            Invoke-RestMethod -Uri "$BaseUrl/api/voice/attempts/$($existing.id)/simulate" -Headers $patientHeaders -Method Post -ContentType 'application/json' -Body '{"value":"CANCELLED"}' | Out-Null
        }
    }
}
$preferences = Invoke-RestMethod -Uri "$BaseUrl/api/voice/preferences" -Headers $patientHeaders
$preferenceBody = @{phone=$preferences.phone;language='mr';timezone='Asia/Kolkata';windowStart='00:00';windowEnd='23:59';consent=$true}
Invoke-RestMethod -Uri "$BaseUrl/api/voice/preferences" -Headers $patientHeaders -Method Put -ContentType 'application/json' -Body ($preferenceBody | ConvertTo-Json) | Out-Null
Invoke-RestMethod -Uri "$BaseUrl/api/voice/preferences/simulate-verification" -Headers $patientHeaders -Method Post | Out-Null
$today = [TimeZoneInfo]::ConvertTimeBySystemTimeZoneId([DateTime]::UtcNow,'India Standard Time').ToString('yyyy-MM-dd')
$message = 'Synthetic end-to-end follow-up ' + [Guid]::NewGuid().ToString()
$request = @{patientId=$preferences.patientId;followUpDate=$today;reminderMessage=$message;reason='Synthetic test only'}
Invoke-RestMethod -Uri "$BaseUrl/api/ai/follow-up/reminders" -Headers $doctorHeaders -Method Post -ContentType 'application/json' -Body ($request | ConvertTo-Json) | Out-Null
$attempt = $null
for ($poll=0; $poll -lt 20; $poll++) {
    $overview = Invoke-RestMethod -Uri "$BaseUrl/api/voice" -Headers $patientHeaders
    $latest = $overview.jobs | Sort-Object id -Descending | Select-Object -First 1
    $attempt = $latest.attempts | Where-Object { -not $_.endedAt } | Select-Object -First 1
    if ($attempt) { break }
    Start-Sleep -Seconds 1
}
if (-not $attempt) { throw 'Scheduler did not produce an eligible simulated attempt. Check limits and calling windows.' }
$responseBody = @{value='CALLBACK_REQUESTED'} | ConvertTo-Json
Invoke-RestMethod -Uri "$BaseUrl/api/voice/attempts/$($attempt.id)/simulate" -Headers $patientHeaders -Method Post -ContentType 'application/json' -Body $responseBody | Out-Null
Invoke-RestMethod -Uri "$BaseUrl/api/voice/attempts/$($attempt.id)/simulate" -Headers $patientHeaders -Method Post -ContentType 'application/json' -Body $responseBody | Out-Null
$doctorOverview = Invoke-RestMethod -Uri "$BaseUrl/api/voice" -Headers $doctorHeaders
$matching = @($doctorOverview.callbacks | Where-Object { $_.attemptId -eq $attempt.id })
if ($matching.Count -ne 1) { throw 'Duplicate callback protection failed.' }
Invoke-RestMethod -Uri "$BaseUrl/api/voice/callbacks/$($matching[0].id)/resolve" -Headers $doctorHeaders -Method Post -ContentType 'application/json' -Body '{"value":"Synthetic callback resolved during verification."}' | Out-Null
$preferenceBody.consent = $false
Invoke-RestMethod -Uri "$BaseUrl/api/voice/preferences" -Headers $patientHeaders -Method Put -ContentType 'application/json' -Body ($preferenceBody | ConvertTo-Json) | Out-Null
$after = Invoke-RestMethod -Uri "$BaseUrl/api/voice/preferences" -Headers $patientHeaders
if ($after.consent) { throw 'Opt-out did not persist.' }
[PSCustomObject]@{mode='mock';scheduledAttempt=$attempt.id;duplicateCallbacksPrevented=$true;doctorResolvedCallback=$true;optOutPersisted=$true;realCallsMade=0} | ConvertTo-Json

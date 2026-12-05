# Verification report — 2026-12-01

No real calls, paid Gemini requests, production migrations, commits or pushes were performed.

| Check | Actual result | Evidence |
| --- | --- | --- |
| Baseline backend | 76 passed | .local-runtime/voice-baseline-backend.log |
| Baseline frontend | 12 passed; build passed after sandbox escalation | Initial execution |
| Final backend regression | 117 run: 116 passed, 1 expected MySQL-only skip, 0 failures/errors; BUILD SUCCESS | .local-runtime/voice-final-regression.log |
| Dedicated MySQL suite | 41 passed, 0 failures/errors/skips; BUILD SUCCESS | .local-runtime/voice-mysql-complete.log |
| Frontend utilities | 16 passed | npm.cmd test |
| React components | 7 passed | npm.cmd run test:ui, Vitest 5.1.2 |
| Production build | Passed, 1631 modules | npm.cmd run build, Vite 6.4.6 |
| AI unit/transport tests | 11 passed | Python unittest discover |
| Python syntax | Passed | compileall -q app |
| Structured HTTP demo | Passed, attempt 8, duplicate callback prevented, resolution and opt-out persisted | scripts/verify-voice-demo.ps1 |
| Conversational callback | Passed, attempt 7, one callback, closed-session replay rejected | scripts/verify-conversation-demo.py |
| Conversational proposal | Passed, attempt 6, speech only proposed, wrong role rejected, patient confirmation committed | same script --proposal |
| Isolated DB helper | Existing datadir/port verified; schemas reused | scripts/start-voice-demo-db.ps1 |
| Whitespace review | git diff --check exited 0; existing CRLF notices only | Final review |
| Dependency audit | Zero high/critical; two moderate existing React Router advisories | Final npm install/audit |
| Browser/visual | BLOCKED, not passed | Browser host unavailable; native tool could not determine URL |
| Live provider/model/speech/billing | NOT RUN | External setup and separate authorization required |

Counts overlap: the MySQL suite repeats feature tests included in the H2 regression. Do not add these counts as unique tests. The Python signature test uses synthetic HMAC data, not a live proxy/handshake. Starlette emitted an httpx deprecation warning; tests passed.

## Exact test commands

From backend-springboot (PowerShell):

```powershell
$env:JAVA_HOME='C:\Program Files\Java\jdk-21'
..\apache-maven-3.9.11\bin\mvn.cmd test
```

Default tests select H2, not the working MySQL database. After starting the isolated database, run only the feature suite on MySQL:

```powershell
$env:VOICE_TEST_MYSQL_URL='jdbc:mysql://127.0.0.1:13307/voice_agent_test?serverTimezone=UTC'
..\apache-maven-3.9.11\bin\mvn.cmd test '-Dtest=CallingWindowTest,VoiceWorkflowIntegrationTest,TwilioWebhookControllerTest,VoiceConcurrencyTest,VoiceMigrationTest'
Remove-Item Env:\VOICE_TEST_MYSQL_URL
```

Test code rejects other URLs. It uses separate voice_agent_test, voice_agent_concurrency_test and voice_agent_migration_test schemas. The migration test drops only explicit scratch voice tables, applies 003/004, and verifies preserved sentinel parent rows. This is not a backup/restore rehearsal on a populated real database.

From frontend:

```powershell
npm.cmd ci
npm.cmd test
npm.cmd run test:ui
npm.cmd run build
```

From ai-service:

```powershell
.\.venv-win\Scripts\python.exe -m unittest discover -s tests -v
.\.venv-win\Scripts\python.exe -m compileall -q app
```

From repository root with the voice-demo Spring profile running:

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\verify-voice-demo.ps1
.\ai-service\.venv-win\Scripts\python.exe scripts/verify-conversation-demo.py
.\ai-service\.venv-win\Scripts\python.exe scripts/verify-conversation-demo.py --proposal
```

Successful checks above returned exit 0. npm audit fix returned exit 1 because two moderate Router advisories remain; it did not force a major upgrade. The PowerShell execution-policy override is process-local.

## Environment and scope

MySQL 8.0.39 ran on loopback 13307 from a task-owned directory. Docker's daemon was unavailable. Task-owned demo services were stopped after verification; synthetic data remains for reproducibility. Maven/npm/pip required escalation for caches/downloads/esbuild access; environmental failures were rerun successfully.

The provider mock never contacted Twilio and the intent mock never contacted Gemini. React tests mock APIs; separate HTTP/WebSocket scripts exercise actual Spring/MySQL. No actual browser E2E was possible.

Remaining Router advisories: GHSA-wrjc-x8rr-h8h6 and GHSA-337j-9hxr-rhxg. Automatic remediation requires Router 7, a separate major application migration. New critical runner advisories were removed with patched compatible Vite/Vitest. Recheck dependencies before deployment.

See IMPLEMENTATION_STATUS.md and TRACEABILITY.md for remaining limitations and concrete next steps.

# Arogya Rural calling and follow-up implementation

Patient-requested keypad calls were added on 2026-12-04. See the
[self-service checklist](SELF_SERVICE_CHECKLIST.md) and
[setup guide](SELF_SERVICE_SETUP.md) for the new Call Me flow and verification limits.

This module adds administrative calling to the existing React, Spring Boot, MySQL and FastAPI application. The application remains the authority for consent, patient access, appointments and outcomes. It does not diagnose, prescribe, or complete clinical visits automatically.

Read [IMPLEMENTATION_STATUS.md](IMPLEMENTATION_STATUS.md) before continuing development. The original requirements are in [IMPLEMENTATION_SPEC.md](IMPLEMENTATION_SPEC.md); evidence and remaining gates are in [TEST_REPORT.md](TEST_REPORT.md) and [TRACEABILITY.md](TRACEABILITY.md).

## Architecture and boundaries

```mermaid
flowchart LR
  UI[Authenticated React portal] --> API[Spring authorization and domain services]
  API --> DB[(MySQL durable jobs and audit)]
  DB --> Worker[Claim and lease worker]
  Worker --> Mock[Deterministic mock provider]
  Worker --> Twilio[Twilio outbound calls]
  Twilio --> Signed[Signed voice / Gather / status callbacks]
  Signed --> API
  Signed --> Relay[ConversationRelay, after recipient acknowledgement]
  Relay --> WS[Signed FastAPI WebSocket]
  WS --> Gemini[Restricted Gemini intent selection]
  WS --> Gateway[Service secret plus expiring call token]
  Gateway --> API
  UI --> Confirm[Exact authenticated proposal confirmation]
  Confirm --> API
```

Structured mode uses TwiML Gather directly. Conversational mode uses the same jobs and attempts; after acknowledgement, English calls receive a one-use ConversationRelay token. Hindi/Marathi remain on the structured approved-audio path until speech capability is explicitly integrated and evaluated. Uploaded Whisper audio transcription is unchanged.

Spring stores only a SHA-256 token hash. The token is carried in a nested TwiML Parameter, not a URL, and is excluded from stored response XML. Tokens bind attempt, provider SID, patient, purpose, language and expiry. They connect once. The service secret alone cannot authorize an action. Patient identity and doctor are never model arguments.

The FastAPI process is a limited intent selector. It does not use patient JWTs or direct SQL. It may request only the seven actions declared in `VoiceConversationService.ACTIONS`. Each tool validates exact argument keys, session eligibility and current turn. FastAPI rejects malformed model arguments before forwarding them. Consequential spoken results use fixed templates based on successful backend responses. Freeform Gemini prose is not spoken.

## Sequences and persistence

1. Booking, rescheduling, leave and doctor-approved follow-up transactions insert durable `voice_jobs` rows. The rows serve as a transactional outbox; no telephone request runs inside these transactions.
2. The worker locks the singleton `voice_control` row, checks eligibility and calling windows, reserves daily capacity, creates an attempt and a lease/fencing token, then commits.
3. It rechecks eligibility before requesting the provider outside the transaction. Ambiguous provider submission becomes `DISPATCH_UNKNOWN`, never a blind retry.
4. Signed callbacks bind account, correlation and SID. Transport progress is monotonic. Gather input advances only its exact step; repeated steps cannot repeat mutations.
5. Structured responses create acknowledgement/callback/suppression outcomes. An acknowledgement never marks an appointment or follow-up clinically completed.
6. Conversational rescheduling first stores an exact proposal. A patient reviews date, time, timezone and location in `/communications` and confirms the proposal ID using their existing JWT. Spring locks the doctor/source appointment, rechecks the source and target fingerprints, and reuses `AppointmentService.updateAppointment`. A spoken yes cannot commit a change.

Tables introduced by manual migration 003: preferences, follow-ups, jobs, attempts, callbacks, suppression, audit, control and rendered turns. Migration 004 adds conversations and proposals. Current entities live under `backend-springboot/.../voice/`. Foreign keys and uniqueness constraints are tested on isolated MySQL. Existing tables and rows are not replaced.

Job path: `PENDING → DISPATCHING → IN_PROGRESS → SUCCEEDED`; unanswered terminal transport can schedule `RETRY_SCHEDULED`; unavailable consent/contact/source produces `SKIPPED`, expiry produces `EXPIRED`, and exhausted attempts produce `EXHAUSTED`. Administrative changes produce `CANCELLED`. `DISPATCH_UNKNOWN` requires reconciliation. Business success is separate from provider completion. Calling-control reservations count attempted dispatches conservatively, including uncertain submissions.

Default limits: 20 attempts/day globally, 3/patient/day, 2 concurrent calls, 3 attempts/job, 180 seconds/call, 30-minute retry multiplier. Global daily counters use UTC. Calling windows use the patient's IANA timezone, including overnight windows. Appointment schedule times use Asia/Kolkata. The worker polls every 30 seconds by default. Known SIDs are reconciled after maximum duration plus grace; unknown creation without a SID remains manual review, consuming concurrency conservatively.

## Identity and authorization

Phone parsing/normalization is not ownership verification. Patients explicitly opt in. Development mock verification is accepted only in explicit development/mock mode. Live eligibility requires an administrator's recorded `STAFF_ATTESTED` verification reference following the clinic's ownership-verification process. This is not an implemented OTP service.

Recipient acknowledgement permits limited administrative information, not medical disclosure or appointment mutation. Authenticated portal confirmation supplies the stronger assurance for rescheduling. If the patient cannot use it, create a staff callback and resolve through existing authorized appointment workflows. Proposals expire with the call session and are abandoned on disconnect; callers must confirm while the session remains eligible.

Patient APIs expose only their records. Doctors require an existing care relationship; their overview is scoped to their jobs. Administrators have operational control. Assignment verifies the selected staff member's role, account and patient access. Staff references must not contain clinical details. Shared/wrong numbers are suppressed; wrong-person responses clear contact verification. Opt-out revokes consent and prevents further dispatch/tool actions. Re-enabling a suppressed number requires fresh staff verification/review and separate patient consent.

## API reference

All `/api/voice` endpoints require the existing JWT. Responses and errors use the application's existing conventions.

| Method/path | Purpose |
| --- | --- |
| GET `/api/voice?page=0` | Scoped jobs, attempts, follow-ups, callbacks, proposals and metrics |
| GET/PUT `/api/voice/preferences` | Own E.164 contact, `language`, IANA `timezone`, `windowStart`, `windowEnd`, explicit `consent` |
| POST `/api/voice/preferences/simulate-verification` | Development/mock-only contact simulation |
| POST `/api/voice/patients/{id}/verify` | Admin attestation, `{value: evidenceReference}` |
| POST `/api/voice/patients/{id}/review-suppression` | Admin review after verification, `{value: evidenceReference}` |
| POST `/api/voice/control` | Admin kill switch, `{enabled: false}` |
| POST `/api/voice/jobs/{id}/cancel` or `/retry` | Scoped cancellation; admin bounded eligible retry |
| POST `/api/voice/attempts/{id}/simulate` | Development mock scenario, `{value: "CALLBACK_REQUESTED"}` |
| POST `/api/voice/callbacks/{id}/assign` | `{userId: staffUserId}` |
| POST `/api/voice/callbacks/{id}/resolve` | `{value: resolutionNote}` |
| POST `/api/voice/followups/{id}/status` | Authorized doctor/admin `COMPLETED` or `CANCELLED` |
| GET `/api/voice/export` | Scoped CSV aggregates, separated by provider mode |
| GET `/api/voice/proposals` | Own unexpired proposals |
| POST `/api/voice/proposals/{id}/confirm` | Exact authenticated patient confirmation |
| POST `/api/voice/attempts/{id}/conversation-session` | Own mock attempt only; one-use synthetic session |

Only POST `/api/webhooks/twilio/voice`, `/gather`, `/status` bypass JWT. They require the Twilio SDK signature validation against configured `PUBLIC_BASE_URL`, expected account and SID. Forwarded headers do not establish trust. Duplicate form parameters and oversized values are rejected.

POST `/api/voice-agent/{connect,turn,tool,close}` requires `X-Voice-Agent-Secret` and `X-Voice-Session`. Body always contains `callSid`; turn adds integer `turn`, tool adds `name` and `arguments`. Unknown envelope keys fail. Do not expose these internal endpoints directly at the public proxy. FastAPI `/voice-agent/relay` validates the Twilio handshake against the exact configured WSS URL and binds the setup SID/token through Spring. Mock handshakes require a loopback client, development mode and the service secret.

## Setup and migration

Prerequisites: MySQL 8, Java 21 (project targets 17), Maven, Node **22.12+** and Python 3.12. Vite was upgraded to 6.4.6 and Vitest to 5.1.2 to avoid newly introduced critical test-runner advisories.

For an existing installation, stop dispatch, back up the database, inspect migrations 003 then 004, and apply them once using the project's manual migration process. Configure Hibernate schema validation for an operator-managed deployment. These migrations were applied only to a scratch schema during implementation. Testing on minimal sentinel parent tables verifies additivity and constraints, not a backup/restore rehearsal of your real populated database. Do that rehearsal before applying to production.

Configuration templates: [backend.env.example](backend.env.example), [agent.env.example](agent.env.example). Spring reads process environment; it does not automatically load these files. FastAPI settings can read its `.env`. Never copy the synthetic demo secrets into a deployed environment.

### Isolated mock demo on Windows

Run from the repository root. The database script uses a dedicated data directory and loopback port 13307, never the existing port 3306. It uses passwordless local root only for synthetic temporary schemas; do not expose this instance.

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\start-voice-demo-db.ps1
```

Start Spring in a separate terminal:

```powershell
cd backend-springboot
$env:JAVA_HOME='C:\Program Files\Java\jdk-21'
..\apache-maven-3.9.11\bin\mvn.cmd spring-boot:run '-Dspring-boot.run.profiles=voice-demo'
```

The demo profile refuses any database URL except its isolated demo schema. It creates only synthetic patient/doctor/admin accounts, an approved doctor, an appointment, a future availability slot, consent and a mock follow-up on first initialization. Synthetic users: `voice.patient@example.test`, `voice.doctor@example.test`, `voice.admin@example.test`; password `VoiceDemo2026!`. The demo's Hibernate `update` is intentionally restricted to this synthetic schema; migration tests separately execute the actual SQL.

Start React in another terminal:

```powershell
cd frontend
npm.cmd ci
$env:VITE_API_URL='http://127.0.0.1:5002/api'
npm.cmd run dev -- --host 127.0.0.1 --port 5176 --strictPort
```

Open `http://127.0.0.1:5176`, sign in and visit Calls & follow-ups. Review SIMULATED labeling, consent/verification, jobs, responses, callbacks and metrics. Simulate attendance and verify the appointment stays booked. Approve a follow-up as the doctor, request a callback as the patient, then assign/resolve it as staff. Exercise busy/no-answer, appointment cancellation/rescheduling and opt-out. These actions do not create telephone calls.

Automated HTTP and conversational checks, from the repository root:

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\verify-voice-demo.ps1
.\ai-service\.venv-win\Scripts\python.exe scripts/verify-conversation-demo.py
.\ai-service\.venv-win\Scripts\python.exe scripts/verify-conversation-demo.py --proposal
```

The Python script drives synthetic ConversationRelay events through a real FastAPI TestClient and real HTTP to Spring/MySQL with the mock intent model. It does not require a running AI server or paid model. Its default scenario checks duplicate callbacks/session replay. `--proposal` creates synthetic availability, proposes a change, verifies speech did not mutate the appointment, rejects doctor confirmation and commits with the patient's JWT. It does not test acoustic speech quality. Backend integration tests additionally cover expiry and slot changes.

To run FastAPI as a service, install `ai-service/requirements.txt` in a virtual environment, configure the agent template, and run `python -m uvicorn app.main:app --host 127.0.0.1 --port 8000` from `ai-service`. For focused transport development without loading other AI features, use the router in a minimal FastAPI app as shown in the test/demo script.

Stop the terminals with Ctrl+C. Stop the isolated MySQL instance with `mysqladmin.exe --protocol=TCP --host=127.0.0.1 --port=13307 --user=root shutdown` from the configured MySQL bin directory. Keep its data directory for resuming the demo; do not delete the working database. Repeated demos consume bounded daily reservations; use a new day or deliberately reset only the isolated synthetic environment rather than bypass production limits.

## Live setup — not executed

1. Verify the account, caller number, country permissions, trial destination restrictions and current charges. Configure an eligible consenting recipient, small limits and provider spending alerts/controls. Do not assume account credit is a hard spending cap.
2. Review [Twilio India voice guidelines](https://www.twilio.com/en-us/guidelines/in/voice). As checked 2026-12-01, Twilio specifies international non-Indian origin numbers for outbound India calls and disallows voice OTP/2FA. Carrier reachability is not guaranteed. This application does not claim legal compliance.
3. Configure public HTTPS for Spring's three exact webhook routes and WSS for FastAPI. Keep the internal agent gateway private. Ensure canonical URL/signature agreement through the reverse proxy; test forged signatures before a live call. Set proxy frame/body limits (8 KiB agent frames), connection limits and timeouts; run Uvicorn with `--ws-max-size 8192`.
4. Verify English Say/Gather and actual provider speech settings. For Hindi/Marathi, provide clinician/native-speaker-reviewed HTTPS audio directories containing `open`, `appointment`, `followup`, `leave`, `requested`, `ack`, `stop`, `end`, `failed` `.mp3` files. The draft scripts are in `VoicePrompts`. Missing capability blocks dispatch rather than silently speaking English. Current localized audio reminders are generic; they do not synthesize the appointment date or clinical message.
5. For English conversation, enable the account's ConversationRelay feature/terms, configure the canonical WSS URL and matching service secrets. Explicitly choose a Gemini model available to your account with Interactions function tools. No model availability or production credentials were verified here. Run controlled evaluations before exposing it to patients.
6. Obtain separate explicit authorization for the exact live test, recipient and cost scope. Turn on both the deployment flag and database control; do not promote mock-verified contacts or jobs to live. Stop after the authorized test, disable both switches and inspect provider status/billing.

Reference pages verified 2026-12-01: [Calls API](https://www.twilio.com/docs/voice/api/call-resource), [signed webhooks](https://www.twilio.com/docs/usage/webhooks/webhooks-security), [ConversationRelay TwiML](https://www.twilio.com/docs/voice/twiml/connect/conversationrelay), [WebSocket events](https://www.twilio.com/docs/voice/conversationrelay/websocket-messages), [relay onboarding/signatures](https://www.twilio.com/docs/voice/conversationrelay/onboarding), [Gemini function calling](https://ai.google.dev/gemini-api/docs/function-calling). Recheck provider documentation before deployment; integrations and speech support can change.

## Privacy, retention and threat model

Twilio receives caller/destination numbers, call routing metadata, language and spoken prompts. In conversational mode its configured speech providers process speech, and Gemini receives the current utterance plus the latest minimal tool result (appointment schedule/available options, never the medical record). No recordings or full transcripts are stored by this module. Gemini requests use `store=False`; this is not a claim about all provider-side logging or retention. Review vendor/account retention separately.

Local daily cleanup removes ended attempts' phone snapshots, error codes and rendered turns after `VOICE_SENSITIVE_METADATA_RETENTION_DAYS` (30; batches of 500). Expired sessions/proposals are removed after `VOICE_SESSION_RETENTION_DAYS` (30), proposals first. Consent/audit history is kept for `VOICE_AUDIT_RETENTION_DAYS` (365; minimum 30), while current consent, suppression, structured job/outcome evidence and approved follow-up tasks remain. These are project defaults, not a statutory retention policy. Review retention with the clinic before real data use. Provider IDs and structured delivery evidence are retained for reconciliation; backups need their own retention controls.

| Threat/failure | Control and remaining limit |
| --- | --- |
| Wrong person/shared phone | Generic opening, acknowledgement, number suppression, verification reset; acknowledgement is not strong identity proof |
| Forged/replayed webhook | SDK signature, canonical URL, account/SID binding, bounded form values, step deduplication |
| Duplicate dispatch | Transactional job creation, unique keys, global lock, leases/fencing; uncertain no-SID submission needs manual reconciliation |
| Prompt injection | Fixed tools/strict schemas, server-derived scope, current-turn fencing, no arbitrary HTTP/SQL, authenticated exact rescheduling |
| Stale proposal/slot conflict | Source and slot fingerprints, expiry, session state, doctor/appointment locks and existing booking constraints |
| Withdrawn consent/kill switch | Recheck before dispatch/tool use; provider cancellation on poll; provider/network delay means immediate hangup is not guaranteed |
| Model/provider outage | Timeouts, bounded turns/clarifications, deterministic fallback, callback offer; no invented successful mutation |
| Credential leakage | Backend-only secrets, hashed call tokens, no raw-token cache, sanitized logs; reverse proxy/APM must also redact headers and bodies |
| Excess cost | Conservative daily/concurrent/patient limits, retries, max duration, provider controls; actual billing not measured locally |

## Analytics and academic evaluation

`jobs` counts durable communications; `attempts` counts dispatch attempts. `providerAcceptedAttempts` counts attempts with a provider SID (mock IDs remain in the mock bucket). `answerRate` is transport answered events divided by accepted attempts, null for zero denominator. It does not mean a verified human answered. Outcomes count one final business outcome per attempt, not distinct people or clinical completion. Export includes transport statuses, language counts, reported duration and job failure reasons. Unknown cost and conversation latency are explicitly `NOT_MEASURED`; no simulated savings or no-show reduction is claimed.

Use [evaluation-template.json](evaluation-template.json) for structured versus conversational trials with synthetic patients/consenting testers. Fill measured values only. Report language, provider mode, model/voice configuration, number of scenarios and exclusions. Backend/API mock success does not establish live Marathi recognition accuracy, real latency or health outcomes.

## Known limits

No live Twilio calls, paid Gemini requests, real audio assets, provider billing verification or populated-database migration rehearsal were performed. Browser visual verification was blocked by the computer-use environment; React component tests and HTTP/WebSocket workflows passed. Conversational speech currently uses English; Hindi/Marathi use configurable structured audio. Phone ownership attestation is a staff workflow, not OTP. Routine enum status values still appear in English. Metrics/retention queries are suitable for the bounded project demo and should be paginated/aggregated further before a large deployment. Two moderate existing React Router advisories remain after compatible security updates; moving to Router 7 is a separate application migration.

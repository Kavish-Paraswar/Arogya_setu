# Patient-requested keypad calls

See [SELF_SERVICE_CHECKLIST.md](SELF_SERVICE_CHECKLIST.md) for implementation status.
This adds `PATIENT_SELF_SERVICE` calls; existing reminder key meanings and
authenticated conversational rescheduling confirmation remain unchanged.

## Patient workflow

Patient dashboard -> Call Agent -> `/communications` -> Call Me.
The authenticated patient's verified, consented number receives the call.
A six-digit code is shown once in the portal. Enter it on the telephone keypad.
It expires after ten minutes, binds to one attempt, and allows three incorrect
entries. The backend stores a BCrypt hash, not the plaintext code. Call duration
and existing daily/concurrency limits still apply. Requests use one attempt, with
no automatic retry that might outlive the displayed code.

The browser keeps the code in component memory only. After refreshing the page,
cancel the active job in call history and request a new call if verification is
still needed. Duplicate active requests are rejected. Failed verification ends
the call; use the existing portal/clinic assistance workflow if unable to verify.

| Key | Main menu action |
| --- | --- |
| 1 | Own medical history: select a visit and hear saved diagnosis/treatment |
| 2 | Available village slots: select, hear exact details, then press 1 to book |
| 3 | Upcoming village doctor visits |
| 4 | Upcoming booked appointments |
| 5 | Request a staff callback and end the call |
| 8 | Repeat |
| 9 | End this call without revoking consent |

In lists, keys 1-5 select; 6 goes forward, 7 backward, and 0 returns to the main
menu. Slots are rechecked under locks at confirmation and booked through the
existing AppointmentService. Session advancement and booking commit together.
Duplicate/stale inputs cannot create another appointment.

History is read directly from authorized saved records without external AI.
Fields longer than 350 characters direct the patient to the full portal text;
clinical instructions are never silently truncated. Prescriptions and lengthy
notes remain in the portal. Clinical text is not stored in the reminder XML cache.

## Isolated mock setup

Follow the existing README's isolated demo instructions, not the working database.
Migration `007_voice_self_service.sql` follows migrations 003-006. The new table is
`voice_self_service_calls`. Operator-managed deployments need a backup and populated
migration rehearsal before rollout; only isolated migration tests were performed.

Set these in the Spring process environment for a development-only mock instance:

```dotenv
VOICE_PROVIDER=mock
VOICE_DEPLOYMENT=development
VOICE_SIMULATION_ENABLED=true
VOICE_CALLING_ENABLED=true
```

1. Enable the application's calling control as an administrator.
2. As a synthetic patient, save English communication preferences and consent.
3. Use Simulate verification (development only).
4. Set calling hours to include the current time.
5. Save complete state/district/taluka/village in the patient profile.
6. Create available future slots for that location using a verified synthetic doctor.
7. Click Call Me, then wait for the worker (normally up to 30 seconds).
8. Enter the portal code in the demo keypad and explore the menus.

Records must exist for the synthetic patient; empty data produces an empty-state
message. Mock mode never places a telephone call. Do not enable simulation live.

## APIs and security

All self-service APIs require existing JWT authentication and patient ownership.
Responses use `Cache-Control: no-store`.

- `POST /api/voice/self-service`: no destination/patient in the body. Returns
  `jobId`, `verificationCode`, `expiresAt`, `mode`.
- `GET /api/voice/self-service/{jobId}`: scoped state/step/expiry, attempt ID,
  verification/end flags and booked appointment ID. Never returns the code.
  Prompt text is returned only for explicit mock simulation.
- `POST /api/voice/self-service/{jobId}/keypad`: mock/development only;
  `{ "step": 0, "digits": "012345" }`; later menus accept a single digit.
- Existing `/api/voice/jobs/{id}/cancel` cancels the request.
- Existing signed Twilio `/api/webhooks/twilio/voice`, `/gather`, `/status` handle
  real provider traffic. They do not use the mock keypad endpoint.

Consent withdrawal, inactive patient, contact changes, kill switch, expiry and
provider mode changes invalidate access. Expired hashes/option IDs are cleared
by retention; sessions are removed after the configured session-retention horizon.
Existing conversational session issuance rejects self-service attempts.

## Manual Twilio checkpoint

The user requires trial-only operation: no paid plan, upgrade or number purchase.
[Twilio's custom trial TwiML reference](https://www.twilio.com/docs/usage/trials/try-out-voice#custom-twiml-during-trial)
supports the basic keypad verbs used here. Earlier upgrade guidance was too broad.
The page's outbound API examples still describe restricted template URLs, so inspect
the account's Console-generated custom-call request before adapting provider submission.
Do not assume our ordinary outbound request works unchanged through the trial flow.
Keep signature validation enabled. ConversationRelay is blocked in this trial flow;
a future turn-based speech design would require separate implementation and evaluation.

Configure locally, never in chat, frontend code or Git:

```dotenv
TWILIO_ACCOUNT_SID=AC...
TWILIO_AUTH_TOKEN=...
TWILIO_FROM_NUMBER=+...
PUBLIC_BASE_URL=https://your-public-backend.example
VOICE_PROVIDER=twilio
VOICE_DEPLOYMENT=production
VOICE_SIMULATION_ENABLED=false
VOICE_INTERACTION_MODE=structured
VOICE_CALLING_ENABLED=false
```

Use an eligible voice-capable number and enable destination geographic permissions.
For Indian recipients, confirm current international originating-number requirements
against [Twilio India guidance](https://www.twilio.com/en-us/guidelines/in/voice).
The backend supplies outbound voice/status URLs per call; the number's inbound
webhook setting is not required for this outbound flow.

Expose the backend through public HTTPS and preserve the canonical URL for signature
verification. Allow only the relevant signed webhook routes through the proxy;
keep internal agent endpoints private. Spring reads process environment variables,
not arbitrary example files. Keep request/response logging redacted at the proxy too.

Before a real call: confirm account capability, caller number, recipient eligibility,
staff contact attestation, explicit consent, calling window and budgets. Obtain
authorization for the specific bounded test. Use synthetic medical records initially.

## Limits and next work

- English prompts verified on a live call (2026-12-06).
- Hindi/Marathi self-service calls use Twilio text-to-speech voices
  (`voice.self-service-voice-hi`/`-mr`, default Google hi-IN/mr-IN Standard A).
  Fixed phrases are translated; names and doctor-written clinical text are read as
  stored. Pronunciation and trial-account voice acceptance need a live listening test.
- The new feature is keypad-based. Existing conversational reminders stay separate;
  any future speech extension must retain verification and confirmed backend actions.
- Booking is village-based over the next 90 days; full patient location is required.
- Domain scheduling uses India time; deployment timezone must be consistent with
  existing appointment-service behavior.
- Browser fixtures verify UI only. A separate real browser-to-Spring-to-MySQL
  test also passed using the guarded mock demo; neither test validates telephony.
- Database list queries and retention batching need optimization before large-scale use.
- Live Twilio setup, populated-database rollout and real speech checks remain pending.

## Repeatable verification commands

### HTTPS connection check (calling disabled)

The private `.local-runtime/twilio-trial.env` contains the Twilio credentials,
NGROK_AUTHTOKEN and PUBLIC_BASE_URL. Never share or commit it. The tunnel helper
updates PUBLIC_BASE_URL automatically. No inbound-number Console webhook change
is needed for this outbound flow: the provider supplies callback URLs per call.

After a restart, run these from the repository root in order (do not launch a
second copy if ports 4041 or 5003 are already occupied):

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/start-voice-demo-db.ps1
python scripts/start-twilio-tunnel.py
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/start-twilio-connection.ps1
```

The backend command remains running. In a second terminal:

```powershell
python scripts/verify-twilio-connection.py
```

The launcher forces calling off and validates the isolated database directory.
The probe uses synthetic account data and locally generated signatures; it never
uses the Calls API. Its report is `.local-runtime/twilio-connection-report.json`.
Passing it verifies HTTPS routing and signature handling, not actual Twilio calls.

The ngrok policy exposes only POST requests to `/api/webhooks/twilio/voice`,
`/api/webhooks/twilio/gather` and `/api/webhooks/twilio/status`. Opening the base
URL in a browser intentionally returns 404. Request capture is disabled.
Keep the backend, ngrok and computer running during checks. Ctrl+C stops a
backend launched in your terminal; the hidden ngrok agent's PID is recorded in
`.local-runtime/ngrok-twilio.pid`. Verify that PID still belongs to ngrok before
stopping it. Restart the backend after a tunnel URL change.

### Application regression checks

From `backend-springboot`, with Java 21 configured: `..\apache-maven-3.9.11\bin\mvn.cmd test`.
The default test profile uses H2. The MySQL test override is guarded to the dedicated
test schema on loopback port 13307; see the existing TEST_REPORT for that setup.

From `frontend`:

```text
npm.cmd run test:ui
npm.cmd run build
npx.cmd playwright test --config playwright.self-service.config.js
```

For the separate real backend E2E, first start the guarded `voice-demo` profile
using the README instructions, then run:

```text
npx.cmd playwright test --config playwright.self-service-e2e.config.js
```

The latter updates only synthetic demo data. It requires mock mode, logs in as
synthetic users, creates a future village slot, and books it through the actual UI.
Both browser configs start/stop their own frontend test server. Never point these
tests at a live or working application database.

# Patient-requested calling implementation checklist

Started: 2026-12-04. This tracks the new patient self-service extension separately
from the existing reminder/conversation implementation and its historical tests.

## Scope and decisions

- Extend existing Spring voice jobs, worker, provider, signatures and portal.
- Introduce a distinct `PATIENT_SELF_SERVICE` purpose; preserve reminder menus
  (where 9 means opt out). In the new menu 9 ends only the current call.
- English keypad flow first. Do not silently substitute English for Hindi/Marathi.
- Patient identity comes from JWT when requesting a call. A one-use portal code
  unlocks that specific call, with expiry and limited guesses. Contact verification
  and explicit consent remain separate prerequisites.
- Booking uses existing AppointmentService after verified in-call confirmation.
  Existing conversational rescheduling still requires portal confirmation.
- No new AI access to medical data. No real calls or working-database migrations.

## Checklist

- [x] 1. Inspect current voice module, UI, domain services and historical evidence.
- [x] 2. Establish scope and identify gaps; preserve pre-existing working changes.
- [x] 3. Implement patient-bound, expiring verification challenge.
- [x] 4. Implement separate keypad state machine and navigation.
- [x] 5. Add persistence and migration 007; isolated MySQL verification passed.
- [x] 6. Add authenticated request/status/mock keypad APIs and eligibility checks.
- [x] 7. Add Call Me UI with verification code, status and mock keypad.
- [x] 8. Integrate new purpose into existing signed webhook handling.
- [x] 9. Add patient-scoped history selection and playback.
- [x] 10. Add slot selection, exact confirmation and idempotent booking.
- [x] 11. Add village schedules and existing appointment playback.
- [x] 12. Reuse staff callbacks and distinct business outcomes.
- [x] 13. Verify English prompt text; document Hindi/Marathi prerequisites.
- [ ] 13a. Validate actual telephone speech; Hindi/Marathi remain deferred.
- [x] 14. Run regression tests, build, MySQL checks and browser UI fixture.
- [x] 14a. Real browser-to-Spring-to-MySQL E2E on guarded mock demo: verified
  call, village visits, exact booking confirmation, saved appointment, end-call consent.
- [ ] 15. Manual: eligible Twilio account/number, credentials, HTTPS, permissions.
- [ ] 16. Manual: authorize one bounded live test with a consenting recipient.
- [ ] 17. Optional conversational extension deferred until live keypad evaluation.
- [x] 18. Update setup instructions, evidence and remaining limitations.

## Current findings

Existing durable jobs, worker limits, mock/Twilio provider, signed callbacks,
consent/suppression, staff callbacks and communications page are reusable.
Implemented: patient request endpoint, per-call verification, self-service
navigation, history playback and new-appointment confirmation.

Historical results in TEST_REPORT.md are not new verification evidence.
No external configuration is required for isolated mock implementation.

## Actual verification on 2026-12-04

- Final full backend regression: 136 run, 135 passed, 1 expected MySQL-only skip,
  zero failures/errors. `.local-runtime/self-service-regression.log`.
- Dedicated MySQL feature/concurrency/migration run: 45 passed, zero failures/skips.
  `.local-runtime/self-service-mysql-tests.log`. Three subsequent HTTP/webhook/session
  tests were added and passed in the final H2 regression, not rerun on MySQL.
- Frontend component suite: 11 passed (4 new, 7 existing).
- Frontend production build: passed, 1642 modules.
- Headless Edge UI fixture: passed at 1365x900 and 390x844; screenshots inspected.
  API responses were mocked. Screenshots in `.local-runtime/self-service-desktop.png`
  and `.local-runtime/self-service-mobile.png`.
- Real browser/backend E2E: 1 passed using `playwright.self-service-e2e.config.js`.
  Guarded `voice-demo` backend on 5002, synthetic MySQL on 13307; no mocked API
  responses. Screenshot: `.local-runtime/self-service-real-backend.png`.
- MySQL migration 007 preserved sentinel existing rows; competing verified calls
  booked exactly one appointment. This is not a populated production rollout rehearsal.
- No real calls, paid AI requests, working-database migration, commit or push.
- Temporary demo backend and task-started isolated MySQL were stopped after testing;
  synthetic demo data remains available for a later restart.

## Manual checkpoint

User confirmed a **Twilio trial account**. Verify its actual custom outbound Voice
capability before proposing an upgrade or placing a live call. Do not request secrets
in chat. See [SELF_SERVICE_SETUP.md](SELF_SERVICE_SETUP.md).

User constraint: **no paid plan, upgrade or number purchase**. Rechecked Twilio's
Voice trial reference: custom TwiML supports Say/Gather/action URLs/Hangup, but
ConversationRelay is blocked. Earlier advice that custom TwiML necessarily requires
an upgrade was too broad. Step 15 remains pending account-specific Console checks,
remaining allowance and a public endpoint. Provider submission/signature behavior
under the trial proxy has not been tested; do not disable signature validation.
Source: https://www.twilio.com/docs/usage/trials/try-out-voice#custom-twiml-during-trial

### Step 15 checkpoint — 2026-12-05

- [x] User confirms trial caller number has Voice capability.
- [x] User confirms recipient verification and trial allowance/custom option checks.
- [x] Created Git-ignored `.local-runtime/twilio-trial.env` setup template with
  provided caller number; verified the path is ignored. No credentials read or stored yet.
- [x] User entered Account SID and Auth Token locally (never in chat).
- [x] Read-only account API confirmed an active Trial account on 2026-12-05.
- [x] Public HTTPS endpoint installed and connected through ngrok.
- [x] Inspect standard Calls request compatibility and validate self-signed webhook routing.
- [x] Prepare separate synthetic connection-check launcher with calling forcibly disabled.
- [x] Configure the confirmed recipient on the synthetic test patient, with consent.
- [ ] Confirm India Low Risk geographic permission in Console (API returned 401).
- [ ] Review and authorize the concrete live test in Step 16.

The setup template is not automatically loaded by Spring. Calling stays disabled.
No account upgrade, purchase, external account change or telephone call occurred.

### Credential check result — 2026-12-05

`python scripts/check-twilio-trial.py --online` successfully authenticated using
the ignored local credential file. It performs GET requests only; output/report
exclude credentials and full phone numbers. No call was made.

The supplied caller number was not returned in the account's owned-number query.
This is not proof that a Console-assigned trial sender is invalid. Requested the
Console-generated Custom-call API example with secrets/SID/recipient redacted to
resolve the account-specific submission path before changing the provider code.
Also requested whether the user has a free ngrok account. ngrok is not currently
on PATH, and PUBLIC_BASE_URL remains empty. Calling remains disabled.

### Trial request and tunnel preparation

User supplied a Console example using POST to the standard Calls resource with
To, From, Url and HTTP Basic authentication. That matches the existing Java
provider's request shape. Its Url is still Twilio's speech-recognition template,
not our webhook: custom-URL acceptance and signature routing remain untested.
The example was inspected only, not executed. No recipient numbers or credentials
were copied into tracked documentation.

User does not yet have ngrok; free-account creation is the next manual step.
Added `NGROK_AUTHTOKEN=` to the Git-ignored local setup file. It is separate from
the Twilio Auth Token. Do not paste either token into chat. Microsoft Store CLI
installation was initiated; final install status is recorded below when available.

- [x] ngrok installed successfully through Microsoft Store (winget exit 0),
  with `ngrok.exe` now discoverable on PATH. No tunnel started.
- [x] User creates free ngrok account and saves NGROK_AUTHTOKEN locally.

### HTTPS connection verified — 2026-12-05

This checkpoint supersedes the earlier pending tunnel notes above.

- ngrok connected; PUBLIC_BASE_URL saved in the ignored local configuration.
- Connection-only Spring backend runs on loopback 5003 using synthetic MySQL on
  13307. Running provider is Twilio; running callingEnabled is false.
- All 13 connection checks passed. Only the three exact Twilio POST webhook
  routes are public; other tested paths/methods return edge 404.
- Unsigned requests are rejected on all three routes. Locally signed requests
  pass signature validation and reject the deliberately unknown synthetic call.
- Evidence: `.local-runtime/twilio-connection-report.json`. No telephone calls.
- Step 15 remains partial: configure the consenting test contact and establish
  actual trial sender/custom-URL eligibility. Self-signed checks do not prove
  Twilio delivery or trial-proxy signature behavior.
- Step 16 (one authorized live call) and optional Step 17 remain pending.

### Recipient preparation — 2026-12-05

- User explicitly confirmed ownership of the supplied recipient and consent to save
  it for a later English keypad test. No authorization to place a call was given.
- Saved contact on the isolated synthetic patient through authenticated APIs.
- Test-admin attestation records the user's declaration and previously confirmed
  Console verification; it is not independent OTP or clinical staff verification.
- English, Asia/Kolkata, calling window 09:00–18:00; synthetic location complete.
- Both launcher calling setting and database calling control remain disabled.
- Read-only India geographic-permission API returned HTTP 401. This does not
  establish whether dialing is enabled; Console confirmation is pending.
- Evidence: `.local-runtime/twilio-test-patient-report.json` (redacted).
- Sender/custom-URL acceptance and actual provider signature delivery are Step 16
  live-test outcomes, not claims established by preparatory setup.

### Step 16 preparation — 2026-12-05

- [x] Added optional exact-recipient and self-service-only dispatch restrictions.
- [x] Prepared explicit live-test launcher switch; requires database control off
  and no active jobs. Default launcher remains connection-only.
- [x] Limited prepared configuration to one daily call reservation, one patient
  attempt, one concurrent call, 180 seconds, with no automatic self-service retry.
- [x] Voice workflow suite: 44 passed, zero failures/errors/skips, including new
  recipient/purpose restrictions and contact-change recheck. Evidence:
  `.local-runtime/step16-tests.log`. PowerShell syntax check passed.
- [x] Repeated all 13 signed HTTPS connection checks successfully.
- [x] Confirmed zero active jobs and zero attempts today in isolated database;
  saved usage counter is from the previous day. Calling control is off.
- [ ] Obtain authorization for the specific phone call, start restricted live
  configuration, run and observe test, then restore disabled connection mode.
- [ ] Verify provider acceptance, actual audio, keypad input and terminal outcome.

See [STEP_16_TRIAL_TEST.md](STEP_16_TRIAL_TEST.md) for the concrete test and cleanup.
No call was placed during this preparation. The Voice Settings upgrade screenshot
does not establish destination eligibility; that remains an unverified trial limit.

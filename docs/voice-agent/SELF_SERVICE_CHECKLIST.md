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
- [ ] 13a. Validate actual telephone speech. English verified live (job 31).
  Hindi/Marathi text-to-speech implemented 2026-12-06; live listening test pending.
- [x] 14. Run regression tests, build, MySQL checks and browser UI fixture.
- [x] 14a. Real browser-to-Spring-to-MySQL E2E on guarded mock demo: verified
  call, village visits, exact booking confirmation, saved appointment, end-call consent.
- [x] 15. Manual: eligible Twilio account/number, credentials, HTTPS, permissions.
- [x] 16. Manual: authorize one bounded live test with a consenting recipient.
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
- [x] India dialing permission: established in practice by completed live calls to
  the Indian recipient on 2026-12-05/06 (Console screen itself not inspected).
- [x] User reviewed and explicitly authorized each concrete live test in Step 16.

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
- [x] Obtain authorization for the specific phone call, start restricted live
  configuration, run and observe test, then restore disabled connection mode.
- [x] Verify provider acceptance, actual audio, keypad input and terminal outcome.

See [STEP_16_TRIAL_TEST.md](STEP_16_TRIAL_TEST.md) for the concrete test and cleanup.
No call was placed during this preparation. The Voice Settings upgrade screenshot
does not establish destination eligibility; that remains an unverified trial limit.

### Step 16 authorized attempt — 2026-12-05

- User authorized one bounded test. One request created job 21 / attempt 19.
- Submission at about 12:41 IST ended as DISPATCH_UNKNOWN without a saved provider
  call ID. No automatic retry. Telephone delivery/audio/keypad remain unverified.
- Both the test monitor's cleanup and subsequent restoration disable calling.
- Read-only provider lookup returned only an earlier completed call at 11:53 IST,
  not a matching record for this attempt. This is not definitive proof of rejection.
- Monitor Alerts API returned HTTP 401 / code 20003; this is the diagnostics API
  response, not a proven error code for the call submission.
- Keep the ambiguous job for reconciliation; do not clear counters or retry.
- Reports: `.local-runtime/step16-call-report.json` and
  `.local-runtime/step16-provider-report.json`. The prior verification code must
  not be reused. Step 16 remains incomplete.

### Explicitly authorized second attempt — 2026-12-05

- User requested another attempt. Added numeric-only provider error reporting;
  46 tests passed, no failures/errors/skips (`step16-retry-tests.log`).
- Rechecked provider list: no record matching the first attempt. Closed that old
  local job as cancelled while preserving unknown-delivery evidence; did not
  reset usage counts. It was over six hours beyond its 180-second time limit.
- Temporarily allowed the user-requested test outside normal hours and increased
  the day's allowance to two total attempts. Created job 22 / attempt 20 once.
- At about 18:32 IST the SDK reported HTTP 400 / code 0. No Call SID saved;
  job remains DISPATCH_UNKNOWN. The specific rejection reason is not available.
- Calling control disabled in cleanup; original 09:00–18:00 window restored.
  Restoring default connection-only backend; no third attempt authorized.
- Report: `.local-runtime/step16-call-report-2.json`. No successful telephone
  delivery, speech or keypad test established. Step 16 remains incomplete.

### Explicitly authorized third attempt — 2026-12-05

- User requested exactly one additional retry. Read-only provider records still
  contained no matching prior test call. Preserved the prior HTTP 400 evidence,
  closed its local job, and allowed three total reservations without resetting usage.
- Job 23 / attempt 21 submitted once at about 18:43 IST. Same result:
  `TWILIO_HTTP_400_CODE_0`, no provider SID, `DISPATCH_UNKNOWN`.
- Monitor cleanup disabled calling and restored 09:00–18:00 hours. Restarted
  connection-only configuration. No further retry authorized.
- Evidence: `.local-runtime/step16-call-report-3.json`. Step 16 remains incomplete.

### Explicitly authorized fourth attempt after token update — 2026-12-05

- Saved credentials authenticated successfully; all 13 HTTPS checks passed after
  restart. User explicitly requested one more test before request changes.
- Preserved prior usage/history and allowed one additional reservation (four total).
- Job 24 / attempt 22 submitted once at about 19:06 IST, returning
  `TWILIO_HTTP_400_CODE_0` without a saved provider SID. No automatic retries.
- Cleanup disabled calling and restored 09:00–18:00 hours; restored default
  connection-only launcher. No further call authorized.
- Evidence: `.local-runtime/step16-call-report-4.json`. Token update did not
  resolve submission failure. Step 16 remains incomplete; request diagnosis needed.

### Diagnostic attempt identified trial parameter restriction — 2026-12-05

- User authorized the required diagnostic work after being told one fresh attempt
  was needed. Job 25 / attempt 23 submitted once at about 19:13 IST.
- Captured HTTP 400 / code 0 with redacted SDK message:
  "Invalid or disallowed parameters provided - trial accounts have limited
  parameter access, upgrade your account to unlock full functionality".
- This establishes parameter restrictions, not the exact offending field or a
  requirement to upgrade. Current request adds TimeLimit, Record and
  StatusCallbackEvent beyond the Console example. Compare/minimize the request
  before another test; retain bounded duration if TimeLimit must be omitted.
- No provider SID returned. No automatic retry. Calling disabled and original
  09:00–18:00 window restored; restarted default connection-only configuration.
- Evidence: `.local-runtime/step16-call-report-5.json` and redacted diagnostic
  line in `.local-runtime/step16-diagnostic-backend.log`.
- SDK diagnostic/redaction and voice workflow tests: 49 passed. Step 16 remains
  incomplete; no additional call authorized by this diagnostic attempt.

### Trial request compatibility fix — 2026-12-05

- Added opt-in minimal trial request: exactly To, From, Url with correlation.
  Isolated launcher enables it; default production provider behavior is preserved.
- Removed optional create-call fields in trial mode, including TimeLimit.
  Persisted start times drive an independent one-second hangup scheduler.
  This is a best-effort 180-second deadline, not a guaranteed provider cutoff.
- Trial mode polls provider status through existing reconciliation without
  depending on status callbacks. Signature validation stays enabled.
- Existing workflow/webhook/diagnostic tests: 55 passed. Three new request and
  deadline tests passed after correcting the mock SDK entry point. Evidence:
  `trial-request-fix-tests.log` and `trial-request-format-tests.log`.
- Loaded fix with calling disabled. No new phone call placed. Actual trial
  acceptance and provider hangup support still require an authorized smoke test.

### Minimal request live test — 2026-12-05

- User explicitly authorized one corrected-request call. Job 26 / attempt 24
  received a provider SID: the HTTP 400 submission failure is resolved for this test.
- User confirmed phone rang, then an error/disconnection. Verification was not
  reached. Provider GET reports completed, 19:20:49–19:20:55 IST, six seconds.
- Per-call Notifications API returned no entries. The webhook/audio failure
  cause is not established; do not bypass signatures to force it through.
- No auto retry. Calling control disabled and normal 09:00–18:00 hours restored;
  restarted connection-only backend. The 180-second hangup was not exercised.
- Evidence: `.local-runtime/step16-call-report-6.json` and
  `.local-runtime/step16-provider-job-26.json`. Step 16 remains partial.

### Seventh authorized attempt with webhook diagnostics — 2026-12-05

- User requested one more call. Added fixed-reason webhook rejection logging
  (no request data) and raised that day's allowance to seven without resetting usage.
- Job 27 / attempt 25 dispatched at about 19:58 IST; phone rang and the user heard
  Twilio's "could not reach your TwiML server" message. Verification not reached.
- The only webhook request (from a Twilio address, via the tunnel) was rejected by
  the backend with `MISSING_SIGNATURE`: no X-Twilio-Signature header reached Spring.
  The 403 is what Twilio reports as an unreachable TwiML server.
- Tunnel policy does not rewrite headers; no app filter wraps requests. Why the
  header is absent is not yet established. Next: log header names only (no values)
  on rejection before any further authorized call. Do not disable signature checks.
- Calling disabled, 09:00–18:00 window restored, connection-only backend restarted.
  Evidence: `.local-runtime/step16-call-report-7.json`, `step16-seventh-backend.log`.

### Eighth authorized attempt with request-shape logging — 2026-12-06

- Added names-only logging (User-Agent, header names, form keys) for unsigned
  webhook requests; verified with a local unsigned probe.
- New UTC day: default one-call allowance, inside 09:00–18:00. Job 28 / attempt 26.
- Provider: no-answer, rang 10:59:06–10:59:51 IST, duration 0. No webhook request
  reached the tunnel, so no request-shape evidence was captured.
- Calling disabled; connection-only backend restored. Evidence:
  `.local-runtime/step16-call-report-1.json`, `step16-eighth-backend.log`.

### Ninth attempt: root cause found, trial verifier added — 2026-12-06

- Job 29 / attempt 27, answered. The voice webhook arrived from Twilio
  (`TwilioProxy/1.1`, real AccountSid/CallSid/From/To fields) with NO
  X-Twilio-Signature header; header names show nothing was stripped in transit.
  The backend correctly refused it, so Twilio played "could not reach your TwiML server".
- Fix: `UnsignedTrialWebhookVerifier`, opt-in via `voice.trial-unsigned-webhooks`
  (default false; also requires trial-minimal mode; enabled only by the trial
  launcher). An unsigned request is accepted only if AccountSid matches, the random
  per-call correlation maps to a live attempt whose saved provider SID equals the
  request's CallSid, and an authenticated REST lookup confirms that call is live on
  our account from our number to the attempt's recipient. Signed requests are
  still validated as before. Normal deployments are unchanged.
- Tests: 70 voice tests passed, including 12 new verifier tests
  (`.local-runtime/unsigned-verifier-tests.log`). Not yet proven on a live call.
- Calling disabled; connection-only backend restored with the new code.

### Tenth attempt: unsigned verifier works on a live call — 2026-12-06

- Job 30 / attempt 28. Initial voice webhook accepted after provider REST lookup;
  backend returned the verification Gather TwiML (393 bytes). First live success
  past the webhook.
- Provider: completed, 11:11:01–11:11:25 IST (24 s). No gather request reached the
  tunnel (Gather uses actionOnEmptyResult=true, so one was expected unless the call
  ended first). Recipient's account of what was heard is pending.
- Calling disabled; connection-only backend restored.
- Recipient reported: heard the code prompt, entered the code, then heard
  "could not reach your TwiML server". The gather request never reached the tunnel,
  while a probe to the same gather path through the tunnel reaches the backend.
- Likely cause: the Gather `action` was a relative path; on a trial call Twilio
  wraps our TwiML in its trial preamble and can resolve relative URLs against its
  own document. Fix: Gather actions now use the absolute PUBLIC_BASE_URL in both
  self-service and reminder flows. 70 voice tests passed
  (`.local-runtime/absolute-action-tests.log`). Not yet proven live.

### Eleventh attempt: first full live call succeeded — 2026-12-06

- Job 31 / attempt 29 with absolute Gather actions and the unsigned trial verifier.
- Live path verified on a real phone: trial preamble, code prompt, six-digit
  verification, main menu, upcoming appointments (4), main menu (0), village
  visits (3), end (9). Seven webhooks, each accepted after provider lookup.
- Job SUCCEEDED, outcome SELF_SERVICE_ENDED. Provider: completed, 105 s
  (11:17:26–11:19:11 IST). Reconciliation closed the attempt (transport COMPLETED)
  without status callbacks. 180-second hangup not exercised (call ended earlier).
- Not exercised live: history, booking, callback, wrong-code lockout.
- Calling disabled; connection-only backend restored.
  Evidence: `.local-runtime/step16-call-report-4.json`, `step16-eleventh-backend.log`.

## Status: Steps 15 and 16 COMPLETE — 2026-12-06

Marked complete at the user's direction, based on job 31 / attempt 29.

- **Step 15 (trial setup): complete.** All checkpoint items satisfied; India dialing
  shown by completed calls.
- **Step 16 (bounded live trial call): complete.** Real-phone smoke test passed:
  trial call creation with the minimal request, code prompt, verification, menu,
  options 4/0/3/9, clean end, job SUCCEEDED, attempt closed via status polling,
  calling disabled afterward.

Known limitations carried forward (not blockers for Steps 15/16):

- Trial webhooks arrive without X-Twilio-Signature. Trial mode uses
  `UnsignedTrialWebhookVerifier` (REST lookup of the live call). Production with a
  normal account must keep `voice.trial-unsigned-webhooks=false` and signatures.
- The application-side 180-second hangup was not exercised live (call ended at 105 s).
- History (1), booking (2), callback (5) and wrong-code lockout are verified in mock
  mode only; each live run needs separate authorization.
- Earlier entries above that say "Step 16 remains incomplete/partial" are historical.

## Step 13a: Hindi and Marathi self-service speech — 2026-12-06

- Added `SelfServicePhrases`: every fixed self-service phrase in English, Hindi and
  Marathi (30 phrases each; placeholder sets checked identical by test).
- Hindi/Marathi calls use Twilio text-to-speech:
  `<Say voice="Google.hi-IN-Standard-A" language="hi-IN">` and
  `<Say voice="Google.mr-IN-Standard-A" language="mr-IN">`. Voices are configurable
  (`voice.self-service-voice-hi`, `voice.self-service-voice-mr`). English markup is
  unchanged from the live-verified version.
- Dates use spoken month names in Hindi/Marathi (Java CLDR), times as H:mm "India
  time" localized; appointment status localized. English keeps ISO dates.
- Not translated by design: doctor, specialization and place names, and the doctor's
  recorded diagnosis/treatment text. These are read exactly as stored (announced as
  "written by the doctor"); no machine translation of clinical content.
- Request no longer rejects Hindi/Marathi. The worker lets self-service calls in
  en/hi/mr dispatch without approved audio files (other call purposes still require
  approved audio for hi/mr). A call ends if the saved language changes mid-call.
- Identity/attempt-binding checks now run before availability checks, so a
  mismatched attempt is always denied rather than answered.
- Portal Call Me panel accepts English, Hindi or Marathi.
- Tests: full backend 166 run, 0 failures, 1 expected MySQL-only skip
  (`.local-runtime/step13a-full-regression.log`); new `SelfServicePhrasesTest` (6)
  and 3 integration tests (Hindi TwiML voice, Marathi village visit, language
  change). Frontend 11 tests and production build passed.
- Not yet verified: how Hindi/Marathi actually sound on a phone, whether the
  trial account accepts the Google voices, and how English names/clinical text
  sound in a Hindi/Marathi voice. Needs a native-speaker listening test.

## Main application: consent-based Call Me — 2026-12-06

At the user's direction, patient-requested calls in the main application now work
from consent alone, at any time:

- `voice.self-service-consent-only` (default true): Call Me no longer needs staff
  contact verification. Rationale: every self-service call asks for the one-time code
  shown in the patient's signed-in portal before any information is read, so a wrong
  number hears nothing protected. Automatic reminders/follow-ups (no code gate) still
  require STAFF_ATTESTED verification.
- `voice.self-service-any-time` (default true): a patient's request is not held to the
  saved calling window; reminders still respect it.
- Changing the phone number still clears consent, so a new number needs fresh consent.
- `VoiceControlInitializer` seeds the disabled calling-control row when absent
  (databases created by Hibernate lacked migration 003's seed). An administrator
  still switches calling on.
- Main-app local profile (git-ignored) imports `.local-runtime/twilio-trial.env`
  and enables Twilio with the trial-only settings. Tunnel script gained `--port`
  (5001 main app, 5003 isolated test); tunnel now forwards to 5001, webhook paths only.
- Patient panel enables Call Me once phone, language and consent are saved.
- Tests: 168 run, 0 failures, 1 expected MySQL-only skip
  (`.local-runtime/consent-only-regression.log`), including 2 new tests.
- Trial account limit: Twilio trial can only call numbers verified in the Twilio Console.

## Call agent upgrade — 2026-12-06

Speech recognition ("speak instead of keypad") was left out on purpose; the keypad is still the only way to answer.

- **Call language actually used.** The Call Agent panel has a language picker (English / हिन्दी / मराठी). It starts on the site language. The choice is sent with the request (`POST /api/voice/self-service {language}`), checked (`en|hi|mr`), and saved as the patient's call language before the job is queued. Before this, calls always used the saved preference, which was `en`.
- **Voice.** Neural voices are configurable through `voice.self-service-voice-{en,hi,mr}`:
  - English: `Polly.Kajal-Neural`, en-IN.
  - Hindi: `Polly.Kajal-Neural`, hi-IN.
  - Marathi: `Google.mr-IN-Wavenet-A`, mr-IN.
- **Prompts.**
  - SSML pauses of 350 ms separate the options.
  - The menu prompts are shorter ("For your medical history, press 1.").
  - After the code is accepted, the call greets the patient by first name. The name is never spoken before the code is verified.
  - If a key isn't recognised, the call says so and repeats the menu.
  - Lists start with a heading.
  - Dates are read as "4 February 2027".
- **Portal panel.**
  - A live status stepper: Requested → Ringing → Connected → Verified → Ended.
  - The code is shown in large digits with an expiry countdown.
  - A step-by-step guide, including "press any key" for the trial message.
  - A keypad menu cheat-sheet.
  - The patient's last 5 self-service calls, with language, duration and outcome.
  - Panel text in en/hi/mr.
- **Admin call dashboard** (`GET /api/voice/dashboard`, admin only; covers the last 30 days):
  - KPI tiles: calls today and this week, connect rate, average duration, failed or not reached, bookings, open callbacks.
  - A 7-day bar chart of calls per day.
  - Call results by category, with labels and icons as well as colour, plus counts by language.
  - Callbacks to action, each with a resolve note.
  - Recent failures with their error codes.
  - A table of the 25 most recent calls. Only the last 4 digits of each phone number are shown.
- Tests:
  - Backend: 171 run, 0 failures, 1 expected skip.
  - Frontend: 15 vitest tests pass, including 4 new ones. `npm run build` succeeds.
- [ ] Live check that the trial account accepts the neural voices and SSML breaks. If a voice is rejected, set the property to a standard voice, for example `Polly.Aditi`.
- [ ] Hindi and Marathi listening test with a native speaker.

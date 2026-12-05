# Implementation checkpoint — 2026-12-01

## Resume here

For the patient-requested Call Me extension added on 2026-12-04, first read
[SELF_SERVICE_CHECKLIST.md](SELF_SERVICE_CHECKLIST.md) and
[SELF_SERVICE_SETUP.md](SELF_SERVICE_SETUP.md). The results below are historical
for the reminder/conversation module; the extension checklist contains newer evidence.

Read this file, IMPLEMENTATION_SPEC.md, TEST_REPORT.md, TRACEABILITY.md and README.md in this directory. Preserve pre-existing user changes recorded in BASELINE_GIT_STATUS.txt. Do not reset the repository, commit/push, test on the working database, or place real calls.

## Current state

Structured calling and the restricted conversational implementation are present and locally tested. Synthetic API/WebSocket workflows, authenticated proposal confirmation, tests and builds passed. Live telephony, paid Gemini, acoustic language evaluation and browser visual/E2E verification are NOT verified. Gate C's actual browser check remains blocked; do not label every acceptance gate complete.

## Implemented

- Durable tasks/jobs in domain transactions; consent, verification provenance, suppression, timezone windows, budgets, leases/fencing, retries, uncertain dispatch and reconciliation.
- Mock/Twilio providers, signed webhooks, structured outcomes, callback assignment/resolution, scoped metrics/export and operational UI.
- Existing appointment/follow-up/leave service integration and editable doctor-approved drafts.
- One-use hashed conversation tokens, SID binding, expiration, turn fencing, seven strict tools and server-derived identity.
- Exact expiring proposals and authenticated patient confirmation using existing AppointmentService locks/rules.
- FastAPI ConversationRelay, bounded async Gemini intent selection, deterministic result speech, mock fixtures, interruption/disconnect handling and urgent-concern routing examples.
- English conversation; Hindi/Marathi structured approved-audio fallback and draft scripts. No audio files supplied.
- Patient preferences/proposals, staff callbacks, admin verification/suppression controls, localized main copy.
- Configurable retention cleanup; migrations 003/004; synthetic bootstrap, setup/environment examples, evaluation worksheet and traceability.

## Latest verified evidence

- Backend: 117 tests, 116 passed, 1 expected MySQL-only skip, no failures/errors. .local-runtime/voice-final-regression.log.
- Isolated MySQL: 41 passed, no failures/errors/skips, including migrations, concurrent claims, rollback, proposal conflicts and retention FK ordering. .local-runtime/voice-mysql-complete.log.
- Frontend: 16 utility tests and 7 React tests passed; production build passed.
- Python: 11 tests passed; compileall passed. Zero paid model requests.
- Structured HTTP demo: attempt 8, scheduler/callback deduplication/doctor resolution/opt-out passed.
- Simulated relay to FastAPI to real Spring/MySQL: proposal attempt 6 and callback attempt 7 passed. Speech did not mutate appointment; doctor confirmation rejected; patient JWT confirmation committed; closed-session replay rejected.
- Vite 6.4.6, Vitest 5.1.2, React plugin 4.7.x; Node 22.12+ required. Compatible updates leave 2 moderate existing Router advisories, zero high/critical.
- Twilio Java 12.0.0 and Python 9.13.0; installed google-genai inspected as 2.25.0. Live model availability untested.

## Remaining checks and limitations

1. Browser visual/E2E is blocked: browser host unavailable and native automation could not determine Chrome URL. Component/API checks are not a substitute claim.
2. Live setup requires eligible account/caller/destination, public HTTPS/WSS, signature agreement, staff-verified consenting contact, spending controls and separate explicit live-test authorization.
3. Supply reviewed Hindi/Marathi audio. Conversation currently uses English; localized structured prompts are static and do not read dynamic appointment details. No acoustic results.
4. Configure and evaluate a real available Gemini model. Deterministic mock success does not measure LLM intent accuracy.
5. Rehearse migrations against a backed-up populated database before operator deployment; only isolated sentinel-schema migrations were run.
6. Local scope limits: status enums remain English; repeated approvals deduplicate tasks/jobs but can repeat legacy in-app notifications; large-volume metrics/retention need further aggregation/pagination; cost/latency are NOT_MEASURED.
7. Existing moderate React Router advisories require a separate major-upgrade assessment.

## Services and data

Task-owned backend (5002), frontend (5176) and MySQL (13307) were stopped after verification. No real calls or working-database migrations occurred. No commit/push.
Synthetic data remains in .local-runtime/voice-mysql. Use scripts/start-voice-demo-db.ps1, then the voice-demo Spring profile and optional React server as documented. Never use temporary demo credentials elsewhere.
Run scripts/verify-voice-demo.ps1 and scripts/verify-conversation-demo.py [--proposal] only against the isolated demo. Repeated runs consume bounded daily reservations.

## Next concrete step

Complete the blocked browser check when access is available, then prepare live configuration/audio/model evaluation. Obtain authorization for a concrete live test only after external prerequisites are ready. Do not repeat passed tests without changes.

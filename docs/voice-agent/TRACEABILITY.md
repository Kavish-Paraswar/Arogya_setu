# Requirements and evidence

Paths below are relative to the repository. Backend voice classes are under `backend-springboot/src/main/java/com/arogya/rural/voice/`; feature tests are under the matching test package. This matrix reports implementation and verification separately.

| ID | Implementation / schema / API | Evidence | Limits |
| --- | --- | --- | --- |
| CONSENT | VoicePreferenceService, VoicePreference, suppression; migration 003; preferences/verify/review APIs | Workflow tests: opt-in, phone change, verification provenance, wrong-person and opt-out | Staff attestation is not automated ownership verification |
| IDENTITY | VoiceAccess, JWT portal; session hashes/SID/assurance, migration 004 | Role/ownership tests, unsigned gateway test, replay and expiry tests | Shared-phone acknowledgement is low assurance |
| SCHEDULER | VoiceWorkflow durable jobs; VoiceDispatchService, Worker, CancellationService, ReconciliationService | MySQL worker concurrency, rollback, fencing, expiry/uncertainty tests | No-SID provider timeout needs manual reconciliation; no live outage trial |
| FOLLOWUP | FollowUpAiService + VoiceWorkflow; approved task, due date, source record/visit links, approval key | Persistence, deduplication, callback and source-access tests; HTTP demo | Identical task/job approval deduplicates; existing in-app notification can still repeat on repeated submissions |
| APPOINTMENT | Existing AppointmentService/DoctorLeaveService integration; stale reminders cancelled | Booking/cancellation test, proposal confirmation and occupied/changed-slot tests | Working database unchanged; no populated backup migration rehearsal |
| PROVIDER | MockVoiceCallProvider, TwilioVoiceCallProvider, VoicePrompts | Synthetic HTTP scheduler demo, SDK compiled, bounded provider requests inspected | No real calls; Hindi/Marathi audio assets not supplied; live speech unverified |
| WEBHOOK | TwilioWebhookController, VoiceInteractionService, VoiceTurn | Signature tampering/account/duplicate-form tests, monotonic outcomes and replay guards | No live reverse-proxy signature round trip |
| AGENT | VoiceConversationService/AgentController; FastAPI calling_agent router/service; seven strict tools | Session/token/turn tests; Python schema, mock injection, interruption/timeout/disconnect tests; simulated relay -> real Spring/MySQL demo | English conversation only; no paid Gemini or acoustic test; deterministic mock is not proof of LLM intent quality |
| CONFIRMATION | VoiceProposal, patient-only exact portal confirmation using existing appointment locks | Authenticated confirmation, role rejection, expiry, changed location and taken slot | Proposal expires/abandons with session; staff callback is alternative |
| UI | CommunicationPage, VoiceOperations, localized copy, sidebar route, edited follow-up approval | Node utility tests, React preference/error/callback/proposal tests, production build | Native/browser visual verification blocked; status enum labels remain English |
| ANALYTICS | Scoped overview and CSV metrics separate mock/Twilio, language, duration and outcomes | Export/overview use existing scope; evaluation-template.json is intentionally blank | Costs and latency NOT_MEASURED; no no-show/clinical impact claims |
| RETENTION | VoiceRetentionService; three configurable horizons | Expired proposal/session deletion order test, no raw token in cache | Current consent/suppression/structured evidence retained; provider/backups separately managed |
| DOCS | README, environment examples, evaluation template, status, test report, demo scripts | Commands and actual results recorded | Live setup is a procedure, not evidence of execution |

## Gates

- A: baseline and repository map recorded.
- B: durable mock workflow and additive migration tests passed on isolated MySQL.
- C: backend structured workflow and React component/API demo passed. Actual browser E2E/visual gate remains blocked by tool availability; do not mark it passed.
- D: session/tools/proposal authorization and simulated conversation callback pipeline passed. Live Gemini/provider and live language verification remain separate.
- E: operational UI, aggregate export, documentation and blank evaluation worksheet implemented; full localized speech remains externally dependent.
- F: regression/build/migration evidence is in TEST_REPORT; inspect listed limitations before deployment. This is not a production-readiness or compliance certification.

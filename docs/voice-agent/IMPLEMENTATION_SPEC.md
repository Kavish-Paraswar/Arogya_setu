# AROGYA RURAL — MULTILINGUAL HEALTHCARE CALLING AND FOLLOW-UP SYSTEM

## 1. ROLE AND OBJECTIVE

Act as a Senior Full Stack Developer and Software Architect with expertise in Spring Boot, React, FastAPI, relational databases, conversational AI, telephony integrations, and automated testing.

Implement a reliable multilingual appointment reminder and follow-up calling system inside my existing BTech major project, Arogya Rural.

This is an implementation task. Inspect the existing repository, make integrated changes, run appropriate checks, fix introduced failures, and document actual results.

Deliver maintainable software appropriate for a BTech project with production-oriented engineering practices. Do not claim production readiness or regulatory compliance without supporting evidence.

Do not stop at architecture suggestions, pseudocode, scaffolding, disconnected demonstrations, or an implementation plan.

## 2. PROJECT CONTEXT

Repository:

C:\Users\swara\Downloads\Arogya_setu\Arogya_setu

Use the actual workspace root if already operating inside this repository.

Existing stack:
- React, Vite, Tailwind CSS.
- Java, Spring Boot, Spring Security, JWT, Spring Data JPA.
- MySQL.
- Python, FastAPI, Gemini.
- faster-whisper for uploaded-audio transcription.
- Existing English, Hindi, and Marathi localization.

Existing functionality includes:
- Patient, doctor, and admin roles.
- Doctor registration and verification.
- Village-based doctor availability.
- Appointment booking, rescheduling, and cancellation.
- Doctor leave management.
- Medical records, prescriptions, and receipts.
- Notifications.
- AI symptom triage.
- Clinical note drafting.
- Prescription OCR.
- Medical-record RAG.
- Doctor-reviewed follow-up recommendations.

Known integration points to inspect:

Backend:
- FollowUpAiService.java
- AppointmentService.java
- NotificationService.java
- DoctorLeaveService.java
- Patient.java
- Appointment.java
- Notification.java
- SecurityConfig.java

Frontend:
- frontend/src/state/LocaleContext.jsx
- frontend/src/components/AiFollowUpAssistant.jsx

AI service:
- ai-service/app/services/voice_transcription_service.py
- ai-service/app/main.py

These names are starting points, not guarantees about the current repository.

The existing follow-up feature is believed to create an immediate notification containing a follow-up date. Confirm its current behavior.

The uploaded-audio transcription service is not a live telephone conversation service.

Inspect current code and schema definitions rather than treating older review documents as current findings.

## 3. PRODUCT GOAL

Enable rural patients to receive reminders and request assistance using an ordinary telephone without needing to open the website.

Support these workflows:

A. Appointment reminder:
Appointment booked
→ Durable reminder scheduled
→ Eligible call dispatched
→ Patient responds
→ Structured outcome stored
→ Patient and doctor interfaces updated.

B. Doctor-approved follow-up:
Consultation completed
→ Existing AI extracts explicit follow-up instructions
→ Doctor reviews date and message
→ Persistent follow-up task saved
→ Eligible reminder scheduled
→ Patient acknowledges or requests assistance
→ Doctor sees the result.

C. Doctor leave or village schedule change:
Existing schedule-change workflow executes
→ Obsolete reminders cancelled
→ Eligible change-notification jobs created
→ Patients receive appropriate notifications
→ Rescheduling or callback requests enter an authorized queue.

D. Conversational assistance:
Patient speaks
→ ConversationRelay handles configured speech interaction
→ FastAPI manages the conversation
→ Gemini proposes an allowed action
→ Spring Boot validates authorization and business rules
→ Actual backend result determines the response.

The agent coordinates appointments and communication. It must not autonomously diagnose, prescribe, change medication, or make treatment decisions.

## 4. DELIVERY SCOPE

Deliver two independently verifiable milestones.

MILESTONE 1 — Reliable structured calling:
- Persistent communication preferences.
- Consent and contact-verification handling.
- Persistent doctor-approved follow-up tasks.
- Durable scheduling.
- Mock provider.
- Twilio Programmable Voice integration.
- Structured speech/keypad interaction.
- Secure webhooks.
- Appointment and doctor-leave integration.
- Callback queue.
- Minimum usable patient, doctor, and admin interfaces.
- Tests and setup documentation.

MILESTONE 2 — Conversational assistance:
- ConversationRelay integration.
- FastAPI WebSocket handling.
- Gemini conversation orchestration.
- Restricted backend tools.
- Explicit, authenticated rescheduling confirmation.
- Failure recovery.
- Expanded analytics.
- Academic evaluation materials.

Complete and locally verify Milestone 1 before starting Milestone 2.

Continue into Milestone 2 when prerequisites are satisfied. Do not request additional approval solely because a milestone was reached.

The following are deferred:
- Cancelled-slot waitlist.
- Caregiver accounts and authorization.
- Offline medical-record access.
- Broad application redesign.
- New staff role.
- Autonomous medical advice.

Document deferred features as future work. Do not implement them without a separate request.

## 5. ENGINEERING RULES

1. Read applicable AGENTS.md instructions.
2. Inspect git status and preserve unrelated user changes.
3. Reuse the existing architecture, services, authorization, and UI patterns.
4. Do not rewrite the application.
5. Keep Spring Boot authoritative for domain data and mutations.
6. FastAPI and Gemini must not directly access MySQL.
7. Do not expose credentials to React.
8. Do not commit secrets, patient data, or private configuration.
9. Do not make paid calls, purchase numbers, or contact real people without explicit authorization.
10. Do not run destructive migrations or integration tests against the working application database.
11. Do not weaken authentication to simplify integration.
12. Do not use a broad admin JWT as an AI service credential.
13. Do not treat model output as authorization or proof of confirmation.
14. Avoid unnecessary infrastructure such as Redis, Kafka, Kubernetes, or another microservice.
15. Do not add nonfunctional controls.
16. Clearly separate mock and live modes.
17. Do not silently substitute English speech for Hindi or Marathi.
18. Do not fabricate test results or provider compatibility.
19. Do not claim live verification from simulation.
20. Do not automatically commit or push changes.
21. Verify evolving provider APIs and SDK behavior using current official documentation.
22. Keep progress updates concise and continue through authorized work.

Make routine engineering decisions autonomously.

Missing credentials must not block locally verifiable implementation. Build a complete mock workflow and identify external verification separately.

## 6. REPOSITORY AUDIT AND BASELINE

Inspect:
- Authentication and role boundaries.
- Patient ownership checks.
- Doctor access to patient information.
- Appointment transitions and uniqueness constraints.
- Booking, cancellation, rescheduling, and leave logic.
- Existing transaction boundaries.
- Follow-up and notification creation.
- Phone storage and validation.
- Localization.
- Timezones.
- Gemini integration.
- AI service security.
- Migration strategy.
- Deployment configuration.
- Test conventions.

Run appropriate existing baseline checks where possible.

Record pre-existing failures separately from failures introduced by this feature.

Create a concise implementation map:
- Existing components to extend.
- New entities and migrations.
- New routes.
- Security boundaries.
- Dependencies.
- Testing strategy.
- Material risks.

Then proceed into implementation.

## 7. IMPLEMENTATION TRACKING

Maintain concise progress documentation under docs/voice-agent/ or the existing documentation structure.

Suggested documents:
- IMPLEMENTATION_STATUS.md
- ARCHITECTURE.md
- TEST_REPORT.md
- PROVIDER_VERIFICATION.md
- REQUIREMENTS_TRACEABILITY.md

Consolidate overlapping documents where practical.

Track:
- Current milestone.
- Completed work.
- Changed files.
- Pending requirements.
- Tests and actual results.
- External dependencies.
- Known defects.
- Blockers.
- Next executable task.

Use clear verification states:
- NOT_STARTED
- IN_PROGRESS
- IMPLEMENTED
- LOCALLY_VERIFIED
- LIVE_VERIFIED
- BLOCKED

Implementation is not equivalent to verification.

After context compaction, inspect progress and current changes before continuing. Do not restart completed work unnecessarily.

## 8. ARCHITECTURE

React:
- Communication preferences.
- Follow-up and call history.
- Attendance responses.
- Callback management.
- Administrative monitoring.

Spring Boot:
- Authentication and authorization.
- Consent and contact verification.
- Follow-up persistence.
- Scheduling and job claiming.
- Provider dispatch.
- Webhooks.
- Call outcomes.
- Conversation authorization.
- Restricted tool execution.
- Appointment mutations.
- Audit and analytics.

FastAPI:
- ConversationRelay WebSocket handling.
- Conversational turns.
- Gemini integration.
- Strict tool schemas.
- Model timeouts and interruptions.
- Authorized calls to Spring Boot.
- Deterministic fallback.

MySQL:
- Preferences and consent evidence.
- Follow-up tasks.
- Call jobs and attempts.
- Callback requests.
- Conversation sessions and proposals where required.
- Deduplication and audit records.

Twilio:
- Telephone connectivity.
- Provider call lifecycle.
- Structured TwiML/Gather interaction.
- ConversationRelay speech interaction.

Gemini:
- Intent interpretation.
- Conversational responses.
- Selection from a restricted tool allowlist.

Structured calling and conversational calling are alternative interaction modes sharing the same scheduling and outcome infrastructure. Do not route every structured call through ConversationRelay.

## 9. IMPLEMENTATION ORDER

Implement schema changes alongside the functionality that needs them.

Implement webhook security before exposing live webhook functionality.

Deliver minimal frontend screens alongside each end-to-end workflow. Do not defer all UI work until the end.

Recommended order:
1. Repository audit and baseline.
2. Communication preferences and consent.
3. Follow-up persistence and migrations.
4. Durable scheduling.
5. Mock provider and minimum UI.
6. Secure Twilio integration.
7. Structured interaction.
8. Appointment and leave integration.
9. Milestone 1 verification.
10. Conversational mode.
11. Expanded analytics and evaluation.
12. Final verification and documentation.

An early acceptance gate must not depend on a component intentionally scheduled for later. Bring the dependency forward or explicitly defer its UI acceptance while verifying the underlying API.

## 10. COMMUNICATION PREFERENCES

Persist:
- Patient association.
- Normalized E.164 phone number.
- Verification status.
- Verification method and provenance.
- Verification timestamp.
- Preferred communication language: en, hi, mr.
- Timezone, default Asia/Kolkata.
- Calling-window start and end.
- Explicit automated-call consent.
- Consent timestamp, source, and policy version.
- Opt-out timestamp.
- Created/updated timestamps.
- Optimistic version where useful.

Requirements:
- Existing patients must not be automatically opted in.
- A stored number is not a verified number.
- Changing the number invalidates its verification.
- Changing the number requires fresh consent for the new contact.
- Re-enabling calls requires affirmative consent.
- Calling language must be backend-persisted and separate from UI language.
- Patients may update only their own preferences.
- Staff access must follow the existing role model.
- Avoid exposing full phone numbers unnecessarily.

Do not implement voice OTP verification for India.

If external verification is unavailable:
- Support an audited authorized staff-verification workflow, or
- A clearly labeled development-only simulation.

Never label simulated verification as genuine.

Use a maintained phone-number parsing library where compatible. Validate timezone identifiers and calling windows. Define behavior for overnight windows and invalid or empty windows.

Frontend:
- Phone input.
- Verification status.
- Language.
- Timezone and calling window.
- Explicit consent.
- Opt-out.
- Loading, validation, success, and error states.

## 11. EXISTING ROLE MODEL

The current roles are patient, doctor, and admin.

“Staff” in this specification means an appropriately authorized doctor or admin.

Do not create a new STAFF role.

Use existing User relationships for callback ownership where suitable.

Doctors may access callbacks and communication details only for patients within their authorized scope.

Callback assignment must not grant otherwise unauthorized medical-record access.

Use existing administrative policies for admin operations.

## 12. IDENTITY AND ACTION AUTHORIZATION

Distinguish:
- Verified ownership of a contact number.
- Identity of the person answering.
- Authorization for a specific action.

Define and enforce an action/assurance matrix.

Unverified answering party:
- Generic introduction.
- Wrong-person response.
- Call termination.
- Number-level suppression request.
- No patient-specific disclosure.
- No appointment mutation.

Recognized recipient under documented low-assurance policy:
- Minimal approved reminder information.
- Low-risk attendance acknowledgement.
- Callback request.
- Rescheduling request without committing a change.

Authenticated patient or explicitly approved stronger assurance:
- Confirmation of an exact rescheduling proposal.
- Consequential changes allowed by existing business rules.

Default rescheduling confirmation:
- Authenticated in-app approval of the exact proposal, or
- Authorized staff resolution.

If implementing telephone-only stronger verification, design and test it explicitly. Do not treat answering the phone, saying “yes,” or knowing a name/date of birth as strong authentication.

Gemini must not choose or elevate identity assurance.

Telephone-only users must still be able to request help. If stronger authentication is unavailable, create a staff request and explain that the change is pending.

## 13. SHARED PHONES AND WRONG-PERSON RESPONSES

Do not assume phone numbers uniquely identify patients.

Shared household numbers may exist.

A wrong-person response must:
- Stop disclosure.
- Record the outcome.
- Suppress automatic retries to the questionable contact.
- Require an authorized correction or review before re-enabling calls.

Do not reveal whether another patient uses the number.

Allow the answering party to request that calls to the number stop without receiving patient information.

Record number-level suppression separately from authenticated changes to a patient’s preferences.

Re-enabling suppressed contacts requires an audited authorized workflow.

## 14. DATABASE DESIGN

Adapt these entities to existing conventions. Reuse equivalent structures instead of creating redundant tables.

CommunicationPreference:
- patient_id
- normalized_phone
- verification_method
- verification_provenance
- phone_verified_at
- preferred_language
- timezone
- calling_window_start
- calling_window_end
- automated_call_consent
- consent_recorded_at
- consent_source
- consent_version
- opted_out_at
- created_at
- updated_at
- version

FollowUpTask:
- patient_id
- doctor_id
- source_medical_record_id where applicable
- source_appointment_id where applicable
- due_at
- approved_message
- status
- created_by
- created_at
- updated_at
- version

CallJob:
- patient_id
- related_appointment_id or follow_up_task_id
- purpose
- execution_mode
- scheduled_at
- expires_at where appropriate
- state
- attempt_count
- max_attempts
- next_attempt_at
- deduplication_key
- reminder_generation or equivalent
- lease_owner
- lease_token or fencing/version field
- lease_expires_at
- cancellation_reason
- created_at
- updated_at

CallAttempt:
- call_job_id
- provider
- execution_mode
- provider_call_sid
- attempt_number
- dispatch_correlation_id
- provider_delivery_status
- business_outcome
- started_at
- answered_at
- ended_at
- duration_seconds
- error_code
- sanitized_error_message
- created_at
- updated_at

StaffCallbackRequest:
- patient_id
- related_call_attempt_id
- assigned_user_id where appropriate
- reason
- status
- requested_at
- resolved_at
- resolution_note
- version

Additional structures only where justified:
- Transactional outbox.
- Consent events.
- Number suppression.
- Attendance responses.
- Callback history.
- Conversation sessions.
- Rescheduling proposals.
- Webhook deduplication.
- Usage reservations.
- Audit events.

Keep attendance acknowledgement separate from appointment completion.

Keep follow-up acknowledgement separate from clinical follow-up completion.

## 15. STATE MACHINES

Define legal transitions in code and tests.

Illustrative job states:
- PENDING
- CLAIMED
- DISPATCHING
- IN_PROGRESS
- RETRY_SCHEDULED
- DISPATCH_UNKNOWN
- SUCCEEDED
- EXHAUSTED
- CANCELLED
- SKIPPED
- EXPIRED

Illustrative transport statuses:
- CREATED
- QUEUED
- RINGING
- ANSWERED
- COMPLETED
- BUSY
- NO_ANSWER
- FAILED
- CANCELLED
- UNKNOWN

Illustrative outcomes:
- NO_RESPONSE
- ATTENDANCE_CONFIRMED
- RESCHEDULE_REQUESTED
- RESCHEDULE_CONFIRMED
- FOLLOW_UP_ACKNOWLEDGED
- CALLBACK_REQUESTED
- WRONG_PERSON
- OPTED_OUT
- AMBIGUOUS_RESPONSE
- VOICEMAIL
- NOT_DISCLOSED

Follow-up states may include:
- SCHEDULED
- CONTACTED
- CALLBACK_REQUESTED
- COMPLETED
- CANCELLED

Define exactly what SUCCEEDED and CONTACTED mean.

A completed telephone call does not prove that a human answered, information was understood, or attendance was confirmed.

Do not infer voicemail or human identity from transport completion alone.

## 16. MIGRATIONS AND DATA SAFETY

Inspect the current schema-management strategy.

Use explicit version-controlled migrations for new schema changes.

Support:
- Fresh databases.
- Existing installations.
- Appropriate indexes.
- Foreign keys.
- Deduplication constraints.
- Existing appointment uniqueness protections.

If introducing Flyway or another migration tool:
- Design existing-schema baselining deliberately.
- Do not blindly enable baseline-on-migrate.
- Test upgrades using an isolated representative database.

Do not automatically migrate the user’s populated working database merely to run tests.

If startup applies migrations automatically, ensure test/demo commands use an isolated database.

Do not print patient records or secrets during inspection.

Document backup and upgrade steps.

Prefer UTC instants for operational timestamps and explicit timezone conversion for calling windows and display.

Preserve the existing appointment date/time model unless a justified compatible migration is required.

## 17. DURABLE SCHEDULING

Use a database-backed scheduler and worker in Spring Boot.

Support purposes:
- APPOINTMENT_REMINDER
- FOLLOW_UP_REMINDER
- DOCTOR_LEAVE_NOTIFICATION
- VILLAGE_SCHEDULE_CHANGE

Configurable controls:
- Reminder offsets.
- Follow-up calling time.
- Polling interval.
- Retry intervals.
- Maximum attempts.
- Maximum duration.
- Daily limits.
- Global concurrency.
- Per-patient frequency.
- Lease duration.
- Calling windows.
- Kill switch.

Inject a Clock or equivalent for tests.

Persist business changes and communication events transactionally using an outbox or equivalent durable design.

Do not rely only on an in-memory post-commit listener for critical job generation.

Use short transactions for claiming and state updates.

Never hold a database transaction open during a Twilio network request.

Implement:
- Atomic claims.
- Multi-worker compatibility.
- Lease recovery.
- Fencing/version checks.
- Deduplication.
- Restart recovery.
- Cancellation propagation.
- Atomic usage reservations.
- Bounded retries.

A worker with an expired lease must not continue dispatching or updating a reclaimed job.

## 18. DISPATCH ELIGIBILITY

Immediately before dispatch, recheck:
- Global enablement.
- Execution mode.
- Consent.
- Contact verification provenance.
- Number suppression.
- Current phone and preferences.
- Calling window.
- Limits and concurrency.
- Appointment status and reminder generation.
- Follow-up validity.
- Job cancellation or expiration.

Changing provider configuration must not convert queued mock jobs into real calls.

If eligibility fails, apply an explicit reschedule, skip, expire, or cancel policy.

Do not indefinitely defer jobs that have lost their purpose.

Never send an “upcoming appointment” reminder after the appointment begins.

If no permitted calling window remains, expire or skip the reminder with a reason.

Define configurable follow-up lateness tolerance.

Retries must consider business outcome:
- No retry after acknowledgement.
- No retry after opt-out.
- No automatic wrong-person retry.
- No blind retry for uncertain dispatch.
- Bounded policy for silence and voicemail.

## 19. AMBIGUOUS DISPATCH AND RACES

Handle:
Call request sent
→ Network timeout
→ Unknown whether Twilio created the call.

Persist dispatch intent and correlation before making the request.

Use DISPATCH_UNKNOWN or equivalent.

Reconcile using documented provider capabilities and correlated callbacks.

Do not assume the provider supports a client idempotency key unless verified.

If reconciliation is inconclusive, prefer manual review over a duplicate call.

Do not redispatch uncertain attempts merely because a worker lease expired.

Support callbacks arriving before the call-creation response is persisted.

Document remaining external race conditions honestly. Do not claim exactly-once telephony.

## 20. PROVIDER ABSTRACTION AND MOCK MODE

Create a provider abstraction such as:

VoiceCallProvider:
- createCall(...)
- cancelCall(...)
- getCallStatus(...)
- getCapabilities(...)

Implement:
- MockVoiceCallProvider.
- TwilioVoiceCallProvider.

Mock mode must exercise the real:
- Jobs.
- Attempts.
- State transitions.
- Consent checks.
- Authorization.
- Outcome handlers.
- Dashboard queries.

Support deterministic scenarios:
- Attendance confirmed.
- Follow-up acknowledged.
- Rescheduling requested.
- Callback requested.
- Opt-out.
- Wrong person.
- Busy.
- No answer.
- Failure.
- Voicemail simulation.
- Silence.
- Duplicate callback.
- Out-of-order callback.
- Dispatch timeout.
- Disconnect.

Provide a controlled local simulation interface.

Do not expose a general call-any-number API.

Development verification and simulation routes must be unavailable in production.

Production configuration must reject unsafe combinations that permit simulated verification to authorize real dispatch.

Show explicit simulated/live labels.

## 21. TWILIO INTEGRATION

Consult current official documentation before selecting SDKs and implementing:
- Call creation.
- Status callbacks.
- TwiML.
- Gather.
- Signature validation.
- ConversationRelay.
- Language/provider combinations.
- India outbound restrictions.
- Caller ID restrictions.
- Geographic permissions.
- Trial limitations.
- Pricing where needed.

Use primary sources such as:
https://www.twilio.com/docs/voice
https://www.twilio.com/docs/usage/security
https://www.twilio.com/docs/voice/twiml/gather
https://www.twilio.com/docs/voice/conversationrelay
https://www.twilio.com/en-us/guidelines/in/voice
https://ai.google.dev/gemini-api/docs

Record URLs, verification dates, selected versions, assumptions, restrictions, and unverified behavior.

Do not assume an Indian caller number or trial account supports the intended workflow.

Flag production legal/compliance questions without declaring compliance.

Use validated configuration. Suggested variables:

VOICE_PROVIDER=mock
VOICE_MODE=structured
VOICE_CALLING_ENABLED=false
VOICE_MAX_ATTEMPTS=3
VOICE_DAILY_CALL_LIMIT=20
VOICE_MAX_DURATION_SECONDS=180
VOICE_MAX_CONCURRENT_CALLS=2
VOICE_SCHEDULER_INTERVAL_SECONDS=30

TWILIO_ACCOUNT_SID=
TWILIO_AUTH_TOKEN=
TWILIO_FROM_NUMBER=

PUBLIC_BASE_URL=
PUBLIC_WSS_BASE_URL=

Reuse existing Gemini variables.

These are development defaults, not provider guarantees.

Live calling must remain disabled by default.

Missing live configuration must fail safely. Do not silently substitute providers.

## 22. STRUCTURED CALLING

Implement TwiML/Gather interaction.

Flow:
1. Identify Arogya Rural.
2. Disclose automation.
3. Establish permitted identity assurance.
4. Present only allowed information.
5. Offer simple actions.
6. Read back important selections.
7. Obtain required confirmation.
8. Record actual outcome.
9. End clearly.

Illustrative keypad actions:
1 — Confirm attendance.
2 — Request rescheduling.
3 — Request callback.
4 — Repeat.
9 — Stop automated calls.

Adapt actions by call purpose.

Handle:
- Invalid input.
- Ambiguous speech.
- Silence.
- Limited reprompts.
- Keypad fallback.
- Wrong person.
- Disconnect.
- Provider failure.
- Mid-call cancellation.
- Generic voicemail behavior.

Before sufficient assurance, do not disclose:
- Diagnosis.
- Medication.
- Prescriptions.
- Clinical notes.
- Sensitive appointment details.
- Medical records.

Do not announce that rescheduling succeeded when only a staff request was created.

Maintain localized templates separately from provider code.

If a language is unavailable:
- Use explicitly configured approved audio where available.
- Offer keypad interaction.
- Offer appropriate staff assistance.
- Otherwise mark the capability unavailable.

Never silently substitute another language.

## 23. WEBHOOK SECURITY

Use narrowly scoped routes, for example:
- POST /api/webhooks/twilio/voice
- POST /api/webhooks/twilio/gather
- POST /api/webhooks/twilio/status

Validate signatures using official SDK mechanisms.

Validate:
- Correct public URL.
- Relevant parameters.
- Expected provider account.
- Expected call attempt.
- Call SID.
- Server-issued correlation.
- Current interaction step.

Handle reverse proxies securely. Do not trust arbitrary forwarded headers.

Exempt only required webhook paths from JWT authentication.

Reject invalid signatures.

Bind Gather responses to a server-issued step identifier or nonce. A valid provider signature alone does not prove the response belongs to the current interaction step.

Handle:
- Duplicates.
- Reordering.
- Late callbacks.
- Concurrent processing.
- Conflicting terminal events.

Repeated callbacks must not repeat mutations, notifications, or callback requests.

Return safe deterministic TwiML for repeated interaction requests.

Do not regress terminal states because an older event arrives.

Escape TwiML safely. Do not interpolate untrusted model or patient content into XML/SSML.

Do not fetch arbitrary audio URLs supplied by callers or Gemini.

## 24. DOMAIN INTEGRATION

Follow-up:
- Preserve existing AI extraction as draft-only.
- Require doctor approval of date, message, and patient association.
- Save FollowUpTask.
- Persist communication event transactionally.
- Preserve appropriate in-app notifications.
- Schedule calls only when eligible.
- Keep follow-ups usable when calling is disabled.
- Support authorized cancellation and manual completion.

Appointments:
- Create reminder events for eligible bookings.
- Supersede old reminders after rescheduling.
- Cancel pending jobs after cancellation.
- Maintain separate attendance response.
- Reuse current appointment business rules and uniqueness protections.

Doctor leave:
- Reuse affected-appointment logic.
- Generate eligible change notifications.
- Do not duplicate cancellation rules.
- Do not automatically select replacement doctors.

Callback queue:
- Create persistent requests.
- Support authorized viewing, filtering, assignment, status changes, and resolution.
- Preserve history.
- Explain that a callback request is not a live transfer.

## 25. CONVERSATIONAL AGENT

Start only after Milestone 1’s required local gates pass.

Use:
- ConversationRelay.
- FastAPI WebSocket.
- Existing Gemini configuration patterns.
- Restricted Spring Boot gateway.

Do not repurpose uploaded-audio transcription as live telephony.

Verify current Gemini SDK/model/tool support.

Create a server-authorized session containing:
- Call attempt.
- Provider Call SID.
- Patient context.
- Purpose.
- Language.
- Assurance level.
- Allowed actions.
- Expiration.
- Session state.
- Pending proposal where applicable.

Validate the provider WebSocket handshake using documented mechanisms.

Bind authorization to the expected call/session.

Use short-lived least-privileged internal authorization.

Do not place sensitive clinical data in query strings.

Prevent arbitrary session creation and replay.

## 26. ALLOWED AGENT TOOLS

Use a fixed allowlist:
- get_upcoming_appointment
- get_available_slots
- confirm_attendance
- propose_reschedule
- confirm_reschedule
- request_staff_callback
- opt_out_of_calls

Define strict schemas and reject unknown fields.

Derive patient identity from the authorized server session, not model arguments.

Spring Boot must validate every action.

Tool behavior:

get_upcoming_appointment:
Return only authorized information from actual data.

get_available_slots:
Return real eligible slots respecting doctor, location, leave, and booking rules.

confirm_attendance:
Record an idempotent acknowledgement without completing the appointment.

propose_reschedule:
Create an expiring server-stored proposal without mutating the appointment.

confirm_reschedule:
Require sufficient assurance, exact proposal confirmation, current availability,
valid source appointment, transaction protection, and idempotency.

request_staff_callback:
Create or reuse an appropriate request and return its actual identifier/status.

opt_out_of_calls:
Persist the applicable suppression/opt-out immediately, cancel eligible pending
jobs, audit the event, and limit or end the conversation.

Do not add unrestricted SQL, arbitrary HTTP, or medical-record retrieval tools.

## 27. PROPOSALS AND CONFIRMATION

Bind each rescheduling proposal to:
- Patient.
- Session.
- Source appointment ID.
- Appointment version or state fingerprint.
- Exact target slot.
- Doctor.
- Location.
- Absolute date and time.
- Expiration.
- Confirmation state.
- Idempotency identifier.

Invalidate it when:
- Appointment changes.
- Appointment is cancelled.
- Proposal expires.
- Session is invalidated.
- Authorization is revoked.
- Confirmation flow is abandoned.

A previous “yes” must not confirm a new proposal.

Gemini cannot bypass confirmation with confirmed=true.

Enforce confirmation through server state and the approved authenticated workflow.

At commit:
- Recheck source appointment.
- Recheck target availability.
- Reuse AppointmentService rules.
- Commit transactionally.
- Return actual result.

Handle concurrent slot loss gracefully.

If stronger verification is unavailable, create a staff rescheduling request.

Never announce success before a committed backend result.

## 28. CONVERSATION RUNTIME

Use asynchronous clients or bounded execution that does not block FastAPI’s event loop.

Configure:
- Maximum duration.
- Maximum turns.
- Maximum tool calls.
- Model timeout.
- Input-size limits.
- Session expiration.
- Clarification limits.
- Connection limits.

Handle interruptions and disconnects.

Cancel or ignore stale model responses and tool proposals from superseded turns.

Do not authorize mutations from a delayed response after session expiration or abandonment.

If an authorized transaction already committed before disconnect, preserve its result and audit it accurately.

On Gemini failure:
- Use approved deterministic fallback.
- Offer callback.
- Use structured interaction where supported.
- Do not invent outcomes.
- End safely when necessary.

Use deterministic backend/template wording for consequential committed results.

Treat patient speech and model output as untrusted.

Enforce permissions in code, not only in a system prompt.

## 29. CLINICAL BOUNDARIES

The agent may coordinate reminders, attendance, scheduling, and callbacks.

It must not:
- Diagnose.
- Recommend new medicines.
- Change dosage.
- Interpret medical records for unsolicited advice.
- Make treatment decisions.
- Promise emergency dispatch.

For clinical questions, offer appropriate professional follow-up.

For apparent urgent concerns, use an approved localized message directing the person to seek immediate appropriate assistance. Do not continue ordinary scheduling as though nothing happened.

Do not invent local emergency numbers or services.

## 30. LANGUAGE CAPABILITIES

Maintain a capability matrix:
- Application language.
- Communication language.
- Provider.
- Recognition configuration.
- Synthesis configuration.
- Keypad support.
- Approved audio availability.
- Documentation verification.
- Local simulation status.
- Live verification status.

Target English, Hindi, and Marathi where supported.

Do not infer telephony language support from UI or Whisper support.

Use patient timezone for relative dates.

Clarify ambiguous dates and times.

Read back absolute dates and times before consequential actions.

Test examples:
- “I cannot come tomorrow.”
- “Please move my appointment to Friday.”
- “Can someone call me back?”
- “मैं कल नहीं आ पाऊँगा।”
- “मुझे डॉक्टर से बात करनी है।”
- “मी उद्या येऊ शकत नाही.”
- “माझी अपॉइंटमेंट शुक्रवारी करा.”
- “माझी appointment next Monday ला करा.”

Test text interpretation separately from telephone speech recognition.

Do not report speech-recognition accuracy from text-only tests.

## 31. FRONTEND

Follow existing layouts, API clients, components, and localization.

Patient:
- Communication preferences.
- Verification and consent.
- Calling window.
- Follow-ups.
- Call history.
- Attendance response.
- Rescheduling-request status.
- Authenticated proposal confirmation where implemented.
- Callback status.

Doctor:
- Follow-up creation in existing workflow.
- Pending follow-ups.
- Communication outcomes.
- Failed-contact indicators.
- Attendance responses.
- Callback and rescheduling-request queue.
- Authorized cancellation and completion.

Admin:
- Mock/live status.
- Calling kill switch.
- Configuration health without secrets.
- Pending/in-progress/failed/uncertain jobs.
- Outcomes.
- Daily limits and usage.
- Language breakdown.
- Authorized retry/cancel controls.

Administrative retries must not bypass consent, verification, suppression, calling windows, limits, or uncertain-dispatch protection.

All screens need:
- Loading and empty states.
- Error and success feedback.
- Accessible labels.
- Keyboard interaction.
- Responsive layout.
- Localized copy.
- Clear date/time display.
- Backend authorization.

Do not expose unrestricted calling controls.

## 32. PRIVACY, RETENTION, AND OPERATIONS

Persist minimum necessary:
- Preferences.
- Consent.
- Call metadata.
- Structured outcomes.
- Sanitized errors.
- Audit evidence.

Do not store recordings or full transcripts by default.

Do not enable recording without separate design and authorization.

Document information sent to Twilio, speech providers, and Gemini.

Distinguish local storage from provider-side retention.

Define configurable retention/cleanup for:
- Call metadata.
- Expired sessions and proposals.
- Operational errors.
- Consent history.
- Audit records.

Protect essential evidence according to the documented policy.

Use sanitized logs and correlation IDs.

Do not log:
- Credentials.
- Full phone numbers.
- Tokens.
- Full webhook bodies.
- Medical content.
- Full transcripts.

Define behavior for active calls when consent is withdrawn or calling is disabled.

Attempt cancellation where supported, suppress further disclosures and mutations,
and document provider cancellation delays.

Apply HTTPS/WSS in production.

Document a concise threat model covering disclosure, spoofed webhooks, duplicate
actions, stale data, prompt injection, credentials, outages, and excess spending.

## 33. ANALYTICS AND ACADEMIC EVALUATION

Provide a dashboard or export showing:
- Unique jobs.
- Attempts.
- Transport outcomes.
- Business outcomes.
- Attendance confirmation.
- Follow-up contact.
- Callback requests.
- Failure reasons.
- Connected duration.
- Conversation response latency where measured.
- Language and provider mode.
- Actual or clearly labeled estimated cost when available.

Define denominators and exclusions.

Keep jobs, attempts, patients, appointments, and follow-ups distinct.

Do not count duplicates as new outcomes.

Separate simulated and real metrics.

Do not equate an answered transport event with verified human contact.

Do not claim reduced no-shows without actual attendance evidence.

Provide a reproducible comparison:
A. Structured calling.
B. Conversational calling.

Measure:
- Task completion.
- Intent correctness.
- Correct backend action.
- False mutation rate.
- Completion time.
- Turns.
- Latency.
- Language-specific performance.
- Failure recovery.
- Staff escalation.
- Cost where available.

Use synthetic patients and consenting testers.

Generate a blank evaluation worksheet or machine-readable scenario report.
Do not fabricate results.

## 34. TESTING

Use existing conventions and add dependencies only when justified.

Backend tests:
- Phone normalization.
- Verification provenance.
- Consent changes.
- Phone-change invalidation.
- Number suppression.
- Ownership and role boundaries.
- Calling windows and timezone boundaries.
- Expiration policies.
- State transitions.
- Job deduplication.
- Transaction rollback.
- Atomic claiming.
- Concurrent workers.
- Lease fencing and recovery.
- Restart recovery.
- Atomic limits.
- Ambiguous dispatch.
- Invalid signatures.
- Wrong-account callbacks.
- Early callbacks.
- Duplicate and reordered callbacks.
- Gather step replay.
- Appointment changes.
- Wrong-person handling.
- Proposal expiration.
- Explicit confirmation.
- Concurrent slot conflicts.
- Callback assignment.

Use isolated MySQL integration tests for locking, constraints, migrations, and concurrency.

Use Testcontainers if available and appropriate; otherwise use a dedicated isolated test database.

Never run destructive tests against the working database.

AI tests:
- Strict schemas.
- Session binding.
- Expiration and replay.
- Unauthorized tool rejection.
- Patient identity enforcement.
- Prompt injection.
- Malformed output.
- Timeout fallback.
- Interrupted/stale turns.
- Disconnect.
- No mutation without confirmation.
- Actual backend-result handling.
- Language capability behavior.

Use mocked Gemini responses for deterministic tests.

Frontend tests:
- Preferences validation.
- Consent and opt-out.
- Verification status.
- Mock/live labeling.
- Outcomes.
- Callback actions.
- Authenticated proposal confirmation.
- Role-aware navigation.
- Errors.

End-to-end mock test:
React
→ Spring Boot
→ MySQL
→ Scheduler
→ Mock provider
→ Outcome handler
→ Dashboard.

Simulated conversational test:
ConversationRelay events
→ FastAPI
→ Mock Gemini
→ Authorized gateway
→ Spring domain service
→ MySQL.

No real calls or paid AI requests in standard automated tests.

Run actual project commands for:
- Backend tests.
- Frontend tests.
- Frontend build.
- AI tests.
- Appropriate compilation/static checks.

Record actual commands, exit codes, pass/fail/skip counts, and blockers.

Fix failures introduced by this work.

Do not remove meaningful tests merely to obtain a passing build.

## 35. DOCUMENTATION

Provide:
- Architecture and trust boundaries.
- Structured/conversational sequences.
- Database model.
- State transitions.
- Transaction boundaries.
- Scheduling and retries.
- Identity/assurance policy.
- API and webhook reference.
- Migration strategy.
- Environment examples.
- Mock setup.
- Live setup.
- Retention behavior.
- Limits and kill switch.
- Failure recovery.
- Test commands.
- Known limitations.

Use Mermaid where helpful.

Live setup checklist:
- Eligible account and caller number.
- Destination permissions.
- Trial restrictions.
- India constraints.
- Public HTTPS/WSS.
- Webhook signatures.
- Speech configuration.
- Language verification.
- Application limits.
- Provider spending controls where supported.
- Consenting recipient.
- Explicit live-test authorization.
- Safe shutdown.

Include official references and verification dates.

Do not execute live calls while writing setup instructions.

## 36. DEMONSTRATION

Provide a reproducible mock demo:
1. Start isolated demo services.
2. Apply migrations.
3. Create synthetic doctor and patient.
4. Complete existing doctor verification.
5. Configure simulated contact verification.
6. Record explicit call consent.
7. Select a communication language.
8. Book an appointment.
9. Show persistent reminder creation.
10. Simulate attendance confirmation.
11. Show that the appointment remains uncompleted.
12. Create an approved follow-up.
13. Simulate a callback request.
14. Resolve it through an authorized user.
15. Demonstrate retry.
16. Demonstrate duplicate-callback protection.
17. Reschedule and show stale-job cancellation.
18. Demonstrate a conversational proposal.
19. Demonstrate authenticated confirmation or staff resolution.
20. Reject an unauthorized action.
21. Opt out and verify pending calls stop.
22. Show separate mock analytics.

Use synthetic data only.

Clearly explain that a simulated Marathi interaction is not proof of live
Marathi speech recognition or synthesis.

Provide a separate authorized live-demo procedure.

## 37. ACCEPTANCE GATES

Gate A:
Repository understood, baseline recorded, implementation map created.

Gate B:
Preferences, consent, migrations, follow-up persistence, scheduler, and mock
provider work locally.

Gate C — Milestone 1:
Structured workflow, secure webhooks, domain integration, minimum UI,
retries/cancellation, and mock end-to-end tests pass.

Do not start conversational mode before Gate C’s required local checks pass.

Gate D — Milestone 2:
Conversation sessions, Gemini tools, backend authorization, exact confirmation,
fallback, and simulated conversational tests pass.

Gate E:
Expanded UI, analytics, evaluation materials, and documentation complete.

Gate F:
Final migrations, tests, build, security review, and demo evidence recorded.

A blocked required check does not count as passed. Report implemented work with
pending verification accurately.

Live verification is separate from local completion and requires explicit
authorization and external setup.

## 38. REQUIREMENTS TRACEABILITY

Maintain a concise matrix:
- Requirement ID.
- Description.
- Implementation files.
- Schema/API changes.
- Relevant tests.
- Verification status.
- Remaining limitations.

Suggested categories:
CONSENT
IDENTITY
SCHEDULER
FOLLOWUP
APPOINTMENT
PROVIDER
WEBHOOK
AGENT
UI
ANALYTICS

Map primary acceptance criteria to evidence.

Do not create excessive documentation that duplicates the code or obscures progress.

## 39. FINAL REVIEW

Inspect:
- git status and diff.
- Migrations.
- Dependencies.
- Authentication changes.
- Configuration defaults.
- Test evidence.
- Logging.
- Sensitive-data handling.
- Frontend integration.
- Temporary routes.
- Mock/live isolation.
- Unused or duplicate code.
- Accidental credentials.
- Unrelated changes.

Remove temporary debugging artifacts introduced by this implementation without deleting user files.

Do not commit or push automatically.

## 40. FINAL REPORT

Report:
1. What was implemented.
2. Milestone and feature status.
3. Important files and migrations.
4. Architecture decisions.
5. Actual test/build results.
6. Exact setup and mock-demo commands.
7. Required environment variables without secrets.
8. Provider documentation verified.
9. Local simulation verified.
10. Live behavior verified, if any.
11. Remaining blockers and limitations.
12. Deferred features.
13. Next concrete step if work remains.

Do not describe blocked verification as success.

Do not claim production readiness, regulatory compliance, or live language
accuracy from a local demonstration.

## 41. START IMPLEMENTATION

Begin with repository inspection, applicable AGENTS.md instructions, git status,
configuration, schema management, and baseline checks.

Create the implementation map and concise progress record.

Then implement Milestone 1 end to end, verify it, and continue to Milestone 2
when its prerequisites are satisfied.

Prioritize a reliable integrated workflow over a superficial voice demonstration.

Implement, test, fix, document, and report truthful evidence.
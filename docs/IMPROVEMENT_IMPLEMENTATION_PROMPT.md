# Implementation Prompt: Arogya Rural Improvements

Paste everything below the line into a coding agent (for example Claude Code) opened at the repository root.

---

## 1. Your role and the goal

You are a senior full-stack engineer working on **Arogya Rural**, a rural healthcare app with three services:

| Service | Stack | Folder | Local port |
|---|---|---|---|
| Backend | Spring Boot 3.3, Java 17+, JPA, MySQL (H2 in tests) | `backend-springboot/` | 5001 |
| AI service | FastAPI, Gemini (`google-genai`), sentence-transformers, FAISS, faster-whisper, Tesseract | `ai-service/` | 8000 |
| Frontend | React 18, Vite, Tailwind, axios, Vitest | `frontend/` | 5173 |

Your goal is to implement the improvements listed in sections 5 to 9. **The project works today and must keep working after every single commit.** A smaller set of safe, tested changes is better than a complete set that breaks login, booking, records, prescriptions, the AI assistants or the Twilio voice flow.

## 2. Non-negotiable safety rules

Read these before touching code. If a task would require breaking one of them, skip the task and record why.

1. **Work on a new branch.** Run `git checkout -b feature/improvements` from the current `feature/twilio` branch. Never commit to `main`. Never push unless the user asks.
2. **Record a baseline first** (section 3). Never end a phase with fewer passing tests than the baseline.
3. **Default behaviour must not change unless the task says so.** Every new capability goes behind a configuration flag or setting whose default reproduces today's behaviour. The exceptions are pure bug fixes and safety fixes, which are named explicitly in the tasks.
4. **Keep API contracts backward compatible.** Do not rename or remove existing endpoints, request fields or response fields. Only add optional fields. The frontend, the tests and the voice agent all depend on current shapes.
5. **No destructive database changes.** Only add new tables or new nullable columns. Never drop, rename or narrow a column. Follow the existing convention in `backend-springboot/migrations/` (numbered SQL files) **and** make sure `spring.jpa.hibernate.ddl-auto=update` still works, because Render relies on it.
6. **Never commit secrets.** Real values live only in `ai-service/.env`, `backend-springboot/src/main/resources/application-local.properties` and Render environment variables, all of which are gitignored. Put placeholders only in `.env.example` files, `application-local.properties.example` and `render.yaml` (`sync: false`).
7. **Do not touch the Twilio voice flow** (`backend-springboot/.../voice/`, `ai-service/app/routes/calling_agent.py`, `ai-service/app/services/calling_*.py`, `scripts/*twilio*`) beyond the two narrowly scoped tasks in section 5. That code has been verified against a real phone and is easy to break.
8. **Medical safety beats convenience.** AI output is advisory. Never let a model write to medical records, prescriptions or appointments without an explicit doctor or patient action. Never send more personal data to Gemini than a task needs.
9. **One logical change per commit**, with a clear message ending in `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`. That way any single change can be reverted on its own.
10. **Stop and report** instead of improvising if a baseline test fails for reasons you don't understand, if a task needs a credential you don't have, or if a change would alter user-visible behaviour that the task did not ask for.

## 3. Phase 0: Baseline (do this before any change)

Run each suite and save the pass, fail and skip counts in a scratch note. Some tests may already fail. Record them so you don't mistake them for regressions.

```bash
# Backend (Windows: the repo ships Maven in apache-maven-3.9.11/ if mvn is not on PATH)
cd backend-springboot && mvn -q test

# AI service (use the existing venv: .venv-win on Windows, .venv elsewhere)
cd ai-service && python -m pytest -q

# Frontend
cd frontend && npm test && npm run test:ui && npm run build
```

Also read these files fully before starting, because most tasks touch them:

- `README.md`, `render.yaml`, `backend-springboot/src/main/resources/application.properties`
- `ai-service/app/core/config.py` and every file in `ai-service/app/services/`
- `backend-springboot/src/main/java/com/arogya/rural/service/AiTriageService.java`, `MedicalRecordQaService.java`, `AppointmentService.java`, `ReportService.java`
- `backend-springboot/src/main/java/com/arogya/rural/security/SecurityConfig.java`
- `frontend/src/components/AiSymptomAssistant.jsx`, `frontend/src/state/LocaleContext.jsx`, `frontend/src/i18n/messages.js`

## 4. How to think through every task

For **each** task, reason through these steps explicitly in your working notes before you write code. Do not skip steps for "small" tasks; small changes are where silent regressions hide.

1. **Restate the problem** in one or two sentences, and point to the exact lines that cause it.
2. **Confirm it is real.** Read the code path end to end. If the problem does not exist as described (the code may have changed), record "not reproduced" and move on.
3. **Find every caller and dependent.** Grep for the function, endpoint, field or setting. List the frontend components, backend services, tests and scripts that rely on it.
4. **Choose the smallest safe design.** Prefer adding to changing. Decide which flag or default keeps today's behaviour, and write that decision down.
5. **Predict what could break**: existing tests, frontend rendering, Render deploy, local startup without optional dependencies (no Gemini key, no Tesseract, no Whisper model), and the H2 test database.
6. **Write or update tests first** where practical: one test that proves the fix and one that proves the old behaviour still holds when the flag is off.
7. **Implement.**
8. **Verify.** Run the affected suite, then the full baseline from section 3. Compare counts with the baseline.
9. **Update docs and examples**: README, `.env.example`, `application-local.properties.example` and `render.yaml` for any new setting.
10. **Commit**, then write one line in a running changelog: task id, what changed, the flag name and its default, and the tests added.

## 5. Phase 1: Bugs and safety gaps (highest priority)

### 1.1 Protect the AI service with a shared secret (opt-in, backward compatible)
- **Problem:** The FastAPI endpoints (`/triage`, `/rag/*`, `/clinical-notes/*`, `/prescription-ocr/*`, `/voice/*`, `/follow-up/*`) accept anyone. Render exposes them publicly, so anyone can spend the Gemini quota or send patient data.
- **Design:**
  - Add `AI_SERVICE_SHARED_SECRET` to `ai-service/app/core/config.py` (default empty).
  - Add a FastAPI dependency that checks the `X-AI-Service-Key` header with `secrets.compare_digest`. Apply it to every router **except** `/health` and the voice-agent websocket, which has its own Twilio signature check.
  - **If the secret is empty, allow requests and log one warning at startup.** That keeps local development working unchanged.
  - In Spring, add `ai.service.shared-secret=${AI_SERVICE_SHARED_SECRET:}` to `AiServiceProperties`. Add the header in `AiServiceConfig.aiRestClient` through `defaultHeader`, only when the value is non-blank.
  - In `render.yaml`, add `AI_SERVICE_SHARED_SECRET` with `sync: false` to both the API and the AI service. Document that both values must match.
  - Optionally disable `/docs` and `/openapi.json` when a new `AI_SERVICE_EXPOSE_DOCS=false` is set (default `true`).
- **Tests:** pytest with FastAPI `TestClient` for no secret configured (allowed), secret configured with a wrong header (401) and the right header (200). Add a Spring test showing the header is sent when configured.

### 1.2 Fix the record Q&A crash on fresh deploys
- **Problem:** `embedding_service.py` forces `HF_HUB_OFFLINE=1` and `local_files_only=True`, so on a fresh server the model never downloads. The hashing fallback then imports scikit-learn, which is missing from `requirements.txt`, so `/rag` fails.
- **Design:**
  - Add `scikit-learn` to `requirements.txt`.
  - Add a `RAG_EMBEDDING_OFFLINE` setting. **Default it to `true`** to preserve local behaviour, but set it to `false` in `render.yaml` so the model can download once.
  - Only set the offline environment variables when the setting is `true`.
  - If both the model and the hashing fallback fail, return a clear 503 with the existing message instead of an unhandled exception.
- **Tests:** monkeypatch `SentenceTransformer` to raise an error and assert the hashing fallback returns 384-dimensional float32 vectors.

### 1.3 Deterministic emergency red-flag screen for triage
- **Problem:** When Gemini times out, errors or has no key, both the Python fallback (`gemini_triage_service.py`) and the Java fallback (`AiTriageService.safeFallbackAssessment`) return `MEDIUM`, even for "severe chest pain, can't breathe".
- **Design:**
  - Create `ai-service/app/services/red_flags.py` with curated phrase lists in **English, Hindi (Devanagari plus common romanised Hinglish) and Marathi**. Cover chest pain, breathing difficulty, unconsciousness or fainting, seizure, heavy bleeding, stroke signs (face drooping, slurred speech, one-sided weakness), severe burns, poisoning, snake bite, suicidal intent, pregnancy bleeding, and high fever in an infant. Match on normalised text: casefolded, with whitespace collapsed.
  - Apply the screen **before** calling Gemini and **after** Gemini responds. If it matches, the final urgency must be `EMERGENCY` whatever the model said, and the recommendation must say to seek emergency care now and call 108.
  - The model may raise urgency but never lower it below a red-flag match.
  - Mirror a minimal version of the same list in Java, inside `AiTriageService`, for the path where the AI service is unreachable. Keep both lists in sync and add a comment in each pointing to the other.
  - **This is a safety fix, so it is not behind a flag.**
- **Tests:** a parametrised pytest with at least 10 emergency phrases per language mapping to `EMERGENCY`, and at least 10 benign phrases (for example "mild headache", "skin rash", "थोडी खांसी") that must **not** trigger. Add a Java unit test for the fallback path.

### 1.4 Multilingual urgent detection in the phone agent (narrow change)
- **Problem:** `apparent_urgent_concern` in `ai-service/app/services/calling_agent.py` only matches English, but Hindi and Marathi calls are supported.
- **Design:** Reuse the phrase lists from task 1.3. Keep the existing English regex as-is and OR it with the new matcher. Change nothing else in the calling agent.
- **Tests:** add Hindi and Marathi cases to `ai-service/tests/test_calling_agent.py`. All existing calling tests must still pass unchanged.

### 1.5 Give the phone agent today's date (narrow change)
- **Problem:** `get_available_slots` needs an ISO date, but the model never learns today's date, so "tomorrow" or "next Monday" cannot be resolved.
- **Design:** In `IntentModel.choose`, add `"today": <ISO date in Asia/Kolkata>` and `"weekday"` to the JSON input. Add one sentence to `SYSTEM` saying relative dates must be resolved against `today` in India time. Do not change tool schemas or mock mode.
- **Tests:** unit-test that the payload contains today's date. Mock the Gemini client.

### 1.6 Stop blocking the FastAPI event loop
- **Problem:** Whisper transcription, Tesseract OCR and `SentenceTransformer.encode` / FAISS run synchronously inside `async def` handlers, so one long request freezes every other request.
- **Design:** Wrap the blocking calls with `await run_in_threadpool(...)` from `starlette.concurrency` in `voice_transcription_service.py`, `ocr_service.py` and `rag_service._retrieve`. Keep the inputs, outputs and error mapping identical.
- **Tests:** the existing behaviour tests should pass. Add one test that the transcription error mapping is unchanged by mocking the model to raise `RuntimeError`.

### 1.7 Timeouts and error-message leakage in two Gemini services
- **Problem:** `follow_up_service.py` and `prescription_extraction_service.py` have no `asyncio.wait_for` timeout. They also return `Gemini API error {code}: {message}` to the client.
- **Design:** Add the same `wait_for(..., timeout=settings.gemini_timeout_seconds)` pattern used in the other services, mapping a timeout to the existing 503. Replace the leaked message with a generic one and log the details server-side only. Keep the status codes the same (503).
- **Tests:** mock a slow client to get a 503 with the generic message, and an `APIError` to get a 503 without provider text.

### 1.8 Use India time for appointment past-time checks
- **Problem:** `AppointmentService` uses `LocalDateTime.now()`, which is the server clock. Render runs UTC, 5.5 hours behind India, so patients can book slots that already passed today.
- **Design:**
  - Add `app.timezone=${APP_TIMEZONE:Asia/Kolkata}`.
  - Expose a `java.time.Clock` bean built from it, and inject it into `AppointmentService`. Replace both `LocalDateTime.now()` calls with `LocalDateTime.now(clock)`.
  - Leave entity `createdAt` timestamps alone, because changing them would mix time zones in existing data.
  - Check the related places that should use the same clock: `AdminQueryService` upcoming/past schedules and `AvailabilityService` past-date validation. Change them only if they compare against appointment or slot dates.
- **Tests:** use a fixed `Clock` set to 23:00 UTC (04:30 the next day in India). A booking for 03:00 India time "today" must be rejected as past. Existing booking tests must pass; update their setup to provide a clock if constructors change.

### 1.9 Remove unnecessary personal data from record Q&A and fix the N+1 query
- **Problem:** `MedicalRecordQaService` puts patient and doctor names into every document sent to Gemini, and it queries prescriptions once per record.
- **Design:**
  - Drop the `Patient:` line from both document builders.
  - Replace the doctor name with `Doctor #<id>` only if needed, or drop it.
  - Do not change the response shape.
  - Load prescriptions for all record ids in one repository call (add `findByMedicalRecordIdIn`), then group them in memory.
- **Tests:** update `MedicalRecordQaServiceTest` to assert the outgoing documents contain no patient name, and that the prescription repository is called once.

### 1.10 Replace hardcoded frontend specializations with the real list
- **Problem:** `frontend/src/data/specializations.js` hardcodes ids 1 to 6 for `RegisterPage` and `DoctorsPage`. The only server endpoint, `/api/doctors/verification/specializations`, requires the doctor role, but registration is public.
- **Design:**
  - Add a public `GET /api/specializations` (new controller) that returns `[{id, name}]` from `SpecializationRepository.findAllOrdered()`, and permit it in `SecurityConfig`.
  - Add `fetchSpecializations()` in the frontend API layer, and load it in both pages.
  - **Keep `data/specializations.js` as the fallback** if the request fails, so the pages never render empty.
  - Registration already sends `specializationName` along with the id, and `AuthService.resolveSpecialization` handles both, so keep sending both.
- **Tests:** a backend test that the endpoint works without authentication, and a Vitest test that the page renders the fetched list, plus the fallback on error.

### 1.11 Reports honour the date range
- **Problem:** `ReportService.summary` always counts medical records all-time, and only filters appointments when **both** dates are set.
- **Design:** Support a single bound (from-only or to-only). Add repository count methods for medical records by `visitDate`. **Keep the existing `totalMedicalRecords` field as all-time** so the admin UI and its note stay correct. Add a new optional field, `medicalRecordsInRange`, and show it in the UI.
- **Tests:** a unit test for each of the four bound combinations.

### 1.12 Refuse the default JWT secret outside development
- **Problem:** `jwt.secret` falls back to `change-this-development-secret-before-production`.
- **Design:** At startup in `JwtService`, if the secret equals that default **and** the new `APP_REQUIRE_STRONG_SECRETS=true` is set, fail fast with a clear message. Otherwise log a prominent warning. Set `APP_REQUIRE_STRONG_SECRETS=true` in `render.yaml`. Local runs and tests are unaffected, because the test profile uses a different secret.

## 6. Phase 2: AI and ML quality upgrades

Do task 2.1 first, because it makes the rest easier and safer.

### 2.1 Shared Gemini helper (behaviour-preserving refactor)
- Create `ai-service/app/services/gemini_client.py` with one cached `genai.Client` and an async `generate_json(system, input, schema, model_cls, timeout)` that returns a validated pydantic model or raises one typed `GeminiUnavailable` error.
- Migrate the five services (`gemini_triage_service`, `gemini_rag_service`, `clinical_note_service`, `follow_up_service`, `prescription_extraction_service`) one at a time, **one commit each**.
- Each service keeps its own fallback and HTTP mapping exactly as before. The external behaviour must not change.
- **Before migrating**, write characterisation tests for each service (no key, timeout, invalid JSON, API error, success) so you can prove nothing changed.
- Leave the calling agent alone (rule 7).

### 2.2 Prescription OCR with Gemini vision (flagged)
- Add `PRESCRIPTION_OCR_ENGINE` with values `tesseract` (default, today's behaviour), `gemini` and `auto` (Gemini first, Tesseract fallback).
- For Gemini, send the image bytes as an inline image part with the existing system prompt and schema. Return the same `PrescriptionOcrResponse`, with `rawText` filled from the model's transcription field.
- For Tesseract, add an `OCR_TESSERACT_LANGS` setting (default `eng`, recommend `eng+hin+mar` in the docs). If a configured language pack is missing, fall back to `eng` with a warning instead of failing.
- **Tests:** mock both engines and check the `auto` fallback order.

### 2.3 Better speech-to-text for Hindi and Marathi
- `VOICE_MODEL` already exists. Document the recommended values (`small` or `medium` for Hindi and Marathi, `base` for low-memory hosts) in the README and `.env.example`. Do not change the default.
- Pass `initial_prompt` with a short domain vocabulary (common symptom words in the selected language) to improve recognition. Gate this with `VOICE_INITIAL_PROMPT_ENABLED` (default `false`).
- Note in the README that the free Render plan likely cannot hold Whisper plus the embedding model in memory.

### 2.4 RAG retrieval quality (all flagged, defaults equal today)
- `RAG_CHUNK_CHARS` (default `0`, meaning no chunking, as today). When greater than 0, split documents on line boundaries into chunks of about that size with a small overlap. Every chunk keeps its parent's `RagSource`.
- `RAG_MIN_SCORE` (default `0.0`, meaning no cutoff, as today). Drop retrieved chunks below the cosine score. If none remain, return the existing "not available" answer.
- `RAG_HYBRID` (default `false`). When true, combine dense scores with a simple keyword score (BM25 or term overlap) using reciprocal rank fusion. This helps exact medicine names and dates.
- Document `sentence-transformers/paraphrase-multilingual-MiniLM-L12-v2` as the recommended `RAG_EMBEDDING_MODEL` for Hindi and Marathi questions. Do not change the default.
- **Tests:** chunking keeps source ids, the threshold filters correctly, and hybrid search ranks an exact medicine-name match first.

### 2.5 Triage evaluation set
- Add `ai-service/tests/eval/triage_cases.json` with at least 30 labelled cases in English, Hindi and Marathi (symptoms, expected minimum urgency, acceptable specializations).
- Add `ai-service/scripts/eval_triage.py`, which runs the live service when `GEMINI_API_KEY` is set and prints accuracy plus an under-triage count. Under-triage means predicted urgency below the expected urgency.
- In normal pytest runs, only test the red-flag layer offline, so CI never needs a key.

## 7. Phase 3: New GenAI and ML features (purely additive)

Every feature here is a **new** endpoint and a **new** UI section behind a flag that defaults to **off**: `FEATURE_<NAME>_ENABLED`, read by the backend and exposed to the frontend through a small `GET /api/features` endpoint. When a flag is off, the feature's UI is hidden and its endpoint returns 404. Existing screens must not change when the flags are off.

### 3.1 Plain-language prescription and record explanation for patients
- `POST /api/ai/explain` (patient role, own records only; reuse the access checks from `MedicalRecordService` and `PrescriptionService`).
- The AI service receives only the diagnosis, treatment, medicines and dosage text, with no names, and returns a short explanation in `en`, `hi` or `mr`.
- The prompt must forbid new medical advice and changing doses, and must add "ask your doctor" for any doubt.
- In the UI, add an "Explain in my language" button on `RecordCard` and `PrescriptionCard`, with read-aloud through the existing speech-synthesis pattern.

### 3.2 Pre-visit summary for doctors
- `GET /api/ai/appointments/{id}/summary` (doctor role, own appointment only).
- Reuse the record Q&A document builder from task 1.9 (de-identified) and return a five-bullet history summary with source record ids.
- Show it as a collapsible panel on the doctor's appointment view. It is advisory only and never auto-fills a form.

### 3.3 No-show risk scoring (ML)
- **Check the data first.** `AppointmentStatus` has only BOOKED, COMPLETED and CANCELLED, so there is no explicit no-show label. Use the proxy label "past appointment still BOOKED" and document it clearly. Do **not** add a new status in this pass.
- The backend builds de-identified feature rows for each upcoming appointment: lead time in days, weekday, the patient's prior proxy-no-show rate, prior cancellation rate, whether it is a first visit, and specialization id.
- The AI service gets `POST /ml/no-show/score`, which trains a small logistic regression (scikit-learn) on the supplied history rows. If there are fewer than 50 labelled rows, it returns a transparent heuristic score instead, and labels it as such.
- Admin-only display: a risk column in the admin appointments list. **It must not trigger calls automatically.** Feeding it into the voice reminder queue is a later, separate decision.

### 3.4 Village visit demand forecast
- `GET /api/admin/forecast/villages?weeks=4` returns, for each village, the weekly bookings for the past 12 weeks plus a simple forecast (moving average or Holt's linear trend), and a flag for "demand above published slots".
- This can be pure Java, with no AI service call. Admin-only.

### 3.5 Anonymised symptom trends (opt-in, privacy-preserving)
- Triage requests are not stored today. Add a new table, `triage_event`, with only: date, village id, recommended specialization, urgency and language. **No free text and no patient id.**
- Write to it only when `FEATURE_TRIAGE_TRENDS_ENABLED=true`. Mention the logging in the patient-facing triage disclaimer when it is enabled.
- An admin endpoint returns weekly counts by village and specialization, and flags spikes with a simple z-score against the trailing 8 weeks.

### 3.6 Allergy and drug-interaction flags
- **Check the data first.** If `Patient` has no allergies field, add a nullable `allergies` text column with an optional input on the profile page.
- When a doctor drafts a prescription, run a deterministic check of the medicines text against the allergies and a small curated interaction list kept in a JSON file in the repo. Optionally ask Gemini to flag possible issues, clearly labelled "AI suggestion, verify".
- Show warnings only. **Never block saving** and never modify the prescription.

## 8. Phase 4: Frontend improvements

### 4.1 Emergency banner (safety fix, not flagged)
- In `AiSymptomAssistant.jsx`, when `assessment.urgency === 'EMERGENCY'`, render a full-width red alert with `role="alert"` above the results. It shows a localised message and a large `tel:108` button.
- De-emphasise the "book doctor" list below the alert, but keep it visible.
- Show `HIGH` with an orange advisory line.
- **Tests:** Vitest renders the banner for EMERGENCY and not for LOW or MEDIUM.

### 4.2 Localise the triage screen
- Wrap every hardcoded English string in `AiSymptomAssistant.jsx` in the existing `LocalizedText` or `translate`, and add the Hindi and Marathi entries to `i18n/messages.js`. That covers the "Recommended specialization", "Next step", "Analyzing...", "Recording..." and "Transcribing voice..." labels, the placeholder, the error messages, "Matching doctors" and "No specific warning signs were returned".
- Localise the urgency label (LOW, MEDIUM, HIGH, EMERGENCY).
- Make read-aloud use the translated labels.
- Do **not** migrate the whole app to keyed messages in this pass. Add a short note in the README recommending keyed messages as future work.

### 4.3 Admin dashboard charts
- Add trend visuals to `AdminOverviewPage`: appointments per week by status, completion and cancellation rate, and per-village schedule counts.
- Prefer small hand-written SVG components so you add no new dependency. If you add a chart library, pin it and confirm `npm run build` and bundle size stay reasonable.
- Feed the charts from a new optional `trends` field on the existing summary endpoint, so old clients keep working.

### 4.4 Records search debounce
- In `MedicalRecordsPage.jsx`, debounce the keyword by about 350 ms before it triggers a fetch, and remove the no-op `useMemo`.
- Ignore stale responses with an `active` flag, the same pattern `AdminOverviewPage` already uses.

### 4.5 Consistent confirmations and readable components
- Replace `window.confirm` in `CommunicationPage.jsx` and `VoiceOperations.jsx` with the existing `ConfirmActionModal`.
- Reformat the dense one-line JSX in `CommunicationPage.jsx`, `AdminOverviewPage.jsx`, `AdminListPage.jsx` and `AdminDetailPage.jsx` into readable multi-line components with the same Tailwind look as the rest of the app (`SectionCard`, `Button`).
- **This is presentation only.** Keep every `data`, `aria-label` and text value that the tests in `frontend/tests/` query, and run `npm run test:ui` after each file.

### 4.6 Login token handling (decision recorded, minimal change)
- Moving the JWT from localStorage to an httpOnly cookie changes CORS, CSRF and logout behaviour across all three services. **Do not do it in this pass.**
- Instead, document the trade-off in the README and make sure `JWT_EXPIRATION_MS` is documented in `.env.example`. Leave the 7-day default unchanged.

## 9. Phase 5: Repo hygiene and CI

- Add `.github/workflows/ci.yml` that runs on push and pull request, with three jobs:
  - the backend with `mvn -B test` on Temurin 17
  - the AI service with `pip install -r requirements.txt pytest` and `pytest -q`, skipping heavy model downloads with an env flag if tests would otherwise fetch models
  - the frontend with `npm ci`, `npm test`, `npm run test:ui` and `npm run build` on Node 22
- No secrets are needed. Tests must pass without `GEMINI_API_KEY`.
- Confirm `.gitignore` still covers env files, keys, `__pycache__`, venvs and `target/`. It was updated recently, so only adjust it if needed.
- Update `README.md` with every new setting, its default and its purpose, in one table.

## 10. Final verification and report

When all phases are done or deliberately skipped:

1. Run the full baseline from section 3 and compare it with the Phase 0 counts. No previously passing test may fail.
2. Start all three services locally **without** `GEMINI_API_KEY` and without the new flags. Manually check that login, patient booking, doctor completing a visit (record plus prescription), the symptom assistant (fallback path), record Q&A (fallback path) and the admin overview all behave as before.
3. Repeat with the flags on, and check each new feature once.
4. Write a final report with:
   - a table of task id, status (done, skipped or not reproduced), flag name and default, tests added
   - every behaviour change that is **not** behind a flag (it should only be tasks 1.3, 1.4, 1.5, 1.6, 1.7, 1.8, 1.9 and 4.1), with one sentence each on why it is safe
   - new environment variables the user must set on Render
   - anything skipped, and why
5. Do not push. Leave the branch for the user to review.

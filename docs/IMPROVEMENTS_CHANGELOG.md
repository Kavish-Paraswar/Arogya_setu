# Improvements changelog (branch feature/improvements)

One line per task: id, what changed, flag and default, tests added. Tasks marked *behaviour change* are the
named bug and safety fixes that apply without a flag.

| Task | Commit | Change | Flag (default) | Tests |
| --- | --- | --- | --- | --- |
| 1.1 | 1e7bae0 | AI service checks `X-AI-Service-Key`; backend sends it; docs can be hidden | `AI_SERVICE_SHARED_SECRET` (empty = off), `AI_SERVICE_EXPOSE_DOCS` (true) | test_service_key.py, AiServiceConfigTest |
| 1.2 | 6df2527 | scikit-learn added; embedding model may download when not cached | `RAG_EMBEDDING_OFFLINE` (true) | test_embedding_service.py |
| 1.3 | 1a2c25e | *Behaviour change:* deterministic red-flag screen forces EMERGENCY + 108 advice (AI service and backend fallback) | none | test_red_flags.py, AiTriageServiceTest |
| 1.4, 1.5 | 89a70e7 | *Behaviour change:* phone agent detects Hindi/Marathi urgency; model gets today's India date | none | test_calling_agent.py |
| 1.6 | 77e0500 | *Behaviour change (internal):* Whisper, Tesseract, embeddings run in a thread pool | none | test_blocking_offload.py |
| 1.7 | 3b968cc | *Behaviour change:* Gemini timeouts and generic 503 messages in follow-up and prescription extraction | none | test_gemini_timeouts.py |
| 1.8 | 8247a3a | *Behaviour change:* "today" and past-slot checks use clinic time zone | `APP_TIMEZONE` (Asia/Kolkata) | AppointmentClinicTimeTest |
| 1.9 | 2f0852f | *Behaviour change:* record Q&A sends no names; prescriptions loaded in one query | none | MedicalRecordQaServiceTest |
| 1.10 | 1bf6d57 | `GET /api/specializations`; forms use it with bundled fallback | none | SpecializationControllerTest, useSpecializations.test.jsx |
| 1.11 | 97e4afd | Reports honour a single date bound; `medicalRecordsInRange` added | none | ReportServiceTest |
| 1.12 | 974df4e | Refuse default JWT secret when required | `APP_REQUIRE_STRONG_SECRETS` (false; Render true) | JwtServiceSecretTest |
| 2.1 | ea5eb79 … a5b9699 | Shared Gemini helper; five services migrated without behaviour change | none | test_gemini_characterisation.py (17) |
| 2.2 | 3765d85 | Optional Gemini vision OCR; Tesseract languages | `PRESCRIPTION_OCR_ENGINE` (tesseract), `OCR_TESSERACT_LANGS` (eng) | test_prescription_ocr_engines.py |
| 2.3 | 34beb93 | Whisper symptom vocabulary prompt | `VOICE_INITIAL_PROMPT_ENABLED` (false) | test_blocking_offload.py |
| 2.4 | 48ba7ac | RAG chunking, min score, hybrid BM25 | `RAG_CHUNK_CHARS` (0), `RAG_MIN_SCORE` (0), `RAG_HYBRID` (false) | test_rag_retrieval.py |
| 2.5 | 1a0b49c | 32 labelled triage cases + live eval script; extra chest-pain combination | none | test_triage_eval_cases.py |
| 3.0 | f118c6c | Feature flags and `GET /api/features` | all `FEATURE_*` (false) | FeatureControllerTest, useFeatures.test.jsx |
| 3.1–3.3 (AI) | 5330981 | `/insights/explain`, `/insights/summary`, `/ml/no-show/score` | gated by backend flags | test_insights_and_ml.py |
| 3.1, 3.2 | 04dd1c9 | Patient explain button; doctor pre-visit summary | `FEATURE_EXPLAIN_ENABLED`, `FEATURE_PREVISIT_SUMMARY_ENABLED` (false) | AiInsightsServiceTest, aiInsights.test.jsx |
| 3.3–3.5 | 2a2823a | No-show risk, village forecast, triage trends (+ migration 008) | `FEATURE_NO_SHOW_ENABLED`, `FEATURE_DEMAND_FORECAST_ENABLED`, `FEATURE_TRIAGE_TRENDS_ENABLED` (false) | AdminInsightsServiceTest, FeatureControllerTest, adminInsights.test.jsx |
| 3.6 | ab3bd22 | Patient allergies (+ migration 009) and visit-form warnings | `FEATURE_ALLERGY_CHECK_ENABLED` (false) | AccountAllergiesTest, allergyCheck.test.jsx |
| 4.1, 4.2 | 158c19f | *Behaviour change:* call-108 emergency banner; assistant labels localised | none | aiSymptomAssistant.test.jsx |
| 4.3 | 4ece418 | Admin 12-week trend chart (optional `trends` summary field) | none | AdminPortalTest, trendChart.test.jsx |
| 4.4 | d33cf42 | Records search debounced (350 ms), stale responses ignored | none | medicalRecordsSearch.test.jsx |
| 4.5 | — | Skipped: remaining `window.confirm` calls are in voice screens whose tests depend on them; admin JSX reformat skipped as cosmetic-only churn | — | — |
| 4.6 | (docs) | README security note on token storage; no cookie migration | — | — |
| 5 | (this commit) | CI workflow, README configuration and optional-features tables, example config updates, render.yaml flags | — | — |

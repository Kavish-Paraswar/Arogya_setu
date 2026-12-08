# Deploying Arogya Rural on Render (free tier)

The whole stack is defined in [`render.yaml`](../render.yaml) (a Render Blueprint):

| Service | Render type | URL after deploy |
|---|---|---|
| `arogya-setu-web` | Static site (React build) | https://arogya-setu-web.onrender.com |
| `arogya-setu-api` | Docker web service (Spring Boot) | https://arogya-setu-api.onrender.com |
| `arogya-setu-ai-us` | Python web service (FastAPI) | https://arogya-setu-ai-us.onrender.com |
| `arogya-setu-db` | PostgreSQL | internal only |

Verified before release: the API image boots on PostgreSQL 16 inside a 512 MB memory limit (about 340 MB used). The full flow passes: admin login, publishing a slot, booking, medical record, prescription, record search, admin lists, voice tables. A production frontend build also logs in through a real browser.

---

## 1. Before you start (about 10 minutes)

Have these ready:

1. **A Render account** (https://render.com). Sign up **with GitHub**, so Render can see the `Arogya_setu` repository.
2. **Gemini API key** from https://aistudio.google.com/apikey
3. **A shared secret** for API ↔ AI service calls. Generate a random string, for example:
   ```powershell
   [Convert]::ToBase64String((1..48 | ForEach-Object { Get-Random -Max 256 }))
   ```
4. **Admin login** you want to use: an email address and a password of at least 12 characters.
5. **Twilio** (for the calling agent): Account SID, Auth Token, and the From number (see section 5).

## 2. Create the Blueprint

1. Render Dashboard → **New +** → **Blueprint**.
2. Connect GitHub if asked, then pick the **Swaraj2410/Arogya_setu** repository, branch **main**.
3. Render reads `render.yaml` and lists 3 services and 1 database. It asks for the values marked "sync: false":

| Service | Variable | Value |
|---|---|---|
| arogya-setu-api | `BOOTSTRAP_ADMIN_EMAIL` | your admin email |
| arogya-setu-api | `BOOTSTRAP_ADMIN_PASSWORD` | 12+ characters |
| arogya-setu-api | `AI_SERVICE_SHARED_SECRET` | the shared secret (step 1.3) |
| arogya-setu-api | `TWILIO_ACCOUNT_SID` | `AC…` |
| arogya-setu-api | `TWILIO_AUTH_TOKEN` | Twilio auth token |
| arogya-setu-api | `TWILIO_FROM_NUMBER` | `+1…` (E.164 format) |
| arogya-setu-ai-us | `GEMINI_API_KEY` | Gemini key |
| arogya-setu-ai-us | `AI_SERVICE_SHARED_SECRET` | **the same** shared secret |

   > Admin email and password are required. The API refuses to start without them.
   > Twilio values may be left empty; the app works, and calling just can't be switched on until they're set.

4. Click **Apply**. The first build takes about 10–15 minutes (the AI service downloads its ML libraries).

### If a name is taken
Render URLs come from the service names. If Render shows a URL with an extra random suffix (for example `arogya-setu-api-x7k2.onrender.com`), update these values in the Render dashboard (**Service → Environment**) and redeploy:

| Where | Variable | Set to |
|---|---|---|
| arogya-setu-web | `VITE_API_URL` | `https://<actual-api-host>/api` |
| arogya-setu-api | `CORS_ALLOWED_ORIGINS` | `https://<actual-web-host>` |
| arogya-setu-api | `AI_SERVICE_BASE_URL` | `https://<actual-ai-host>` |
| arogya-setu-api | `PUBLIC_BASE_URL` | `https://<actual-api-host>` |

Changing `VITE_API_URL` needs **Manual Deploy → Clear build cache & deploy** on the web service, because it is baked in at build time.

## 3. Check the deployment

Open each one (on the free plan the first request after idling can take about a minute):

- [ ] https://arogya-setu-api.onrender.com/health → `{"status":"ok"}`
- [ ] https://arogya-setu-ai-us.onrender.com/health → `{"status":"ok", ...}`
- [ ] https://arogya-setu-web.onrender.com → landing page
- [ ] Log in with the admin email and password → admin overview
- [ ] Register a patient (the demo location data covers Maharashtra → Pune), register a doctor, approve the doctor as admin, publish a slot, then book it

For the full feature checklist, see [TESTING_GUIDE.md](TESTING_GUIDE.md).

## 4. Updating the app

Every push to `main` redeploys automatically (Render's auto-deploy is on for Blueprint services). CI (`.github/workflows/ci.yml`) runs the backend, AI and frontend tests on the same push.

## 5. Calling agent on Render

Render gives the API a public HTTPS URL, so **ngrok is not needed** in production. `PUBLIC_BASE_URL` points Twilio's callbacks at the API.

1. Twilio Console → **Phone Numbers → Verified Caller IDs**: verify every phone number you want to call (trial accounts can only call verified numbers).
2. Set `TWILIO_FROM_NUMBER` to the trial number Twilio assigned for those recipients. A mismatch gives Twilio error **573002** ("From number isn't assigned to this verified recipient").
3. Log in as admin → **Calls & follow-ups** → **Enable calling**. If it says "Provider is not configured", one of the three `TWILIO_*` values is missing or malformed.
4. As a patient: Calls & follow-ups → save phone + consent → **Call Me** → answer the call and enter the 6-digit code.

After upgrading Twilio from trial to paid, set `VOICE_TRIAL_MINIMAL_REQUEST=false` and `VOICE_TRIAL_UNSIGNED_WEBHOOKS=false`. This turns on full Twilio signature validation and status callbacks.

## 6. Free-tier limits

| Limit | Effect | Workaround |
|---|---|---|
| Services sleep after 15 min idle | First request takes about 1 minute; a call request may wait for the API to wake | Paid "Starter" plan, or an uptime pinger on `/health` |
| **Free PostgreSQL is deleted after 30 days** | All data is lost; the API then fails to start | Upgrade the DB to a paid plan, or recreate it before expiry (Render emails you) |
| Ephemeral disk | **Doctor verification documents** (stored under `uploads/`) are lost when the API restarts or redeploys | Paid plan with a persistent disk mounted at `/app/uploads`, or ask the doctor to re-upload before approval |
| 512 MB RAM | Fine for the API (about 340 MB). The AI service runs without local models (about 150 MB): RAG embeddings and voice transcription go to Gemini (`RAG_EMBEDDING_ENGINE=gemini`, `VOICE_ENGINE=gemini`, slim `requirements-render.txt`) | Loading the local models instead exceeds 512 MB and Render restarts the service |
| Gemini blocks Render's Singapore region ("User location is not supported") | The AI service runs in Oregon (`arogya-setu-ai-us`) | — |
| No Tesseract on Render Python | OCR uses Gemini vision (`PRESCRIPTION_OCR_ENGINE=gemini`) | — |

## 6a. RAG settings and how they were chosen

Record Q&A is evaluated with `ai-service/scripts/eval_rag.py` against `ai-service/tests/eval/rag_cases.json`: 18 synthetic cases covering medicines, dates, multi-record and chronic trends, Hindi and Marathi questions, "not available" questions and a prompt injection hidden in a record. With `--distractors`, every history also gets 15 unrelated older visits, so retrieval has to pick from 19–25 documents rather than a few.

Results (2026-12-08, `gemini-embedding-001` at 768 dimensions, `gemini-2.5-flash`):

| Setting | recall@4, Gemini embeddings | recall@4, hashing fallback |
|---|---|---|
| Dense only | 1.00 | 0.64 |
| Dense + linked chunks (2) | **1.00** (chosen) | **0.78** |
| Hybrid BM25 + linked | 0.93 (misses "visit in November": BM25 ranks on rare words like "patient") | 0.71 |

Answer checks with the chosen settings: 17/18 passed. The one miss was a Gemini timeout, and the labelled excerpt fallback answered instead.

Settings on Render, and why:

- **`RAG_TOP_K=4`**: top-3 dropped to 0.93.
- **`RAG_HYBRID=false`**: BM25 fusion lowered recall with both embedders.
- **`RAG_LINKED_CHUNKS=2`**: a visit's diagnosis and its prescription are separate documents.
- **`RAG_MIN_SCORE=0`**: Gemini cosine scores sit in a narrow band (0.53–0.74), and irrelevant records sometimes score above relevant ones, so no threshold separates them.
- **`RAG_CHUNK_CHARS=0`**: records are short, so one chunk per record.

Re-run the evaluation after changing the embedding model or these values:

```
cd ai-service
RAG_EMBEDDING_ENGINE=gemini python scripts/eval_rag.py --sweep --distractors      # retrieval only, all combinations
RAG_EMBEDDING_ENGINE=gemini GEMINI_MODEL=gemini-2.5-flash python scripts/eval_rag.py --distractors
```

The offline subset of the evaluation runs in pytest with the hashing embedder (`tests/test_rag_eval_and_sources.py`).

## 6b. Gemini timeouts and retries

Measured on 2026-12-08 with `gemini-2.5-flash`:

- **Text calls** (triage, record Q&A, notes): p50 6 s, p90 9 s. Calls that succeed finish within about 15 s. The rest hang for 25–40 s or more, and a fresh attempt usually answers quickly. The thinking level made no difference.
- **Image calls** (prescription OCR): 6–15 s or 41–47 s, and they always succeeded.

| Setting | Render | Why |
|---|---|---|
| `GEMINI_TIMEOUT_SECONDS` / `GEMINI_RETRIES` | 15 / 2 | Gives up on a hung text call early and retries it |
| `GEMINI_MEDIA_TIMEOUT_SECONDS` / `GEMINI_MEDIA_RETRIES` | 60 / 0 | Slow image and audio calls still succeed, so wait instead of retrying |

The worst case is 85 s, under the API's `AI_SERVICE_READ_TIMEOUT` of 100 s. The previous 25 s × 2 policy made 6 of 9 model features fall back in a local run; the new one had none.

Before and after changing these values, check the live service. As admin, open `GET /api/admin/ai/status?probe=true` (it also lists the last outcome for each feature), or run `ai-service/scripts/smoke_ai.py`.

## 6c. AI configuration reference

Every AI value can be set without a code change. The full lists, with comments, are in `ai-service/.env.example` (AI service) and `backend-springboot/src/main/resources/application.properties` (API, `${ENV_VAR:default}`). `tests/test_render_config.py` fails if an AI setting is missing from `.env.example`, or if the timeout chain breaks.

| Where | Setting (env var) | Default | Render | Purpose |
|---|---|---|---|---|
| AI | `GEMINI_MODEL` | gemini-2.5-flash | same | Generation model |
| AI | `GEMINI_TIMEOUT_SECONDS` / `GEMINI_RETRIES` | 8 / 0 | 15 / 2 | Text calls (see 6b) |
| AI | `GEMINI_MEDIA_TIMEOUT_SECONDS` / `GEMINI_MEDIA_RETRIES` | text values | 60 / 0 | OCR and voice calls |
| AI | `GEMINI_RETRY_BACKOFF_SECONDS` / `_MAX_SECONDS` | 2 / 10 | same | Wait before retrying a 429 or 5xx |
| AI | `GEMINI_MAX_CONCURRENCY` | 4 | 4 | Gemini calls in flight per process |
| AI | `RAG_EMBEDDING_ENGINE` | local | gemini | `gemini` keeps memory under 512 MB |
| AI | `RAG_GEMINI_EMBEDDING_MODEL` / `_DIMENSIONS` / `_TIMEOUT_SECONDS` | gemini-embedding-001 / 768 / 10 | same | Embeddings |
| AI | `RAG_TOP_K`, `RAG_HYBRID`, `RAG_LINKED_CHUNKS`, `RAG_MIN_SCORE`, `RAG_CHUNK_CHARS` | 4, false, 0, 0, 0 | 4, false, 2, 0, 0 | Retrieval (see 6a) |
| AI | `RAG_MAX_DOCUMENTS` / `RAG_MAX_DOCUMENT_CHARS` | 200 / 6000 | same | Request limits |
| AI | `PRESCRIPTION_OCR_ENGINE`, `VOICE_ENGINE` | tesseract, local | gemini, gemini | No local models on Render |
| AI | `OCR_MAX_IMAGE_BYTES`, `VOICE_MAX_AUDIO_BYTES` | 5 MB, 15 MB | same | Upload limits |
| AI | `NO_SHOW_*` | see `.env.example` | same | No-show heuristic weights and thresholds |
| AI | `LOG_LEVEL` | INFO | INFO | `gemini_call` metric lines at INFO |
| API | `AI_SERVICE_BASE_URL` / `_CONNECT_TIMEOUT` / `_READ_TIMEOUT` | localhost:8000 / 2s / 12s | AI public URL / 30s / 100s | Must be longer than the AI service's worst case |
| API | `AI_SERVICE_SHARED_SECRET` | empty | set in dashboard | Same value on both services |
| API | `AI_RAG_MAX_DOCUMENTS` / `AI_RAG_MAX_DOCUMENT_CHARS` | 200 / 6000 | default | Keep equal to the AI service |
| API | `AI_VOICE_MAX_AUDIO_BYTES` / `AI_OCR_MAX_IMAGE_BYTES` | 15 MB / 5 MB | default | Keep equal to the AI service |
| API | `AI_WARMUP_ENABLED` / `AI_WARMUP_MIN_INTERVAL_SECONDS` | true / 60 | default | Wake the AI service when an AI screen opens |
| API | `INSIGHTS_*` (forecast, trends, no-show, dashboard) | the original values | default | Admin analytics tuning, validated at startup |
| API | `FEATURE_*_ENABLED` | false | false | Opt-in features |
| Web | `VITE_AI_TIMEOUT_MS` | 110000 | 110000 | Must be longer than the API's read timeout |
| Web | `VITE_AI_WARMUP_INTERVAL_MS` | 60000 | default | Repeat warm-up requests from one tab |

Values intentionally left in code: input lengths that are part of the API contract (rough notes 3–4000 characters), the RRF constant and BM25 k1/b (standard values; hybrid retrieval is off), and the hashing fallback's 384 dimensions.

## 7. Troubleshooting

| Symptom | Check |
|---|---|
| API deploy fails right after start | Logs: "Set BOOTSTRAP_ADMIN_EMAIL…" means admin values are missing. "JWT secret" means `JWT_SECRET` was removed |
| Frontend loads but login fails with a network error | `VITE_API_URL` is wrong (rebuild with a cleared cache), or `CORS_ALLOWED_ORIGINS` doesn't match the web URL exactly |
| AI features say "temporarily unavailable" | AI service asleep (retry), `GEMINI_API_KEY` missing, or the two `AI_SERVICE_SHARED_SECRET` values differ |
| Call never rings | Admin calling switch off, `TWILIO_*` missing, unverified recipient, or 573002 (see section 5). The call history shows the error code |
| API stops working about 30 days after creation | The free DB expired (section 6) |

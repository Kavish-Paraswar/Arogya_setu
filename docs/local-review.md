# Local project review — 2026-09-25

Scope: source inspection of startup, authentication and booking, frontend production build, backend tests, and local HTTP checks. This is not a complete security audit.

## Findings

1. **Critical: public administrator registration.** `AuthService.java:44` accepts the requested role, and line 55 stores it directly. `SecurityConfig.java:48` permits unauthenticated registration, and the role enum includes `admin`. Anyone can register with administrator privileges. Restrict public registration and provision privileged accounts through an authenticated administrative workflow.
2. **High: concurrent double booking.** `AppointmentService.java:98` checks whether a slot is booked before saving at line 108. The appointment entity has ordinary indexes, with no slot uniqueness constraint, and the repository has no locking query. Concurrent transactions can both pass the check. Serialize booking/rescheduling against the availability row and enforce the active reservation invariant in the database. Add a concurrent booking test.
3. **High when deployed without configuration: known JWT signing secret.** `application.properties:14` supplies a checked-in fallback secret. Require a strong external secret outside local development and fail startup if it is absent.

## Validation and local setup

- React production build passed.
- Maven tests passed: 35 tests, zero failures or errors.
- MySQL connection succeeded; backend health and public location endpoints responded.
- This frontend and its React entry returned HTTP 200 on port 5174. Backend GET and login CORS preflight accepted that origin; unauthenticated records access returned HTTP 401.
- AI service health returned HTTP 200 on port 8000. Python compilation and `pip check` passed. A Gemini key is configured (not printed); external generation was not tested. Tesseract is not on PATH, so OCR needs its executable configured.
- At initial review the location database contained eight sample rows. The subsequent location-dropdown change imported the supplied CSV: 35 states/UTs, 781 districts, 7,076 talukas, and 677,075 villages.
- Corrected the ignored local properties file to use `data/lgd_locations.csv`; backslashes in the previous Java properties value were stripped during parsing.
- Port 5173 was occupied by another checkout. This workspace uses port 5174, with matching origins added to the ignored local backend configuration.
- Created `ai-service/.venv-win` because the copied environments use Unix layouts; added the new environment to `.gitignore`.
- No connected browser was available for visual or interactive verification. Authenticated UI workflows and external AI generation have not been verified.

## Run commands (PowerShell)

Frontend, from `frontend`:

```powershell
npm.cmd run dev -- --host 127.0.0.1 --port 5174 --strictPort
```

Backend, from `backend-springboot`, with Java 17+ and Maven on PATH:

```powershell
mvn.cmd spring-boot:run '-Dspring-boot.run.profiles=local' '-Dspring-boot.run.arguments=--server.address=127.0.0.1'
```

AI service, from `ai-service`:

```powershell
.\.venv-win\Scripts\python.exe -m uvicorn app.main:app --host 127.0.0.1 --port 8000
```

The local backend configuration and AI `.env` are ignored and should remain uncommitted. AI generation, local speech models, and the Tesseract executable require separate working configuration beyond a successful health response.

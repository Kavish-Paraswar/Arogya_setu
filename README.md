# Arogya Rural

Rural doctor scheduling and digital health records.

A full-stack healthcare web application for village-based doctor schedule publishing, patient appointment booking,
medical records, prescriptions, notifications, and admin reports.

The project is built as a Software Engineering academic project with real database-backed workflows. The
doctor and patient sections do not depend on dummy data for core operations. Doctors create real availability
slots in the database, patients book from those slots, doctors complete visits by creating medical records and
prescriptions, and patients view those records from the database.

## Project Summary

Arogya Rural solves common rural healthcare workflow problems:

- Patients need a simple way to see doctor visits for their registered village and book valid appointment slots.
- Doctors need to publish village availability and view upcoming visits.
- Hospitals need reliable appointment lifecycle tracking.
- Medical records and prescriptions should be stored digitally and accessed securely.
- Admins need summary reports for hospital activity.
- Patients need preliminary symptom triage that routes them to an existing doctor specialization without exposing
  medical records to an AI provider.
- Doctors need draft clinical documentation support while keeping final medical record saving under doctor review.

The system supports three roles:

- `patient`
- `doctor`
- `admin`

Each role has protected routes, role-specific dashboards, and database-scoped access.

## Deployment

The full stack (frontend, Spring Boot API, AI service, PostgreSQL) deploys to Render from `render.yaml`.
See [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md) for step-by-step instructions.

## Quick Start: How to Run the Project

Run the project with three local services:

- Spring Boot backend on `http://localhost:5001`
- FastAPI AI service on `http://localhost:8000`
- React frontend on `http://localhost:5173`

### Prerequisites

- Java 17 or later
- Maven
- Node.js 18 or later
- Python 3.11 or later
- MySQL running locally
- Gemini API key for AI features
- Tesseract OCR for prescription image OCR

Install Tesseract on macOS:

```bash
brew install tesseract
```

### 1. Start MySQL

Create the local database:

```sql
CREATE DATABASE arogya_rural;
```

### 2. Start the AI Service

```bash
cd ai-service
python3 -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt
cp .env.example .env
```

Edit `ai-service/.env` and set your Gemini key:

```env
GEMINI_API_KEY=your_real_key_here
GEMINI_MODEL=gemini-3.7-flash
VOICE_MODEL=base
VOICE_DEVICE=cpu
VOICE_COMPUTE_TYPE=int8
```

Run FastAPI:

```bash
uvicorn app.main:app --reload --port 8000
```

Check it:

```bash
curl http://localhost:8000/health
```

### 3. Start the Spring Boot Backend

In a new terminal:

```bash
cd backend-springboot
cp src/main/resources/application-local.properties.example src/main/resources/application-local.properties
```

Edit `src/main/resources/application-local.properties` and set:

```properties
spring.datasource.username=root
spring.datasource.password=your_mysql_password
jwt.secret=change-this-to-a-long-random-local-secret
ai.service.base-url=http://localhost:8000
```

Run Spring Boot:

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=local
```

Check it:

```bash
curl http://localhost:5001/health
```

### 4. Start the React Frontend

In a third terminal:

```bash
cd frontend
npm install
npm run dev
```

Open:

```text
http://localhost:5173
```

### Optional Verification Commands

```bash
cd backend-springboot
mvn test
```

```bash
cd frontend
npm run build
```

```bash
cd ai-service
source .venv/bin/activate
python3 -m compileall app
```

## Key Features

### Patient Features

- Patient registration and login.
- Patient registration with state, district, taluka, and village.
- Patient dashboard with upcoming appointments, records, doctors, and village visit schedules.
- Real doctor search by name or specialization.
- Doctor schedule discovery for the patient's registered village.
- Appointment booking using real doctor availability slots.
- Appointment rescheduling using available slots.
- Appointment cancellation.
- Appointment deletion from the database.
- Medical record viewing.
- Prescription viewing inside medical records.
- Printable prescription sheet.
- Patient-scoped notifications.
- AI Symptom Assistant for preliminary triage and doctor-specialization routing.
- Multilingual voice symptom entry in English, Hindi, and Marathi.

### Doctor Features

- Doctor registration and login.
- Doctor dashboard with statistics, upcoming visits, availability, and recent notes.
- Doctor availability slot creation with state, district, taluka, village, date, start time, and end time.
- Doctor availability slot deletion when not booked.
- Upcoming appointment queue.
- Complete visit workflow.
- AI Clinical Note Assistant for draft-only documentation inside the Complete Visit workflow.
- AI Prescription OCR Digitizer for draft-only prescription extraction from PNG/JPG images.
- Smart Follow-Up Agent for explicit follow-up reminder drafts with doctor confirmation.
- Medical record creation from appointment.
- Optional prescription creation during visit completion.
- Completed appointment status update.
- Doctor-scoped appointment and record access.
- Doctor-only RAG Medical Record Assistant for grounded Q&A over authorized records and prescriptions.

### Admin Features

- Admin login.
- Admin dashboard.
- Summary counts for patients, doctors, active appointments, and records.
- Appointment status reports.
- Specialization-wise doctor summaries.
- System-level monitoring view.

## Real Database-Backed Workflows

### Appointment Booking Flow

1. Doctor logs in.
2. Doctor adds availability slots with state, district, taluka, village, date, start time, and end time.
3. Patient logs in.
4. Patient sees schedules for their registered village or selects a doctor and date.
5. System loads only open slots from the database.
6. Patient books one available slot.
7. Backend checks:
   - user authentication,
   - patient ownership,
   - doctor existence,
   - slot availability,
   - duplicate appointment conflict.
8. Appointment is stored with status `booked`.
9. Patient and doctor notifications are created.

### Appointment Reschedule Flow

1. Patient opens the appointments page.
2. Patient clicks reschedule.
3. System loads real open slots for the same doctor.
4. Patient selects a new date and slot.
5. Backend validates availability and conflict rules.
6. Appointment date and time are updated in the database.

### Appointment Cancel/Delete Flow

- Cancel changes appointment status to `cancelled`.
- Delete removes the appointment record from the database.
- Deleted appointments no longer appear in the patient appointment list or doctor dashboard.

### Doctor Visit Completion Flow

1. Doctor opens the dashboard.
2. Doctor selects a booked appointment.
3. Doctor can optionally type rough consultation notes and generate an AI draft.
4. AI draft values are only applied after the doctor clicks Apply to Form.
5. Doctor reviews and edits diagnosis, treatment, notes, visit date, medicines, and dosage instructions.
6. System creates a medical record only when the doctor clicks Complete Visit.
7. System creates a prescription if prescription fields are provided.
8. Appointment status changes to `completed`.
9. Patient can view the record and prescription.

## Tech Stack

### Frontend

- React 18
- Vite 5
- Tailwind CSS 3
- React Router 6
- Axios
- lucide-react icons
- dayjs

### Backend

- Java 17+
- Spring Boot 3.x
- Maven
- Spring MVC / Spring Web
- Spring Data JPA
- Hibernate
- MySQL
- Spring Security
- JWT authentication
- BCrypt password hashing
- JUnit / Spring Boot Test

### AI Service

- Python 3.11+
- FastAPI
- Google Gen AI Python SDK
- SentenceTransformers local embeddings
- FAISS local vector search
- Tesseract OCR through pytesseract
- faster-whisper local speech transcription
- Gemini, configured through environment variables

## Project Structure

```text
Project/
├── backend-springboot/
│   ├── pom.xml
│   ├── src/
│   │   ├── main/java/com/arogya/rural/
│   │   │   ├── config/
│   │   │   ├── controller/
│   │   │   ├── dto/
│   │   │   ├── entity/
│   │   │   ├── exception/
│   │   │   ├── repository/
│   │   │   ├── security/
│   │   │   └── service/
│   │   ├── main/resources/
│   │   └── test/
│   └── README.md
├── frontend/
│   ├── src/
│   │   ├── api/
│   │   ├── components/
│   │   ├── data/
│   │   ├── layouts/
│   │   ├── pages/
│   │   └── state/
│   └── package.json
├── ai-service/
│   ├── app/
│   │   ├── core/
│   │   ├── prompts/
│   │   ├── routes/
│   │   ├── schemas/
│   │   └── services/
│   ├── requirements.txt
│   └── README.md
├── docs/
│   ├── api.md
│   ├── syllabus-alignment.md
│   ├── srs-smart-hospital.docx
│   ├── srs-smart-hospital.html
│   └── srs-smart-hospital.pdf
└── README.md
```

## Main Frontend Pages

- `LandingPage.jsx` - public project landing page.
- `LoginPage.jsx` - user login.
- `RegisterPage.jsx` - patient and doctor registration (admin creation is restricted).
- `PatientDashboard.jsx` - patient workspace.
- `DoctorDashboard.jsx` - doctor workspace, availability, and visit completion.
- `AdminDashboard.jsx` - admin monitoring dashboard.
- `AppointmentPage.jsx` - booking, listing, rescheduling, cancellation, deletion.
- `MedicalRecordsPage.jsx` - medical records and prescriptions.
- `NotificationsPage.jsx` - user notifications.
- `AIAssistantPage.jsx` - patient AI symptom triage and doctor routing.
- `MedicalRecordsPage.jsx` - doctor RAG medical record Q&A appears in the existing records workflow.
- `DoctorDashboard.jsx` - AI clinical note drafting appears inside the existing Complete Visit workflow.

## Main Backend Modules

- `AuthController.java` - registration, login, current user.
- `DoctorController.java` - doctor listing.
- `LocationController.java` - state, district, taluka, and village dropdown data.
- `AvailabilityController.java` - doctor availability slots.
- `AppointmentController.java` - appointment booking, listing, update, delete.
- `MedicalRecordController.java` - medical record listing, creation, update.
- `PrescriptionController.java` - prescription listing and creation.
- `NotificationController.java` - notification listing and read status.
- `ReportController.java` - admin summary reports.
- `AiTriageController.java` - patient AI symptom triage through the FastAPI service.
- `AiMedicalRecordQaController.java` - doctor-only RAG medical record Q&A through the FastAPI service.
- `AiClinicalNoteController.java` - doctor-only clinical note draft generation through the FastAPI service.
- `AiPrescriptionOcrController.java` - doctor-only prescription OCR draft extraction through the FastAPI service.
- `AiVoiceController.java` - patient-only voice transcription through the FastAPI service.
- `AiFollowUpController.java` - doctor-only follow-up analysis and confirmed reminder creation.

## Database Entities

The JPA entities represent the core hospital domain:

- `User`
- `Patient`
- `Doctor`
- `Specialization`
- `DoctorAvailability`
- `Appointment`
- `MedicalRecord`
- `Prescription`
- `Notification`

Important relationships:

- One `User` can have one `Patient` profile.
- One `User` can have one `Doctor` profile.
- One `Specialization` has many `Doctors`.
- One `Doctor` has many `DoctorAvailability` slots.
- One `Patient` has many `Appointments`.
- One `Doctor` has many `Appointments`.
- One `Patient` has many `MedicalRecords`.
- One `Doctor` has many `MedicalRecords`.
- One `MedicalRecord` has many `Prescriptions`.
- One `User` has many `Notifications`.
- `Patient` stores state, district, taluka, and village.
- `DoctorAvailability` stores the village location for each published schedule.

## API Overview

Base path:

```text
/api
```

### Authentication

- `POST /auth/register`
- `POST /auth/login`
- `GET /auth/me`

### Doctors

- `GET /doctors`

### Availability

- `GET /availability`
- `POST /availability`
- `DELETE /availability/{id}`

### Appointments

- `GET /appointments`
- `POST /appointments`
- `PATCH /appointments/{id}`
- `DELETE /appointments/{id}`

### Medical Records

- `GET /records`
- `POST /records`
- `PATCH /records/{id}`

### Prescriptions

- `GET /prescriptions`
- `POST /prescriptions`

### Notifications

- `GET /notifications`
- `PATCH /notifications/{id}/read`

### Reports

- `GET /reports/summary`

### AI

- `POST /ai/triage`
- `POST /ai/medical-records/{patientId}/ask`
- `POST /ai/clinical-notes/generate`
- `POST /ai/prescriptions/extract`
- `POST /ai/voice/transcribe`
- `POST /ai/follow-up/analyze`
- `POST /ai/follow-up/reminders`
- `POST /ai/explain` (opt-in, patients)
- `GET /ai/appointments/{id}/summary` (opt-in, doctors)
- `GET /admin/insights/no-show`, `GET /admin/forecast/villages`, `GET /admin/insights/triage-trends` (opt-in, admins)
- `GET /features` (which opt-in features are on)
- `GET /specializations` (public list for forms)

See [docs/api.md](docs/api.md) for the API reference.

## Security

- Passwords are hashed using BCrypt.
- JWT tokens are issued after login and registration.
- Protected backend routes use Spring Security and a JWT filter.
- Service-level checks restrict patient, doctor, and admin access.
- Patients can only access their own appointments, records, prescriptions, and notifications.
- Doctors can only access their own appointment queue and records.
- Appointment booking and rescheduling require real availability slots.
- The backend authenticates to the AI service with a shared secret header (`X-AI-Service-Key`) when `AI_SERVICE_SHARED_SECRET` is set on both services. Set it in production.
- With `APP_REQUIRE_STRONG_SECRETS=true` the backend refuses to start with a missing or default `JWT_SECRET`.
- Symptom text is screened by a deterministic emergency red-flag list (English, Hindi, Marathi and romanised Hindi) before and after the AI model, so emergencies are flagged even when Gemini is unavailable.
- Only clinical text is sent to Gemini; record Q&A, summaries and explanations do not include patient or doctor names.
- Known limitation: the browser keeps the login token in `localStorage`, so a cross-site scripting bug could read it. A future change could move it to an `HttpOnly`, `Secure`, `SameSite` cookie with CSRF protection; that needs coordinated backend and frontend changes and is not done yet. Until then, keep a strict Content Security Policy on the static site and avoid rendering untrusted HTML.

## Optional Features

These are switched off by default; the application behaves exactly as before until you turn one on. Set the environment variable on the backend (API) service to `true` and restart. While a feature is off its endpoints answer 404 and its screens stay hidden.

| Variable | What it adds | Who sees it | Notes |
| --- | --- | --- | --- |
| `FEATURE_EXPLAIN_ENABLED` | "Explain in my language" on records and prescriptions, with read aloud | Patients | Needs `GEMINI_API_KEY`. Sends only the diagnosis, treatment, medicines and dosage text. |
| `FEATURE_PREVISIT_SUMMARY_ENABLED` | Short history summary in the doctor's Complete Visit panel | Doctors | Loads only when the doctor asks. Falls back to a list of the latest entries without Gemini. |
| `FEATURE_NO_SHOW_ENABLED` | Risk that upcoming appointments are missed | Admins (Reports) | Logistic regression on de-identified history, or simple rules below 50 past appointments. Past appointments still marked booked count as missed. Display only: no calls or messages. |
| `FEATURE_DEMAND_FORECAST_ENABLED` | Expected appointments per village for the next weeks versus published slots | Admins (Reports) | Holt's linear trend over 12 weeks, computed in the backend. |
| `FEATURE_TRIAGE_TRENDS_ENABLED` | Weekly symptom-check counts by village and specialty with unusual-week alerts | Admins (Reports) | Starts recording anonymous rows (date, village, specialty, urgency, language) in `triage_events`; no names or symptom text. Patients see a notice in the symptom checker. |
| `FEATURE_ALLERGY_CHECK_ENABLED` | Allergies field in the patient profile and warnings in the visit form | Patients, doctors | Deterministic check against a curated list in `frontend/src/data/allergyCrossReactions.js`. Never blocks saving. |

All AI output is advisory and is never written to records, prescriptions or appointments without a clinician acting on it.

## Configuration Reference

Settings added by the improvement work. Defaults keep the previous behaviour unless stated.

| Service | Variable | Default | Purpose |
| --- | --- | --- | --- |
| Backend and AI | `AI_SERVICE_SHARED_SECRET` | empty (no check) | Shared secret for backend to AI service calls. Set the same random value on both services in production. |
| AI | `AI_SERVICE_EXPOSE_DOCS` | `true` | Set `false` to hide `/docs` and `/openapi.json`. |
| AI | `RAG_EMBEDDING_OFFLINE` | `true` | `false` lets the embedding model download once (Render sets `false`). |
| AI | `RAG_CHUNK_CHARS` | `0` (off) | Split long records into chunks of about this many characters. |
| AI | `RAG_MIN_SCORE` | `0` (off) | Drop weak dense matches below this cosine score. |
| AI | `RAG_HYBRID` | `false` | Combine dense and BM25 keyword ranking. |
| AI | `PRESCRIPTION_OCR_ENGINE` | `tesseract` | `gemini` reads the image with Gemini; `auto` tries Gemini then Tesseract. |
| AI | `OCR_TESSERACT_LANGS` | `eng` | For example `eng+hin+mar` when those Tesseract packs are installed. |
| AI | `VOICE_INITIAL_PROMPT_ENABLED` | `false` | Prime Whisper with common symptom words. |
| Backend | `APP_TIMEZONE` | `Asia/Kolkata` | Clinic time zone for "today" and past-slot checks (previously the server's zone). |
| Backend | `APP_REQUIRE_STRONG_SECRETS` | `false` | `true` refuses to start with a missing or default JWT secret (Render sets `true`). |
| Backend | `FEATURE_*_ENABLED` | `false` | See Optional Features. |

Database changes are additive only: `backend-springboot/migrations/008_triage_events.sql` (new table) and `009_patient_allergies.sql` (nullable column). With `JPA_DDL_AUTO=update` they are applied automatically.

Triage quality can be checked against the labelled cases in `ai-service/tests/eval/triage_cases.json`: the red-flag cases run in the normal test suite, and `python scripts/eval_triage.py` (from `ai-service`, with `GEMINI_API_KEY` set) scores the live model.

## Setup Instructions

### 1. Backend Setup

```bash
cd backend-springboot
```

Create the MySQL database:

```sql
CREATE DATABASE arogya_rural;
```

Create `src/main/resources/application-local.properties` from
`src/main/resources/application-local.properties.example`, then set your MySQL password and JWT secret.

Start the Spring Boot backend:

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=local
```

The local API runs at:

```text
http://localhost:5001
```

The backend can optionally import LGD state, district, taluka, and village CSV data. See
[backend-springboot/README.md](backend-springboot/README.md) for the import steps.

### 2. Frontend Setup

```bash
cd frontend
npm install
npm run dev
```

The local frontend runs at:

```text
http://localhost:5173
```

The frontend API client defaults to:

```text
http://localhost:5001/api
```

You can override it with `frontend/.env`:

```env
VITE_API_URL=http://localhost:5001/api
```

### 3. AI Service Setup

```bash
cd ai-service
python3 -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt
cp .env.example .env
```

Set `GEMINI_API_KEY` in `ai-service/.env`, then run:

```bash
uvicorn app.main:app --reload --port 8000
```

Spring Boot calls this service through:

```properties
ai.service.base-url=http://localhost:8000
```

The first RAG request may download the local embedding model:

```properties
RAG_EMBEDDING_MODEL=sentence-transformers/all-MiniLM-L6-v2
RAG_TOP_K=4
```

Install Tesseract for real prescription image OCR:

```bash
brew install tesseract
```

Voice transcription uses local `faster-whisper`. The first real voice request can download the configured Whisper model:

```properties
VOICE_MODEL=base
VOICE_DEVICE=cpu
VOICE_COMPUTE_TYPE=int8
```

The clinical note, prescription OCR, triage, and follow-up analyzers reuse `GEMINI_API_KEY` and `GEMINI_MODEL`. Draft
features do not add database writes; the doctor or patient must explicitly apply, edit, or confirm results in the normal
Spring Boot workflow.

## Creating Users

Use the registration page or `POST /api/auth/register` to create patient and doctor accounts. Admin accounts use the controlled bootstrap profile below. Doctors,
patients, slots, appointments, records, and prescriptions are stored in MySQL through the Spring Boot API.

## Testing

Backend tests live in `backend-springboot/src/test/`.

Run tests:

```bash
cd backend-springboot
mvn test
```

Current tested workflows include:

- Login and bad credential rejection.
- Patient registration with rural location validation.
- Patient-scoped appointment listing.
- Appointment booking.
- Location-based doctor availability creation and filtering.
- Registered doctor details in booking response.
- Appointment deletion disappearing from doctor list.
- Doctor completion with medical record and prescription.
- Role-based access prevention.
- Admin report access.
- Notification read status update.
- AI symptom triage service rules.
- Doctor-only medical record RAG authorization and document building.
- Doctor-only clinical note draft validation and response sanitization.
- Doctor-only prescription OCR validation and response sanitization.
- Patient-only voice transcription validation and language handling.
- Doctor-only follow-up analysis, date calculation, authorization, and notification confirmation.

Frontend production build:

```bash
cd frontend
npm run build
```

## Agile Plan

### Sprint 1: Authentication and Foundation

Deliverables:

- React app structure.
- Spring Boot API setup.
- JPA entities and repositories.
- MySQL connection.
- JWT login/register.
- Protected routes.
- Patient, doctor, and admin roles.

### Sprint 2: Appointment Workflow

Deliverables:

- Doctor listing.
- Doctor availability slots.
- Slot-based appointment booking.
- Appointment list filters.
- Appointment reschedule, cancel, and delete.
- Patient and doctor appointment visibility.

### Sprint 3: Medical Records and Prescriptions

Deliverables:

- Doctor visit completion.
- Medical record creation.
- Prescription creation.
- Patient medical record view.
- Prescription print view.

### Sprint 4: Notifications, Reports, and Testing

Deliverables:

- Notifications.
- Admin summary reports.
- LGD location import support.
- JUnit/Spring Boot backend tests.
- SRS and syllabus documentation.

## Software Engineering Syllabus Mapping

The project maps to major Software Engineering syllabus units:

- Unit I: Software Engineering paradigms.
- Unit II: Requirements engineering.
- Unit III: Agile methodology.
- Unit IV: Static and dynamic interaction modeling.
- Unit V: Software architecture design.
- Unit VI: Design patterns.

Full mapping is available in:

- [docs/syllabus-alignment.md](docs/syllabus-alignment.md)

## SRS Documents

The project includes a formal Software Requirement Specification:

- [docs/srs-smart-hospital.docx](docs/srs-smart-hospital.docx)
- [docs/srs-smart-hospital.pdf](docs/srs-smart-hospital.pdf)
- [docs/srs-smart-hospital.html](docs/srs-smart-hospital.html)

The SRS includes:

- Abstract.
- Introduction.
- Problem statement.
- System overview.
- Requirement engineering methodology.
- Functional requirements.
- Non-functional requirements.
- Constraints.
- Hardware and software requirements.
- Conclusion.

## Architecture

The system follows a layered client-server architecture.

```text
Browser
  ↓
React Frontend
  ↓
Axios API Clients
  ↓
Spring MVC Controllers
  ↓
Spring Security JWT Filter
  ↓
Services
  ↓
Spring Data JPA Repositories
  ↓
Hibernate
  ↓
MySQL Database
```

AI triage uses a separate service while preserving Spring Boot as the security and business-logic layer:

```text
React -> Spring Boot -> FastAPI -> Gemini
FastAPI -> Spring Boot -> MySQL doctor lookup -> React
```

Doctor medical-record Q&A uses local retrieval before Gemini:

```text
React -> Spring Boot -> JWT + doctor authorization -> MySQL authorized records
Spring Boot -> FastAPI -> SentenceTransformers -> FAISS -> retrieved chunks -> Gemini
Gemini -> FastAPI -> Spring Boot -> React
```

Doctor clinical-note drafting uses Gemini structured output without changing the save workflow:

```text
Doctor -> React -> Spring Boot JWT + doctor check -> FastAPI -> Gemini structured draft
Spring Boot -> React preview -> doctor applies/edits -> existing Complete Visit API -> MySQL
```

Prescription OCR uses local OCR before Gemini and remains draft-only:

```text
Doctor -> React image upload -> Spring Boot JWT + file validation -> FastAPI -> Tesseract OCR -> Gemini structured draft
Spring Boot -> React preview -> doctor applies/edits -> existing Complete Visit API -> MySQL
```

Voice triage transcribes locally before reusing the existing triage flow:

```text
Patient -> React MediaRecorder -> Spring Boot JWT + audio validation -> FastAPI -> faster-whisper transcript
React editable symptoms -> Spring Boot triage -> FastAPI -> Gemini -> Spring doctor lookup -> React
```

Follow-up reminders are human-confirmed notifications:

```text
Doctor -> React Complete Visit notes -> Spring Boot authorization -> FastAPI -> Gemini follow-up extraction
Spring Boot date calculation -> React doctor review -> Spring Boot creates Notification -> MySQL
```

Architecture qualities:

- Modular frontend pages and reusable components.
- Centralized API clients.
- Separated backend controllers, services, repositories, security, and entities.
- Role-based access control.
- Relational database persistence.
- Automated Spring Boot service tests.

## Design Patterns Used

- MVC-style architecture: React views, Spring MVC controllers, JPA entities.
- Facade: frontend API modules hide Axios details.
- Adapter: API client adapts Axios and token storage.
- Chain of Responsibility: Spring Security filter chain.
- Repository: Spring Data JPA repositories encapsulate persistence operations.
- DTO mapper: response mapper separates entity persistence from API response shape.

## Suggested PPT Structure

Use this slide order for presentation:

1. Title Slide
   - Project name
   - Team members
   - Guide/department details

2. Problem Statement
   - Manual scheduling issues
   - Record access problems
   - Need for role-based hospital system

3. Objectives
   - Real slot-based appointment booking
   - Digital medical records
   - Doctor availability management
   - Secure patient/doctor/admin access

4. System Users
   - Patient
   - Doctor
   - Admin

5. Tech Stack
   - React, Tailwind, Spring Boot, Spring Data JPA, Hibernate, MySQL, JWT

6. System Architecture
   - Browser to React to Spring Boot to Hibernate to MySQL

7. Database Design
   - User, Patient, Doctor, Specialization, Availability, Appointment, Record, Prescription, Notification

8. Patient Module
   - Book, reschedule, cancel, delete appointments
   - View records and prescriptions

9. Doctor Module
   - Add availability
   - View appointments
   - Complete visit
   - Create record and prescription

10. Admin Module
    - Dashboard
    - Reports
    - Monitoring

11. Key Workflows
    - Booking workflow
    - Doctor visit completion workflow

12. Security
    - JWT
    - bcrypt
    - Role-based access
    - Data scoping

13. Testing
    - JUnit and Spring Boot Test
    - Tested workflows

14. Output Screens
    - Login/Register
    - Patient dashboard
    - Appointment page
    - Doctor dashboard
    - Medical records
    - Admin dashboard

15. Conclusion and Future Scope
    - Current achievements
    - Payment, video consultation, lab integration, analytics

## Suggested Report Structure

Use this order for a written report:

1. Cover page
2. Certificate or declaration
3. Acknowledgement
4. Abstract
5. Introduction
6. Problem statement
7. Objectives
8. Scope
9. Requirement analysis
10. Functional requirements
11. Non-functional requirements
12. System design
13. Architecture diagram
14. Database design
15. Module description
16. Implementation details
17. Testing
18. Result screenshots
19. Conclusion
20. Future scope
21. References

## Suggested Screenshots for PPT and Report

Capture these screens:

- Landing page.
- Login page.
- Registration page with role selection.
- Patient dashboard.
- Appointment booking with real slots.
- Appointment reschedule/cancel/delete actions.
- Doctor dashboard.
- Doctor availability form.
- Doctor complete visit form.
- AI clinical note draft preview inside Complete Visit.
- Medical records page with prescription.
- Doctor medical record Q&A assistant.
- Admin dashboard.
- Backend test output.

## Future Scope

- Payment gateway for consultation fees.
- Video consultation.
- Lab test integration.
- Insurance claim processing.
- File upload for reports and prescriptions.
- SMS/email reminders.
- Doctor rating and feedback.
- Advanced admin analytics.
- Audit logs for medical record access.
- Deployment with HTTPS and production database backups.

## Viva Points

- The project is not only CRUD; it has real role-based workflows.
- Patients book only real doctor availability slots from the database.
- Doctors can complete appointments and create linked records and prescriptions.
- Deleting an appointment removes it from both patient and doctor views because it is deleted from the database.
- JWT and bcrypt secure authentication.
- Patient privacy is enforced through backend query scoping.
- The architecture is layered and maintainable.
- The project includes SRS, syllabus alignment, API documentation, and automated tests.


## Administration Portal

The React portal at `/admin` uses the existing Spring Boot/JPA backend. It provides database counts,
manual doctor verification, doctor/patient account management, appointment and village-schedule monitoring,
consultation receipts, reports, CSV exports, and append-only admin audit logs. The portal displays operational
metadata and record counts; it does not load clinical diagnoses or prescriptions into administrative pages.

### Migration command

For the existing **MySQL 8** database, stop the backend, take your normal database backup, and run from
`backend-springboot` (enter the database password at the prompt):

```sh
mysql -u root -p arogya_rural --execute="source migrations/001_admin_portal.sql"
```

Use your configured database/user names. The additive script checks columns/indexes before adding them,
creates missing tables, preserves records, and can be rerun. It prints completed actions. MySQL DDL commits
individually; if an existing conflicting registration prevents a unique index, correct that conflict and rerun.
The client closes its connection when finished. No force sync, database recreation, or automatic approval of
existing doctors occurs. Older doctors become pending and missing registration fields display as Not provided.
Existing appointment locations are backfilled only when a matching published slot still exists; unknown
historical creation dates stay null. New appointments snapshot the consultation location.

This checkout has no Express backend or `migrate:rural` npm script. Consequently the migration is SQL,
not an npm command. The application's existing Hibernate `ddl-auto=update` also supports additive development
schema updates. The explicit SQL migration is MySQL-specific; PostgreSQL deployments must use their existing
Hibernate schema-update configuration or a separately reviewed PostgreSQL migration.

### Controlled administrator creation

Existing admin accounts continue to work. Public registration rejects `role=admin` with 403.
There is no public admin-creation API. For a local bootstrap, set environment variables securely:

- `BOOTSTRAP_ADMIN_EMAIL`
- `BOOTSTRAP_ADMIN_PASSWORD` (at least 12 characters)

Then run once from `backend-springboot`:

```sh
mvn spring-boot:run -Dspring-boot.run.profiles=bootstrap-admin
```

Stop after the bootstrap completion message and restart normally without this profile. Existing credentials
are never overwritten; an existing non-admin account is never elevated. No credentials are hard-coded.
For a fictional demonstration doctor only, also set `BOOTSTRAP_DEMO_DOCTOR=true` and
`BOOTSTRAP_DEMO_PASSWORD` (at least 12 characters). This creates `demo-doctor@example.invalid`, a verified
fictional profile whose council/registration values explicitly say DEMO. No existing seeded credentials change.
Remove the bootstrap environment variables after use.

### Doctor verification workflow

1. Register as Doctor with specialization, qualification, experience, fee, council, claimed registration number,
   and registration state. Registration year is optional. Council + number must be unique.
2. Log in while pending. On the dashboard/profile, save corrected professional details and upload a medical
   registration certificate. Qualification/other professional certificates are optional.
3. Submit for review. An admin reviews the detail page and securely views/downloads documents, records an
   optional note/reference URL, and approves or rejects with a required reason.
4. A rejected doctor can correct details, replace documents, and resubmit. Approved details/documents are locked.
5. Approval creates a notification, audit entry, verification timestamp, reviewer ID, and permanent Provider ID.
   Verified active doctors may publish schedules and receive bookings. Backend guards enforce these rules.

**Arogya Rural Provider ID is an internal platform identifier and is not a government medical registration number.**
It is generated once as `AR-DR-YYYY-XXXXXX`, using the approval year and zero-padded database Doctor ID.
It appears separately from the claimed council registration on doctor cards/profiles, appointments,
prescription print views, admin lists, and consultation receipts.

**Doctor authenticity is manually reviewed by an administrator based on submitted professional information and
documents. The application does not claim automatic government-registry verification unless such an integration
is explicitly implemented.** No such integration is implemented here.

Verification uploads are private files in `backend-springboot/uploads/doctor-verification/` when running from
that directory. Configure `VERIFICATION_UPLOAD_DIRECTORY` to an absolute persistent directory in deployment.
Back up this directory with the database. PDF/JPG/JPEG/PNG files are limited to 5 MB, checked by MIME type,
extension and signature, and stored under random filenames. Owner/admin authenticated endpoints deliver them;
no static directory is exposed. No Aadhaar/PAN documents are requested. No npm/Maven dependencies were added.

### Account suspension

Admins may suspend/reactivate doctors or patients with an optional reason. Suspension blocks existing JWTs
on subsequent requests, hides doctor discovery/schedules, and prevents new bookings. The admin sees the count
of future booked appointments and a link to review them. Suspension does not cancel them or delete history.
The legacy appointment DELETE endpoint now cancels and retains a booked appointment; completed visits cannot
be deleted or reopened.

### Billing / receipt tracking

Completing an appointment creates one invoice in the same transaction, with a write lock and unique
appointment constraint. Repeating completion does not duplicate the invoice. Invoice numbers are
`AR-BILL-YYYY-XXXXXXXX` using appointment ID; consultation fee and Provider ID are snapshots.
Admin Billing tracks unpaid/paid/waived states and supports Browser Print / Save as PDF.
This is payment status tracking, not a payment gateway. No taxes, insurance, or online collection are added.

### Reports and audit logs

Admin reports aggregate accounts, verification states, appointment statuses, schedules, village counts,
specializations, and billing amounts in the database. Filters accept from/to dates. Account totals use account
creation dates, appointments/invoices use consultation dates, schedules use visit dates, and the total medical
record count remains all-time. CSV exports apply current filters and neutralize spreadsheet formulas.
Audit logs capture verification decisions, account status changes, and payment changes with actor, target,
timestamp, previous/new status and reason. Normal APIs cannot update/delete audit rows. No passwords, tokens,
clinical records or document contents are placed in audit metadata.

See [Admin Portal delivery and manual checks](docs/admin-portal.md) and [API reference](docs/api.md).

## Workflow enhancements

See [implementation, migration, verification and backup guide](docs/workflow-enhancements.md) and [exact file manifest](docs/workflow-enhancement-files.md). Apply the new workflow migration before restarting an existing database. The guide records tested behavior and outstanding browser/production checks.

## Calling and follow-up system

See the [voice-agent implementation and setup guide](docs/voice-agent/README.md), [continuation checkpoint](docs/voice-agent/IMPLEMENTATION_STATUS.md), and [verification report](docs/voice-agent/TEST_REPORT.md). Calls default to disabled. Structured mock workflows, restricted conversational tools, authenticated rescheduling proposals and synthetic demos are included; live provider/language validation remains separate. Apply manual migrations 003 and 004 only after backup and review. Frontend tooling requires Node 22.12+.
#   A r o g y a _ s e t u 
 
 

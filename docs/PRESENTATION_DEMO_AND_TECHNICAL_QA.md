# Arogya Rural: Presentation Demo and Technical Q&A

Use this document as a speaking guide. The safest presentation order is **doctor publishes a visit → patient discovers and books it → doctor completes the consultation → patient sees the resulting record, prescription, and notification → admin sees the updated totals**. This order proves that the modules share real database data.

## 1. Thirty-second introduction

> Arogya Rural is a role-based rural healthcare platform for patients, doctors, and administrators. Doctors publish village-specific visits, patients book real available slots, and completed consultations create secure medical records and digital prescriptions. The system also includes AI-assisted triage, clinical-note drafting, prescription OCR, record Q&A, voice transcription, and follow-up reminders. React provides the user interface, Spring Boot owns security and business rules, MySQL stores the data, and a separate FastAPI service handles AI workloads.

## 2. Services and URLs

| Service | URL | Purpose |
|---|---|---|
| React/Vite frontend | `http://127.0.0.1:5173` | Browser UI for all roles |
| Spring Boot backend | `http://127.0.0.1:5001` | REST API, security, validation, workflows, and persistence |
| Backend health | `http://127.0.0.1:5001/health` | Returns `{"status":"ok"}` |
| FastAPI AI service | `http://127.0.0.1:8000` | AI, OCR, voice, embeddings, and RAG operations |
| AI health | `http://127.0.0.1:8000/health` | Confirms that the AI service process is available |
| MySQL | `localhost:3306` | Persistent relational database |

## 3. Start the project on Windows

Start MySQL first. Then open three PowerShell terminals at the project root.

### Terminal 1: AI service

```powershell
cd ai-service
.\.venv-win\Scripts\python.exe -m uvicorn app.main:app --host 127.0.0.1 --port 8000
```

### Terminal 2: Spring Boot backend

```powershell
cd backend-springboot
$env:JAVA_HOME='C:\Program Files\Java\jdk-21'
..\apache-maven-3.9.11\bin\mvn.cmd spring-boot:run '-Dspring-boot.run.profiles=local' '-Dspring-boot.run.arguments=--server.address=127.0.0.1'
```

Wait for `Started ArogyaRuralApplication` and `ACCEPTING_TRAFFIC`.

### Terminal 3: React frontend

```powershell
cd frontend
npm.cmd run dev -- --host 127.0.0.1 --port 5173 --strictPort
```

Open `http://127.0.0.1:5173`.

### Quick health check

```powershell
curl.exe http://127.0.0.1:5001/health
curl.exe http://127.0.0.1:8000/health
```

## 4. Prepare before entering the presentation room

Do this once before the presentation, rather than spending demo time entering setup data.

1. Create three clearly named local accounts: one doctor, one patient, and one admin. Use presentation-only credentials and keep the password outside this repository.
2. Give the doctor and patient the **same village**. A patient’s Village Visits screen filters schedules using the registered state, district, taluka, and village.
3. Give the doctor a recognizable specialization such as General Medicine.
4. Keep two browser sessions ready: a normal window for the doctor and an incognito/private window for the patient. Keep the admin account logged out until its segment.
5. Publish at least two future slots. Use one for the live booking and keep one unused as a backup.
6. Keep one already-booked appointment as a backup for the Complete Visit demonstration.
7. Prepare these short inputs in a text file so typing does not slow the demo:
   - Symptoms: `Fever, dry cough and body pain for two days.`
   - Visit reason: `Fever and cough for two days.`
   - Rough notes: `Fever for two days, mild dehydration, no breathing difficulty. Advise fluids, rest and paracetamol. Review after three days if fever continues.`
   - Diagnosis: `Viral fever`
   - Treatment: `Hydration, rest and symptomatic care`
   - Medicines: `Paracetamol 500 mg`
   - Dosage: `One tablet after food, twice daily for three days`
8. Do not use real patient information. All names and clinical details should be fictional.

## 5. Recommended 10–12 minute live demo

### Part A: problem and landing page — 45 seconds

1. Open the landing page.
2. Explain the problem: rural patients need village-specific schedules, reliable booking, and portable digital records.
3. Point out the three roles and the main features.
4. Say: “The data shown in the dashboards comes from MySQL through the Spring Boot API; it is not static demo data.”

### Part B: doctor publishes a village visit — 90 seconds

1. Log in as the doctor.
2. Briefly show the doctor dashboard: appointment queue, upcoming village visits, records, and quick actions.
3. Open **Village Schedule**.
4. Select state → district → taluka → village from the LGD-backed dependent dropdowns.
5. Choose a future date and a clear time range such as 10:00–10:30.
6. Click **Publish Schedule**.
7. Point out that the saved visit appears immediately in the schedule list.

Say: “The backend verifies that the authenticated doctor owns the schedule, validates the location and time, and persists it in `doctor_availability`.”

### Part C: patient discovers and books that real slot — 2 minutes

1. Switch to the patient window.
2. Show **Doctors Visiting Your Village**. The doctor’s new visit should appear because both accounts use the same location.
3. Open **Find Doctors** to show specialization, name, location, and availability filtering.
4. Open **Appointments**.
5. Select the doctor, the published date, and the open slot.
6. Enter the visit reason and click **Confirm Appointment**.
7. Show the appointment in the **Upcoming** tab.
8. Open **Notifications** and show the booking notification.

Say: “A patient cannot invent an arbitrary time. The selected time must match an unbooked availability row for that doctor and date.”

### Part D: AI triage and voice — 90 seconds

1. Open **AI Health Assistant** as the patient.
2. Select English, Hindi, or Marathi.
3. Paste the prepared symptom text and click analyze.
4. Show urgency, recommended specialization, warning signs, and matching doctors.
5. If microphone permission and the local Whisper model are already tested, record one short sentence and show the editable transcript. Otherwise explain the voice path without downloading a model live.
6. Point out the visible disclaimer that this is preliminary guidance, not a diagnosis.

Say: “Spring Boot supplies only the symptom text and allowed specialization names. The response is validated, and an unknown specialization is rejected or replaced by a safe fallback. Patient medical records are not sent into symptom triage.”

### Part E: doctor completes the booked consultation — 3 minutes

1. Return to the doctor window and refresh **Appointments** or the dashboard.
2. Locate the patient’s booked appointment and choose **Complete Visit**.
3. Select the appointment/patient in the completion form.
4. Paste the rough notes into the **AI Clinical Note** assistant and generate a draft.
5. Review the draft before applying it. Emphasize that AI never saves the final record automatically.
6. Enter or verify diagnosis, treatment, notes, visit date, medicines, and dosage.
7. Click **Complete Visit**.
8. Show that the appointment moves to **Completed**, a medical record is created, and the prescription is linked to it.
9. If the follow-up assistant suggests a date, review it and explicitly create the reminder.

Say: “The doctor remains responsible for the final record. AI produces drafts; the normal authenticated Spring Boot workflow performs the database write.”

### Part F: records, prescription, RAG, and patient result — 2 minutes

1. As the doctor, open **Medical Records** and show the new record.
2. In the record Q&A assistant, select the patient and ask: `What treatment and medicines were prescribed?`
3. Explain that the RAG service retrieves only the authorized patient’s record chunks and returns source references.
4. Open **Prescriptions** and use **Print** to show the printable digital document.
5. Switch to the patient and show the same record and prescription in the patient-scoped views.
6. Show the follow-up or record notification and mark it read.

### Part G: admin dashboard — 45 seconds

1. Log out and sign in as admin.
2. Show total users, doctors, appointments, records, upcoming visits, and specialization summary.
3. Explain that the admin endpoints are protected with the `ADMIN` role and aggregate database data.

### Closing line — 15 seconds

> The project demonstrates one connected healthcare lifecycle: a doctor publishes a rural visit, a patient discovers and books a valid slot, the doctor completes the consultation, and the patient receives a lasting digital record, prescription, and follow-up communication.

## 6. What each technology is used for

| Technology | Use in this project | Why it fits |
|---|---|---|
| React 18 | Pages, components, forms, role dashboards, and state-driven UI | Reusable components and fast client-side navigation |
| React Router | Public, protected, and role-specific routes | Central route protection and clear navigation |
| Axios | Calls the Spring Boot REST API and attaches JWT tokens | Centralized request and error handling |
| Tailwind CSS | Responsive visual design | Consistent utility-based styling |
| Vite | Frontend development server and production build | Fast development and compact build tooling |
| Java 17+ / Spring Boot 3 | Main backend application | Mature validation, security, transactions, and REST support |
| Spring MVC | REST controllers and request/response handling | Clean HTTP API layer |
| Spring Security | Authentication filter chain and role authorization | Protects routes before business logic runs |
| JWT / JJWT | Stateless login token | Lets the API authenticate each request without server sessions |
| BCrypt | Password hashing | Stores one-way password hashes rather than plaintext passwords |
| Spring Data JPA | Repository abstraction | Reduces database boilerplate while retaining domain entities |
| Hibernate | Object-relational mapping | Maps Java entities and relationships to MySQL tables |
| MySQL | Persistent operational data | Relational integrity for users, appointments, records, and prescriptions |
| HikariCP | JDBC connection pooling | Reuses database connections efficiently |
| ModelMapper and response mapper | Entity-to-DTO response conversion | Keeps persistence objects separate from API response shapes |
| FastAPI | Separate Python AI microservice | Keeps Python ML libraries outside the core Java service |
| Pydantic | AI request and structured-response validation | Rejects malformed or unsafe model output |
| Google GenAI / Gemini | Triage, note drafting, prescription structuring, record answers, and follow-up extraction | Generates constrained structured drafts and responses |
| Sentence Transformers | Converts questions and record chunks into embeddings | Enables semantic similarity search |
| FAISS | In-memory vector similarity search | Retrieves the most relevant medical-record chunks for RAG |
| Tesseract + pytesseract | Extracts text from prescription images | Performs OCR locally before structured extraction |
| faster-whisper | English, Hindi, and Marathi speech transcription | Local speech-to-text keeps audio processing under application control |
| JUnit 5, Mockito, Spring Boot Test, H2 | Automated backend testing | Tests service rules and workflows without modifying the local MySQL data |
| LGD location CSV | State, district, sub-district, and village master data | Provides real Indian administrative-location dropdowns |

## 7. Architecture and request flow

```text
Browser / React
      |
      | HTTPS/JSON + JWT
      v
Spring Boot Controllers
      |
      v
Spring Security -> Services -> JPA Repositories -> Hibernate -> MySQL
                         |
                         | only for AI-assisted operations
                         v
                     FastAPI
            /------------|-------------\
        Gemini     local OCR/voice    embeddings + FAISS
```

The design intentionally keeps Spring Boot as the trust boundary. It checks the JWT, role, record ownership, input size, and business rules before calling FastAPI. FastAPI does not directly read MySQL.

### Example: booking flow

1. React sends the selected doctor, date, start time, and reason with a bearer token.
2. the JWT filter validates the token and creates the authenticated principal.
3. `AppointmentService` resolves the patient from that principal.
4. It verifies the doctor exists and the requested time matches a real availability record.
5. It checks that the slot is not already booked.
6. JPA saves the appointment in a transaction.
7. Notifications are created for the patient and doctor.
8. A DTO is returned; JPA entities are not serialized directly.

## 8. Main modules

| Module | Responsibility |
|---|---|
| Authentication | Registration, login, current-user identity, BCrypt, and JWT creation |
| Location | Imports and serves state → district → taluka → village options |
| Doctor | Doctor listing and specialization filtering |
| Availability | Doctor-owned village visit publication and deletion |
| Appointment | Booking, rescheduling, cancellation, deletion, and status tracking |
| Medical record | Doctor-created diagnosis, treatment, notes, and visit history |
| Prescription | Medicines and dosage linked to a medical record, doctor, and patient |
| Notification | User-scoped booking, schedule, record, prescription, and follow-up messages |
| Reports | Admin-only totals and specialization summaries |
| AI triage | Symptoms → urgency → valid specialization → available doctors |
| Clinical notes | Rough consultation text → doctor-reviewed structured draft |
| Prescription OCR | Image → local OCR text → structured doctor-reviewed draft |
| Voice | Audio → local Whisper transcript → editable symptom text |
| Medical-record RAG | Authorized records → chunks → embeddings/FAISS → grounded answer |
| Follow-up | Consultation notes → suggested timing → doctor-confirmed notification |

## 9. Database relationships

- `User` stores identity, email, password hash, role, and timestamps.
- A user can have one `Patient` profile or one `Doctor` profile.
- A `Doctor` belongs to one `Specialization`.
- A doctor has many `DoctorAvailability` rows.
- An `Appointment` belongs to one patient and one doctor.
- A `MedicalRecord` belongs to one patient and one doctor.
- A `Prescription` belongs to one medical record, one patient, and one doctor.
- A `Notification` belongs to one user.
- `Location` stores LGD state, district, sub-district, and village codes and names.

Important indexed columns include appointment doctor, patient, date, and status; record doctor, patient, and visit date; and availability doctor and date.

## 10. Security answer

The current security controls are:

- Passwords are hashed with BCrypt.
- JWTs are signed and checked on protected requests.
- Spring Security enforces route-level roles.
- Services also enforce ownership, such as patient-only access to the patient’s data and doctor-only access to the doctor’s records.
- DTOs prevent password hashes and internal persistence details from being returned.
- AI inputs and outputs have length, type, enum, and schema validation.
- AI drafts require human confirmation before writes.
- Triage does not send the patient’s record history to Gemini.
- OCR and voice transcription are designed to run locally.

For production, remove the development JWT fallback and require a secret manager/environment secret, disable public admin registration, restrict direct FastAPI network access, use HTTPS, add refresh-token/revocation strategy and audit logs, and enforce booking uniqueness/locking at the database level.

## 11. Is anything hardcoded?

Most environment-dependent values are configurable:

- Database host, port, name, username, and password use environment variables or a local ignored properties file.
- JWT secret and expiry are configurable.
- CORS origins, server port, AI base URL, timeouts, Gemini model, embedding model, retrieval count, and voice model/device are configurable.
- The frontend API URL uses `VITE_API_URL`.

Some domain and UI constants intentionally remain in code: supported roles/statuses, English/Hindi/Marathi language codes, INR formatting, accepted upload types, 5 MB image and 15 MB audio limits, validation lengths, dashboard display counts, and a frontend specialization list. The frontend specialization list should eventually come from a backend `/specializations` endpoint so IDs cannot drift from the database. Localhost values are development defaults, not fixed deployment requirements.

## 12. AI design answers

### Is this AI making a diagnosis?

No. Triage gives preliminary urgency and routing guidance. The UI displays a disclaimer, warning signs, and a recommendation to seek professional care. Final diagnosis and treatment are recorded by a doctor.

### What is RAG here?

Retrieval-Augmented Generation first retrieves the record chunks most relevant to a question, then asks Gemini to answer using that context. Sentence Transformers create embeddings and FAISS performs similarity search. The response includes record sources, and the Spring service provides only data that the authenticated doctor is authorized to access.

### Why use a separate FastAPI service?

Python has strong OCR, speech, embedding, and AI libraries. Separating it keeps the Spring Boot service focused on authentication, business rules, and persistence. It also allows AI components to scale or change independently.

### What happens if Gemini fails?

Triage has a safe, validated fallback that routes to General Medicine when possible and includes warning signs. Other draft features return a controlled service-unavailable response rather than writing invalid output. The core scheduling, booking, records, prescriptions, notifications, and reports do not depend on Gemini.

### How do you reduce hallucination risk?

The application uses structured schemas, allowed specialization lists, Pydantic validation, Spring-side sanitization, RAG source filtering, safe fallback responses, disclaimers, and explicit doctor confirmation before clinical data is saved.

## 13. Likely technical questions and strong answers

### Why React with Spring Boot?

React gives a responsive component-based interface, while Spring Boot provides a strong transactional and security layer. A REST boundary also lets the frontend and backend be deployed or scaled separately.

### Why MySQL instead of MongoDB?

The domain is relational: appointments connect users, doctors, patients, schedules, records, and prescriptions. MySQL gives joins, transactions, constraints, indexes, and predictable consistency for those relationships.

### Why JWT instead of server sessions?

JWT keeps API authentication stateless. Each request carries a signed identity and role, which suits a separate React client. Production would add shorter access-token lifetime, refresh-token rotation, and revocation controls.

### Authentication versus authorization?

Authentication proves who the user is during login and token validation. Authorization decides what that authenticated user may do, based on role and resource ownership.

### How are passwords secured?

Spring Security’s BCrypt encoder hashes each password with a salt. Login compares the submitted password against the hash. Plaintext passwords are never stored.

### How does role-based access work?

The JWT contains the role. Spring Security turns it into an authority such as `ROLE_ADMIN`. Route rules protect admin endpoints, and services perform finer checks for patient and doctor ownership.

### Why use DTOs?

DTOs define the public API contract, hide fields such as password hashes, avoid lazy-loading serialization problems, and let the API shape evolve separately from database entities.

### Why are service methods transactional?

A transaction treats a multi-step business operation as one unit. If validation or persistence fails, changes can roll back rather than leaving partial data.

### How is double booking prevented?

The service accepts only a real doctor availability start time and checks whether a booked appointment already uses it. A production upgrade should add a database unique constraint or pessimistic/optimistic locking to make the rule safe under two truly simultaneous requests.

### How is rural location data handled?

An importer reads the Local Government Directory CSV in batches, stores the administrative hierarchy, and records an import fingerprint so unchanged data is not imported again. The API returns dependent options for state, district, taluka, and village.

### Does the AI service access the database?

No. Spring Boot queries and authorizes the data, then sends a minimal request to FastAPI. This keeps database credentials and authorization logic in one service.

### How is patient privacy enforced?

Repositories and services scope patient queries to the authenticated patient. Doctors must be connected through an appointment or record before follow-up or record-Q&A operations. Unauthorized resources commonly return “not found” to avoid revealing their existence.

### What design patterns are present?

- Layered/MVC structure: controllers, services, repositories, entities, and DTOs.
- Repository pattern: Spring Data interfaces isolate persistence.
- Facade/adapter: frontend API modules hide Axios details.
- Chain of responsibility: Spring Security’s filter chain.
- Dependency injection: Spring and FastAPI provide collaborators.
- Mapper: entity-to-response conversion is centralized.
- Strategy-like separation: AI clients/services can be replaced behind service interfaces and boundaries.

### What testing was performed?

The current backend suite has **39 passing tests with zero failures or errors**. It covers authentication, authorization, booking, availability, record and prescription workflows, admin reports, notifications, location import/dataset behavior, triage, clinical notes, OCR validation, voice validation, record Q&A, and follow-up logic. Tests use H2 and mocks so they do not alter local MySQL data. The React production build also succeeds, and Python source compilation plus dependency checks pass.

### What are the current limitations?

- This is an academic/local deployment; HTTPS, managed secrets, backups, monitoring, and audit logging still need production setup.
- Public admin registration is convenient for the demo but must be replaced by controlled provisioning.
- Booking needs a database-level concurrency invariant.
- The frontend specialization constants should come from the backend.
- OCR requires the Tesseract executable, and the first Whisper use may need to download a model.
- AI quality and latency depend on model availability, so the UI keeps human review and safe fallback paths.

### What would you build next?

Database-enforced slot locking, controlled admin onboarding, audit logs, encrypted file storage, lab reports, teleconsultation, SMS/email reminders, deployment automation, observability, backups, accessibility testing, and a backend-driven specialization catalog.

## 14. Validation evidence as of 27 September 2026

- Frontend returned HTTP 200 on port 5173.
- Spring Boot health returned HTTP 200 on port 5001.
- FastAPI health returned HTTP 200 on port 8000.
- Spring Boot connected to local MySQL successfully.
- The location importer recognized 677,075 existing LGD location rows.
- The location API returned all 35 state/UT entries.
- Backend tests: 39 passed, 0 failed, 0 errors.
- React production build: passed; 1,605 modules transformed.
- Python compilation: passed.
- Python dependency check: no broken requirements.
- Triage endpoint: returned a valid schema-compliant safe response.
- Tesseract was not found on `PATH`; do not rely on live OCR until it is installed and tested.

## 15. Demo recovery plan

- If the UI cannot load, check the three terminals and the health URLs first.
- If booking shows no slot, confirm doctor, date, and published schedule; the appointment time must equal the schedule start time.
- If the patient cannot see a village visit, confirm all four location values match the doctor schedule.
- If an AI call is slow, explain the validated fallback/human-review design and continue with core workflows.
- If voice is slow, type the same symptom sentence and explain that faster-whisper runs locally.
- If OCR fails, state that Tesseract is an external local binary and show manual prescription entry, which is the authoritative workflow.
- If a live record cannot be completed, use the prepared booked appointment.
- Keep screenshots of the doctor schedule, confirmed appointment, completed record, prescription, notification, and admin dashboard as the final backup.

## 16. Final presentation advice

Demonstrate one connected story instead of opening every page randomly. Keep explaining the business rule proved by each click: matching village, real availability, authenticated role, database persistence, patient-scoped access, doctor review, and admin aggregation. Spend more time on the end-to-end workflow than on the landing page. When asked about a limitation, acknowledge it and name the production fix; that shows engineering judgment.

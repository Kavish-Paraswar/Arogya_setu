# Arogya Setu (Arogya Rural) – Complete Feature List

Arogya Setu connects rural patients with doctors who visit their village on a published schedule. It has three roles (**Patient**, **Doctor**, **Admin**), an AI service, and an automated phone-calling agent. It works in **English, Hindi and Marathi**.

Status column: ✅ on by default · ⚙️ needs configuration (API keys, Twilio) · 🔒 optional feature flag, off by default.

---

## 1. Public pages (no login)

| Feature | Details | Status |
|---|---|---|
| Landing page | Explains the service, with links to sign in and register | ✅ |
| Language switcher | English / हिंदी / मराठी on every page; the choice is remembered on the device | ✅ |
| Login | One login page for all roles; email + password; redirects to that role's dashboard | ✅ |
| Forgot password help | Explains that an administrator resets accounts (no email reset) | ✅ |
| Registration wizard | Multi-step: account → location → details → review | ✅ |
| Role choice at sign-up | Register as a Patient or a Doctor (admins are created by the system) | ✅ |
| Location picker | Cascading State → District → Taluka → Village dropdowns from a built-in location database | ✅ |
| Registration validation | Email format, duplicate email, password length (10+), password confirmation, required fields | ✅ |
| 404 page | Friendly "page not found" | ✅ |

## 2. Patient features

### Dashboard (`/patient`)
- Greeting, home village and quick stats: village visits, upcoming appointments, medical records, unread notifications
- **"Next 14 days in your village"** strip that marks days with a doctor visit
- Next scheduled visit card and the patient's next appointment
- Upcoming village visits and recent records
- Embedded AI symptom assistant
- "Find doctors" section and shortcut tiles

### Find doctors (`/doctors`, `/doctors/:id`)
- Search by doctor name or specialization
- Filters: specialization, location (village/taluka), availability
- Only **verified** doctors are listed (pending, rejected and suspended doctors are hidden)
- Doctor profile: specialization, qualification, experience, fee, Arogya Provider ID, medical council registration, upcoming village visits with **Book Appointment**

### Village visits (`/village-visits`)
- Published doctor visits for the patient's own registered village
- Filters: change state/district/taluka/village, date range, specialization; **Reset to my village**
- 14-day visit calendar strip
- Each visit card shows the time, doctor, location, "This week" / "Available" / "Fully booked" badges, and **Book Appointment**

### Appointments (`/appointments`)
- Booking form: specialization → doctor → date → open slot → reason
- **Booking summary** shown before **Confirm Appointment** → "Appointment Confirmed"
- Double-booking prevention: a booked slot disappears for everyone else
- **Reschedule** to another open slot
- **Cancel** with confirmation; history is kept
- Status tabs Upcoming / Completed / Cancelled with counts, plus a date filter

### Medical records, prescriptions and receipts
- `/records`: consultation history (diagnosis, treatment, notes, medicines, dosage) with keyword and date search, and **Print**
- `/prescriptions`: digital prescription cards with **Print** (includes the doctor's Provider ID)
- `/receipts`: consultation invoices with payment status; **View receipt**, **Print / Save as PDF**, and the note "This invoice is not proof of payment"

### AI Symptom Assistant (`/ai-assistant`)
- Describe symptoms by typing or by **voice recording** (English/Hindi/Marathi transcription)
- Choose the answer language (English/Hindi/Marathi)
- Result: urgency meter (Low → Emergency), recommended specialization (only from specializations that exist in the system), reason, next step, warning signs
- **Emergency detection** in all three languages and romanised Hindi, which always works even without the AI. It shows a red box with **Call 108** and a `tel:108` link.
- Lists **matching doctors** with **View Schedule** and **Book Appointment**
- **Read Response** reads the answer aloud (browser speech)
- Safety disclaimer: guidance only, not a diagnosis

### Calls & follow-ups (`/communications`)
- **Calling preferences:** phone with country code, timezone, calling language, calling window (call after / before), consent checkbox
- Editing the phone number automatically clears consent; **Withdraw calling consent** button
- **Call Agent (self-service call):** press **Call Me** → the phone rings → enter the 6-digit code shown on screen → keypad menu:
  - 1 Medical history · 2 Book an appointment · 3 Village doctor visits · 4 Upcoming appointments · 5 Staff call back
  - 6/7 More/previous · 8 Repeat · 0 Main menu · 9 End call
- Booking by phone, with slot locking so phone and web bookings can't collide
- Recent calls list, follow-up reminders, callback requests, call history
- Confirm reschedule proposals that came from calls

### Notifications (`/notifications`)
- Booking, cancellation, reschedule and new-record notifications
- Unread badge on the top-bar bell and the sidebar; **Mark as read**, **Mark all as read**, **Open related page**, pagination

### Profile (`/profile`)
- Edit name, age, gender, phone, address and blood group (plus allergies 🔒)
- Preferred language, which switches the whole UI
- Change password (current password required; new one 10+ characters); signs you out afterwards

## 3. Doctor features

### Verification (shown until approved)
- Professional details: specialization, qualification, experience, fee, medical council, registration number, state and year
- Upload documents: **registration certificate** (required), qualification, other
  - PDF/JPG/PNG only, 5 MB limit, file content checked against its type
  - **View** / delete uploaded files
- **Submit / Re-submit for Review**, with a progress timeline: account created → details → certificate → submitted → administrator decision
- Rejected doctors see the rejection reason and can fix their details and re-submit
- Scheduling is locked until the doctor is verified

### Dashboard (`/doctor`)
- Today's timeline with a "Now" marker, the next patient card, stats, recent appointments and recent medical notes
- **Start visit** opens the **Complete Visit** form

### Complete Visit form
- Visit date, diagnosis, treatment, prescription (medicines + dosage) and notes
- Validation: required fields; "Enter both medicines and dosage instructions"
- Completing a visit creates the medical record, the prescription and the invoice, and marks the appointment completed
- **AI Clinical Note Assistant:** rough notes → **Generate AI Draft** (marked "Draft only") → **Apply to Form** → **Confirm Apply**, or **Discard**
- **AI Prescription Digitizer (OCR):** upload a photo of a paper prescription (PNG/JPG, 5 MB) → **Extract Draft** → structured medicines (dosage, frequency, duration, instructions) plus the raw text → **Apply to Form**
- **AI Follow-Up Suggestion:** **Generate Follow-Up Reminder** → suggested date and message (editable; past dates rejected) → **Create Reminder**, which can trigger an automated reminder call
- Allergy warnings for prescribed medicines 🔒 and a pre-visit AI summary 🔒

### Village schedule (`/doctor/schedule`)
- Publish a visit: State → District → Taluka → Village, date, start/end time, with a live preview
- Validation: no past dates, end time after start time, no duplicate slots
- **Delete Visit** (cancels it and keeps history; blocked if the slot is booked)
- Schedule list split into Today / Upcoming / Past, with a date filter
- **Leave planner:** preview which bookings a leave affects, then apply leave and explicitly cancel the affected appointments

### Records & prescriptions
- `/records`: patient records with search
- **AI Medical Record Assistant:** choose a patient and ask questions, or use quick prompts (Summarize medical history, Recent medications, Previous diagnoses, Last consultation summary)
  - Answers come only from that patient's records and show **Sources**
  - It won't invent missing data (retrieval-augmented: sentence-transformers + FAISS)
- `/prescriptions`: issued prescriptions with **Print**

### Also
Appointments queue, notifications, profile (shows the Provider ID), and the Calls & follow-ups page (mark follow-ups completed, resolve callbacks with a note).

## 4. Admin features (`/admin`)

| Area | Features |
|---|---|
| Overview | KPI tiles (patients, doctors by status, appointments by status, schedules, records, bills, paid/unpaid amounts, rates), trend chart, specialization summary, Pending Verification Queue, recent registrations, today's appointments, upcoming schedules, recent admin actions |
| Doctor verification | List, filter and search; open a doctor; **View/Download** documents; **Approve** (with a manual review note and an optional official reference URL), which issues a Provider ID like `AR-DR-2026-000001`; **Reject** (reason required) |
| Patients | List and filter (status, village, taluka); detail view with activity counts |
| Account control | **Suspend / Reactivate** doctors and patients (history is kept; warns about future bookings) |
| Password recovery | **Reset account password**: needs the admin's own password, the new password typed twice, and an "I have verified this account holder" tick; all old sessions are signed out |
| Appointments | All appointments, filtered by doctor, patient, status, date range, village/taluka/district |
| Village schedules | All published visits, filtered by doctor, date, period, location |
| Billing | Invoices with payment status tracking: **Mark paid / unpaid / waived**, **Print / Save as PDF** (no online payment collection) |
| Audit logs | Every admin action (verify, reject, suspend, reactivate, bill status, password reset), filtered by action, target, date and admin |
| Reports (`/admin/reports`) | Date-range summary, village schedule counts, specialization stats; **Clear dates** |
| AI insights 🔒 | No-show risk, village demand forecast, triage trends |
| Shared list tools | Filter chips with ×, **Clear filters**, `/` jumps to Search, pagination, filters stored in the URL (shareable), **Export filtered CSV** (doctors, appointments, billing) |
| Calls dashboard | Live vs mock mode banner, **Enable/Disable calling** (master switch), call metrics (today, 7 days), job list with cancel/retry, callbacks (assign staff, resolve), patient contact verification, number suppression review, metrics CSV export |

## 5. Calling agent (Twilio) ⚙️

- Patient-requested **self-service calls** with a 6-digit on-screen code check
- Automated **reminder and follow-up calls**, sent only to patients who have consented and only inside their calling window and timezone
- Keypad menus in English, Hindi and Marathi
- A background worker checks for due calls (every 30 s), with a retry policy; calls rejected by the provider are closed instead of blocking
- Twilio webhooks (voice, gather, status) with signature checks; a trial-account mode cross-checks each call with the Twilio API
- Calling stays off until all Twilio settings are present, and an admin can switch it off globally
- Mock provider for demos, simulated verification for testing, daily data clean-up

## 6. AI service (FastAPI, Gemini) ⚙️

| Service | Used by |
|---|---|
| Symptom triage + red-flag emergency screen | Patient AI assistant |
| Voice transcription (faster-whisper) | Voice symptom input |
| Clinical note drafting | Doctor visit form |
| Prescription OCR (Gemini vision) | Doctor visit form |
| Follow-up analysis | Doctor visit form |
| Medical-record Q&A (RAG with FAISS) | Doctor records page |
| Explain prescription simply 🔒 | Prescription card |
| Pre-visit appointment summary 🔒 | Doctor visit |
| No-show scoring / insights 🔒 | Admin insights |
| Calling-agent conversation endpoints | Phone agent |

Every AI answer is labelled a draft or guidance. If the AI is unavailable, the app falls back to a safe answer or a clear "temporarily unavailable" message. AI calls are protected by a shared secret between the API and the AI service.

## 7. Platform-wide

- **Security:** JWT login, role-based access (patients, doctors and admins can each see only their own pages), patients can't see each other's records or receipts, hashed passwords, suspended accounts can't sign in
- **Languages:** full English/Hindi/Marathi UI, plus Hindi/Marathi AI answers and voice
- **Mobile:** bottom navigation bar (4 items + More sheet with every page, language and logout); admin tables scroll sideways
- **Accessibility:** keyboard navigation, visible focus rings, screen-reader labels, ARIA roles on alerts and status messages
- **UX:** loading skeletons, toast messages, empty states, printable pages
- **Data:** location database import, default specializations seeded on first start, admin account created from environment settings
- **Deployment:** Render Blueprint (static web, Docker API, Python AI service, PostgreSQL); MySQL and H2 work locally; health check endpoint

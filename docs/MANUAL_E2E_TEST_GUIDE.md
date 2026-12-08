# Arogya Setu – Manual End-to-End Test Guide (phase by phase)

This guide tests every feature in [FEATURES.md](FEATURES.md) by hand, in the order a real day would go. A doctor joins, an admin approves them, the doctor publishes visits, patients book, the doctor treats them, billing is settled, and phone calls follow up. **Run the phases in order:** each one creates what the next one needs.

For each step:
- Tick it when the **Expected** result matches.
- If it doesn't, log it in the [Bug log](#bug-log) with a screenshot.
- Tags: **[AI]** needs Gemini working · **[CALL]** needs Twilio · **[FLAG]** an optional feature that must be switched on first.

Plan for about 4–5 hours for the whole guide. Phases 0–9 cover the core product (about 2.5 h).

---

## Phase 0 – Preparation (15 min)

### 0.1 Pick where you test
| | Live (Render) | Local |
|---|---|---|
| Website | https://arogya-setu-web.onrender.com | http://localhost:5173 |
| API | https://arogya-setu-api.onrender.com | http://localhost:5001 |
| AI service | https://arogya-setu-ai-us.onrender.com | http://localhost:8000 |

### 0.2 Wake the services (live only)
Free Render services sleep after about 15 minutes idle, and the first request can take **up to 60 s**.
- [ ] Open `https://arogya-setu-ai-us.onrender.com/health` → `{"status":"ok"...}`
- [ ] Open the website and wait until the login page loads. Then sign in once with any account to wake the API. If "Signing in..." hangs, wait 60 s and try again.

### 0.3 Check the settings that AI and calling depend on
In Render → **arogya-setu-ai-us** → Environment:
- [ ] `GEMINI_API_KEY` is set
- [ ] `GEMINI_MODEL=gemini-2.5-flash` (3.7 keeps failing with "high demand" errors; 3.5 is too slow)
- [ ] `GEMINI_TIMEOUT_SECONDS=15` and `GEMINI_RETRIES=2` (a stuck text call is retried quickly)
- [ ] `GEMINI_MEDIA_TIMEOUT_SECONDS=60` and `GEMINI_MEDIA_RETRIES=0` (prescription photos and voice take longer)
- [ ] `RAG_EMBEDDING_ENGINE=gemini` and `VOICE_ENGINE=gemini` (the local models exceed the free plan's memory)
- [ ] `RAG_HYBRID=false`, `RAG_TOP_K=4`, `RAG_LINKED_CHUNKS=2` (chosen from the RAG evaluation; see DEPLOYMENT.md 6a)
- [ ] As admin, open `/api/admin/ai/status?probe=true`: `aiService.reachable` is true, `probe.generation.outcome` and `probe.embeddings.outcome` are `ok`

In Render → **arogya-setu-api** → Environment (for Phase 11 calling):
- [ ] `TWILIO_ACCOUNT_SID`, `TWILIO_AUTH_TOKEN` and `TWILIO_FROM_NUMBER` are set
- [ ] `PUBLIC_BASE_URL=https://arogya-setu-api.onrender.com` (**not** an ngrok URL; ngrok is only for local)
- [ ] Your test phone number is a **verified caller ID** in Twilio (required on a trial account)

> If the AI settings aren't fixed, every **[AI]** step will show fallback or "temporarily unavailable" answers. Mark them BLOCKED, not FAIL.

### 0.4 Test files (keep them in one folder)
Ready-made set: `C:\Users\swara\Downloads\Arogya_test_files` (see its README.txt). All files are fictitious samples.

| File | What it is |
|---|---|
| `cert.pdf` | A small real PDF (any document) – used as a doctor certificate |
| `big.pdf` | Any PDF larger than 5 MB |
| `fake.pdf` | A text file renamed to `.pdf` |
| `rx.jpg` / `rx.png` | A clear photo of a handwritten or printed prescription (for example Paracetamol 500 mg, Cetirizine 10 mg) |
| `photo.gif` | Any GIF (an unsupported type) |

### 0.5 Accounts you will create
Use your own tag (for example today's date) so you can find them later. Use a different browser profile or incognito window for each role, so sessions don't mix.

| Code | Role | Name | Email | Password | Village |
|---|---|---|---|---|---|
| P1 | Patient | Test Patient One | `test+p1-<tag>@example.com` | `TestPass#2026` | **Village X** (e.g. Adivare, Ambegaon, Pune) |
| P2 | Patient | Test Patient Two | `test+p2-<tag>@example.com` | `TestPass#2026` | Village X |
| P3 | Patient | Test Patient Three | `test+p3-<tag>@example.com` | `TestPass#2026` | **Village Y** (e.g. Aghane, same taluka) |
| DA | Doctor | Test Doctor A | `test+da-<tag>@example.com` | `TestPass#2026` | General Medicine, fee 300 |
| DB | Doctor | Test Doctor B | `test+db-<tag>@example.com` | `TestPass#2026` | Dermatology, fee 250 |
| ADMIN | Admin | – | your admin email | your admin password | – |

Dates used below: **T** = today, **T+2** = two days from today, and so on.

---

## Phase 1 – Public pages and language (logged out) (10 min)

- [ ] 1.1 Open the website → landing page with sign-in and register links. No console errors (F12 → Console).
- [ ] 1.2 Switch the language to **हिंदी** → headings and buttons turn Hindi. Switch to **मराठी** → Marathi. Reload → the choice is kept.
- [ ] 1.3 Switch back to **English**.
- [ ] 1.4 Open `/some-wrong-page` → friendly "not found" page with a way home.
- [ ] 1.5 Open `/patient`, `/doctor` and `/admin` while logged out → each one redirects to login.
- [ ] 1.6 Login page: an empty submit is blocked; a wrong password → error message, still on login.
- [ ] 1.7 **Forgot password?** → explains that an administrator resets accounts (no email is sent).

## Phase 2 – Registration validation (15 min)

Open **Create account**.
- [ ] 2.1 Invalid email (`abc`) → can't continue
- [ ] 2.2 Password under 10 characters → can't continue
- [ ] 2.3 Password and confirmation don't match → can't continue
- [ ] 2.4 Empty name → can't continue
- [ ] 2.5 Location step: District stays disabled until State is chosen, Taluka until District, Village until Taluka
- [ ] 2.6 The Review step shows everything you entered; **Back** keeps your values
- [ ] 2.7 Note whether an **error message** tells you why Continue is disabled (known gap: often none)

## Phase 3 – Create the accounts (20 min)

- [ ] 3.1 Register **P1**: patient, village X, age 34, phone `+91…`, blood group O+, address. → lands on the patient dashboard; the village chip shows village X.
- [ ] 3.2 Log out. Register **P1 again with the same email** → "email already registered" error.
- [ ] 3.3 Register **P2** (village X) with the minimum fields → succeeds.
- [ ] 3.4 Register **P3** (village Y) → succeeds.
- [ ] 3.5 Register **DA** as a **Doctor**: General Medicine, MBBS, 5 years, fee 300, council name, registration number `TEST-<tag>-A`, state, year → lands on the doctor dashboard with **Verification Pending**.
- [ ] 3.6 Register **DB** as a Doctor: Dermatology, fee 250, registration number `TEST-<tag>-B`.

## Phase 4 – Doctor verification (25 min)

### As DA (pending)
- [ ] 4.1 **Village Schedule** → publishing is blocked; a notice says verification is required
- [ ] 4.2 The progress timeline shows: Account created ✓ · Professional details ✓ · Certificate ✗ · Submitted ✗ · Administrator decision ✗
- [ ] 4.3 **Submit for Review** before uploading → "Medical registration certificate is required"
- [ ] 4.4 Upload `big.pdf` as the registration certificate → rejected (5 MB limit)
- [ ] 4.5 Upload `fake.pdf` → rejected (content doesn't match the file type)
- [ ] 4.6 Upload `photo.gif` → rejected (PDF, JPG or PNG only)
- [ ] 4.7 Upload `cert.pdf` as the registration certificate → "Document uploaded." **View** opens it in a new tab
- [ ] 4.8 Upload `cert.pdf` as the qualification document as well, then delete it → it disappears
- [ ] 4.9 **Submit / Re-submit for Review** → "Submitted for administrator review."; the timeline updates
- [ ] 4.10 Edit a professional detail (for example the fee) → you're told it needs resubmitting → re-submit

### As DB
- [ ] 4.11 Upload `cert.pdf` and submit for review

### As ADMIN
- [ ] 4.12 `/admin` overview: KPI tiles load; **Pending Verification Queue** lists DA and DB
- [ ] 4.13 **Doctor Verification** → filter Verification Status = pending → DA and DB are listed; a filter chip appears
- [ ] 4.14 Open **DB** → **View** opens the certificate; **Download** saves it
  - On free Render, documents are lost when the API restarts. A 500 error here after a restart is that known limit, not a new bug. Re-upload and try again.
- [ ] 4.15 **Reject Doctor** with an empty reason → **Confirm** is disabled. Enter `Test rejection – blurry certificate` → status **rejected**
- [ ] 4.16 Open **DA** → **Approve Doctor** → add a manual review note → Confirm → status **verified**, plus a Provider ID `AR-DR-YYYY-NNNNNN` (write it down)

### Back as doctors
- [ ] 4.17 DB dashboard → **Verification Rejected** with the reason; can edit and re-submit
- [ ] 4.18 DA dashboard → unlocked (no pending banner); **Profile** shows the Provider ID

## Phase 5 – Doctor publishes the schedule (DA) (15 min)

Go to **Village Schedule** → Publish Village Visit.
- [ ] 5.1 Village X, **T+2**, 10:00–13:00 → appears under **Upcoming Visits**; the preview card matched before publishing
- [ ] 5.2 Village X, **T+3**, 10:00–12:00
- [ ] 5.3 Village Y, **T+2**, 14:00–16:00
- [ ] 5.4 Village X, **T+4**, 10:00–11:00 (spare slot for rescheduling)
- [ ] 5.5 A past date → blocked (the date picker won't allow it, or "Availability date cannot be in the past")
- [ ] 5.6 End time before start time → "End time must be after start time"
- [ ] 5.7 Repeat 5.1 exactly → "Availability slot already exists"
- [ ] 5.8 Publish a throwaway visit (T+6) → **Delete Visit** → confirm with a reason → it's removed or marked cancelled
- [ ] 5.9 The schedule list has **Today's Visit / Upcoming Visits / Past Visits**; the date filter (top right) narrows the list
- [ ] 5.10 **Dashboard** shows "Add Village Visit" and upcoming visits

## Phase 6 – Patient discovery and booking (30 min)

### As P1 (village X)
- [ ] 6.1 Dashboard **"Next 14 days in your village"** marks T+2, T+3 and T+4; the next-visit card shows DA
- [ ] 6.2 **Find Doctors** → search `Test Doctor A` → found. Specialization = General Medicine → DA is still listed. **DB (rejected) never appears**
- [ ] 6.3 **View Schedule** on DA → profile shows General Medicine, ₹300, Provider ID and the village-X visits
- [ ] 6.4 **Village Visits** → only village-X visits are listed; **the village-Y (14:00) visit is not there**. Change the village filter to Y → the Y visit appears; **Reset to my village** brings back X
- [ ] 6.5 **Appointments** → doctor DA, date T+2, choose the 10:00 slot, reason `fever check` → **Booking summary** shows doctor, date/time and village → **Confirm Appointment** → "Appointment Confirmed"
- [ ] 6.6 Book DA on **T+3** as well
- [ ] 6.7 Try T+2 again → the 10:00 slot is no longer offered
- [ ] 6.8 On the T+3 booking: **Reschedule** → date T+4 → choose the slot → **Save** → "Appointment rescheduled successfully."
- [ ] 6.9 On that booking: **Cancel** → Confirm → "Appointment cancelled. Its history is retained."; it shows under the **Cancelled** tab
- [ ] 6.10 The **Upcoming / Completed / Cancelled** tabs show correct counts; the date filter works
- [ ] 6.11 Bell badge > 0; **Notifications** list the booking, reschedule and cancel events
- [ ] 6.12 Note: the booking form also offers the village-Y slot to P1. Decide whether that's intended (cross-village booking)

### As P2 (village X)
- [ ] 6.13 Appointments → DA, T+2 → P1's 10:00 slot is **not** offered

### As P3 (village Y)
- [ ] 6.14 Dashboard and Village Visits show **only** the village-Y visit (14:00), never village X's

### As DA
- [ ] 6.15 **Appointments** (doctor view) lists P1's booking for T+2 with the reason; the dashboard shows P1 as the next patient on that day

## Phase 7 – AI Symptom Assistant (P1) (20 min) [AI]

Open **AI Assistant**.
- [ ] 7.1 `ache` → "Describe your symptoms in at least 5 characters."
- [ ] 7.2 `fever and body ache for 3 days` (English) → urgency meter, recommended specialization, reason, next step, warning signs. Note the response time.
  - **Check it's real AI:** a generic reason ("should be reviewed by a qualified clinician") every time means the fallback is in use, so Gemini isn't working
- [ ] 7.3 `skin rash and severe itching for two days` → should suggest **Dermatology** (General Medicine every time means fallback)
- [ ] 7.4 **Matching doctors** lists DA → **View Schedule** opens the profile; **Book Appointment** opens booking
- [ ] 7.5 Emergency, English: `severe chest pain and I cannot breathe` → red box "This may be an emergency" + **Call 108** (works even without AI)
- [ ] 7.6 Emergency, Hindi: `सीने में तेज दर्द, सांस नहीं आ रही` → emergency box
- [ ] 7.7 Emergency, Marathi: `छातीत खूप दुखत आहे, श्वास घेता येत नाही` → emergency box
- [ ] 7.8 Emergency, romanised: `seene mein bahut dard hai` → emergency box
- [ ] 7.9 Set the language button to **हिंदी**, ask a normal question → the answer is in Hindi. Repeat with **मराठी**
- [ ] 7.10 **Read Response** → the browser reads the answer aloud (needs speakers)
- [ ] 7.11 **Start Recording** → allow the microphone → speak `I have fever and headache` → stop → the text appears in the box. Repeat in Hindi and Marathi
- [ ] 7.12 Deny microphone permission → a clear message tells you to type instead
- [ ] 7.13 The **Call 108** link on a phone opens the dialler with 108

## Phase 8 – Doctor completes the visit (DA) (35 min)

Dashboard → **Start visit** on P1's T+2 booking.

### Validation
- [ ] 8.1 **Complete Visit** with Diagnosis/Treatment empty → blocked ("Please fill out this field")
- [ ] 8.2 Medicines filled, dosage empty → "Enter both medicines and dosage instructions to create a prescription."

### AI Clinical Note Assistant [AI]
- [ ] 8.3 Rough notes `ab` → **Generate AI Draft** → "Enter rough consultation notes with at least 3 characters."
- [ ] 8.4 Notes `fever 3 days, throat red, no cough, paracetamol 500 tds 3 days` → **Generate AI Draft** → "AI Generated Draft" marked **Draft only**, with diagnosis, treatment and medicines filled in. **The visit form hasn't changed yet**
- [ ] 8.5 **Apply to Form** → **Confirm Apply** → Diagnosis, Treatment, Medicines and Dosage are filled. **Discard** clears a draft

### AI Prescription Digitizer [AI]
- [ ] 8.6 Open "Read a paper prescription" → **Extract Draft** with no file → "Upload a prescription image first."
- [ ] 8.7 Choose `cert.pdf` → "Upload a PNG or JPG prescription image."
- [ ] 8.8 Choose `rx.jpg` → **Extract Draft** → "Structured Prescription Draft" with each medicine's dosage, frequency and duration, plus **Raw extracted text** → **Apply to Form** fills Medicines and Dosage

### AI Follow-Up Suggestion [AI]
- [ ] 8.9 Notes: `Review in 5 days if fever persists` → **Generate Follow-Up Reminder** → follow-up required, timing, reason, suggested date and message
- [ ] 8.10 Change the date to yesterday → rejected; set T+7 and edit the message → **Create Reminder** → success

### Complete
- [ ] 8.11 **Complete Visit** → the form closes; the appointment moves to **Completed**; dashboard stats update; it appears in **Recent Medical Notes**

### Records & AI record assistant
- [ ] 8.12 **Patient Records** → P1's record is listed. Keyword `fever` finds it; `zzzz` finds nothing (clear the search afterwards)
- [ ] 8.13 [AI] AI Medical Record Assistant → patient P1 → **Summarize medical history** → **Ask AI** → an answer with **Sources**
- [ ] 8.14 [AI] Ask `What is the patient's blood sugar level?` → says it's **not in the records** (no made-up number)
- [ ] 8.15 [AI] Try **Recent medications**, **Previous diagnoses** and **Last consultation summary**
- [ ] 8.16 **Prescriptions** → the prescription is listed → **Print** shows the doctor name and Provider ID

### Leave planner
- [ ] 8.17 Village Schedule → leave panel → choose a date range covering a booked visit → **preview** lists the affected appointments → apply leave → the affected bookings are cancelled explicitly and the patient gets a notification. (Use a spare booking: book P2 on the village-Y slot first if needed.)

## Phase 9 – Patient after the visit (P1) (20 min)

- [ ] 9.1 **Medical Records** → the record shows diagnosis, treatment, notes, medicines and dosage → **Print** gives a clean printable page
- [ ] 9.2 **Prescriptions** → the card is shown → **Print** works
- [ ] 9.3 **Receipts** → an invoice for the visit (₹300, unpaid) → **View receipt** → "This invoice is not proof of payment." → **Print / Save as PDF**
- [ ] 9.4 **Notifications** → **Mark as read** lowers the badge by 1; **Mark all as read** → badge 0; **Open related page** navigates
- [ ] 9.5 The follow-up reminder from 8.10 is visible (Notifications or Calls & follow-ups)
- [ ] 9.6 **Profile** → change the address → **Save profile** → "Profile updated…"; reload → still saved
- [ ] 9.7 Age `200` → rejected (maximum 130)
- [ ] 9.8 Preferred language → **मराठी** → Save → the whole interface switches to Marathi. Switch back to English and save
- [ ] 9.9 Change password (use **P3** so P1 stays usable):
  - wrong current password → "Current password is incorrect"
  - 9-character new password → blocked
  - valid → you're signed out
  - log in with the new password → works

## Phase 10 – Admin operations (40 min)

Log in as ADMIN.

### Lists (do every one: Doctors, Patients, Appointments, Village Schedules, Billing, Audit Logs)
- [ ] 10.1 The list loads with a record count
- [ ] 10.2 Choosing a filter adds a chip; **×** on the chip removes it; **Clear filters** resets everything
- [ ] 10.3 Press `/` → the cursor jumps to Search (where there's a search box)
- [ ] 10.4 **Next / Previous** pagination (once there are enough rows)
- [ ] 10.5 Copy the URL with a filter into a new tab → same results and chip

### Exports
- [ ] 10.6 **Export filtered CSV** on Doctors, Appointments and Billing → the file opens in Excel with a header plus data rows; it respects the active filter

### Billing
- [ ] 10.7 Billing → open P1's invoice → **Print / Save as PDF**
- [ ] 10.8 **Mark paid** → paid; **Mark waived** → waived; **Mark unpaid** → unpaid (each asks to confirm)
- [ ] 10.9 P1 → Receipts shows the updated payment status

### Accounts
- [ ] 10.10 Patients → P2 → **Suspend Account** → reason → Confirm. In another window, P2 login → "Account suspended"
- [ ] 10.11 **Reactivate Account** → P2 can log in again
- [ ] 10.12 Suspend **DA** (who has future bookings) → the warning mentions future booked appointments → cancel the dialog, **don't** suspend
- [ ] 10.13 Patients → P2 → **Reset account password**:
  - wrong admin password → "Administrator password is incorrect"
  - correct admin password + new password twice + tick **I have verified this account holder** → "Password reset…"
  - P2 logs in with the new password; P2's old session is signed out

### Reports & audit
- [ ] 10.14 **Reports** → numbers render. Set From/To to a past year → numbers change; **Clear dates** restores them
- [ ] 10.15 **Audit Logs** → contains DOCTOR_VERIFIED, DOCTOR_REJECTED, PATIENT_SUSPENDED, PATIENT_REACTIVATED, BILL_STATUS_UPDATED and the password reset, with admin and time
- [ ] 10.16 Filter audit logs by Action and Target Type

### Role guard
- [ ] 10.17 As P1, open `/admin` and `/admin/doctors` → redirected away. As DA, open `/admin` → redirected away

## Phase 11 – Calls & follow-ups (40 min) [CALL]

> Real calls cost money and ring real phones. Use only your own Twilio-verified number.

### Admin
- [ ] 11.1 **Calls & follow-ups** → banner shows **Live provider** (or Mock) and "Calling is disabled/enabled"; **Refresh** works
- [ ] 11.2 **Enable calling** → confirm → "Calling is enabled". (If it says the provider is not configured, the Twilio settings are missing on Render)
- [ ] 11.3 The Call Dashboard shows calls today / 7 days and the jobs list; **Download metrics CSV** works

### Patient P1
- [ ] 11.4 Calling preferences: your verified phone `+91…`, timezone `Asia/Kolkata`, language, window 09:00–20:00, tick **consent** → **Save preferences** → "Saved successfully."
- [ ] 11.5 Edit the phone number → the consent tick clears automatically → put your number back, tick consent, save
- [ ] 11.6 **Withdraw calling consent** → **Call Me** becomes disabled → give consent again
- [ ] 11.7 Call Agent → choose a language → **Call Me** → status Requested → Ringing
- [ ] 11.8 Answer. If you hear a Twilio trial message, press any key
- [ ] 11.9 Type the **6-digit code** shown on screen → "Call verified"
- [ ] 11.10 Press **1** → hear your medical history (the visit from Phase 8)
- [ ] 11.11 **0** main menu → **3** → village doctor visits are read out
- [ ] 11.12 **4** → upcoming appointments are read out
- [ ] 11.13 **2** → book an appointment → pick a slot → confirm with 1 → "booked". Check Appointments on the web: the new booking is there
- [ ] 11.14 **5** → staff callback requested → it appears under callbacks for staff
- [ ] 11.15 **8** repeats, **6/7** move between options, **9** ends the call; the call shows as Ended with an outcome in Recent calls
- [ ] 11.16 Repeat a short call in **Hindi** and **Marathi**
- [ ] 11.17 Wrong code three times → the call ends (verification failed)
- [ ] 11.17b Keep requesting calls → after the daily per-patient limit, **Call Me** is refused with a message

### Doctor / admin follow-up handling
- [ ] 11.18 DA → Calls & follow-ups → the follow-up from 8.10 is listed → **Mark completed** → status updates
- [ ] 11.19 Admin → callbacks → assign staff → **resolve** with a note → status Resolved
- [ ] 11.20 Admin → **Disable calling** when you're done

## Phase 12 – Language sweep (logged in) (30 min)

For **each role** (P1, DA, ADMIN): switch the top-bar language to **हिंदी**, open every sidebar page, then repeat in **मराठी**.
- [ ] 12.1 Sidebar, page titles, buttons and messages are translated
- [ ] 12.2 Write down every string still in English, by page (known gaps: dashboard stat cards, empty-state messages, "Calls & follow-ups", "Call Agent", the doctor verification panel, admin KPI names, "Mark paid/unpaid/waived", server error messages)
- [ ] 12.3 No text overflows buttons, cards or the mobile bottom bar
- [ ] 12.4 Dates and weekdays show in the selected language

## Phase 13 – Mobile, accessibility, security (25 min)

### Mobile (phone, or browser dev tools at 375 px wide)
- [ ] 13.1 Each role has a bottom bar (4 items + **More**); **More** opens a sheet with all pages, language and logout; it closes after you tap a page
- [ ] 13.2 Admin tables scroll sideways; the page itself doesn't
- [ ] 13.3 Booking, the AI assistant and the visit form are usable one-handed; no labels are cut off

### Keyboard & screen reader
- [ ] 13.4 Log in using only **Tab / Enter**; the focus ring is visible on every field
- [ ] 13.5 Complete a booking using only the keyboard (Tab, arrow keys, Space, Enter)
- [ ] 13.6 Dialogs (Confirm, Reset password) trap focus; **Esc** closes them

### Security / isolation
- [ ] 13.7 As P2, open P1's receipt (Receipts → copy P1's receipt link while logged in as P1) → error, no data
- [ ] 13.8 After logout, the browser **Back** button doesn't reveal private pages
- [ ] 13.9 A suspended user's existing session stops working

## Phase 14 – Optional features [FLAG] (20 min)

Switch on in Render → arogya-setu-api → Environment (set to `true`, then redeploy), and test each:

| Setting | Where to look | Expected |
|---|---|---|
| `FEATURE_ALLERGY_CHECK_ENABLED` | Patient profile → Allergies; doctor visit form | Prescribing a listed allergen shows a warning |
| `FEATURE_PREVISIT_SUMMARY_ENABLED` | Doctor → Start visit | AI summary of the patient's history before the consult |
| `FEATURE_EXPLAIN_ENABLED` | Patient → Prescriptions → **Explain simply** | Plain-language explanation in the chosen language |
| `FEATURE_NO_SHOW_ENABLED` | Admin → Reports / insights | No-show risk per appointment |
| `FEATURE_DEMAND_FORECAST_ENABLED` | Admin insights | Village demand forecast |
| `FEATURE_TRIAGE_TRENDS_ENABLED` | Admin insights | Trends from AI symptom checks |

## Phase 15 – Wrap-up

- [ ] 15.1 Admin overview numbers match what you did (2 doctors: 1 verified, 1 rejected; 3 patients; completed and cancelled appointments; 1+ bill)
- [ ] 15.2 Decide what to do with the test accounts: keep them, or **suspend** them from the admin panel (don't touch real users)
- [ ] 15.3 Disable calling if it's still on
- [ ] 15.4 Fill in the summary below

---

## Known limits (not bugs)
- **Free Render:** services sleep, so the first load takes up to 60 s. The database expires after 30 days. **Uploaded doctor documents are lost when the API restarts.**
- **Twilio trial:** calls only verified numbers and plays a trial message first.
- AI answers are drafts and guidance only, never a diagnosis.

## Summary
| Phase | Pass | Fail | Blocked | Notes |
|---|---|---|---|---|
| 0 Prep | | | | |
| 1 Public & language | | | | |
| 2 Registration validation | | | | |
| 3 Accounts | | | | |
| 4 Verification | | | | |
| 5 Schedule | | | | |
| 6 Booking | | | | |
| 7 AI assistant | | | | |
| 8 Visit completion | | | | |
| 9 Patient after visit | | | | |
| 10 Admin | | | | |
| 11 Calls | | | | |
| 12 Language | | | | |
| 13 Mobile/a11y/security | | | | |
| 14 Optional features | | | | |

## Bug log
| # | Step | What you did | Expected | Actual | Screenshot | Severity (Critical/Major/Minor) |
|---|---|---|---|---|---|---|
| 1 | | | | | | |

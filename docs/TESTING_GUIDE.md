# Arogya Rural – Complete Manual Test Script

A step-by-step script covering every screen, button, validation rule and role. Work through it **top to bottom**: later sections use data created earlier.

Each line reads **action → expected result**. Tick `[x]` on a pass. On a fail, write the step ID (for example `P-4.3`) in the bug log at the end.

---

## 0. Setup

### 0.1 Start the services
```powershell
$env:JAVA_HOME='C:\Program Files\Java\jdk-21'
.\scripts\Start-Project.ps1 -WithAI
```
- [ ] S-1 `http://127.0.0.1:5001/health` → `{"status":"ok"}`
- [ ] S-2 `http://127.0.0.1:8000/health` → `{"status":"ok", ...}`
- [ ] S-3 `http://127.0.0.1:5173` → landing page

### 0.2 Fix known gaps first
| Gap | Affects | Fix |
|---|---|---|
| Tesseract not installed | Prescription OCR (D-7) | Add `PRESCRIPTION_OCR_ENGINE=gemini` to `ai-service/.env`, then restart the AI service |
| ngrok stops on reboot or sleep | Real phone calls (C-*) | `python scripts/start-twilio-tunnel.py --port 5001`, then restart the backend |

### 0.3 Test accounts you will create
Use **separate browser profiles** (Chrome profile / Edge / Firefox / incognito) so several roles can be logged in at once.

| Name | Role | Village | Purpose |
|---|---|---|---|
| ADMIN | admin | – | Existing admin in your DB |
| DR-A | doctor | – | Gets approved; main doctor |
| DR-B | doctor | – | Gets rejected, then resubmits |
| P1 | patient | Village **X** | Main patient, English |
| P2 | patient | Village **X** | Second patient, Hindi; for isolation tests |
| P3 | patient | Village **Y** (different) | Must NOT see village X visits |

Keep a test file such as `a.pdf` and `cert.jpg` (both under 5 MB), a `big.pdf` over 5 MB, a `fake.pdf` (a renamed `.txt`), and a clear photo of a handwritten or printed prescription.

---

## 1. Language (run this sweep in every role)

### 1.1 Where language can be changed
- [ ] L-1 Landing page header dropdown: English / Hindi / Marathi
- [ ] L-2 Login page, top right
- [ ] L-3 Dashboard top bar (desktop, compact dropdown)
- [ ] L-4 Mobile "More" sheet (narrow window → More → Language)
- [ ] L-5 Profile → **Preferred language** (saved to the account)
- [ ] L-6 AI Assistant → assistant / voice language
- [ ] L-7 Calls & follow-ups → call language and communication-preference language

### 1.2 Behaviour
- [ ] L-8 Switch to **हिन्दी** on the landing page → hero, nav, buttons and footer change to Hindi
- [ ] L-9 Switch to **मराठी** → same, in Marathi
- [ ] L-10 Refresh the page → the chosen language persists (stored in the browser)
- [ ] L-11 Open login and register → still in the chosen language
- [ ] L-12 DevTools → Elements: `<html lang="hi">` / `"mr"` matches the selection
- [ ] L-13 Log in → the dashboard keeps the language
- [ ] L-14 Profile → set Preferred language = Marathi → **Save profile** → the whole app switches to Marathi
- [ ] L-15 Log out and log in again in a fresh browser → note whether the account's preferred language is applied
- [ ] L-16 For each language, open **every page in the sidebar** and look for leftover English. Write down each untranslated string. Known suspects to check:
  - Login: "Forgot password?" panel text, "New to Arogya Rural?"
  - Admin detail: "Mark paid/unpaid/waived", Provider-ID disclaimer, document notice, "Suspend this account?" dialog
  - Admin reset-password dialog body text
  - Doctor leave panel: "From"/"To" labels, "N schedules and N booked appointments are affected"
  - Toast messages, error messages from the server, dates and number formats
- [ ] L-17 Long Hindi/Marathi words don't overflow buttons, cards or the mobile bottom bar
- [ ] L-18 The AI symptom result appears in the selected assistant language (see P-10)

---

## 2. Public pages (logged out)

- [ ] G-1 Landing: logo, tagline, hero title, hero image and "village visit notice" card render
- [ ] G-2 Nav **Why / How it works / Features / AI** → each scrolls to its section (`#problem`, `#how`, `#features`, `#ai`)
- [ ] G-3 **Find a Doctor** → goes to login/register (not a blank page)
- [ ] G-4 **Doctor Login** → login page
- [ ] G-5 Header **Login** / **Register** buttons work
- [ ] G-6 Scroll the whole page: no broken images, no layout jumps
- [ ] G-7 Narrow the window to ~375 px: nav collapses, hero stacks, no horizontal scrollbar
- [ ] G-8 `/xyz-not-real` → 404 page with a way back home
- [ ] G-9 While logged out, open `/patient`, `/doctor`, `/admin`, `/records`, `/admin/doctors` → each redirects to login
- [ ] G-10 After that redirect, log in → you land on the page you originally asked for (if your role allows it)

---

## 3. Registration – patient (P1, P2, P3)

Go to `/register`. There are 4 steps: **Account → Location → Profile → Review**.

### 3.1 Step 1, Account – negative tests
- [ ] R-1 Click **Continue** with everything empty → errors on name, email, password, account type
- [ ] R-2 Email `abc` → "Enter a valid email address."
- [ ] R-3 Password `12345` (5 chars) → "Use at least 6 characters."
- [ ] R-4 Confirm password differs → "Passwords do not match."
- [ ] R-5 Password eye icon → shows and hides the password
- [ ] R-6 Account type shows only **Patient** and **Doctor** (no admin)

### 3.2 Step 2, Location
- [ ] R-7 State dropdown loads states. Pick one → District loads → Taluka loads → Village loads
- [ ] R-8 Change State → district/taluka/village reset
- [ ] R-9 Continue with village empty → "This location is required."

### 3.3 Step 3, Optional health profile
- [ ] R-10 Age, gender (Male/Female/Other), phone, address, blood group are optional; leave all blank → Continue works

### 3.4 Step 4, Review
- [ ] R-11 Review shows everything you entered; **Back** keeps the values
- [ ] R-12 **Create Account** → button shows "Creating account..." → lands on `/patient`
- [ ] R-13 Register P1 (village X, fill all optional fields), P2 (village X, Hindi), P3 (village Y)
- [ ] R-14 Register again with P1's email → "Email already registered"
- [ ] R-15 Logged-in user opening `/register` or `/login` → redirected to their dashboard

---

## 4. Registration – doctor (DR-A, DR-B) and verification

### 4.1 Register
- [ ] R-16 Account type **Doctor** → step 2 becomes **Professional Details**
- [ ] R-17 Empty professional fields → "This professional detail is required."
- [ ] R-18 Experience `-1` → "Enter zero or a positive number." Experience `2.5` → "Enter whole years."
- [ ] R-19 Consultation fee `-50` → rejected
- [ ] R-20 Register DR-A (General Physician, fee 300) and DR-B (another specialization)
- [ ] R-21 Register a third doctor with the **same council + registration number** as DR-A → "Medical council and registration number already registered"

### 4.2 Pending-doctor experience (DR-A)
- [ ] V-1 After login, the dashboard shows **Verification Pending** and explains that publishing is blocked
- [ ] V-2 Open **Village Schedule** → publishing is not available while pending
- [ ] V-3 **Professional Verification** panel: edit details → **Save professional details** → "Professional details saved..."
- [ ] V-4 Upload `big.pdf` (over 5 MB) → "Upload a PDF, JPG or PNG up to 5 MB"
- [ ] V-5 Upload `fake.pdf` → "File content must be PDF, JPG or PNG" or "Filename, type and file content must match"
- [ ] V-6 Click **Submit** without a registration certificate → "Medical registration certificate is required"
- [ ] V-7 Upload **Medical registration certificate** (`a.pdf`) → "Document uploaded." Also upload the optional qualification certificate (`cert.jpg`)
- [ ] V-8 **View** a document → it opens. **Remove** it → "Document removed." Re-upload it
- [ ] V-9 **Submit / Re-submit for Review** → "Submitted for administrator review." The timeline shows "Submitted for review"
- [ ] V-10 Repeat V-7 and V-9 for DR-B

---

## 5. Login, session and account basics (all roles)

- [ ] A-1 Wrong password → red alert "We could not sign you in..."; no crash
- [ ] A-2 Unknown email → same generic message (doesn't reveal whether the account exists)
- [ ] A-3 Password eye toggle works
- [ ] A-4 **Forgot password?** → expands the "contact your administrator" text; click again to collapse
- [ ] A-5 **Create account** link → register
- [ ] A-6 Patient login → `/patient`, doctor → `/doctor`, admin → `/admin`
- [ ] A-7 Patient manually opens `/doctor`, `/admin`, `/admin/doctors` → blocked or redirected
- [ ] A-8 Doctor opens `/admin`, `/receipts`, `/ai-assistant` → blocked
- [ ] A-9 Admin opens `/patient`, `/doctor/schedule` → blocked
- [ ] A-10 Logout from the sidebar, the top-bar icon and the mobile More sheet → each returns to the public area. The browser Back button does not reveal protected data
- [ ] A-11 Top bar on a home page shows "Good morning/afternoon/evening, FirstName"
- [ ] A-12 Top-bar avatar/name → `/profile`; bell → `/notifications`

---

## 6. ADMIN

Log in as ADMIN.

### 6.1 Overview (`/admin`)
- [ ] AD-1 KPI counts (patients, doctors, appointments, schedules) match reality; each tile link opens the filtered list
- [ ] AD-2 Sections: Recent Doctor Registrations, Pending Verification Queue, Upcoming Village Schedules, Recent Admin Actions → DR-A and DR-B appear as pending
- [ ] AD-3 **View all** links open the right lists

### 6.2 Doctor verification (`/admin/doctors`)
- [ ] AD-4 Filter verificationStatus = pending → DR-A and DR-B are listed
- [ ] AD-5 Open DR-B → sections Basic Account, Professional Profile, Medical Registration, Verification Information, Platform Activity
- [ ] AD-6 Verification documents → **View** opens the file; **Download** saves it
- [ ] AD-7 **Reject Doctor** → the dialog requires a reason; an empty reason is blocked ("A rejection reason is required"). Enter a reason → confirm → status becomes *rejected*
- [ ] AD-8 As DR-B: you see **Verification Rejected** plus the rejection reason; edit details and **Re-submit**
- [ ] AD-9 As ADMIN: DR-B is pending again → approve it this time (or leave it rejected, your choice)
- [ ] AD-10 Open DR-A → **Approve Doctor** → review dialog → confirm → *verified*, plus a Provider ID like `AR-DR-2026-000123`
- [ ] AD-11 Approving the same doctor again isn't offered ("Only pending submissions may be reviewed")
- [ ] AD-12 As DR-A: the dashboard unlocks and the profile shows the Provider ID. Professional details can no longer be edited ("Approved professional details... cannot be changed")

### 6.3 Lists and filters (repeat for every list)
For **Doctors, Patients, Appointments, Village Schedules, Billing, Audit Logs**:
- [ ] AD-13 Every filter field changes the results; each active filter shows as a chip
- [ ] AD-14 The × on a chip removes that filter; **Clear filters** removes all
- [ ] AD-15 Press `/` on the keyboard → focus jumps to the Search box
- [ ] AD-16 Filters are in the URL: copy the URL into a new tab → same filtered view
- [ ] AD-17 Previous / Next pagination works; the page resets to 1 when a filter changes
- [ ] AD-18 A filter with no matches → "No … match these filters" plus a Clear button
- [ ] AD-19 The table header stays sticky while scrolling a long table
- [ ] AD-20 **Export filtered CSV** (Doctors, Appointments, Billing) → the file downloads and opens in Excel; rows match the filters
- [ ] AD-21 Date filters with From later than To → "From date must precede to date"

### 6.4 Patients
- [ ] AD-22 Open P2 → **Suspend Account** → confirm message mentions retained history → status *suspended*
- [ ] AD-23 P2 tries to log in → refused. If P2 was already logged in, the next action fails or logs out
- [ ] AD-24 **Reactivate Account** → P2 can log in again
- [ ] AD-25 **Reset account password** → wrong admin password → "Administrator password is incorrect"
- [ ] AD-26 New password under 10 characters → blocked. Mismatched confirm → "Passwords do not match." The "I have verified..." checkbox is required
- [ ] AD-27 Correct values → "Password reset. All previous sessions are invalid." P2 logs in with the new password; the old one fails

### 6.5 Doctors – suspend with bookings (do after P-7 creates bookings)
- [ ] AD-28 Open DR-A while DR-A has future bookings → warning "This doctor has N future booked appointments" with a **Review appointments** link
- [ ] AD-29 Suspend DR-A → the appointments are kept. DR-A can't log in, and patients can't book DR-A
- [ ] AD-30 Reactivate DR-A (needed for the rest of the script)

### 6.6 Billing (`/admin/invoices`, after D-9 completes a visit)
- [ ] AD-31 An invoice exists for the completed appointment, with the fee and a Provider-ID snapshot
- [ ] AD-32 Open it → **Print / Save as PDF** prints only the receipt
- [ ] AD-33 **Mark paid** → status *paid*; **Mark waived**; **Mark unpaid** → each confirms and updates
- [ ] AD-34 Filter paymentStatus = paid → shows only paid invoices

### 6.7 Reports and audit
- [ ] AD-35 `/admin/reports` → appointment status breakdown, specialization summary, village schedule counts
- [ ] AD-36 Set a **From/To** date range → numbers change; **Clear dates** resets them
- [ ] AD-37 `/admin/audit-logs` → entries for DOCTOR_VERIFIED, DOCTOR_REJECTED, PATIENT_SUSPENDED, PATIENT_REACTIVATED, BILL_STATUS_UPDATED and the password reset, each with admin, time and target
- [ ] AD-38 Filter by action and by targetType → correct rows
- [ ] AD-39 Audit rows can't be edited or deleted (append-only)

### 6.8 Admin – calls and notifications
- [ ] AD-40 `/communications` → mode banner (Live/Mock), calling enabled/disabled, **Refresh**
- [ ] AD-41 **Enable/Disable calling** → confirm prompt → the banner text flips. Leave it **enabled** for section 9
- [ ] AD-42 Admin call dashboard lists calls with outcome, duration and language
- [ ] AD-43 **Download metrics CSV** → the file downloads
- [ ] AD-44 Communication operations: **Attest contact verification** and **Review number suppression** stay disabled until Patient ID ≥ 1 and a reference of at least 10 characters are entered
- [ ] AD-45 `/notifications` works for the admin

---

## 7. DOCTOR (DR-A, verified)

### 7.1 Dashboard (`/doctor`)
- [ ] D-1 Stat cards (Pending Appointments, Patients Seen, Prescriptions) start at 0
- [ ] D-2 Quick actions **Add Village Visit**, **View Appointments**, **Patient Records** and **Prescriptions** each navigate correctly
- [ ] D-3 Empty states: "Booked patient visits will appear here", "Publish a visit when you know which village you will serve next"

### 7.2 Village schedule (`/doctor/schedule`)
- [ ] D-4 **Plan a Village Visit**: pick state → district → taluka → **village X**, date = tomorrow, 10:00–13:00 → **Preview** shows the details → **Publish Schedule** → it appears under Upcoming Visits
- [ ] D-5 Publish another slot in village X (day after tomorrow) and one in **village Y**
- [ ] D-6 Date in the past → "Availability date cannot be in the past"
- [ ] D-7 End time before start time → "End time must be after start time"
- [ ] D-8 Exactly the same slot again → "Availability slot already exists"
- [ ] D-9 Tabs/filters: **Today**, **Upcoming Visits**, **Past Visits**, filter by date
- [ ] D-10 Cancel/delete an **unbooked** slot → it disappears
- [ ] D-11 (After P-7) Try to delete a **booked** slot → "Cannot delete a slot with a booked appointment"

### 7.3 Leave panel (same page)
- [ ] D-12 Choose From/To covering a day with no bookings, enter a reason → **Preview affected visits** → "N schedules and 0 booked appointments are affected" → **Confirm leave** → confirm dialog → saved
- [ ] D-13 Try to publish a slot on that leave date → "This date is covered by doctor leave"
- [ ] D-14 (After P-7) Leave over a **booked** day → the preview lists the bookings. **Confirm leave** stays disabled until "I explicitly agree to cancel these bookings..." is ticked → confirm → the patient's appointment becomes cancelled and the patient gets a notification
  - Do D-14 on a spare booking so the main booking survives

### 7.4 Appointments (`/appointments`, doctor view)
- [ ] D-15 Queue shows booked visits; filter by status (Upcoming/Completed/Cancelled) and by date
- [ ] D-16 Card buttons: **Complete Visit**, **Patient Records**, **Cancel & Retain**

### 7.5 Complete visit (dashboard → Start visit / Complete Visit on P1's booking)
- [ ] D-17 The panel shows "Visit in progress" with the patient's name and reason
- [ ] D-18 Click **Complete Visit** with diagnosis/treatment empty → validation error
- [ ] D-19 Medicines filled but dosage empty → "Enter both medicines and dosage instructions to create a prescription."

**AI Clinical Note Assistant**
- [ ] D-20 Rough notes `ab` → "Rough notes must contain at least 3 characters"
- [ ] D-21 Notes: `fever 3 days, throat red, no cough, give paracetamol 500 tds 3 days` → **Generate AI Draft** → "Generating..." → draft with Diagnosis/Treatment/Medicines/Dosage, marked **Draft only**. The form is NOT changed yet
- [ ] D-22 **Regenerate** → a new draft. **Discard** → the draft disappears
- [ ] D-23 Generate again → **Apply to Form** → **Confirm Apply** → the fields fill. Edit one manually
- [ ] D-24 Notes longer than 4000 characters → rejected

**Prescription OCR**
- [ ] D-25 **Extract Draft** with no image → "Upload a prescription image first."
- [ ] D-26 Upload a `.pdf` → "Upload a PNG or JPG prescription image."
- [ ] D-27 Upload the prescription photo → **Extract Draft** → a structured draft (medicine, dosage, frequency, duration, instructions) plus "Raw extracted text"
- [ ] D-28 **Apply to Form** → **Confirm Apply** → prescription fields filled; **Discard** works

**Save**
- [ ] D-29 **Complete Visit** → "Saving..." → success. The appointment moves to Completed; Patients Seen +1, Prescriptions +1
- [ ] D-30 Try to edit or reopen that completed appointment → "Completed or cancelled appointments cannot be reopened"

### 7.6 Follow-up assistant (on the completed visit/record)
- [ ] D-31 **Generate Follow-Up Reminder** → AI suggests follow-up required yes/no, a reason and a suggested date
- [ ] D-32 Notes with no follow-up instruction → "No follow-up reminder is currently suggested."
- [ ] D-33 Create a reminder with no date → "Select a follow-up date before creating a reminder." A past date → "Follow-up date cannot be in the past"
- [ ] D-34 Valid date, edit the reminder message → **Create Reminder** → success. The patient sees it in notifications and on Calls & follow-ups
- [ ] D-35 **Reanalyze Follow-Up** and **Discard** work

### 7.7 Patient records and RAG (`/records`)
- [ ] D-36 Lists only DR-A's patients' records; keyword search (diagnosis/treatment/notes) and visit-date filter work
- [ ] D-37 **Ask from authorized records**: select P1 → question `ab` → "Question must contain at least 3 characters"
- [ ] D-38 Quick prompts **Summarize medical history**, **Last consultation summary**, **Recent medications**, **Previous diagnoses** → each gives an answer plus **Sources** linking to records
- [ ] D-39 Ask "What is the patient's blood sugar?" (not in the records) → the assistant says the information isn't in the records rather than inventing a value
- [ ] D-40 The patient dropdown never shows patients DR-A hasn't treated

### 7.8 Prescriptions, notifications, profile
- [ ] D-41 `/prescriptions` → the new prescription; **Print** shows the doctor name and Provider ID
- [ ] D-42 `/notifications` → booking notifications from P-7. **Mark as read** lowers the badge; **Mark all as read**; **Open related page**; Previous/Next pagination
- [ ] D-43 `/profile` → doctor profile with Doctor ID. Change name → **Save profile** → the top bar updates
- [ ] D-44 **Change password**: wrong current → "Current password is incorrect". New under 10 characters → blocked. Mismatch → "Passwords do not match." Valid → you're signed out; log in with the new password

### 7.9 Doctor – calls and follow-ups (`/communications`)
- [ ] D-45 Follow-ups list shows the D-34 reminder → **Mark completed** → its status changes
- [ ] D-46 Callbacks (after C-13) → enter a resolution note → **Resolve** (disabled while the note is empty)
- [ ] D-47 **Assign callback** needs a callback ID and staff user ID ≥ 1

---

## 8. PATIENT (P1)

### 8.1 Dashboard (`/patient`)
- [ ] P-1 "Next 14 days in your village" strip highlights the days DR-A posted
- [ ] P-2 Upcoming Doctor Visit card shows DR-A (village X). P3 must NOT see this card (test with P3)
- [ ] P-3 Quick tiles: Find Doctors, Village Visits, AI Assistant, Call Agent, Medical records, Prescriptions, Receipts, Notifications → each navigates

### 8.2 Find doctors (`/doctors`)
- [ ] P-4 Search by doctor name, then by specialization text
- [ ] P-5 Specialization filter, Location (village/taluka) filter and **Available only** toggle all work. Combining filters with no results shows "Try a different specialization..."
- [ ] P-6 Doctor card → `/doctors/:id`: specialization, qualification, fee, Provider ID and published visits. **Back to doctors** works. Pending or rejected doctors (DR-B, if rejected) are not listed or bookable

### 8.3 Village visits (`/village-visits`)
- [ ] P-6a Shows doctors visiting village X (Today / Upcoming / Past). Specialization filter and date filter work. Change location → **Reset to my village** returns you

### 8.4 Book (`/appointments`)
- [ ] P-7 Booking form: specialization (optional) → **Select doctor** DR-A → **Visit date** → open slots load → pick a slot → enter a reason → booking summary appears → **Confirm Appointment** → "Appointment Confirmed"
- [ ] P-8 A date with no slots → "Try another date or check the doctor's upcoming village schedule."
- [ ] P-9 **Book another appointment** → book DR-A's second slot too (the spare for D-14)
- [ ] P-9a Book the **same slot** a second time → "Doctor already has a booked appointment in this slot" or the slot is no longer offered
- [ ] P-9b P2 tries to book the slot P1 took → not available
- [ ] P-9c List filters: Upcoming / Completed / Cancelled, filter by date
- [ ] P-9d **Reschedule** → choose a new date and slot → **Save** → "Appointment rescheduled successfully." Only open slots of the same doctor are offered. **Close** cancels without changes
- [ ] P-9e **Cancel** a spare booking → "Appointment cancelled. Its history is retained." It shows under Cancelled
- [ ] P-9f Both P1 and DR-A get booking/cancel notifications; the unread badge count goes up

### 8.5 AI Symptom Assistant (`/ai-assistant`)
- [ ] P-10 Symptoms `ache` (under 5 characters) → "Symptoms must contain at least 5 characters"
- [ ] P-11 `fever and body ache for 3 days` → **Analyze Symptoms** → urgency (Low/Medium/High), recommended specialization, reason, next step and warning signs
- [ ] P-12 **Matching doctors** → **View Schedule** / **Book Appointment** take you to that doctor or booking
- [ ] P-13 Emergency: `severe chest pain and cannot breathe` → red **EMERGENCY** box, "Call 108", "Do not wait for an appointment"
- [ ] P-14 The same emergency in Hindi `सीने में तेज दर्द, सांस नहीं आ रही`, in Marathi `छातीत खूप दुखत आहे`, and romanised `seene mein bahut dard` → each is flagged as an emergency
- [ ] P-15 Assistant language Hindi → the result text appears in Hindi; repeat for Marathi
- [ ] P-16 **Read Response** → the browser speaks the result (Chrome/Edge)
- [ ] P-17 Voice: **Start Recording** → allow the mic → speak an English symptom → **Stop Recording** → "Transcribing voice..." → the text fills the box and stays editable
- [ ] P-18 Repeat the voice test in Hindi and Marathi
- [ ] P-19 Deny microphone permission → "Microphone access failed..." message; typing still works
- [ ] P-20 A specialization with no doctors → "The specialization exists, but no doctors are registered for it yet."

### 8.6 Records, prescriptions, receipts
- [ ] P-21 `/records` → the D-29 record: diagnosis, treatment, doctor notes, medicines, dosage. Keyword search and visit-date filter work
- [ ] P-22 **Print** on a record → a clean printable page
- [ ] P-23 `/prescriptions` → card with medicines and dosage. **Print** shows the doctor and Provider ID
- [ ] P-24 `/receipts` → the invoice → **View receipt** → "This invoice is not proof of payment." → **Print / Save as PDF**. Pagination works if there are several
- [ ] P-25 P2 has **no** P1 records, prescriptions or receipts (log in as P2 and check)

### 8.7 Notifications (`/notifications`)
- [ ] P-26 Grouped (Today / Yesterday / Earlier). **Mark as read** decrements the badge in the top bar, sidebar and mobile "More" dot
- [ ] P-27 **Mark all as read** → badge 0. **Open related page** opens the right appointment or record. Previous/Next pagination works

### 8.8 Profile (`/profile`)
- [ ] P-28 Edit age, gender, phone, address, blood group → **Save profile** → "Profile updated. Historical appointment details are unchanged." The values persist after refresh
- [ ] P-29 Age `200` → rejected (max 130)
- [ ] P-30 Change **village to Y** → save → the dashboard now shows village Y visits. Old appointments still show their original location. Change back to X
- [ ] P-31 Preferred language → see L-14
- [ ] P-32 Change password → same checks as D-44

---

## 9. CALLING AGENT (patient-requested phone call)

### 9.1 Prerequisites (check every time)
- [ ] C-1 ngrok running (`python scripts/start-twilio-tunnel.py --port 5001`; "port 4041 occupied" means it's already up) and the backend restarted after it
- [ ] C-2 The patient's phone number is a **Verified Caller ID** in the Twilio trial console, and `TWILIO_FROM_NUMBER` in `.local-runtime/twilio-trial.env` is the trial number Twilio assigned to **that** recipient (otherwise error 573002)
- [ ] C-3 ADMIN has calling **enabled** (AD-41)
- [ ] C-4 P1's profile has a full state/district/taluka/village, and DR-A has a future open slot in village X (for menu key 2)

### 9.2 Preferences (P1 → Calls & follow-ups)
- [ ] C-5 Without saved consent, **Call Me** is unavailable and explains why
- [ ] C-6 Fill phone `+91…`, timezone `Asia/Kolkata`, language, call window start/end → tick consent → **Save**. An invalid phone shows a validation error
- [ ] C-7 Editing the phone number clears the consent tick (expected, so you must re-consent)
- [ ] C-8 **Stop calls** (withdraw consent) → Call Me is disabled. Consent again

### 9.3 Live call
- [ ] C-9 Choose call language → **Call Me** → "Your call is queued" plus a **6-digit code** and an "Expires in" countdown
- [ ] C-10 Click **Call Me** again → rejected (duplicate active request)
- [ ] C-11 The phone rings within ~30 s (status: Ringing → Connected). If you hear the trial message, press any key, then enter the code
- [ ] C-12 Wrong code 3 times → the call ends, "Code not verified"
- [ ] C-13 New call, correct code → "Call verified". Test every menu key:

| Key | Expected |
|---|---|
| 1 | List of visits; select one → hear the saved diagnosis/treatment |
| 2 | Open village slots; select → hear the details → press 1 to book → check `/appointments` shows it |
| 3 | Upcoming village doctor visits |
| 4 | Your booked appointments |
| 5 | "Staff will call back", then hang-up → the callback appears for the doctor/admin (D-46) |
| 6 / 7 | Next / previous page inside a list |
| 0 | Back to the main menu |
| 8 | Repeat the menu |
| 9 | End the call (consent kept) |

- [ ] C-14 Repeat C-13 with language Hindi, then Marathi → prompts are spoken in that language
- [ ] C-15 Request a call, then **Cancel this call** before answering → it shows CANCELLED
- [ ] C-16 Refresh the page during an active call → the code is gone (by design); cancel the job from history
- [ ] C-17 "Your recent calls" and the admin call dashboard show the outcome, duration and language for each call
- [ ] C-18 Admin disables calling mid-call → the call is ended by the system

---

## 10. Security and data isolation (all roles)

- [ ] X-1 As P2, open P1's appointment, record and receipt URLs (copy them from P1's session) → error, not data
- [ ] X-2 As DR-B, open DR-A's patient records → error
- [ ] X-3 DevTools → Application → Local Storage: delete the token → the next action sends you to login
- [ ] X-4 Edit the token to garbage → the API returns 401 and you're logged out
- [ ] X-5 Use an API client (Postman) with a **patient** token on `GET /api/admin/doctors` → 403
- [ ] X-6 A suspended user's old token stops working
- [ ] X-7 After a password change or admin reset, the old session is invalid

## 11. Responsive, mobile and accessibility

- [ ] M-1 At ≤ 1024 px the sidebar hides and a **bottom bar** with 4 items plus **More** appears, for each role
- [ ] M-2 More → a sheet with all destinations, language and logout. It closes after navigating, with Esc, and by tapping outside
- [ ] M-3 Tables (admin) scroll horizontally on phones; forms are usable at 375 px
- [ ] M-4 Keyboard only: Tab through login, the booking form and admin filters; focus is always visible; Enter submits
- [ ] M-5 Browser zoom at 200% → nothing is cut off
- [ ] M-6 Print preview (records, prescription, receipt, invoice) hides the navigation

## 12. Optional features (off by default)

Set each one as a backend environment variable, restart the backend and test. Then turn it off and confirm the screen disappears.

| Variable | Test |
|---|---|
| `FEATURE_EXPLAIN_ENABLED=true` | Patient record/prescription → **Explain in my language** → simple explanation → **Read aloud** |
| `FEATURE_PREVISIT_SUMMARY_ENABLED=true` | Doctor → Complete Visit → **Show history summary** → summary of earlier records |
| `FEATURE_ALLERGY_CHECK_ENABLED=true` | Patient profile → Allergies field → `penicillin`. Doctor prescribes `amoxicillin` → warning "Check allergies before prescribing"; saving still allowed |
| `FEATURE_NO_SHOW_ENABLED=true` | Admin reports → upcoming appointments with risk levels |
| `FEATURE_DEMAND_FORECAST_ENABLED=true` | Admin reports → expected demand vs published slots per village (red = over capacity) |
| `FEATURE_TRIAGE_TRENDS_ENABLED=true` | Patient sees an anonymous-count notice in the symptom checker. Admin reports → weekly trends after a few checks |

## 13. Automated suites (final sanity check)

```powershell
cd backend-springboot; ..\apache-maven-3.9.11\bin\mvn.cmd test
cd ..\frontend; npm.cmd test; npm.cmd run test:ui; npm.cmd run build
cd ..\ai-service; .\.venv-win\Scripts\python.exe -m pytest
```

---

## Bug log

| Step ID | Role | Language | What happened | Expected | Screenshot / log reference |
|---|---|---|---|---|---|
| | | | | | |

**Where to look:** API errors → `.local-runtime/backend.log` (search for the `reference=` ID shown in the UI). AI → `.local-runtime/ai.log`. UI → DevTools Console and Network tabs. Calls → the call history error code, or `voice_attempts.error_code` in MySQL.

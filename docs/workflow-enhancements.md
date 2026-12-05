# Workflow enhancements: implementation and verification

Updated 3 November 2026. This work preserves React/Vite, Spring Boot/JPA, MySQL and the existing FastAPI service. No commit, push, deployment, production migration, or modification of real clinical records was performed. Existing uncommitted admin-portal work was retained.

## Implemented

- Shared API error handling distinguishes offline/backend unreachable, timeout, rate limit, validation and server errors. Backend validation includes field errors; unexpected failures expose a reference ID instead of exception details.
- Registration has password confirmation, visibility toggle, role-specific professional/location steps and a final review. Numeric zero remains valid for experience and consultation fees. Invalid location hierarchy, malformed email, password mismatch and BCrypt's UTF-8 size limit are handled.
- Doctor onboarding shows a checklist, submission timestamp and rejection feedback. Verified credentials remain protected. The existing upload workflow keeps the previous document if the replacement upload fails: upload the new document successfully before removing the old one.
- Bookings lock the provider row before checking availability. Rescheduling, appointment cancellation, slot cancellation and leave use the same provider lock ordering. Rescheduling stays transactional; a failed target-slot check preserves the previous booking. Completed/cancelled appointments cannot be reopened or edited.
- A database uniqueness constraint plus a checked active marker prevents two non-cancelled appointments at the same provider/date/start time. Cancelled histories retain a NULL marker, permitting slot reuse. Completed appointments retain occupancy. This application models one appointment per published start time, not multiple capacities or arbitrary-duration bookings.
- Doctor leave previews affected bookings and requires explicit cancellation consent. Appointment/schedule histories are retained, patients receive in-app notices, and repeat application of the same leave range is idempotent. Publishing into a leave range is rejected.
- Village visits have location, date range and specialization filters, persisted within the browser session, date grouping and booking links carrying doctor/date/time. The doctor view includes past schedules. Cancellation uses an accessible confirmation dialog.
- Own-profile editing uses an allowlisted DTO, keeping email, role, account status, provider identifiers and approved professional credentials outside the writable fields. Historical appointment location snapshots are unchanged.
- Password changes require the current password and invalidate existing JWTs by increasing the user's token version. Admin-assisted recovery requires the administrator's password, records an audit entry and invalidates sessions. There is no public reset bypass and no fake email/SMS delivery.
- Notification timestamps, pagination, unread count, mark-all-read and role-aware destination allowlists. Old notification timestamps remain unknown rather than invented. Appointment status changes only notify on actual changes; repeated cancellations do not duplicate notifications.
- Patients can access and print their own consultation invoices/receipts. Other patients' records return not found. Staff-controlled unpaid/paid/waived status is retained; unpaid invoices are explicitly not proof of payment. No payment gateway was added.
- Reports add completion/cancellation percentages, denominator and aging of submitted pending verification requests. CSV export writes one 100-row database page at a time and retains spreadsheet formula-injection escaping.
- Pages load in separate route chunks. Mobile navigation now opens a real menu containing all role routes, language selection and logout. Dialog focus restoration, visible keyboard focus, reduced-motion rules and small-screen wrapping were added.
- Hindi/Marathi dictionaries and reactive localized UI components, document language, localized dates/times and INR formatting that preserves paise. See coverage limitations below.
- AI requests have a separate 90-second frontend timeout. Existing explicit review/apply flows are preserved. Follow-up responses are discarded when patient/visit/source notes change, and unverified doctors cannot use patient follow-up operations.
- Windows startup/shutdown, paired database/document backup, and isolated restore scripts.

## API changes

All endpoints below use `/api` and existing bearer authentication. Server-side ownership/role checks remain authoritative.

| Method | Path | Purpose |
|---|---|---|
| PATCH | `/account/profile` | Update own allowlisted profile and preferred language |
| POST | `/account/password` | Current-password-verified password change and session invalidation |
| POST | `/admin/doctors/{id}/password-reset` | Administrator-assisted recovery |
| POST | `/admin/patients/{id}/password-reset` | Administrator-assisted recovery |
| POST | `/doctor-leave/preview` | Preview own affected slots/bookings |
| POST | `/doctor-leave` | Apply own leave, with explicit booking cancellation |
| GET | `/notifications/page?page=1&limit=20` | Own notifications, total pages and unread count |
| GET | `/notifications/unread-count` | Own unread count |
| PATCH | `/notifications/read-all` | Mark own notices read |
| GET | `/receipts?page=1&limit=20` | Own consultation invoices |
| GET | `/receipts/{id}` | Own printable invoice detail |
| GET | `/availability` | Adds `from`, `to`, `specialization` alongside existing filters |
| GET | `/admin/reports/summary` | Adds rates, denominator, pending-over-seven-days and metric notes |

Leave body: `{ "from": "YYYY-MM-DD", "to": "YYYY-MM-DD", "reason": "…", "cancelAffectedAppointments": false }`. Preview first; explicitly set the last field true only after reviewing affected bookings.

Profile body: name, preferredLanguage (`en`, `hi`, `mr`), and patient age/gender/phone/address/bloodGroup/state/district/taluka/village. Password body: currentPassword, newPassword. Recovery body: adminPassword, newPassword. Never put credentials in URLs or logs.

The legacy notification list endpoint remains for compatibility. Legacy DELETE appointment/schedule operations retain history rather than physically deleting it.

## Schema and migration

New columns: users.token_version/preferred_language; appointments.active_slot_marker; doctor_availability.status/cancellation_reason/cancelled_by/cancelled_at; notifications.created_at. New doctor_leave table and notification/leave indexes. Appointment unique index and check constraint enforce active-slot integrity.

Stop writers and back up both the database and verification documents before upgrading. Migration 002 stops on pre-existing duplicate non-cancelled provider/date/time groups; it does not delete or guess which clinical history to keep. Review those records before retrying. MySQL DDL auto-commits, so restore is the rollback procedure; do not drop the new integrity constraint as a shortcut.

From the repository root, with MySQL 8.0.16 or later:

```powershell
Push-Location .\backend-springboot
mysql.exe -u root -p arogya_rural --execute="source migrations/001_admin_portal.sql"
# Continue only if the preceding command succeeds.
mysql.exe -u root -p arogya_rural --execute="source migrations/002_workflow_enhancements.sql"
Pop-Location
```

This fixes the earlier missing-file error: migrations are inside **backend-springboot**, not the repository root. Both scripts are additive and rerunnable. Do not use MySQL's `--force` option. Check output and exit status before starting the backend. Existing installations must apply the SQL migration; Hibernate `update` alone is not a substitute for backfilling markers and checking conflicts.

A PostgreSQL variant is supplied as `backend-springboot/migrations/002_workflow_enhancements_postgresql.sql`. It assumes the existing admin schema and runs transactionally. Neither dialect's SQL migration was executed on a production database during this task.

## Running locally on Windows

The bundled Maven executable is at `<repository>/apache-maven-3.9.11/bin/mvn.cmd`; the earlier `..\apache-maven...` command works only when your working directory is **backend-springboot**.

Prerequisites: Java 17+ (this workspace uses JDK 21), Node/npm, MySQL running, frontend dependencies installed, and the existing ignored local Spring configuration with correct DB credentials. AI additionally needs its Python environment/dependencies and provider configuration.

After applying migrations, from the repository root:

```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21'
.\scripts\Start-Project.ps1
# Or include the configured AI service:
.\scripts\Start-Project.ps1 -WithAI
# Stop only process trees started and tracked by these scripts:
.\scripts\Stop-Project.ps1
```

Frontend: `http://127.0.0.1:5173`; backend health: `http://127.0.0.1:5001/health`; optional AI health: `http://127.0.0.1:8000/health`.

Scripts reuse a healthy service already on a required port. They refuse to start over an occupied port whose expected health check fails. Reused untracked processes are never stopped by Stop-Project. It validates PID plus start time before stopping a tracked process tree. Logs/process records go into ignored `.local-runtime/`. If startup fails, inspect its service log and error log; correct DB credentials instead of repeatedly changing guessed Maven paths. Previously running services require a restart to load Java changes; a healthy old process is not proof it contains the new code.

Manual backend run:

```powershell
Push-Location .\backend-springboot
..\apache-maven-3.9.11\bin\mvn.cmd spring-boot:run '-Dspring-boot.run.profiles=local' '-Dspring-boot.run.jvmArguments=-Duser.timezone=Asia/Kolkata'
Pop-Location
```

Scripts were parsed with PowerShell's parser; their full start/stop and backup/restore lifecycle was not executed in this validation pass.

## Tests and evidence

```powershell
Push-Location .\backend-springboot
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21'
..\apache-maven-3.9.11\bin\mvn.cmd test
Pop-Location
Push-Location .\frontend
npm.cmd test
npm.cmd run build
Pop-Location
git diff --check
```

The frontend tests use Node's built-in test runner; no new dependency is required. They check registration errors and numeric zero, multibyte password limits, error messaging, notification destinations, dictionary coverage and money/date formatting. They are utility regression tests, not simulated browser interactions.

Backend integration tests use disposable H2 databases in MySQL compatibility mode and fictional fixtures. Concurrent callers compete for one slot; service rollback and direct database uniqueness/check constraints are tested separately. Tests also exercise JWT invalidation, stale bearer behavior on login, validation details, profile protection/history, leave consent/idempotence, notification ownership, receipt ownership and existing admin/invoice/AI behavior. No paid AI calls are made.

The final command results are recorded in the completion note below. A successful H2 test does **not** certify MySQL/PostgreSQL migration compatibility or production locking behavior; run the concurrency/migration acceptance cases against a disposable instance of the deployed engine before rollout.

Browser verification was attempted but not completed: the browser access host was unavailable, and native app approval timed out. No registration, approval, booking, printing, mobile, keyboard or language-switching workflow is claimed as browser-verified. Code contains native-dialog focus behavior and visible focus styles; screen-reader, contrast, zoom and touch behavior still need manual checks.

## Deployment configuration

- Apply migrations before releasing application code; back up and test restoration first. Prefer `JPA_DDL_AUTO=validate` after establishing the deployed schema.
- Set DATABASE_URL/DB_HOST/DB_PORT/DB_NAME, DB_USERNAME and DB_PASSWORD through private environment configuration. Do not commit local properties, logs, backups or uploads.
- Set a strong JWT_SECRET; the development fallback is not suitable for deployment. Configure JWT_EXPIRATION_MS deliberately. Password changes increment tokenVersion; older tokens lacking this claim are treated as version zero for compatibility, so changing a password revokes them.
- Set CORS_ALLOWED_ORIGINS to the actual frontend origin and build frontend with the actual VITE_API_URL. Use HTTPS and a restricted database connection in hosting configuration.
- Appointment dates/times are local clinic wall times; run Java with `-Duser.timezone=Asia/Kolkata` (the local runner sets this). Do not reinterpret stored appointment dates as UTC instants. International clinic time zones are outside this implementation.
- Put VERIFICATION_UPLOAD_DIRECTORY on durable private storage, with the same files available after restart. Pair it with database backups. No antivirus scanning integration is supplied.
- Set AI_SERVICE_BASE_URL and provider credentials privately. The frontend's 90-second cap is separate from AI_SERVICE_READ_TIMEOUT on the backend; keep reverse-proxy and backend limits consistent. Unavailable AI returns an error, never a fake successful draft.
- Auth rate limiting defaults to 30 POST auth attempts per remote address/minute in one JVM. Configure `app.auth.rate-limit` for the environment. It ignores untrusted forwarded-IP headers. Behind a proxy, all clients may share one address unless trusted proxy handling is configured; add edge rate limiting for multi-instance deployment. It is not a distributed limiter.
- SQL display is off by default and bind logging/request-detail logging is disabled. Review any local/hosting overrides before deployment.
- JWT storage remains the existing browser localStorage design; no cookie/session architecture migration was attempted.

## Backup and isolated restore

From the repository root, after stopping all writers (including any untracked/externally started services):

```powershell
.\scripts\Backup-Project.ps1 -Database arogya_rural -DatabaseUser root -DocumentDirectory '.\backend-springboot\uploads\doctor-verification' -MaintenanceConfirmed
```

Use the actual configured document directory. The script prompts for the MySQL password, dumps the database, copies documents, and records a dump SHA-256 in a manifest. The ignored `.local-backups/<timestamp>/` output contains sensitive information; store it privately and encrypt it using your approved backup system. This script does not encrypt backups.

To rehearse restoration without overwriting the application database or uploads:

```powershell
.\scripts\Restore-TestBackup.ps1 -BackupDirectory '.\.local-backups\<timestamp>' -TestDatabase arogya_restore_demo_01 -RestoredDocumentDirectory '.\.local-backups\restored-demo-documents' -DatabaseUser root
```

Choose a fresh `arogya_restore_*` database and a new document destination. The script verifies the dump hash, uses CREATE DATABASE without IF NOT EXISTS (so an existing target fails), imports into that new database, and copies files. It never drops or overwrites a database. On failure the isolated partial target is left for inspection.

Then compare row counts, invoice uniqueness and file references; point a separate backend at the restored database and restored documents; verify fictional login, invoice access and authorized certificate downloads. Do not switch production to the restored copy until those checks pass. No backup or restore was performed here, and no restore is claimed successful.

## Remaining limitations / incomplete scope

- Localization is substantial but not exhaustive: core labels/navigation/statuses/forms and safety copy are translated; some longer instructional copy, dynamic validation/server messages, notification bodies and print-only labels still fall back to English. User-entered names, locations and clinical text are intentionally not translated. Native Hindi/Marathi review has not occurred. Full requested translation coverage remains unfinished.
- Browser/mobile/printing/accessibility workflows remain unverified due to the tooling blocker above. Frontend tests do not replace those checks.
- Startup/shutdown lifecycle, both SQL migrations, deployed-engine concurrency, backup and isolated restoration still need execution in the intended environment.
- Recovery is administrator-assisted, not an email/SMS token workflow. Support staff must verify identity out of band. There is no configured notification delivery provider or online payment collection.
- No complete load test, query-count benchmark, large-data export benchmark or image optimization was performed. Route splitting and page-at-a-time exports exist; patient/doctor legacy list APIs are not all converted to pagination.
- Leave is date-range cancellation with retained history; reversing leave or restoring cancelled schedules is not implemented. Repeating the same date range returns the existing leave record. It does not edit its reason.
- Notification content localization and generalized delivery/event deduplication are not complete. Booking/cancellation/leave paths are guarded, but there is no global idempotency-key framework for every endpoint.
- AI source context guards were added for follow-up, but no live provider/voice/OCR end-to-end checks were run.

## Manual acceptance checklist

Use fictional accounts and a separate test database/document directory.

1. Run migration 001 then 002 twice. Both reruns should succeed. In a separate disposable schema with conflicting active slots, 002 must stop before changing the schema; no histories should disappear.
2. Try patient registration with missing location, invalid email, mismatch and duplicate email. Correct fields, review, submit once; confirm patient-only navigation.
3. Register a doctor with zero experience/fee and required professional fields. Confirm pending onboarding and blocked publication/practice. Upload a certificate; try an invalid replacement and confirm the original remains.
4. As admin, reject with a reason. As doctor, correct and resubmit. Approve as admin; check provider identifier and audit entry. Doctor cannot modify approved credentials.
5. Publish two future slots. Filter by village/date range/specialization; follow a booking link and check doctor/date/time selection. Compete for the same slot from two sessions; only one may succeed.
6. Reschedule into a free slot, then into a taken slot. The rejected attempt must preserve the original booking/location. Cancel twice and confirm retained history, one status-change event and reusable slot. Reject past bookings and reopening finished visits.
7. Preview leave with bookings. Decline cancellation and verify no changes. Explicitly confirm; affected patients receive notices and publishing/booking on that leave range fails.
8. Complete a fictional visit and repeat completion; exactly one invoice must exist. Check prescription/receipt print layout. Another patient must not access that receipt by changing the ID. Unpaid/waived labels must be clear.
9. Edit own profile/language, reload and verify persistence; attempt role/status/email changes through the API and confirm protected fields remain unchanged. Historical location snapshots must remain intact.
10. Change password with an incorrect then correct current password. Old bearer tokens fail, new login succeeds. Admin recovery requires the admin password, leaves an audit entry and invalidates prior sessions.
11. Verify notification counts, timestamp, pagination, read-all and related links for each role. Other users' notices must stay private.
12. Suspend/reactivate a fictional doctor and patient. Confirm server access restrictions and retained appointment history.
13. Check report date boundaries, zero denominators, status totals, aging and CSV filters. Open CSV in a spreadsheet and confirm a name beginning with `=` is text, not an executable formula.
14. Check English/Hindi/Marathi switching and persistence. At 320/375/768px widths and 200% zoom, navigate every role menu using keyboard and touch; inspect focus visibility, modal focus/escape/restoration, form labels, errors and print pages.
15. Stop only the test backend/AI service. Confirm actionable UI failure states, editable clinical drafts and explicit retry. Change a visit while AI follow-up is pending; its old result must not populate the new context.
16. Run startup twice, then shutdown; confirm it reuses healthy services and stops only owned process trees. Test occupied-port/missing-credential cases.
17. Back up and restore to a fresh isolated database/documents directory; compare counts and access before calling the backup tested.

## Final validation results — 3 November 2026

- Backend Maven suite: **76 tests, 0 failures, 0 errors, 0 skipped**; BUILD SUCCESS. Includes 16 enhancement workflow tests, direct database invariant checks and the pending-provider follow-up restriction.
- Frontend Node tests: **12 passed, 0 failed**.
- Vite production build: **passed**, 11.13 seconds in the final run. Initial application JS chunk: **233.21 kB / 81.44 kB gzip**, including the translation dictionary. This is a bundle measurement, not a browser-speed benchmark. The hero image remains 2.16 MB. Browserslist reported stale compatibility data; the build still passed.
- PowerShell: all five scripts parsed without syntax errors. Lifecycle/restore execution not performed.
- `git diff --check`: passed. No lint command is defined in frontend/package.json.
- Browser workflows: none completed; browser host unavailable/native approval timed out.
- Live migrations, deployment, backup and restore: not performed.


## Development blank-screen fix

Vite's development CommonJS interop creates a local `lazy` binding at the React import position. A lazy page declaration preceding that import caused a temporal-dead-zone error in development, although the production build passed. App.jsx now places static imports before lazy declarations. `npm run test:dev` (with Vite running) evaluates the actual served entry module with dependency stubs and checks route-tree construction. It detects this initialization failure; it is not a full browser-rendering test.

Local startup follow-up: the database and verification documents were backed up under ignored `.local-backups/`, migrations 001 and 002 completed successfully on the local MySQL database, and the current backend was restarted. Frontend, backend and AI health requests returned HTTP 200. Backup restoration and production deployment were not performed.

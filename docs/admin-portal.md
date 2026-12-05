# Admin Portal delivery notes

Implemented in the existing React 18 / Vite / Tailwind and Spring Boot / JPA stack, as confirmed in chat.
No Express backend was introduced. No new npm or Maven dependency was needed: Spring already provides
multipart upload support, and Java provides filesystem, CSV, and transaction primitives.

## Delivered functionality

- `/admin`: database summaries and links to recent registrations, pending verification, today's appointments,
  upcoming village schedules, and recent administrative actions.
- Doctor management: search, filters, pagination, grouped professional review, private documents,
  manual approval/rejection, rejection reasons, and immutable internal Provider IDs.
- Pending/rejected doctor dashboard and profile: professional corrections (including specialization),
  document uploads/removal/replacement, status and rejection feedback, and resubmission.
- Doctor/patient suspension and reactivation, in-app notifications, future appointment warnings,
  and preservation of appointment/clinical history.
- Patient account details and operational appointment counts; appointment and schedule monitoring.
- Consultation invoices, fee and Provider ID snapshots, payment status tracking, printable receipt,
  database financial aggregates, filtered CSV exports, and append-only audit-log browsing.
- Provider identification in doctor cards/profiles, appointment details, prescription printing, receipts,
  and admin lists/exports. Claimed medical registration stays separate from platform identification.

## Schema and migration

`users`: account_status (active/suspended).

`doctors`: medical_council_name, medical_council_registration_number, registration_state,
registration_year, verification_status (pending/verified/rejected), verification_submitted_at,
verified_at, verified_by, verification_note, verification_source_url, rejection_reason,
internal_registration_id. Unique council/registration pair and Provider ID indexes.

New tables: doctor_verification_documents, admin_audit_logs, consultation_invoices.
Explicit owner/actor/appointment/doctor/patient foreign keys. Invoice appointment and invoice number
are unique. Common status/date/action filters have indexes in the migration.

`appointments`: created_at plus state/district/taluka/village snapshots. Old timestamps remain unknown;
location backfill uses matching original schedule records only. History is retained on cancellation.

From `backend-springboot`, using the actual MySQL user/database names:

```sh
mysql -u root -p arogya_rural --execute="source migrations/001_admin_portal.sql"
```

The migration checks before adding columns/indexes and creates missing tables. It does not recreate the database.
**The SQL migration has not been executed against your live MySQL database during this task.** Tests create a
separate H2 test schema; they do not prove production migration compatibility or its second-run behavior.
The SQL is for MySQL 8. Existing PostgreSQL deployments retain Hibernate schema-update support; a dedicated
PostgreSQL migration is not supplied. Existing doctors default to pending rather than being silently approved.

## Workflows and security

Approval checks complete professional fields and a registration certificate, locks the doctor row, and
atomically writes verification, audit and notification data. Provider ID is
`AR-DR-YYYY-XXXXXX` (approval year + zero-padded Doctor ID). Re-approval preserves it.
Rejection requires a reason; correction and resubmission returns the doctor to pending.

Completion locks the appointment and creates exactly one invoice in the same transaction. The unique
appointment constraint provides a database backstop. Invoice number is `AR-BILL-YYYY-XXXXXXXX`, using the
appointment ID. Fee and Provider ID snapshots do not change when the doctor profile changes.

Audits record actor, action, target, time, description, and previous/new status/reason for approval,
rejection, suspension/reactivation and payment changes. No normal update/delete audit API exists.
No clinical notes, document binaries, JWTs or password hashes are written to audit metadata.

Public admin registration is rejected. Admin APIs require server-side ADMIN authorization. JWT requests
reload account status, so suspension applies to existing sessions. Patient discovery, schedules and booking
exclude unavailable providers. Clinical creation/update and scheduling require verified active doctors.
Documents require owner/admin authentication, randomized filenames, path containment, MIME/extension/signature
validation and a 5 MB limit. Uploads are ignored by Git and are not statically served. Approved submissions
cannot be edited by doctors. CSV values are escaped and protected against spreadsheet formula execution.

Existing admin clinical permissions outside the new portal remain unchanged to preserve the previous API;
the new portal fetches operational metadata only. No government registry integration is claimed.

## API inventory

See [API reference](api.md#admin-portal-apis) for exact methods, paths, filters and request bodies.
New namespaces: `/api/admin/**` and `/api/doctors/verification/**`.
There is no public admin creation endpoint. A controlled `bootstrap-admin` profile is documented in the README,
including optional fictional demonstration doctor data and environment-only passwords.

## Validation

- Backend: Maven/JUnit suite, **59 tests, 0 failures, 0 errors, 0 skipped**, including 20 new integration tests.
- Existing rural location, booking, notifications and AI tests passed. The new clinical workflow test also
  exercises medical record/prescription creation and invoice generation.
- Frontend: `npm run build` passed. Vite reports only the pre-existing stale Browserslist data notice.
- `git diff --check` passed. No lint script is configured in this frontend or Maven project.
- No live browser walkthrough or live database migration was performed; the scenarios below are manual checks.
- No commit or push was made. Pre-existing untracked user files were preserved.

## Manual checks after migration and restart

1. Log in with an existing administrator, or use the documented controlled bootstrap profile once.
2. Register **Dr Rahul Patil** with fictional council/registration `DEMO-MMC-2026-001`, General Medicine,
   MBBS, 5 years, fee 300, Maharashtra. Confirm pending status and that schedule publication is blocked.
3. Upload a demo PDF/JPG/PNG registration certificate; optionally upload qualification proof. Submit.
4. In Admin ? Doctor Verification, review the professional data and private document; approve with a note.
   Check the Provider ID and notification. Also exercise reject ? correct details ? resubmit on another demo account.
5. As the verified doctor, publish a future village slot in Maharashtra / Gondia / Tirora / Mundikota.
6. Register/log in as a patient in that village and book the slot. Confirm pending/rejected doctors stay hidden.
7. As doctor, complete the visit with a record and prescription. Check the prescription print identifiers.
8. In Admin ? Billing, confirm one invoice with the 300 fee snapshot, print the receipt, mark paid, and verify its audit entry.
9. Suspend the doctor. Confirm the future-booking warning, hidden discovery/schedules, and rejected new bookings.
   Confirm existing appointments and records remain; reactivate and check discovery again.
10. Exercise admin filters/pagination, reports, CSV exports, empty results and API failure states.

## Assumptions and remaining deployment checks

- Manual administrator review establishes platform verification; it does not certify a government licence.
- Local private-file storage is used. Production must configure a persistent `VERIFICATION_UPLOAD_DIRECTORY`
  and back it up with the database. No SMS/email, payment gateway, or server-generated PDF was added.
- No production credentials, existing account states, or live data were modified in this session.
- No Express/Jest/Supertest/npm migration command is supplied because this checkout is Spring Boot;
  Maven/JUnit and the additive SQL migration are the equivalents.
- Live MySQL migration, browser usability checks, and deployment remain unexecuted, as described above.

## Exact files created

- [backend-springboot/migrations/001_admin_portal.sql](../backend-springboot/migrations/001_admin_portal.sql)
- [backend-springboot/src/main/java/com/arogya/rural/config/AdminBootstrap.java](../backend-springboot/src/main/java/com/arogya/rural/config/AdminBootstrap.java)
- [backend-springboot/src/main/java/com/arogya/rural/controller/AdminController.java](../backend-springboot/src/main/java/com/arogya/rural/controller/AdminController.java)
- [backend-springboot/src/main/java/com/arogya/rural/controller/VerificationController.java](../backend-springboot/src/main/java/com/arogya/rural/controller/VerificationController.java)
- [backend-springboot/src/main/java/com/arogya/rural/entity/AdminAuditLog.java](../backend-springboot/src/main/java/com/arogya/rural/entity/AdminAuditLog.java)
- [backend-springboot/src/main/java/com/arogya/rural/entity/ConsultationInvoice.java](../backend-springboot/src/main/java/com/arogya/rural/entity/ConsultationInvoice.java)
- [backend-springboot/src/main/java/com/arogya/rural/entity/DoctorVerificationDocument.java](../backend-springboot/src/main/java/com/arogya/rural/entity/DoctorVerificationDocument.java)
- [backend-springboot/src/main/java/com/arogya/rural/repository/AdminAuditLogRepository.java](../backend-springboot/src/main/java/com/arogya/rural/repository/AdminAuditLogRepository.java)
- [backend-springboot/src/main/java/com/arogya/rural/repository/ConsultationInvoiceRepository.java](../backend-springboot/src/main/java/com/arogya/rural/repository/ConsultationInvoiceRepository.java)
- [backend-springboot/src/main/java/com/arogya/rural/repository/DoctorVerificationDocumentRepository.java](../backend-springboot/src/main/java/com/arogya/rural/repository/DoctorVerificationDocumentRepository.java)
- [backend-springboot/src/main/java/com/arogya/rural/service/AdminActionService.java](../backend-springboot/src/main/java/com/arogya/rural/service/AdminActionService.java)
- [backend-springboot/src/main/java/com/arogya/rural/service/AdminQueryService.java](../backend-springboot/src/main/java/com/arogya/rural/service/AdminQueryService.java)
- [backend-springboot/src/main/java/com/arogya/rural/service/InvoiceService.java](../backend-springboot/src/main/java/com/arogya/rural/service/InvoiceService.java)
- [backend-springboot/src/main/java/com/arogya/rural/service/ProfessionalDetails.java](../backend-springboot/src/main/java/com/arogya/rural/service/ProfessionalDetails.java)
- [backend-springboot/src/main/java/com/arogya/rural/service/ProviderGuard.java](../backend-springboot/src/main/java/com/arogya/rural/service/ProviderGuard.java)
- [backend-springboot/src/main/java/com/arogya/rural/service/VerificationDocumentService.java](../backend-springboot/src/main/java/com/arogya/rural/service/VerificationDocumentService.java)
- [backend-springboot/src/main/java/com/arogya/rural/service/VerificationService.java](../backend-springboot/src/main/java/com/arogya/rural/service/VerificationService.java)
- [backend-springboot/src/test/java/com/arogya/rural/service/AdminPortalTest.java](../backend-springboot/src/test/java/com/arogya/rural/service/AdminPortalTest.java)
- [docs/admin-portal.md](../docs/admin-portal.md)
- [frontend/src/api/admin.js](../frontend/src/api/admin.js)
- [frontend/src/components/ConfirmActionModal.jsx](../frontend/src/components/ConfirmActionModal.jsx)
- [frontend/src/components/DoctorVerificationPanel.jsx](../frontend/src/components/DoctorVerificationPanel.jsx)
- [frontend/src/components/ProviderIdentification.jsx](../frontend/src/components/ProviderIdentification.jsx)
- [frontend/src/pages/admin/AdminDetailPage.jsx](../frontend/src/pages/admin/AdminDetailPage.jsx)
- [frontend/src/pages/admin/AdminListPage.jsx](../frontend/src/pages/admin/AdminListPage.jsx)
- [frontend/src/pages/admin/AdminOverviewPage.jsx](../frontend/src/pages/admin/AdminOverviewPage.jsx)
- [frontend/src/pages/admin/AdminShell.jsx](../frontend/src/pages/admin/AdminShell.jsx)

## Exact files modified

- [.gitignore](../.gitignore)
- [README.md](../README.md)
- [backend-springboot/src/main/java/com/arogya/rural/dto/request/RegisterRequest.java](../backend-springboot/src/main/java/com/arogya/rural/dto/request/RegisterRequest.java)
- [backend-springboot/src/main/java/com/arogya/rural/dto/response/AppointmentResponse.java](../backend-springboot/src/main/java/com/arogya/rural/dto/response/AppointmentResponse.java)
- [backend-springboot/src/main/java/com/arogya/rural/dto/response/DoctorResponse.java](../backend-springboot/src/main/java/com/arogya/rural/dto/response/DoctorResponse.java)
- [backend-springboot/src/main/java/com/arogya/rural/entity/Appointment.java](../backend-springboot/src/main/java/com/arogya/rural/entity/Appointment.java)
- [backend-springboot/src/main/java/com/arogya/rural/entity/Doctor.java](../backend-springboot/src/main/java/com/arogya/rural/entity/Doctor.java)
- [backend-springboot/src/main/java/com/arogya/rural/entity/User.java](../backend-springboot/src/main/java/com/arogya/rural/entity/User.java)
- [backend-springboot/src/main/java/com/arogya/rural/exception/GlobalExceptionHandler.java](../backend-springboot/src/main/java/com/arogya/rural/exception/GlobalExceptionHandler.java)
- [backend-springboot/src/main/java/com/arogya/rural/repository/AppointmentRepository.java](../backend-springboot/src/main/java/com/arogya/rural/repository/AppointmentRepository.java)
- [backend-springboot/src/main/java/com/arogya/rural/repository/DoctorAvailabilityRepository.java](../backend-springboot/src/main/java/com/arogya/rural/repository/DoctorAvailabilityRepository.java)
- [backend-springboot/src/main/java/com/arogya/rural/repository/DoctorRepository.java](../backend-springboot/src/main/java/com/arogya/rural/repository/DoctorRepository.java)
- [backend-springboot/src/main/java/com/arogya/rural/repository/MedicalRecordRepository.java](../backend-springboot/src/main/java/com/arogya/rural/repository/MedicalRecordRepository.java)
- [backend-springboot/src/main/java/com/arogya/rural/repository/PatientRepository.java](../backend-springboot/src/main/java/com/arogya/rural/repository/PatientRepository.java)
- [backend-springboot/src/main/java/com/arogya/rural/repository/UserRepository.java](../backend-springboot/src/main/java/com/arogya/rural/repository/UserRepository.java)
- [backend-springboot/src/main/java/com/arogya/rural/security/JwtAuthenticationFilter.java](../backend-springboot/src/main/java/com/arogya/rural/security/JwtAuthenticationFilter.java)
- [backend-springboot/src/main/java/com/arogya/rural/security/SecurityConfig.java](../backend-springboot/src/main/java/com/arogya/rural/security/SecurityConfig.java)
- [backend-springboot/src/main/java/com/arogya/rural/security/UserPrincipal.java](../backend-springboot/src/main/java/com/arogya/rural/security/UserPrincipal.java)
- [backend-springboot/src/main/java/com/arogya/rural/service/AppointmentService.java](../backend-springboot/src/main/java/com/arogya/rural/service/AppointmentService.java)
- [backend-springboot/src/main/java/com/arogya/rural/service/AuthService.java](../backend-springboot/src/main/java/com/arogya/rural/service/AuthService.java)
- [backend-springboot/src/main/java/com/arogya/rural/service/AvailabilityService.java](../backend-springboot/src/main/java/com/arogya/rural/service/AvailabilityService.java)
- [backend-springboot/src/main/java/com/arogya/rural/service/MedicalRecordService.java](../backend-springboot/src/main/java/com/arogya/rural/service/MedicalRecordService.java)
- [backend-springboot/src/main/java/com/arogya/rural/service/PrescriptionService.java](../backend-springboot/src/main/java/com/arogya/rural/service/PrescriptionService.java)
- [backend-springboot/src/main/resources/application.properties](../backend-springboot/src/main/resources/application.properties)
- [backend-springboot/src/test/java/com/arogya/rural/service/ServiceWorkflowTest.java](../backend-springboot/src/test/java/com/arogya/rural/service/ServiceWorkflowTest.java)
- [docs/api.md](../docs/api.md)
- [frontend/src/App.jsx](../frontend/src/App.jsx)
- [frontend/src/components/AppointmentCard.jsx](../frontend/src/components/AppointmentCard.jsx)
- [frontend/src/components/Badge.jsx](../frontend/src/components/Badge.jsx)
- [frontend/src/components/DoctorCard.jsx](../frontend/src/components/DoctorCard.jsx)
- [frontend/src/components/PrescriptionCard.jsx](../frontend/src/components/PrescriptionCard.jsx)
- [frontend/src/components/Sidebar.jsx](../frontend/src/components/Sidebar.jsx)
- [frontend/src/index.css](../frontend/src/index.css)
- [frontend/src/pages/AdminDashboard.jsx](../frontend/src/pages/AdminDashboard.jsx)
- [frontend/src/pages/AppointmentPage.jsx](../frontend/src/pages/AppointmentPage.jsx)
- [frontend/src/pages/DoctorDashboard.jsx](../frontend/src/pages/DoctorDashboard.jsx)
- [frontend/src/pages/DoctorDetailsPage.jsx](../frontend/src/pages/DoctorDetailsPage.jsx)
- [frontend/src/pages/ProfilePage.jsx](../frontend/src/pages/ProfilePage.jsx)
- [frontend/src/pages/RegisterPage.jsx](../frontend/src/pages/RegisterPage.jsx)

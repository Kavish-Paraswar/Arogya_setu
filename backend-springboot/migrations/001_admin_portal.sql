-- MySQL 8 additive migration. Select the existing database before sourcing this file.
-- No existing table or row is deleted. DDL auto-commits in MySQL; reruns resume safely.
DELIMITER //
DROP PROCEDURE IF EXISTS migrate_arogya_admin//
CREATE PROCEDURE migrate_arogya_admin()
BEGIN
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='users' AND column_name='account_status') THEN
    ALTER TABLE users ADD COLUMN account_status VARCHAR(20) NOT NULL DEFAULT 'active';
    SELECT 'Added users.account_status' AS migration_action;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='doctors' AND column_name='medical_council_name') THEN
    ALTER TABLE doctors ADD COLUMN medical_council_name VARCHAR(255) NULL;
    SELECT 'Added doctors.medical_council_name' AS migration_action;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='doctors' AND column_name='medical_council_registration_number') THEN
    ALTER TABLE doctors ADD COLUMN medical_council_registration_number VARCHAR(255) NULL;
    SELECT 'Added doctors.medical_council_registration_number' AS migration_action;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='doctors' AND column_name='registration_state') THEN
    ALTER TABLE doctors ADD COLUMN registration_state VARCHAR(255) NULL;
    SELECT 'Added doctors.registration_state' AS migration_action;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='doctors' AND column_name='registration_year') THEN
    ALTER TABLE doctors ADD COLUMN registration_year INT NULL;
    SELECT 'Added doctors.registration_year' AS migration_action;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='doctors' AND column_name='verification_status') THEN
    ALTER TABLE doctors ADD COLUMN verification_status VARCHAR(20) NOT NULL DEFAULT 'pending';
    SELECT 'Added doctors.verification_status' AS migration_action;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='doctors' AND column_name='verification_submitted_at') THEN
    ALTER TABLE doctors ADD COLUMN verification_submitted_at DATETIME(6) NULL;
    SELECT 'Added doctors.verification_submitted_at' AS migration_action;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='doctors' AND column_name='verified_at') THEN
    ALTER TABLE doctors ADD COLUMN verified_at DATETIME(6) NULL;
    SELECT 'Added doctors.verified_at' AS migration_action;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='doctors' AND column_name='verified_by') THEN
    ALTER TABLE doctors ADD COLUMN verified_by BIGINT NULL;
    SELECT 'Added doctors.verified_by' AS migration_action;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='doctors' AND column_name='verification_note') THEN
    ALTER TABLE doctors ADD COLUMN verification_note VARCHAR(2000) NULL;
    SELECT 'Added doctors.verification_note' AS migration_action;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='doctors' AND column_name='rejection_reason') THEN
    ALTER TABLE doctors ADD COLUMN rejection_reason VARCHAR(2000) NULL;
    SELECT 'Added doctors.rejection_reason' AS migration_action;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='doctors' AND column_name='verification_source_url') THEN
    ALTER TABLE doctors ADD COLUMN verification_source_url VARCHAR(255) NULL;
    SELECT 'Added doctors.verification_source_url' AS migration_action;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='doctors' AND column_name='internal_registration_id') THEN
    ALTER TABLE doctors ADD COLUMN internal_registration_id VARCHAR(255) NULL;
    SELECT 'Added doctors.internal_registration_id' AS migration_action;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='appointments' AND column_name='state') THEN
    ALTER TABLE appointments ADD COLUMN state VARCHAR(255) NULL;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='appointments' AND column_name='district') THEN
    ALTER TABLE appointments ADD COLUMN district VARCHAR(255) NULL;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='appointments' AND column_name='taluka') THEN
    ALTER TABLE appointments ADD COLUMN taluka VARCHAR(255) NULL;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='appointments' AND column_name='village') THEN
    ALTER TABLE appointments ADD COLUMN village VARCHAR(255) NULL;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='appointments' AND column_name='created_at') THEN
    ALTER TABLE appointments ADD COLUMN created_at DATETIME(6) NULL;
  END IF;
  -- Preserve the location of existing appointments where the original slot still exists.
  UPDATE appointments a JOIN doctor_availability s ON s.doctor_id=a.doctor_id AND s.available_date=a.appointment_date AND s.start_time=a.appointment_time
  SET a.state=s.state, a.district=s.district, a.taluka=s.taluka, a.village=s.village WHERE a.village IS NULL;
  CREATE TABLE IF NOT EXISTS doctor_verification_documents (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    doctor_id BIGINT NOT NULL,
    document_type VARCHAR(255), stored_file_name VARCHAR(255), original_file_name VARCHAR(255),
    mime_type VARCHAR(255), file_size BIGINT NOT NULL, uploaded_at DATETIME(6),
    CONSTRAINT fk_verification_doctor FOREIGN KEY (doctor_id) REFERENCES doctors(id)
  );
  CREATE TABLE IF NOT EXISTS admin_audit_logs (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    admin_user_id BIGINT NOT NULL, action VARCHAR(255), target_type VARCHAR(255), target_id BIGINT,
    description VARCHAR(2000), metadata VARCHAR(4000), created_at DATETIME(6),
    CONSTRAINT fk_audit_admin FOREIGN KEY (admin_user_id) REFERENCES users(id)
  );
  CREATE TABLE IF NOT EXISTS consultation_invoices (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    appointment_id BIGINT NOT NULL, doctor_id BIGINT NOT NULL, patient_id BIGINT NOT NULL,
    invoice_number VARCHAR(255) NOT NULL, doctor_provider_id_snapshot VARCHAR(255),
    consultation_fee_snapshot DECIMAL(10,2), amount DECIMAL(10,2), payment_status VARCHAR(255),
    generated_at DATETIME(6), updated_at DATETIME(6),
    CONSTRAINT fk_invoice_appointment FOREIGN KEY (appointment_id) REFERENCES appointments(id),
    CONSTRAINT fk_invoice_doctor FOREIGN KEY (doctor_id) REFERENCES doctors(id),
    CONSTRAINT fk_invoice_patient FOREIGN KEY (patient_id) REFERENCES patients(id)
  );
  IF NOT EXISTS (SELECT 1 FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='doctors' AND index_name='uk_doctor_council') THEN
    CREATE UNIQUE INDEX uk_doctor_council ON doctors (medical_council_name,medical_council_registration_number);
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='doctors' AND index_name='uk_doctor_provider') THEN
    CREATE UNIQUE INDEX uk_doctor_provider ON doctors (internal_registration_id);
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='doctors' AND index_name='idx_doctor_verification') THEN
    CREATE INDEX idx_doctor_verification ON doctors (verification_status);
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='users' AND index_name='idx_user_account_status') THEN
    CREATE INDEX idx_user_account_status ON users (account_status);
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='consultation_invoices' AND index_name='uk_invoice_appointment') THEN
    CREATE UNIQUE INDEX uk_invoice_appointment ON consultation_invoices (appointment_id);
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='consultation_invoices' AND index_name='uk_invoice_number') THEN
    CREATE UNIQUE INDEX uk_invoice_number ON consultation_invoices (invoice_number);
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='consultation_invoices' AND index_name='idx_invoice_payment') THEN
    CREATE INDEX idx_invoice_payment ON consultation_invoices (payment_status);
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='admin_audit_logs' AND index_name='idx_audit_created') THEN
    CREATE INDEX idx_audit_created ON admin_audit_logs (created_at);
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='admin_audit_logs' AND index_name='idx_audit_action') THEN
    CREATE INDEX idx_audit_action ON admin_audit_logs (action);
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.referential_constraints WHERE constraint_schema=DATABASE() AND constraint_name='fk_doctor_verifier') THEN
    ALTER TABLE doctors ADD CONSTRAINT fk_doctor_verifier FOREIGN KEY (verified_by) REFERENCES users(id);
  END IF;
  SELECT 'Admin portal migration complete'  AS migration_action;
END//
CALL migrate_arogya_admin()//
DROP PROCEDURE migrate_arogya_admin//
DELIMITER ;

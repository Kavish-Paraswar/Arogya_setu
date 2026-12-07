-- Additive; apply after 006 only after backup and isolated rehearsal.
CREATE TABLE voice_self_service_calls (
 job_id BIGINT PRIMARY KEY, patient_id BIGINT NOT NULL, attempt_id BIGINT,
 code_hash VARCHAR(100), expires_at DATETIME(6), verified_at DATETIME(6),
 failed_checks INT NOT NULL DEFAULT 0, step INT NOT NULL DEFAULT 0,
 invalid_inputs INT NOT NULL DEFAULT 0, page INT NOT NULL DEFAULT 0,
 state VARCHAR(255), option_ids VARCHAR(1000), selected_slot_id BIGINT,
 slot_fingerprint VARCHAR(1000), booked_appointment_id BIGINT,
 version BIGINT NOT NULL DEFAULT 0,
 INDEX idx_self_service_expiry (expires_at),
 FOREIGN KEY (job_id) REFERENCES voice_jobs(id),
 FOREIGN KEY (patient_id) REFERENCES patients(id),
 FOREIGN KEY (attempt_id) REFERENCES voice_attempts(id)
);

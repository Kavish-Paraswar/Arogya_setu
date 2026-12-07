-- Additive MySQL 8 migration. Apply to an isolated test DB first.
-- No existing application tables are altered. Existing schema must already exist.
CREATE TABLE voice_preferences (
  patient_id BIGINT PRIMARY KEY,
  phone VARCHAR(20),
  language VARCHAR(8) NOT NULL,
  timezone VARCHAR(64) NOT NULL,
  window_start TIME NOT NULL,
  window_end TIME NOT NULL,
  consent BIT NOT NULL,
  consent_at DATETIME(6),
  consent_version VARCHAR(255),
  consent_source VARCHAR(255),
  opted_out_at DATETIME(6),
  verified_at DATETIME(6),
  verification_method VARCHAR(255),
  updated_at DATETIME(6),
  version BIGINT NOT NULL,
  FOREIGN KEY (patient_id) REFERENCES patients(id)
) ENGINE=InnoDB;

CREATE TABLE voice_audit (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  patient_id BIGINT,
  actor_id BIGINT,
  action VARCHAR(255),
  reference VARCHAR(255),
  created_at DATETIME(6),
  INDEX idx_voice_audit_patient (patient_id,
  created_at)
) ENGINE=InnoDB;

CREATE TABLE voice_followups (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  patient_id BIGINT,
  doctor_id BIGINT,
  created_by BIGINT,
  source_medical_record_id BIGINT,
  source_appointment_id BIGINT,
  approval_key VARCHAR(64) UNIQUE,
  due_at DATETIME(6),
  approved_message VARCHAR(500),
  status VARCHAR(255),
  created_at DATETIME(6),
  version BIGINT NOT NULL,
  FOREIGN KEY (patient_id) REFERENCES patients(id),
  FOREIGN KEY (doctor_id) REFERENCES doctors(id),
  INDEX idx_voice_followup_due (status,due_at)
) ENGINE=InnoDB;

CREATE TABLE voice_jobs (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  patient_id BIGINT,
  doctor_id BIGINT,
  appointment_id BIGINT,
  follow_up_task_id BIGINT,
  purpose VARCHAR(255),
  execution_mode VARCHAR(255),
  scheduled_at DATETIME(6),
  expires_at DATETIME(6),
  state VARCHAR(255),
  attempt_count INT NOT NULL,
  max_attempts INT NOT NULL,
  deduplication_key VARCHAR(255) NOT NULL UNIQUE,
  appointment_fingerprint VARCHAR(255),
  lease_expires_at DATETIME(6),
  lease_token VARCHAR(255),
  cancellation_reason VARCHAR(255),
  created_at DATETIME(6),
  version BIGINT NOT NULL,
  FOREIGN KEY (patient_id) REFERENCES patients(id),
  FOREIGN KEY (doctor_id) REFERENCES doctors(id),
  FOREIGN KEY (appointment_id) REFERENCES appointments(id),
  FOREIGN KEY (follow_up_task_id) REFERENCES voice_followups(id),
  INDEX idx_voice_job_due (state,scheduled_at),
  INDEX idx_voice_job_patient (patient_id)
) ENGINE=InnoDB;

CREATE TABLE voice_attempts (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  job_id BIGINT,
  patient_id BIGINT,
  execution_mode VARCHAR(255),
  provider_call_sid VARCHAR(255) UNIQUE,
  attempt_number INT NOT NULL,
  correlation VARCHAR(255) NOT NULL UNIQUE,
  transport_status VARCHAR(255),
  outcome VARCHAR(255),
  phone VARCHAR(255),
  language VARCHAR(255),
  started_at DATETIME(6),
  answered_at DATETIME(6),
  ended_at DATETIME(6),
  duration_seconds INT,
  error_code VARCHAR(255),
  interaction_step INT NOT NULL,
  reprompts INT NOT NULL,
  recipient_acknowledged BIT NOT NULL,
  version BIGINT NOT NULL,
  FOREIGN KEY (job_id) REFERENCES voice_jobs(id),
  INDEX idx_voice_attempt_patient (patient_id,started_at)
) ENGINE=InnoDB;

CREATE TABLE voice_callbacks (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  patient_id BIGINT,
  doctor_id BIGINT,
  attempt_id BIGINT UNIQUE,
  assigned_user_id BIGINT,
  reason VARCHAR(255),
  status VARCHAR(255),
  requested_at DATETIME(6),
  resolved_at DATETIME(6),
  resolution_note VARCHAR(500),
  version BIGINT NOT NULL,
  FOREIGN KEY (patient_id) REFERENCES patients(id),
  FOREIGN KEY (doctor_id) REFERENCES doctors(id),
  FOREIGN KEY (attempt_id) REFERENCES voice_attempts(id),
  FOREIGN KEY (assigned_user_id) REFERENCES users(id)
) ENGINE=InnoDB;

CREATE TABLE voice_suppressions (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  phone VARCHAR(20) NOT NULL UNIQUE,
  reason VARCHAR(255),
  created_at DATETIME(6)
) ENGINE=InnoDB;

CREATE TABLE voice_control (
  id BIGINT PRIMARY KEY,
  enabled BIT NOT NULL,
  usage_day DATETIME(6),
  reserved_today INT NOT NULL,
  version BIGINT NOT NULL
) ENGINE=InnoDB;

INSERT INTO voice_control (id,enabled,reserved_today,version) VALUES (1,0,0,0);

CREATE TABLE voice_turns (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 attempt_id BIGINT,
 step_number INT NOT NULL,
 response_xml VARCHAR(6000),
 UNIQUE KEY uk_voice_turn (attempt_id,step_number),
 FOREIGN KEY (attempt_id) REFERENCES voice_attempts(id)
) ENGINE=InnoDB;


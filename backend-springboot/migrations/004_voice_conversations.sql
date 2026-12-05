-- Additive migration. Apply only after 003, with an operator-reviewed backup.
CREATE TABLE voice_conversations (
 id VARCHAR(255) PRIMARY KEY, token_hash VARCHAR(64) NOT NULL UNIQUE,
 attempt_id BIGINT NOT NULL UNIQUE, patient_id BIGINT NOT NULL,
 provider_call_sid VARCHAR(255), purpose VARCHAR(255), language VARCHAR(255),
 assurance VARCHAR(255), state VARCHAR(255), expires_at DATETIME(6),
 tool_calls INT NOT NULL DEFAULT 0, turn_number INT NOT NULL DEFAULT 0, version BIGINT NOT NULL DEFAULT 0,
 FOREIGN KEY (attempt_id) REFERENCES voice_attempts(id), FOREIGN KEY (patient_id) REFERENCES patients(id)
);
CREATE TABLE voice_proposals (
 id VARCHAR(255) PRIMARY KEY, conversation_id VARCHAR(255) NOT NULL, patient_id BIGINT NOT NULL,
 appointment_id BIGINT NOT NULL, doctor_id BIGINT NOT NULL, slot_id BIGINT NOT NULL,
 source_fingerprint VARCHAR(255), slot_fingerprint VARCHAR(255), target_date DATE, target_time TIME(6),
 location VARCHAR(500), expires_at DATETIME(6), state VARCHAR(255), confirmed_at DATETIME(6), version BIGINT NOT NULL DEFAULT 0,
 INDEX idx_voice_proposal_patient (patient_id,state),
 FOREIGN KEY (conversation_id) REFERENCES voice_conversations(id), FOREIGN KEY (patient_id) REFERENCES patients(id),
 FOREIGN KEY (appointment_id) REFERENCES appointments(id), FOREIGN KEY (doctor_id) REFERENCES doctors(id),
 FOREIGN KEY (slot_id) REFERENCES doctor_availability(id)
);

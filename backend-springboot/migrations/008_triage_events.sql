-- Additive; apply after 007. Only needed where ddl-auto is not "update".
-- Anonymous symptom-check outcomes for the opt-in triage trends feature (FEATURE_TRIAGE_TRENDS_ENABLED).
-- No patient id, no symptom text, no time of day.
CREATE TABLE triage_events (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 event_date DATE NOT NULL,
 village VARCHAR(120),
 specialization VARCHAR(120),
 urgency VARCHAR(20) NOT NULL,
 language VARCHAR(10),
 INDEX idx_triage_event_date (event_date)
);

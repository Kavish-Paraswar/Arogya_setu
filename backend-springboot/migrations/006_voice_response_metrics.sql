ALTER TABLE voice_attempts ADD COLUMN response_latency_total_ms BIGINT NOT NULL DEFAULT 0;
ALTER TABLE voice_attempts ADD COLUMN measured_responses INT NOT NULL DEFAULT 0;
ALTER TABLE voice_conversations ADD COLUMN last_measured_turn INT NOT NULL DEFAULT 0;

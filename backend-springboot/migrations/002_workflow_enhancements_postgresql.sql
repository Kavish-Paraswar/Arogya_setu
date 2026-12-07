-- PostgreSQL; stop writers and back up first. Requires the existing admin schema.
BEGIN;
DO $$ BEGIN
 IF EXISTS (SELECT 1 FROM appointments WHERE status <> 'cancelled' GROUP BY doctor_id,appointment_date,appointment_time HAVING COUNT(*)>1) THEN
  RAISE EXCEPTION 'Conflicting non-cancelled appointments: review before migration';
 END IF;
END $$;
ALTER TABLE users ADD COLUMN IF NOT EXISTS token_version INT NOT NULL DEFAULT 0;
ALTER TABLE users ADD COLUMN IF NOT EXISTS preferred_language VARCHAR(255) NOT NULL DEFAULT 'en';
ALTER TABLE appointments ADD COLUMN IF NOT EXISTS active_slot_marker INT NULL;
ALTER TABLE doctor_availability ADD COLUMN IF NOT EXISTS status VARCHAR(255) NOT NULL DEFAULT 'available';
ALTER TABLE doctor_availability ADD COLUMN IF NOT EXISTS cancellation_reason VARCHAR(255) NULL;
ALTER TABLE doctor_availability ADD COLUMN IF NOT EXISTS cancelled_by BIGINT NULL;
ALTER TABLE doctor_availability ADD COLUMN IF NOT EXISTS cancelled_at TIMESTAMP NULL;
ALTER TABLE notifications ADD COLUMN IF NOT EXISTS created_at TIMESTAMP NULL;
UPDATE appointments SET active_slot_marker=CASE WHEN status='cancelled' THEN NULL ELSE 1 END;
CREATE UNIQUE INDEX IF NOT EXISTS uk_appointment_live_slot ON appointments(doctor_id,appointment_date,appointment_time,active_slot_marker);
DO $$ BEGIN
 IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conrelid='appointments'::regclass AND conname='ck_appointment_live_marker') THEN
  ALTER TABLE appointments ADD CONSTRAINT ck_appointment_live_marker CHECK ((status <> 'cancelled' AND active_slot_marker IS NOT NULL AND active_slot_marker=1) OR (status='cancelled' AND active_slot_marker IS NULL));
 END IF;
END $$;
CREATE TABLE IF NOT EXISTS doctor_leave(id BIGSERIAL PRIMARY KEY,doctor_id BIGINT NOT NULL REFERENCES doctors(id),from_date DATE,to_date DATE,reason VARCHAR(255),created_by BIGINT,created_at TIMESTAMP);
CREATE INDEX IF NOT EXISTS idx_leave_doctor_dates ON doctor_leave(doctor_id,from_date,to_date);
CREATE INDEX IF NOT EXISTS idx_notification_user_read ON notifications(user_id,is_read,id);
COMMIT;

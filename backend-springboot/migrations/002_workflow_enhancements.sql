-- MySQL 8.0.16+; stop all application writers and take a paired DB/document backup first.
-- Run 001_admin_portal.sql before this file. Never delete conflicting histories automatically.
-- DDL auto-commits. This migration is additive and rerunnable after resolving a preflight error.
DELIMITER //
DROP PROCEDURE IF EXISTS migrate_arogya_enhancements//
CREATE PROCEDURE migrate_arogya_enhancements()
BEGIN
 IF EXISTS (SELECT 1 FROM appointments WHERE status <> 'cancelled' GROUP BY doctor_id, appointment_date, appointment_time HAVING COUNT(*) > 1) THEN
  SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Conflicting non-cancelled appointments: review doctor/date/time groups before migration';
 END IF;
 IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='users' AND column_name='token_version') THEN
  ALTER TABLE users ADD COLUMN token_version INT NOT NULL DEFAULT 0;
 END IF;
 IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='users' AND column_name='preferred_language') THEN
  ALTER TABLE users ADD COLUMN preferred_language VARCHAR(255) NOT NULL DEFAULT 'en';
 END IF;
 IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='appointments' AND column_name='active_slot_marker') THEN
  ALTER TABLE appointments ADD COLUMN active_slot_marker INT NULL;
 END IF;
 IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='doctor_availability' AND column_name='status') THEN
  ALTER TABLE doctor_availability ADD COLUMN status VARCHAR(255) NOT NULL DEFAULT 'available';
 END IF;
 IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='doctor_availability' AND column_name='cancellation_reason') THEN
  ALTER TABLE doctor_availability ADD COLUMN cancellation_reason VARCHAR(255) NULL;
 END IF;
 IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='doctor_availability' AND column_name='cancelled_by') THEN
  ALTER TABLE doctor_availability ADD COLUMN cancelled_by BIGINT NULL;
 END IF;
 IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='doctor_availability' AND column_name='cancelled_at') THEN
  ALTER TABLE doctor_availability ADD COLUMN cancelled_at DATETIME(6) NULL;
 END IF;
 IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='notifications' AND column_name='created_at') THEN
  ALTER TABLE notifications ADD COLUMN created_at DATETIME(6) NULL;
 END IF;
 UPDATE appointments SET active_slot_marker=CASE WHEN status='cancelled' THEN NULL ELSE 1 END;
 IF NOT EXISTS (SELECT 1 FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='appointments' AND index_name='uk_appointment_live_slot') THEN
  CREATE UNIQUE INDEX uk_appointment_live_slot ON appointments(doctor_id,appointment_date,appointment_time,active_slot_marker);
 END IF;
 IF NOT EXISTS (SELECT 1 FROM information_schema.table_constraints WHERE constraint_schema=DATABASE() AND table_name='appointments' AND constraint_name='ck_appointment_live_marker') THEN
  ALTER TABLE appointments ADD CONSTRAINT ck_appointment_live_marker CHECK ((status <> 'cancelled' AND active_slot_marker IS NOT NULL AND active_slot_marker=1) OR (status='cancelled' AND active_slot_marker IS NULL));
 END IF;
 CREATE TABLE IF NOT EXISTS doctor_leave (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY, doctor_id BIGINT NOT NULL,
  from_date DATE, to_date DATE, reason VARCHAR(255), created_by BIGINT, created_at DATETIME(6),
  CONSTRAINT fk_leave_doctor FOREIGN KEY (doctor_id) REFERENCES doctors(id)
 );
 IF NOT EXISTS (SELECT 1 FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='doctor_leave' AND index_name='idx_leave_doctor_dates') THEN
  CREATE INDEX idx_leave_doctor_dates ON doctor_leave(doctor_id,from_date,to_date);
 END IF;
 IF NOT EXISTS (SELECT 1 FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='notifications' AND index_name='idx_notification_user_read') THEN
  CREATE INDEX idx_notification_user_read ON notifications(user_id,is_read,id);
 END IF;
 SELECT 'Enhancement migration complete. Old notification timestamps remain unknown.' AS migration_action;
END//
CALL migrate_arogya_enhancements()//
DROP PROCEDURE migrate_arogya_enhancements//
DELIMITER ;

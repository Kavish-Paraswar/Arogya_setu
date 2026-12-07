-- Additive: existing notifications retain NULL delivery keys and their content/read state.
ALTER TABLE notifications ADD COLUMN delivery_key VARCHAR(100) NULL;
CREATE UNIQUE INDEX uk_notification_delivery_key ON notifications(delivery_key);

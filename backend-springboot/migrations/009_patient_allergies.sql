-- Additive; apply after 008. Only needed where ddl-auto is not "update".
-- Nullable free-text allergies for the opt-in allergy check (FEATURE_ALLERGY_CHECK_ENABLED).
ALTER TABLE patients ADD COLUMN allergies VARCHAR(500) NULL;

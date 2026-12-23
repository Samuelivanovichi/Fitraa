-- ============================================================================
-- FITRAA - V7: Brazilian Holidays, Home Calisthenics Mode, Custom AI Daily
-- Workouts, and Catalog Deep Audit Tracking
-- ============================================================================

ALTER TABLE training_logs
    ADD COLUMN IF NOT EXISTS session_mode VARCHAR(30) NOT NULL DEFAULT 'STANDARD',
    ADD COLUMN IF NOT EXISTS custom_title VARCHAR(180),
    ADD COLUMN IF NOT EXISTS custom_items_json JSONB,
    ADD COLUMN IF NOT EXISTS holiday_name VARCHAR(120),
    ADD COLUMN IF NOT EXISTS rescheduled_note VARCHAR(255);

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM pg_constraint
        WHERE conname = 'chk_training_logs_session_mode'
    ) THEN
        ALTER TABLE training_logs
            ADD CONSTRAINT chk_training_logs_session_mode
            CHECK (session_mode IN ('STANDARD', 'HOME_CALISTHENICS', 'CUSTOM_AI_DAY'));
    END IF;
END $$;

CREATE TABLE IF NOT EXISTS system_metadata (
    meta_key   VARCHAR(80)  PRIMARY KEY,
    meta_value VARCHAR(255) NOT NULL,
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

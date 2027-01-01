-- =============================================================================
-- V16: Performance FK Indexes, Persistent Security Columns & Full Supabase RLS
-- =============================================================================

-- 1. Missing Foreign Key indexes (eliminates 400+ sequential scans on routine
--    delete, workout item updates, social cleanup, and account deletion)
CREATE INDEX IF NOT EXISTS idx_training_logs_workout_split_id
    ON training_logs (workout_split_id)
    WHERE workout_split_id IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_workout_set_logs_workout_item_id
    ON workout_set_logs (workout_item_id)
    WHERE workout_item_id IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_shared_workouts_source_split_id
    ON shared_workouts (source_split_id)
    WHERE source_split_id IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_workout_posts_training_log_id
    ON workout_posts (training_log_id)
    WHERE training_log_id IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_refresh_tokens_replaced_by
    ON refresh_tokens (replaced_by_token_id)
    WHERE replaced_by_token_id IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_social_moderation_tickets_post_id
    ON social_moderation_tickets (post_id)
    WHERE post_id IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_workout_set_logs_completed_at
    ON workout_set_logs (completed_at DESC);

-- 2. Drop duplicate redundant indexes (already covered by UNIQUE constraints)
DROP INDEX IF EXISTS idx_training_logs_user_date;
DROP INDEX IF EXISTS idx_split_days_workout_split_id;

-- 3. Persistent security & privacy columns
ALTER TABLE users
    ADD COLUMN IF NOT EXISTS tokens_revoked_before TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS discoverable_by_name BOOLEAN NOT NULL DEFAULT TRUE;

ALTER TABLE refresh_tokens
    ADD COLUMN IF NOT EXISTS client_type VARCHAR(16) NOT NULL DEFAULT 'WEB';

-- 4. Enable Row-Level Security (RLS) on ALL core tables (Supabase defense-in-depth)
ALTER TABLE users ENABLE ROW LEVEL SECURITY;
ALTER TABLE refresh_tokens ENABLE ROW LEVEL SECURITY;
ALTER TABLE password_reset_tokens ENABLE ROW LEVEL SECURITY;
ALTER TABLE exercises ENABLE ROW LEVEL SECURITY;
ALTER TABLE workout_splits ENABLE ROW LEVEL SECURITY;
ALTER TABLE split_days ENABLE ROW LEVEL SECURITY;
ALTER TABLE workout_items ENABLE ROW LEVEL SECURITY;
ALTER TABLE training_logs ENABLE ROW LEVEL SECURITY;
ALTER TABLE workout_set_logs ENABLE ROW LEVEL SECURITY;
ALTER TABLE shared_workouts ENABLE ROW LEVEL SECURITY;
ALTER TABLE security_audit_logs ENABLE ROW LEVEL SECURITY;
ALTER TABLE system_metadata ENABLE ROW LEVEL SECURITY;

-- Revoke PostgREST anon/authenticated privileges on public tables when running on Supabase
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'anon') THEN
        REVOKE ALL ON ALL TABLES IN SCHEMA public FROM anon;
    END IF;
    IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'authenticated') THEN
        REVOKE ALL ON ALL TABLES IN SCHEMA public FROM authenticated;
    END IF;
END $$;

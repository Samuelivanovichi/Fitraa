-- ============================================================================
-- FITRAA - V3 Multi-Language Support (pt-BR, en, es) & Shared Workouts
-- ============================================================================

-- ----------------------------------------------------------------------------
-- 1. USERS: Preferred UI & Engine Language
-- ----------------------------------------------------------------------------
ALTER TABLE users
    ADD COLUMN language VARCHAR(10) NOT NULL DEFAULT 'pt-BR';

ALTER TABLE users
    ADD CONSTRAINT chk_users_language CHECK (language IN ('pt-BR', 'en', 'es'));

-- ----------------------------------------------------------------------------
-- 2. EXERCISES: Full 3-Language Catalog Columns (pt-BR, en, es)
-- ----------------------------------------------------------------------------
ALTER TABLE exercises
    ADD COLUMN name_es         VARCHAR(200) NOT NULL DEFAULT '',
    ADD COLUMN instructions_en JSONB        NOT NULL DEFAULT '[]'::jsonb,
    ADD COLUMN instructions_es JSONB        NOT NULL DEFAULT '[]'::jsonb,
    ADD COLUMN explanation_en  TEXT         NOT NULL DEFAULT '',
    ADD COLUMN explanation_es  TEXT         NOT NULL DEFAULT '',
    ADD COLUMN purpose_en      TEXT         NOT NULL DEFAULT '',
    ADD COLUMN purpose_es      TEXT         NOT NULL DEFAULT '';

ALTER TABLE exercises
    ADD CONSTRAINT chk_exercises_instructions_en_array CHECK (jsonb_typeof(instructions_en) = 'array'),
    ADD CONSTRAINT chk_exercises_instructions_es_array CHECK (jsonb_typeof(instructions_es) = 'array');

CREATE INDEX idx_exercises_name_es_lower ON exercises (LOWER(name_es));

-- ----------------------------------------------------------------------------
-- 3. SHARED WORKOUTS: Immutable Public Snapshots Shared by Code & Link
-- ----------------------------------------------------------------------------
CREATE TABLE shared_workouts (
    id                   UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    share_code           VARCHAR(16)  NOT NULL,
    creator_user_id      UUID         NOT NULL,
    source_split_id      UUID,
    creator_display_name VARCHAR(120) NOT NULL,
    split_name           VARCHAR(120) NOT NULL,
    split_type           VARCHAR(30)  NOT NULL,
    days_per_week        SMALLINT     NOT NULL,
    split_snapshot       JSONB        NOT NULL,
    import_count         INTEGER      NOT NULL DEFAULT 0,
    is_active            BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at           TIMESTAMPTZ  NOT NULL DEFAULT NOW(),

    CONSTRAINT uq_shared_workouts_code UNIQUE (share_code),
    CONSTRAINT fk_shared_workouts_creator FOREIGN KEY (creator_user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_shared_workouts_source_split FOREIGN KEY (source_split_id) REFERENCES workout_splits (id) ON DELETE SET NULL,
    CONSTRAINT chk_shared_workouts_days_per_week CHECK (days_per_week BETWEEN 1 AND 7),
    CONSTRAINT chk_shared_workouts_snapshot_object CHECK (jsonb_typeof(split_snapshot) = 'object'),
    CONSTRAINT chk_shared_workouts_import_count CHECK (import_count >= 0)
);

CREATE INDEX idx_shared_workouts_creator ON shared_workouts (creator_user_id, created_at DESC);

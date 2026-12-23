-- ============================================================================
-- FITRAA - V1 Initial Database Schema (PostgreSQL 16)
-- ============================================================================

-- ----------------------------------------------------------------------------
-- 1. USERS
-- ----------------------------------------------------------------------------
CREATE TABLE users (
    id                       UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email                    VARCHAR(255) NOT NULL,
    password_hash            VARCHAR(255) NOT NULL,
    full_name                VARCHAR(120) NOT NULL,
    weight_kg                NUMERIC(5, 2),
    height_cm                NUMERIC(5, 2),
    age                      SMALLINT,
    sex                      VARCHAR(20),
    fitness_level            VARCHAR(20),
    session_duration_minutes SMALLINT,
    weight_unit              VARCHAR(5)   NOT NULL DEFAULT 'KG',
    sound_enabled            BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at               TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at               TIMESTAMPTZ  NOT NULL DEFAULT NOW(),

    CONSTRAINT uq_users_email UNIQUE (email),
    CONSTRAINT chk_users_email_normalized CHECK (email = LOWER(BTRIM(email))),
    CONSTRAINT chk_users_weight_kg CHECK (weight_kg IS NULL OR (weight_kg >= 20 AND weight_kg <= 400)),
    CONSTRAINT chk_users_height_cm CHECK (height_cm IS NULL OR (height_cm >= 80 AND height_cm <= 260)),
    CONSTRAINT chk_users_age CHECK (age IS NULL OR (age >= 13 AND age <= 120)),
    CONSTRAINT chk_users_sex CHECK (sex IS NULL OR sex IN ('MALE', 'FEMALE', 'OTHER', 'PREFER_NOT_TO_SAY')),
    CONSTRAINT chk_users_fitness_level CHECK (fitness_level IS NULL OR fitness_level IN ('BEGINNER', 'INTERMEDIATE', 'ADVANCED')),
    CONSTRAINT chk_users_session_duration CHECK (session_duration_minutes IS NULL OR (session_duration_minutes >= 15 AND session_duration_minutes <= 240)),
    CONSTRAINT chk_users_weight_unit CHECK (weight_unit IN ('KG', 'LB'))
);

-- ----------------------------------------------------------------------------
-- 2. REFRESH TOKENS (Rotating tokens with reuse-detection family)
-- ----------------------------------------------------------------------------
CREATE TABLE refresh_tokens (
    id                   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id              UUID         NOT NULL,
    token_hash           VARCHAR(128) NOT NULL,
    token_family_id      UUID         NOT NULL,
    expires_at           TIMESTAMPTZ  NOT NULL,
    revoked_at           TIMESTAMPTZ,
    replaced_by_token_id UUID,
    user_agent           VARCHAR(512),
    ip_address           VARCHAR(64),
    created_at           TIMESTAMPTZ  NOT NULL DEFAULT NOW(),

    CONSTRAINT fk_refresh_tokens_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_refresh_tokens_replaced_by FOREIGN KEY (replaced_by_token_id) REFERENCES refresh_tokens (id) ON DELETE SET NULL,
    CONSTRAINT uq_refresh_tokens_hash UNIQUE (token_hash),
    CONSTRAINT chk_refresh_tokens_expires_after_created CHECK (expires_at > created_at)
);

CREATE INDEX idx_refresh_tokens_user_id ON refresh_tokens (user_id);
CREATE INDEX idx_refresh_tokens_family_id ON refresh_tokens (token_family_id);
CREATE INDEX idx_refresh_tokens_expires_at ON refresh_tokens (expires_at);

-- ----------------------------------------------------------------------------
-- 3. EXERCISES (Catalog ingested from ExerciseDB + MinIO media keys)
-- ----------------------------------------------------------------------------
CREATE TABLE exercises (
    id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    external_id        VARCHAR(100) NOT NULL,
    name_en            VARCHAR(200) NOT NULL,
    name_pt            VARCHAR(200) NOT NULL,
    body_part          VARCHAR(80)  NOT NULL,
    target_muscle      VARCHAR(80)  NOT NULL,
    secondary_muscles  JSONB        NOT NULL DEFAULT '[]'::jsonb,
    equipment          VARCHAR(80)  NOT NULL,
    instructions_pt    JSONB        NOT NULL DEFAULT '[]'::jsonb,
    explanation_pt     TEXT         NOT NULL,
    purpose_pt         TEXT         NOT NULL,
    media_object_key   VARCHAR(512),
    media_content_type VARCHAR(100),
    source_media_url   VARCHAR(1024),
    created_at         TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at         TIMESTAMPTZ  NOT NULL DEFAULT NOW(),

    CONSTRAINT uq_exercises_external_id UNIQUE (external_id),
    CONSTRAINT chk_exercises_secondary_muscles_array CHECK (jsonb_typeof(secondary_muscles) = 'array'),
    CONSTRAINT chk_exercises_instructions_pt_array CHECK (jsonb_typeof(instructions_pt) = 'array')
);

CREATE INDEX idx_exercises_body_part ON exercises (body_part);
CREATE INDEX idx_exercises_target_muscle ON exercises (target_muscle);
CREATE INDEX idx_exercises_equipment ON exercises (equipment);
CREATE INDEX idx_exercises_name_pt_lower ON exercises (LOWER(name_pt));
CREATE INDEX idx_exercises_name_en_lower ON exercises (LOWER(name_en));

-- ----------------------------------------------------------------------------
-- 4. WORKOUT SPLITS (Routines owned by a user; max 1 active per user)
-- ----------------------------------------------------------------------------
CREATE TABLE workout_splits (
    id                    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id               UUID         NOT NULL,
    name                  VARCHAR(120) NOT NULL,
    description           TEXT,
    split_type            VARCHAR(30)  NOT NULL,
    days_per_week         SMALLINT     NOT NULL,
    is_active             BOOLEAN      NOT NULL DEFAULT FALSE,
    generated_by_local_ai BOOLEAN      NOT NULL DEFAULT FALSE,
    ai_rationale          TEXT,
    created_at            TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at            TIMESTAMPTZ  NOT NULL DEFAULT NOW(),

    CONSTRAINT fk_workout_splits_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT chk_workout_splits_type CHECK (split_type IN ('UPPER_LOWER', 'THREE_DAYS', 'FIVE_DAYS', 'PUSH_PULL_LEGS', 'FULL_BODY', 'CUSTOM')),
    CONSTRAINT chk_workout_splits_days_per_week CHECK (days_per_week BETWEEN 1 AND 7)
);

CREATE INDEX idx_workout_splits_user_id ON workout_splits (user_id);

-- Enforce at most one active workout split per user at database level
CREATE UNIQUE INDEX uq_workout_splits_active_per_user
    ON workout_splits (user_id)
    WHERE is_active = TRUE;

-- ----------------------------------------------------------------------------
-- 5. SPLIT DAYS (1 = Monday .. 7 = Sunday, ISO-8601)
-- ----------------------------------------------------------------------------
CREATE TABLE split_days (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    workout_split_id UUID         NOT NULL,
    day_of_week      SMALLINT     NOT NULL,
    name             VARCHAR(120) NOT NULL,
    is_rest_day      BOOLEAN      NOT NULL DEFAULT FALSE,
    notes            TEXT,
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at       TIMESTAMPTZ  NOT NULL DEFAULT NOW(),

    CONSTRAINT fk_split_days_workout_split FOREIGN KEY (workout_split_id) REFERENCES workout_splits (id) ON DELETE CASCADE,
    CONSTRAINT uq_split_days_split_day_of_week UNIQUE (workout_split_id, day_of_week),
    CONSTRAINT chk_split_days_day_of_week CHECK (day_of_week BETWEEN 1 AND 7)
);

CREATE INDEX idx_split_days_workout_split_id ON split_days (workout_split_id);

-- ----------------------------------------------------------------------------
-- 6. WORKOUT ITEMS (Exercises configured within a split day)
-- ----------------------------------------------------------------------------
CREATE TABLE workout_items (
    id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    split_day_id       UUID          NOT NULL,
    exercise_id        UUID          NOT NULL,
    order_index        INTEGER       NOT NULL,
    set_mode           VARCHAR(20)   NOT NULL DEFAULT 'STANDARD',
    sets_count         SMALLINT      NOT NULL,
    reps_target        VARCHAR(30)   NOT NULL,
    work_seconds       INTEGER,
    rest_seconds       INTEGER       NOT NULL DEFAULT 90,
    intra_rest_seconds INTEGER,
    clusters_per_set   SMALLINT,
    target_weight      NUMERIC(6, 2),
    notes              TEXT,
    created_at         TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    updated_at         TIMESTAMPTZ   NOT NULL DEFAULT NOW(),

    CONSTRAINT fk_workout_items_split_day FOREIGN KEY (split_day_id) REFERENCES split_days (id) ON DELETE CASCADE,
    CONSTRAINT fk_workout_items_exercise FOREIGN KEY (exercise_id) REFERENCES exercises (id) ON DELETE RESTRICT,
    CONSTRAINT uq_workout_items_day_order UNIQUE (split_day_id, order_index) DEFERRABLE INITIALLY DEFERRED,
    CONSTRAINT chk_workout_items_order_index CHECK (order_index >= 0),
    CONSTRAINT chk_workout_items_set_mode CHECK (set_mode IN ('STANDARD', 'CLUSTER', 'REST_PAUSE', 'DROPSET', 'EMOM', 'AMRAP', 'CUSTOM')),
    CONSTRAINT chk_workout_items_sets_count CHECK (sets_count BETWEEN 1 AND 30),
    CONSTRAINT chk_workout_items_work_seconds CHECK (work_seconds IS NULL OR (work_seconds >= 5 AND work_seconds <= 3600)),
    CONSTRAINT chk_workout_items_rest_seconds CHECK (rest_seconds >= 0 AND rest_seconds <= 1800),
    CONSTRAINT chk_workout_items_intra_rest_seconds CHECK (intra_rest_seconds IS NULL OR (intra_rest_seconds >= 5 AND intra_rest_seconds <= 300)),
    CONSTRAINT chk_workout_items_clusters_per_set CHECK (clusters_per_set IS NULL OR (clusters_per_set BETWEEN 2 AND 10)),
    CONSTRAINT chk_workout_items_target_weight CHECK (target_weight IS NULL OR target_weight >= 0)
);

CREATE INDEX idx_workout_items_split_day_id ON workout_items (split_day_id);
CREATE INDEX idx_workout_items_exercise_id ON workout_items (exercise_id);

-- ----------------------------------------------------------------------------
-- 7. TRAINING LOGS (Annual calendar projection & daily session status)
-- ----------------------------------------------------------------------------
CREATE TABLE training_logs (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id          UUID        NOT NULL,
    workout_split_id UUID,
    split_day_id     UUID,
    scheduled_date   DATE        NOT NULL,
    status           VARCHAR(20) NOT NULL DEFAULT 'PLANNED',
    started_at       TIMESTAMPTZ,
    completed_at     TIMESTAMPTZ,
    duration_seconds INTEGER,
    notes            TEXT,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT fk_training_logs_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_training_logs_workout_split FOREIGN KEY (workout_split_id) REFERENCES workout_splits (id) ON DELETE SET NULL,
    CONSTRAINT fk_training_logs_split_day FOREIGN KEY (split_day_id) REFERENCES split_days (id) ON DELETE SET NULL,
    CONSTRAINT uq_training_logs_user_date UNIQUE (user_id, scheduled_date),
    CONSTRAINT chk_training_logs_status CHECK (status IN ('PLANNED', 'COMPLETED', 'SKIPPED', 'REST')),
    CONSTRAINT chk_training_logs_duration CHECK (duration_seconds IS NULL OR duration_seconds >= 0),
    CONSTRAINT chk_training_logs_time_order CHECK (completed_at IS NULL OR started_at IS NULL OR completed_at >= started_at)
);

CREATE INDEX idx_training_logs_user_date ON training_logs (user_id, scheduled_date);
CREATE INDEX idx_training_logs_split_day_id ON training_logs (split_day_id);

-- ----------------------------------------------------------------------------
-- 8. WORKOUT SET LOGS (Individual completed sets recorded by the timer/UI)
-- ----------------------------------------------------------------------------
CREATE TABLE workout_set_logs (
    id                        UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    training_log_id           UUID          NOT NULL,
    workout_item_id           UUID,
    exercise_id               UUID          NOT NULL,
    set_number                SMALLINT      NOT NULL,
    set_mode                  VARCHAR(20)   NOT NULL DEFAULT 'STANDARD',
    reps_completed            SMALLINT,
    weight_used               NUMERIC(6, 2),
    work_seconds_actual       INTEGER,
    rest_seconds_actual       INTEGER,
    intra_rest_seconds_actual INTEGER,
    clusters_completed        SMALLINT,
    completed_at              TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    notes                     TEXT,
    created_at                TIMESTAMPTZ   NOT NULL DEFAULT NOW(),

    CONSTRAINT fk_workout_set_logs_training_log FOREIGN KEY (training_log_id) REFERENCES training_logs (id) ON DELETE CASCADE,
    CONSTRAINT fk_workout_set_logs_workout_item FOREIGN KEY (workout_item_id) REFERENCES workout_items (id) ON DELETE SET NULL,
    CONSTRAINT fk_workout_set_logs_exercise FOREIGN KEY (exercise_id) REFERENCES exercises (id) ON DELETE RESTRICT,
    CONSTRAINT chk_workout_set_logs_set_number CHECK (set_number BETWEEN 1 AND 50),
    CONSTRAINT chk_workout_set_logs_set_mode CHECK (set_mode IN ('STANDARD', 'CLUSTER', 'REST_PAUSE', 'DROPSET', 'EMOM', 'AMRAP', 'CUSTOM')),
    CONSTRAINT chk_workout_set_logs_reps CHECK (reps_completed IS NULL OR reps_completed >= 0),
    CONSTRAINT chk_workout_set_logs_weight CHECK (weight_used IS NULL OR weight_used >= 0),
    CONSTRAINT chk_workout_set_logs_work_seconds CHECK (work_seconds_actual IS NULL OR work_seconds_actual >= 0),
    CONSTRAINT chk_workout_set_logs_rest_seconds CHECK (rest_seconds_actual IS NULL OR rest_seconds_actual >= 0),
    CONSTRAINT chk_workout_set_logs_intra_rest CHECK (intra_rest_seconds_actual IS NULL OR intra_rest_seconds_actual >= 0),
    CONSTRAINT chk_workout_set_logs_clusters CHECK (clusters_completed IS NULL OR clusters_completed >= 1)
);

CREATE INDEX idx_workout_set_logs_training_log_id ON workout_set_logs (training_log_id);
CREATE INDEX idx_workout_set_logs_exercise_id ON workout_set_logs (exercise_id);
CREATE INDEX idx_workout_set_logs_item_set ON workout_set_logs (training_log_id, workout_item_id, set_number);

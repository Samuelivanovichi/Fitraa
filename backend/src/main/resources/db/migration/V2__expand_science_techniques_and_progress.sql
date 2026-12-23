-- ============================================================================
-- FITRAA - V2 Scientific Profile, 28 Training Techniques, 16 Splits & Progress
-- ============================================================================

-- ----------------------------------------------------------------------------
-- 1. USERS: Scientific Ficha Técnica & Onboarding Flag
-- ----------------------------------------------------------------------------
ALTER TABLE users
    ADD COLUMN onboarding_completed     BOOLEAN      NOT NULL DEFAULT FALSE,
    ADD COLUMN primary_goal             VARCHAR(40),
    ADD COLUMN training_experience_months SMALLINT,
    ADD COLUMN days_per_week_available  SMALLINT,
    ADD COLUMN equipment_access         VARCHAR(30),
    ADD COLUMN sleep_hours_avg          NUMERIC(3, 1),
    ADD COLUMN stress_level             VARCHAR(20),
    ADD COLUMN recovery_capacity        VARCHAR(20),
    ADD COLUMN body_fat_percentage      NUMERIC(4, 1),
    ADD COLUMN activity_level           VARCHAR(30),
    ADD COLUMN injuries_limitations     JSONB        NOT NULL DEFAULT '[]'::jsonb,
    ADD COLUMN priority_muscle_groups   JSONB        NOT NULL DEFAULT '[]'::jsonb,
    ADD COLUMN preferred_split_type     VARCHAR(30);

ALTER TABLE users
    ADD CONSTRAINT chk_users_primary_goal CHECK (
        primary_goal IS NULL OR primary_goal IN (
            'HYPERTROPHY',
            'STRENGTH',
            'FAT_LOSS',
            'BODY_RECOMPOSITION',
            'ENDURANCE',
            'GENERAL_HEALTH',
            'ATHLETIC_PERFORMANCE'
        )
    ),
    ADD CONSTRAINT chk_users_training_experience_months CHECK (
        training_experience_months IS NULL OR (training_experience_months >= 0 AND training_experience_months <= 600)
    ),
    ADD CONSTRAINT chk_users_days_per_week_available CHECK (
        days_per_week_available IS NULL OR (days_per_week_available >= 1 AND days_per_week_available <= 7)
    ),
    ADD CONSTRAINT chk_users_equipment_access CHECK (
        equipment_access IS NULL OR equipment_access IN (
            'FULL_GYM',
            'HOME_DUMBBELLS',
            'HOME_BARBELL',
            'CALISTHENICS',
            'MINIMAL_BANDS'
        )
    ),
    ADD CONSTRAINT chk_users_sleep_hours_avg CHECK (
        sleep_hours_avg IS NULL OR (sleep_hours_avg >= 3.0 AND sleep_hours_avg <= 14.0)
    ),
    ADD CONSTRAINT chk_users_stress_level CHECK (
        stress_level IS NULL OR stress_level IN ('LOW', 'MODERATE', 'HIGH')
    ),
    ADD CONSTRAINT chk_users_recovery_capacity CHECK (
        recovery_capacity IS NULL OR recovery_capacity IN ('LOW', 'MODERATE', 'HIGH')
    ),
    ADD CONSTRAINT chk_users_body_fat_percentage CHECK (
        body_fat_percentage IS NULL OR (body_fat_percentage >= 3.0 AND body_fat_percentage <= 65.0)
    ),
    ADD CONSTRAINT chk_users_activity_level CHECK (
        activity_level IS NULL OR activity_level IN (
            'SEDENTARY',
            'LIGHT',
            'MODERATE',
            'ACTIVE',
            'VERY_ACTIVE'
        )
    ),
    ADD CONSTRAINT chk_users_injuries_limitations_array CHECK (
        jsonb_typeof(injuries_limitations) = 'array'
    ),
    ADD CONSTRAINT chk_users_priority_muscle_groups_array CHECK (
        jsonb_typeof(priority_muscle_groups) = 'array'
    ),
    ADD CONSTRAINT chk_users_preferred_split_type CHECK (
        preferred_split_type IS NULL OR preferred_split_type IN (
            'FULL_BODY',
            'AB',
            'UPPER_LOWER',
            'ABC',
            'THREE_DAYS',
            'ABCD',
            'ABCDE',
            'FIVE_DAYS',
            'PUSH_PULL_LEGS',
            'PPLUL',
            'ARNOLD_SPLIT',
            'TORSO_LIMBS',
            'ANTERIOR_POSTERIOR',
            'HLM',
            'SPECIALIZATION',
            'CUSTOM'
        )
    );

-- ----------------------------------------------------------------------------
-- 2. WORKOUT SPLITS: Expand SplitType Constraint to All 16 Splits
-- ----------------------------------------------------------------------------
ALTER TABLE workout_splits
    DROP CONSTRAINT chk_workout_splits_type;

ALTER TABLE workout_splits
    ADD CONSTRAINT chk_workout_splits_type CHECK (
        split_type IN (
            'FULL_BODY',
            'AB',
            'UPPER_LOWER',
            'ABC',
            'THREE_DAYS',
            'ABCD',
            'ABCDE',
            'FIVE_DAYS',
            'PUSH_PULL_LEGS',
            'PPLUL',
            'ARNOLD_SPLIT',
            'TORSO_LIMBS',
            'ANTERIOR_POSTERIOR',
            'HLM',
            'SPECIALIZATION',
            'CUSTOM'
        )
    );

-- ----------------------------------------------------------------------------
-- 3. WORKOUT ITEMS: Training Technique (28 methods), Cadence & Superset Group
-- ----------------------------------------------------------------------------
ALTER TABLE workout_items
    ADD COLUMN training_technique VARCHAR(40) NOT NULL DEFAULT 'STRAIGHT_SETS',
    ADD COLUMN cadence            VARCHAR(20),
    ADD COLUMN superset_group     VARCHAR(20);

ALTER TABLE workout_items
    ADD CONSTRAINT chk_workout_items_training_technique CHECK (
        training_technique IN (
            'STRAIGHT_SETS',
            'ASCENDING_PYRAMID',
            'REVERSE_PYRAMID',
            'WAVE_LOADING',
            'GVT',
            'FST_7',
            'CLUSTER_SET',
            'REST_PAUSE',
            'MYO_REPS',
            'EMOM',
            'AMRAP',
            'EDT',
            'DROP_SET',
            'STRIP_SET',
            'MECHANICAL_DROP_SET',
            'LENGTHENED_PARTIALS',
            'METHOD_21',
            'BI_SET',
            'SUPER_SET',
            'TRI_SET',
            'GIANT_SET',
            'PRE_EXHAUSTION',
            'POST_EXHAUSTION',
            'TEMPO_TRAINING',
            'PAUSED_REPS',
            'ECCENTRICS',
            'PEAK_CONTRACTION',
            'BFR'
        )
    );

-- ----------------------------------------------------------------------------
-- 4. WORKOUT SET LOGS: Technique, Completed-to-End, RPE & Progression Index
-- ----------------------------------------------------------------------------
ALTER TABLE workout_set_logs
    ADD COLUMN training_technique VARCHAR(40) NOT NULL DEFAULT 'STRAIGHT_SETS',
    ADD COLUMN completed_to_end   BOOLEAN     NOT NULL DEFAULT TRUE,
    ADD COLUMN rpe                SMALLINT;

ALTER TABLE workout_set_logs
    ADD CONSTRAINT chk_workout_set_logs_training_technique CHECK (
        training_technique IN (
            'STRAIGHT_SETS',
            'ASCENDING_PYRAMID',
            'REVERSE_PYRAMID',
            'WAVE_LOADING',
            'GVT',
            'FST_7',
            'CLUSTER_SET',
            'REST_PAUSE',
            'MYO_REPS',
            'EMOM',
            'AMRAP',
            'EDT',
            'DROP_SET',
            'STRIP_SET',
            'MECHANICAL_DROP_SET',
            'LENGTHENED_PARTIALS',
            'METHOD_21',
            'BI_SET',
            'SUPER_SET',
            'TRI_SET',
            'GIANT_SET',
            'PRE_EXHAUSTION',
            'POST_EXHAUSTION',
            'TEMPO_TRAINING',
            'PAUSED_REPS',
            'ECCENTRICS',
            'PEAK_CONTRACTION',
            'BFR'
        )
    ),
    ADD CONSTRAINT chk_workout_set_logs_rpe CHECK (
        rpe IS NULL OR (rpe >= 1 AND rpe <= 10)
    );

CREATE INDEX idx_workout_set_logs_exercise_completed
    ON workout_set_logs (exercise_id, completed_at DESC);

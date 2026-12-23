-- ============================================================================
-- FITRAA - V5 Themes, Extended Accents & Sound Profiles, Avatars & Password Reset
-- ============================================================================

-- 1. Theme preset & avatar object key on users
ALTER TABLE users
    ADD COLUMN theme_preset      VARCHAR(32) NOT NULL DEFAULT 'DEFAULT',
    ADD COLUMN avatar_object_key VARCHAR(255);

ALTER TABLE users
    ADD CONSTRAINT chk_users_theme_preset
        CHECK (theme_preset IN ('DEFAULT', 'IRON_ECLIPSE', 'IMPERIAL_SALON', 'EMERALD_REALM', 'DEEP_ABYSS'));

-- 2. Expand accent_color options safely
ALTER TABLE users
    DROP CONSTRAINT IF EXISTS chk_users_accent_color;

ALTER TABLE users
    ADD CONSTRAINT chk_users_accent_color
        CHECK (accent_color IN (
            'CRIMSON', 'WHITE', 'ORANGE', 'PURPLE', 'EMERALD', 'BLUE', 'GOLD',
            'TEAL', 'ROSE', 'SLATE', 'SAGE'
        ));

-- 3. Migrate legacy V4 sound_profile values & expand to 8 profiles
ALTER TABLE users
    DROP CONSTRAINT IF EXISTS chk_users_sound_profile;

UPDATE users SET sound_profile = 'TACTICAL_BEEP' WHERE sound_profile = 'CLASSIC';
UPDATE users SET sound_profile = 'CLEAN_DIGITAL' WHERE sound_profile = 'DIGITAL_PRO';
UPDATE users SET sound_profile = 'GYM_WHISTLE'   WHERE sound_profile = 'WHISTLE';

ALTER TABLE users
    ALTER COLUMN sound_profile TYPE VARCHAR(32),
    ALTER COLUMN sound_profile SET DEFAULT 'TACTICAL_BEEP';

ALTER TABLE users
    ADD CONSTRAINT chk_users_sound_profile
        CHECK (sound_profile IN (
            'TACTICAL_BEEP',
            'BOXING_BELL',
            'CLEAN_DIGITAL',
            'DEEP_PULSE',
            'SOFT_CHIME',
            'GYM_WHISTLE',
            'CYBER_SYNTH',
            'ZEN_GONG'
        ));

-- 4. Password reset tokens (SHA-256 hex digest only, 30-min expiry, single-use)
CREATE TABLE password_reset_tokens (
    id         UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id    UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    token_hash VARCHAR(64) NOT NULL UNIQUE,
    expires_at TIMESTAMPTZ NOT NULL,
    used_at    TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT chk_password_reset_expires_after_created CHECK (expires_at > created_at)
);

CREATE INDEX idx_password_reset_tokens_user_id ON password_reset_tokens (user_id);
CREATE INDEX idx_password_reset_tokens_expires_at ON password_reset_tokens (expires_at);

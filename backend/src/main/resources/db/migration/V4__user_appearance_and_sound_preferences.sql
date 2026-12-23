-- ============================================================================
-- FITRAA - V4 User Appearance (Accent Color & Theme Mode) and Sound Profile
-- ============================================================================

ALTER TABLE users
    ADD COLUMN accent_color  VARCHAR(20) NOT NULL DEFAULT 'CRIMSON',
    ADD COLUMN theme_mode    VARCHAR(10) NOT NULL DEFAULT 'DARK',
    ADD COLUMN sound_profile VARCHAR(20) NOT NULL DEFAULT 'CLASSIC';

ALTER TABLE users
    ADD CONSTRAINT chk_users_accent_color
        CHECK (accent_color IN ('CRIMSON', 'WHITE', 'ORANGE', 'PURPLE', 'EMERALD', 'BLUE', 'GOLD')),
    ADD CONSTRAINT chk_users_theme_mode
        CHECK (theme_mode IN ('DARK', 'LIGHT')),
    ADD CONSTRAINT chk_users_sound_profile
        CHECK (sound_profile IN ('CLASSIC', 'BOXING_BELL', 'DIGITAL_PRO', 'SOFT_CHIME', 'WHISTLE'));

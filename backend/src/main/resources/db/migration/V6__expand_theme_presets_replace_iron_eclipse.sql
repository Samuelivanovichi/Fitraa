-- V6: Replace IRON_ECLIPSE with 10 new original copyright-free theme presets (14 total)

UPDATE users
SET theme_preset = 'DEFAULT'
WHERE theme_preset = 'IRON_ECLIPSE';

DO $$
DECLARE
    constraint_name TEXT;
BEGIN
    SELECT conname INTO constraint_name
    FROM pg_constraint
    WHERE conrelid = 'users'::regclass
      AND contype = 'c'
      AND pg_get_constraintdef(oid) LIKE '%theme_preset%';

    IF constraint_name IS NOT NULL THEN
        EXECUTE format('ALTER TABLE users DROP CONSTRAINT %I', constraint_name);
    END IF;
END $$;

ALTER TABLE users
    ADD CONSTRAINT chk_users_theme_preset CHECK (
        theme_preset IN (
            'DEFAULT',
            'IMPERIAL_SALON',
            'EMERALD_REALM',
            'DEEP_ABYSS',
            'DESERT_ALCHEMY',
            'TIME_LABYRINTH',
            'REACTOR_ZONE',
            'SCARLET_DOMAIN',
            'PHANTOM_VIOLET',
            'STEEL_AURA',
            'STELLAR_GOLD',
            'URBAN_WEB',
            'NOCTURNE_VELVET',
            'GILDED_ROSE'
        )
    );

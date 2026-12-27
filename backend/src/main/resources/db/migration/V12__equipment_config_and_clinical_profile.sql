-- V12: Configuração de equipamentos de Academia (ausentes) e de Casa (disponíveis) na ficha técnica do usuário

ALTER TABLE users
    ADD COLUMN IF NOT EXISTS missing_gym_equipment JSONB NOT NULL DEFAULT '[]'::jsonb;

ALTER TABLE users
    ADD COLUMN IF NOT EXISTS home_equipment JSONB NOT NULL DEFAULT '[]'::jsonb;

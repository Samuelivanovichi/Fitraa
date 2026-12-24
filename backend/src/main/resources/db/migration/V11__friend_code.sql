-- V11: Código único de amizade por usuário (busca e adição apenas por nome ou código, sem e-mail)

ALTER TABLE users
    ADD COLUMN IF NOT EXISTS friend_code VARCHAR(16);

UPDATE users
SET friend_code = 'FIT-' || UPPER(SUBSTRING(REPLACE(id::text, '-', ''), 1, 6))
WHERE friend_code IS NULL OR friend_code = '';

CREATE UNIQUE INDEX IF NOT EXISTS uq_users_friend_code
    ON users (friend_code);

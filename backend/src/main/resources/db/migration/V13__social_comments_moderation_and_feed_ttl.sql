-- V13: Comentários em stories/feed, mais reações, validade de 7 dias no feed e tickets de denúncia para moderação

-- 1. Expandir reações permitidas (6 reações estilo rede social fitness)
ALTER TABLE workout_post_reactions
    DROP CONSTRAINT IF EXISTS workout_post_reactions_emoji_check;

ALTER TABLE workout_post_reactions
    ADD CONSTRAINT workout_post_reactions_emoji_check
    CHECK (emoji IN ('FIRE', 'MUSCLE', 'CLAP', 'HEART', 'TROPHY', 'SHOCK'));

-- 2. Garantir duração de 7 dias para todos os posts do feed existentes sem data de expiração
UPDATE workout_posts
SET expires_at = created_at + INTERVAL '7 days'
WHERE post_type = 'FEED' AND expires_at IS NULL;

-- 3. Comentários em stories e posts do feed
CREATE TABLE workout_post_comments (
    id UUID PRIMARY KEY,
    post_id UUID NOT NULL REFERENCES workout_posts(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    content VARCHAR(320) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_workout_post_comments_post_created
    ON workout_post_comments (post_id, created_at ASC);

CREATE INDEX idx_workout_post_comments_user
    ON workout_post_comments (user_id);

-- 4. Tickets de denúncia de stories e posts do feed (preserva evidência da imagem, legenda e relato)
CREATE TABLE social_moderation_tickets (
    id UUID PRIMARY KEY,
    reporter_user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    reported_user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    post_id UUID REFERENCES workout_posts(id) ON DELETE SET NULL,
    post_type VARCHAR(16) NOT NULL CHECK (post_type IN ('STORY', 'FEED')),
    reason_category VARCHAR(40) NOT NULL,
    ticket_content VARCHAR(1000) NOT NULL,
    post_caption VARCHAR(280),
    evidence_media_object_key VARCHAR(255) NOT NULL,
    hide_for_reporter BOOLEAN NOT NULL DEFAULT TRUE,
    status VARCHAR(24) NOT NULL DEFAULT 'OPEN' CHECK (status IN ('OPEN', 'IN_REVIEW', 'RESOLVED', 'DISMISSED')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_social_moderation_tickets_reporter_post
    ON social_moderation_tickets (reporter_user_id, post_id);

CREATE INDEX idx_social_moderation_tickets_status_created
    ON social_moderation_tickets (status, created_at DESC);

-- Segurança Supabase: habilitar Row-Level Security nas novas tabelas públicas
ALTER TABLE workout_post_comments ENABLE ROW LEVEL SECURITY;
ALTER TABLE social_moderation_tickets ENABLE ROW LEVEL SECURITY;

-- V10: Ecossistema de Amigos (amizades, sequência em conjunto, treinar juntos, stories/feed) e Canal de Suporte Real

CREATE TABLE friendships (
    id UUID PRIMARY KEY,
    requester_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    addressee_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    status VARCHAR(20) NOT NULL CHECK (status IN ('PENDING', 'ACCEPTED')),
    shared_streak_days INTEGER NOT NULL DEFAULT 0 CHECK (shared_streak_days >= 0),
    last_shared_streak_date DATE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_friendships_no_self CHECK (requester_id <> addressee_id)
);

CREATE UNIQUE INDEX uq_friendships_pair
    ON friendships (LEAST(requester_id, addressee_id), GREATEST(requester_id, addressee_id));

CREATE INDEX idx_friendships_requester_status
    ON friendships (requester_id, status);

CREATE INDEX idx_friendships_addressee_status
    ON friendships (addressee_id, status);

CREATE TABLE joint_workout_invites (
    id UUID PRIMARY KEY,
    sender_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    receiver_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    scheduled_date DATE NOT NULL,
    mode VARCHAR(24) NOT NULL CHECK (mode IN ('SENDER_WORKOUT', 'RECEIVER_WORKOUT', 'HYBRID')),
    status VARCHAR(20) NOT NULL CHECK (status IN ('PENDING', 'ACCEPTED', 'DECLINED', 'COMPLETED')),
    workout_title VARCHAR(160),
    note VARCHAR(400),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    responded_at TIMESTAMPTZ,
    CONSTRAINT chk_joint_invites_no_self CHECK (sender_id <> receiver_id)
);

CREATE INDEX idx_joint_invites_receiver
    ON joint_workout_invites (receiver_id, status, scheduled_date DESC);

CREATE INDEX idx_joint_invites_sender
    ON joint_workout_invites (sender_id, scheduled_date DESC);

CREATE TABLE workout_posts (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    training_log_id UUID REFERENCES training_logs(id) ON DELETE SET NULL,
    post_type VARCHAR(16) NOT NULL CHECK (post_type IN ('STORY', 'FEED')),
    media_object_key VARCHAR(255) NOT NULL,
    caption VARCHAR(280),
    workout_title VARCHAR(160),
    streak_days INTEGER NOT NULL DEFAULT 0 CHECK (streak_days >= 0),
    expires_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_workout_posts_user_created
    ON workout_posts (user_id, created_at DESC);

CREATE INDEX idx_workout_posts_type_expires
    ON workout_posts (post_type, expires_at);

CREATE TABLE workout_post_reactions (
    id UUID PRIMARY KEY,
    post_id UUID NOT NULL REFERENCES workout_posts(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    emoji VARCHAR(16) NOT NULL CHECK (emoji IN ('FIRE', 'MUSCLE', 'CLAP')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_post_reaction_user UNIQUE (post_id, user_id)
);

CREATE INDEX idx_workout_post_reactions_post
    ON workout_post_reactions (post_id);

CREATE TABLE support_tickets (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    user_email VARCHAR(255) NOT NULL,
    user_name VARCHAR(120) NOT NULL,
    category VARCHAR(40) NOT NULL,
    subject VARCHAR(160) NOT NULL,
    message TEXT NOT NULL,
    status VARCHAR(24) NOT NULL DEFAULT 'OPEN' CHECK (status IN ('OPEN', 'REPLIED', 'CLOSED')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_support_tickets_user_created
    ON support_tickets (user_id, created_at DESC);

-- Segurança Supabase: habilitar Row-Level Security em todas as novas tabelas públicas
ALTER TABLE friendships ENABLE ROW LEVEL SECURITY;
ALTER TABLE joint_workout_invites ENABLE ROW LEVEL SECURITY;
ALTER TABLE workout_posts ENABLE ROW LEVEL SECURITY;
ALTER TABLE workout_post_reactions ENABLE ROW LEVEL SECURITY;
ALTER TABLE support_tickets ENABLE ROW LEVEL SECURITY;

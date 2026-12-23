-- V9: LGPD (Lei nº 13.709/2018) consent tracking & Security Audit Trail (Art. 37 & Art. 48)

ALTER TABLE users
    ADD COLUMN IF NOT EXISTS lgpd_consent_accepted_at TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS lgpd_consent_version VARCHAR(24),
    ADD COLUMN IF NOT EXISTS health_data_consent_accepted_at TIMESTAMPTZ;

CREATE TABLE IF NOT EXISTS security_audit_logs (
    id UUID PRIMARY KEY,
    user_id UUID NULL REFERENCES users(id) ON DELETE SET NULL,
    subject_hash VARCHAR(64) NOT NULL,
    event_type VARCHAR(64) NOT NULL,
    outcome VARCHAR(24) NOT NULL,
    masked_ip VARCHAR(64),
    user_agent_summary VARCHAR(160),
    details_json JSONB NOT NULL DEFAULT '{}'::jsonb,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_security_audit_logs_user_created
    ON security_audit_logs (user_id, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_security_audit_logs_event_created
    ON security_audit_logs (event_type, created_at DESC);

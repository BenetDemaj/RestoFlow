-- =====================================================================
--  V5 — Refresh token-at
-- =====================================================================
--  Access token-i jeton 15 minuta dhe nuk ruhet askund: verifikohet
--  vetëm me nënshkrimin. Por pikërisht prandaj nuk anulohet dot.
--  Refresh token-i është i vetmi që ka gjurmë në databazë — dhe i vetmi
--  që mund t'i hiqet një punonjësi të larguar ose një pajisjeje të humbur.
-- =====================================================================

CREATE TABLE refresh_tokens
(
    id             UUID PRIMARY KEY,
    tenant_id      UUID         NOT NULL REFERENCES tenants (id),
    user_id        UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    device_id      UUID,                  -- FK shtohet me tabelën devices
    token_hash     VARCHAR(255) NOT NULL, -- SHA-256, jo BCrypt (shih koment)
    issued_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    expires_at     TIMESTAMPTZ  NOT NULL,
    revoked_at     TIMESTAMPTZ,
    revoked_reason VARCHAR(60),
    replaced_by    UUID REFERENCES refresh_tokens (id),
    last_ip        INET,
    user_agent     TEXT,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE UNIQUE INDEX ux_rt_hash ON refresh_tokens (token_hash);
CREATE INDEX ix_rt_active ON refresh_tokens (user_id) WHERE revoked_at IS NULL;
CREATE INDEX ix_rt_cleanup ON refresh_tokens (expires_at);
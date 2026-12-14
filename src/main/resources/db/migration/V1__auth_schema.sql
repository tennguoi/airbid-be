-- =====================================================================
-- V1 - Authentication schema
-- users / user_credentials / auth_sessions / user_identities / user_action_tokens
-- Enums are stored as VARCHAR + CHECK constraints (easier to extend later).
-- =====================================================================

CREATE TABLE users (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email             VARCHAR(255),
    full_name         VARCHAR(255) NOT NULL,
    platform_role     VARCHAR(32)  NOT NULL DEFAULT 'USER',
    status            VARCHAR(32)  NOT NULL DEFAULT 'ACTIVE',
    email_verified_at TIMESTAMPTZ,
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ux_users_email UNIQUE (email),
    CONSTRAINT ck_users_platform_role CHECK (platform_role IN ('SUPER_ADMIN', 'ADMIN', 'USER')),
    CONSTRAINT ck_users_status CHECK (status IN ('ACTIVE', 'LOCKED', 'DISABLED'))
);

CREATE INDEX ix_users_status ON users (status);

-- Password login is optional: users who only sign in with Google/SSO
-- have no row in this table.
CREATE TABLE user_credentials (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id             UUID NOT NULL,
    password_hash       TEXT NOT NULL,
    password_changed_at TIMESTAMPTZ,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ux_user_credentials_user_id UNIQUE (user_id),
    CONSTRAINT fk_user_credentials_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

-- One row per issued refresh token. On every rotation a new row is
-- created and the previous one is revoked; rows sharing the same
-- family_id belong to the same rotation chain.
CREATE TABLE auth_sessions (
    id                     UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id                UUID NOT NULL,
    family_id              UUID NOT NULL,
    refresh_token_hash     VARCHAR(64) NOT NULL,
    expires_at             TIMESTAMPTZ NOT NULL,
    revoked_at             TIMESTAMPTZ,
    replaced_by_session_id UUID,
    user_agent             TEXT,
    ip_address             INET,
    last_used_at           TIMESTAMPTZ,
    created_at             TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ux_auth_sessions_refresh_token_hash UNIQUE (refresh_token_hash),
    CONSTRAINT fk_auth_sessions_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_auth_sessions_replaced_by FOREIGN KEY (replaced_by_session_id) REFERENCES auth_sessions (id) ON DELETE SET NULL
);

CREATE INDEX ix_auth_sessions_user_id ON auth_sessions (user_id);
CREATE INDEX ix_auth_sessions_family_id ON auth_sessions (family_id);
CREATE INDEX ix_auth_sessions_expires_at ON auth_sessions (expires_at);

-- External identity providers (Google, Microsoft, ...).
CREATE TABLE user_identities (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id        UUID NOT NULL,
    provider       VARCHAR(32)  NOT NULL,
    subject        VARCHAR(255) NOT NULL,
    provider_email VARCHAR(255),
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ux_user_identities_provider_subject UNIQUE (provider, subject),
    CONSTRAINT fk_user_identities_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE INDEX ix_user_identities_user_id ON user_identities (user_id);

-- One-time tokens for email verification and password reset.
-- Only the SHA-256 hash of the token is stored.
CREATE TABLE user_action_tokens (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id    UUID NOT NULL,
    type       VARCHAR(32) NOT NULL,
    token_hash VARCHAR(64) NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    used_at    TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_user_action_tokens_type CHECK (type IN ('EMAIL_VERIFICATION', 'PASSWORD_RESET')),
    CONSTRAINT ux_user_action_tokens_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_user_action_tokens_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE INDEX ix_user_action_tokens_user_id ON user_action_tokens (user_id);
CREATE INDEX ix_user_action_tokens_expires_at ON user_action_tokens (expires_at);

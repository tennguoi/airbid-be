-- =====================================================================
-- V2 - Organizations & Memberships schema (P1-01)
-- =====================================================================

CREATE TABLE organizations (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name                VARCHAR(255) NOT NULL,
    org_type            VARCHAR(32)  NOT NULL,
    tax_code            VARCHAR(64),
    contact_phone       VARCHAR(32),
    verification_status VARCHAR(32)  NOT NULL DEFAULT 'UNVERIFIED',
    created_by          UUID         NOT NULL,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT fk_organizations_created_by FOREIGN KEY (created_by) REFERENCES users (id),
    CONSTRAINT ck_organizations_type CHECK (org_type IN ('ADVERTISER', 'STATION')),
    CONSTRAINT ck_organizations_verification_status CHECK (
        verification_status IN ('UNVERIFIED', 'PENDING', 'NEEDS_INFO', 'REJECTED', 'VERIFIED', 'SUSPENDED')
    )
);

CREATE INDEX ix_organizations_created_by ON organizations (created_by);

CREATE TABLE organization_members (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID        NOT NULL,
    user_id         UUID        NOT NULL,
    role            VARCHAR(32) NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ux_org_members_org_user UNIQUE (organization_id, user_id),
    CONSTRAINT fk_org_members_org FOREIGN KEY (organization_id) REFERENCES organizations (id) ON DELETE CASCADE,
    CONSTRAINT fk_org_members_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT ck_org_members_role CHECK (role IN ('OWNER', 'MANAGER', 'MEMBER'))
);

CREATE INDEX ix_org_members_user_id ON organization_members (user_id);

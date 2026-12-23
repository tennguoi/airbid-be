-- =====================================================================
-- V3 - Organization verification submissions (P1-02)
-- =====================================================================

CREATE TABLE organization_verifications (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id     UUID        NOT NULL,
    submitted_by        UUID        NOT NULL,
    business_license_no VARCHAR(64),
    document_url        TEXT        NOT NULL,
    note                TEXT,
    decision            VARCHAR(32),
    decision_note       TEXT,
    reviewed_by         UUID,
    reviewed_at         TIMESTAMPTZ,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT fk_org_verifs_org FOREIGN KEY (organization_id) REFERENCES organizations (id) ON DELETE CASCADE,
    CONSTRAINT fk_org_verifs_submitter FOREIGN KEY (submitted_by) REFERENCES users (id),
    CONSTRAINT fk_org_verifs_reviewer FOREIGN KEY (reviewed_by) REFERENCES users (id),
    CONSTRAINT ck_org_verifs_decision CHECK (decision IS NULL OR decision IN ('VERIFIED', 'NEEDS_INFO', 'REJECTED', 'SUSPENDED'))
);

CREATE INDEX ix_org_verifs_org ON organization_verifications (organization_id);

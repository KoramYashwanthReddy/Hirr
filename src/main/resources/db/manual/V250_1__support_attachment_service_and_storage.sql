-- ============================================================================
-- V250_1: MODULE 37 - SECURE ATTACHMENT SERVICE, FILE STORAGE & ACCESS-CONTROLLED DOWNLOADS
-- ============================================================================

CREATE TABLE IF NOT EXISTS support_attachments (
    id BIGSERIAL PRIMARY KEY,
    attachment_id VARCHAR(64) NOT NULL UNIQUE,
    ticket_reference VARCHAR(32) NOT NULL,
    conversation_id VARCHAR(64),
    message_id VARCHAR(64),
    note_id VARCHAR(64),
    uploader_user_id BIGINT NOT NULL,
    uploader_email VARCHAR(255) NOT NULL,
    uploader_name VARCHAR(150) NOT NULL,
    uploader_role VARCHAR(100) NOT NULL,
    uploader_type VARCHAR(32) NOT NULL, -- 'CUSTOMER', 'AGENT', 'SYSTEM'
    company_id VARCHAR(64),
    original_filename VARCHAR(255) NOT NULL,
    sanitized_filename VARCHAR(255) NOT NULL,
    media_type VARCHAR(128) NOT NULL,
    file_size BIGINT NOT NULL,
    storage_key VARCHAR(512) NOT NULL,
    storage_provider VARCHAR(32) NOT NULL DEFAULT 'LOCAL_FILESYSTEM',
    visibility VARCHAR(32) NOT NULL DEFAULT 'PUBLIC', -- 'PUBLIC', 'INTERNAL'
    status VARCHAR(32) NOT NULL DEFAULT 'AVAILABLE', -- 'PENDING', 'AVAILABLE', 'REJECTED', 'DELETED'
    sha256_checksum VARCHAR(64),
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP NOT NULL,
    version BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_sa_ticket_ref ON support_attachments (ticket_reference, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_sa_message_id ON support_attachments (message_id);
CREATE INDEX IF NOT EXISTS idx_sa_note_id ON support_attachments (note_id);
CREATE INDEX IF NOT EXISTS idx_sa_company ON support_attachments (company_id);
CREATE INDEX IF NOT EXISTS idx_sa_visibility ON support_attachments (visibility);
CREATE INDEX IF NOT EXISTS idx_sa_status ON support_attachments (status);

-- Seed Initial Support Attachments for Baseline Verification
INSERT INTO support_attachments (
    attachment_id, ticket_reference, conversation_id, message_id,
    uploader_user_id, uploader_email, uploader_name, uploader_role, uploader_type,
    company_id, original_filename, sanitized_filename, media_type, file_size,
    storage_key, storage_provider, visibility, status, sha256_checksum
)
VALUES
    (
        'ATT-HIRR-001', 'HIRR-1X9C4V3B', 'CONV-HIRR-1X9C4V3B', 'MSG-001',
        2, 'candidate@hirrapp.com', 'Jane Candidate', 'ROLE_USER', 'CUSTOMER',
        'GLOBAL', 'oauth-login-error.png', 'oauth_login_error.png', 'image/png', 1048576,
        'support-attachments/HIRR-1X9C4V3B/seed-oauth-login-error.png', 'LOCAL_FILESYSTEM',
        'PUBLIC', 'AVAILABLE', 'e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855'
    ),
    (
        'ATT-HIRR-002', 'HIRR-2Y8D5W4C', 'CONV-HIRR-2Y8D5W4C', 'MSG-004',
        3, 'acme.recruiter@acmecorp.com', 'Acme Recruiter', 'ROLE_RECRUITER', 'CUSTOMER',
        'COMP-ACME-CORP', 'vat-exemption-certificate.pdf', 'vat_exemption_certificate.pdf', 'application/pdf', 524288,
        'support-attachments/HIRR-2Y8D5W4C/seed-vat-exemption-certificate.pdf', 'LOCAL_FILESYSTEM',
        'PUBLIC', 'AVAILABLE', 'ca978112ca1bbdcafac231b39a23dc4da786eff8147c4e72b9807785afee48bb'
    ),
    (
        'ATT-HIRR-003', 'HIRR-2Y8D5W4C', 'CONV-HIRR-2Y8D5W4C', NULL,
        105, 'acme.agent@hyrrapp.com', 'Elena Acme Specialist', 'ROLE_SUPPORT_AGENT', 'AGENT',
        'COMP-ACME-CORP', 'tax-audit-investigation.log', 'tax_audit_investigation.log', 'text/plain', 12288,
        'support-attachments/HIRR-2Y8D5W4C/seed-tax-audit-investigation.log', 'LOCAL_FILESYSTEM',
        'INTERNAL', 'AVAILABLE', '4e07408562bedb8b60ce05c1decfe3ad16b72230967de01f640b7e4729b49fce'
    )
ON CONFLICT (attachment_id) DO NOTHING;


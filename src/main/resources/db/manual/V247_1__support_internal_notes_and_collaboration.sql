-- ============================================================================
-- V247_1: MODULE 34 - SUPPORT INTERNAL NOTES, PRIVATE DISCUSSIONS & COLLABORATION
-- ============================================================================

CREATE TABLE IF NOT EXISTS support_internal_notes (
    id BIGSERIAL PRIMARY KEY,
    note_id VARCHAR(64) NOT NULL UNIQUE,
    ticket_reference VARCHAR(32) NOT NULL,
    author_user_id BIGINT NOT NULL,
    author_name VARCHAR(150) NOT NULL,
    author_email VARCHAR(255) NOT NULL,
    author_role VARCHAR(100) NOT NULL,
    content TEXT NOT NULL,
    note_type VARCHAR(32) NOT NULL DEFAULT 'NOTE',
    parent_note_id BIGINT,
    visibility VARCHAR(32) NOT NULL DEFAULT 'INTERNAL_ONLY',
    company_id VARCHAR(64),
    is_edited BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT fk_sin_parent_note FOREIGN KEY (parent_note_id) REFERENCES support_internal_notes(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_sin_ticket_ref ON support_internal_notes (ticket_reference, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_sin_parent_note ON support_internal_notes (parent_note_id);
CREATE INDEX IF NOT EXISTS idx_sin_author ON support_internal_notes (author_user_id);
CREATE INDEX IF NOT EXISTS idx_sin_company ON support_internal_notes (company_id);


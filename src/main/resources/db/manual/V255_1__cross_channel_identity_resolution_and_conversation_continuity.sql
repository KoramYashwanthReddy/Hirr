-- =============================================================================
-- Migration: V255_1__cross_channel_identity_resolution_and_conversation_continuity.sql
-- Module 44: Cross-Channel Identity Resolution & Unified Conversation Continuity
-- Phase 9: Omnichannel Communication Services
-- =============================================================================

CREATE TABLE IF NOT EXISTS support_channel_identities (
    id VARCHAR(64) PRIMARY KEY,
    customer_id BIGINT NOT NULL,
    customer_email VARCHAR(255) NOT NULL,
    channel_type VARCHAR(32) NOT NULL,
    channel_identifier VARCHAR(255) NOT NULL,
    verification_status VARCHAR(32) NOT NULL DEFAULT 'UNVERIFIED',
    verification_method VARCHAR(64),
    verification_token_hash VARCHAR(255),
    verified_at TIMESTAMPTZ,
    is_primary BOOLEAN DEFAULT FALSE,
    company_id VARCHAR(64) DEFAULT 'GLOBAL',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_used_at TIMESTAMPTZ
);

CREATE INDEX IF NOT EXISTS idx_supp_chid_cust_id ON support_channel_identities(customer_id);
CREATE INDEX IF NOT EXISTS idx_supp_chid_chan_lookup ON support_channel_identities(channel_type, channel_identifier);
CREATE INDEX IF NOT EXISTS idx_supp_chid_ver_status ON support_channel_identities(verification_status);

CREATE TABLE IF NOT EXISTS support_identity_conflicts (
    id VARCHAR(64) PRIMARY KEY,
    channel_type VARCHAR(32) NOT NULL,
    channel_identifier VARCHAR(255) NOT NULL,
    existing_customer_id BIGINT NOT NULL,
    existing_customer_email VARCHAR(255) NOT NULL,
    claimed_customer_id BIGINT NOT NULL,
    claimed_customer_email VARCHAR(255) NOT NULL,
    conflict_reason TEXT NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'DETECTED',
    resolution_notes TEXT,
    resolved_by_user_id BIGINT,
    resolved_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_supp_iconf_status ON support_identity_conflicts(status);
CREATE INDEX IF NOT EXISTS idx_supp_iconf_claimed ON support_identity_conflicts(claimed_customer_id);

CREATE TABLE IF NOT EXISTS support_conversation_continuity_links (
    id VARCHAR(64) PRIMARY KEY,
    customer_id BIGINT NOT NULL,
    source_channel VARCHAR(32) NOT NULL,
    source_reference VARCHAR(255) NOT NULL,
    target_ticket_reference VARCHAR(64) NOT NULL,
    association_reason TEXT,
    associated_by_user_id BIGINT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_supp_ccl_cust_id ON support_conversation_continuity_links(customer_id);
CREATE INDEX IF NOT EXISTS idx_supp_ccl_target_tck ON support_conversation_continuity_links(target_ticket_reference);

-- Seed verified channel identities for standard test customer
INSERT INTO support_channel_identities (
    id, customer_id, customer_email, channel_type, channel_identifier,
    verification_status, verification_method, verified_at, is_primary, company_id
) VALUES 
('CHID-A101-EMAIL', 2, 'candidate@hirrapp.com', 'EMAIL', 'candidate@hirrapp.com', 'VERIFIED', 'PRIMARY_AUTHENTICATED_SESSION', CURRENT_TIMESTAMP, TRUE, 'GLOBAL'),
('CHID-A102-INAPP', 2, 'candidate@hirrapp.com', 'IN_APP', 'user-2', 'VERIFIED', 'PRIMARY_AUTHENTICATED_SESSION', CURRENT_TIMESTAMP, TRUE, 'GLOBAL'),
('CHID-A103-CHAT', 2, 'candidate@hirrapp.com', 'LIVE_CHAT', 'CHAT-9K2M4P7X', 'VERIFIED', 'LIVE_CHAT_HANDSHAKE', CURRENT_TIMESTAMP, FALSE, 'GLOBAL')
ON CONFLICT (id) DO NOTHING;


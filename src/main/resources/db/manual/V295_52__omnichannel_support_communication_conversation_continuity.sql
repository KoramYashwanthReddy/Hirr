-- ============================================================================
-- MODULE 138: Omnichannel Support Communication & Conversation Continuity
-- Migration: V295_52__omnichannel_support_communication_conversation_continuity.sql
-- ============================================================================

-- 1. Omnichannel Channel Configuration & Provider Availability Registry (INV-OMN-01)
CREATE TABLE IF NOT EXISTS app_omnichannel_channel_configs (
    id                              BIGSERIAL PRIMARY KEY,
    channel_id                      VARCHAR(64) NOT NULL UNIQUE, -- IN_APP, EMAIL, LIVE_CHAT, SMS_GATEWAY, WHATSAPP_BUSINESS
    display_name                    VARCHAR(128) NOT NULL,
    supported_direction             VARCHAR(32) NOT NULL DEFAULT 'BIDIRECTIONAL', -- INBOUND, OUTBOUND, BIDIRECTIONAL
    provider_code                   VARCHAR(64) NOT NULL,
    provider_configured             BOOLEAN NOT NULL DEFAULT FALSE,
    operational_status              VARCHAR(32) NOT NULL DEFAULT 'UNCONFIGURED', -- OPERATIONAL, DEGRADED, UNCONFIGURED, DISABLED
    identity_verification_method    VARCHAR(64) NOT NULL,
    supports_read_receipts          BOOLEAN NOT NULL DEFAULT FALSE,
    supports_attachments            BOOLEAN NOT NULL DEFAULT TRUE,
    max_message_length              INTEGER NOT NULL DEFAULT 5000,
    max_attachment_size_bytes       BIGINT NOT NULL DEFAULT 10485760,
    allowed_mime_types_csv          VARCHAR(512) DEFAULT 'application/pdf,image/png,image/jpeg,text/plain',
    max_retry_attempts              INTEGER NOT NULL DEFAULT 3,
    retry_backoff_seconds           INTEGER NOT NULL DEFAULT 30,
    requires_explicit_consent       BOOLEAN NOT NULL DEFAULT TRUE,
    created_at                      TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at                      TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_omn_chan_status ON app_omnichannel_channel_configs(operational_status);

-- 2. Verified External & Cross-Channel Identity Mappings (INV-OMN-02)
CREATE TABLE IF NOT EXISTS app_omnichannel_verified_identities (
    id                              BIGSERIAL PRIMARY KEY,
    identity_id                     VARCHAR(64) NOT NULL UNIQUE,
    user_id                         BIGINT NOT NULL,
    user_email                      VARCHAR(256) NOT NULL,
    company_id                      VARCHAR(128) NOT NULL DEFAULT 'GLOBAL',
    channel_id                      VARCHAR(64) NOT NULL,
    external_endpoint               VARCHAR(256) NOT NULL,
    verification_status             VARCHAR(32) NOT NULL DEFAULT 'VERIFIED', -- VERIFIED, PENDING_VERIFICATION, UNVERIFIED, REVOKED
    verification_method             VARCHAR(64) NOT NULL,
    verified_at                     TIMESTAMP WITH TIME ZONE,
    created_at                      TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at                      TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_omn_identity_chan_endpoint UNIQUE (channel_id, external_endpoint, company_id)
);

CREATE INDEX IF NOT EXISTS idx_omn_id_user ON app_omnichannel_verified_identities(user_id, company_id);
CREATE INDEX IF NOT EXISTS idx_omn_id_lookup ON app_omnichannel_verified_identities(channel_id, external_endpoint);

-- 3. Customer Communication Preferences & Channel Consent (INV-OMN-05)
CREATE TABLE IF NOT EXISTS app_omnichannel_preferences (
    id                              BIGSERIAL PRIMARY KEY,
    preference_id                   VARCHAR(64) NOT NULL UNIQUE,
    user_id                         BIGINT NOT NULL,
    user_email                      VARCHAR(256) NOT NULL,
    company_id                      VARCHAR(128) NOT NULL DEFAULT 'GLOBAL',
    in_app_enabled                  BOOLEAN NOT NULL DEFAULT TRUE,
    email_enabled                   BOOLEAN NOT NULL DEFAULT TRUE,
    live_chat_enabled               BOOLEAN NOT NULL DEFAULT TRUE,
    sms_enabled                     BOOLEAN NOT NULL DEFAULT FALSE,
    whatsapp_enabled                BOOLEAN NOT NULL DEFAULT FALSE,
    promotional_opt_in              BOOLEAN NOT NULL DEFAULT FALSE,
    preferred_channel               VARCHAR(64) NOT NULL DEFAULT 'IN_APP',
    consent_evidence_ref            VARCHAR(128) NOT NULL DEFAULT 'ACCOUNT_TERMS_SERVICE_CONSENT',
    consent_updated_at              TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by                      VARCHAR(128) NOT NULL DEFAULT 'SYSTEM',
    created_at                      TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at                      TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_omn_pref_user_comp UNIQUE (user_id, company_id)
);

CREATE INDEX IF NOT EXISTS idx_omn_pref_user ON app_omnichannel_preferences(user_id);

-- 4. Canonical Omnichannel Messages & Delivery Evidence Ledger (INV-OMN-01, INV-OMN-06, INV-OMN-08)
CREATE TABLE IF NOT EXISTS app_omnichannel_messages (
    id                              BIGSERIAL PRIMARY KEY,
    message_id                      VARCHAR(64) NOT NULL UNIQUE,
    conversation_id                 VARCHAR(64) NOT NULL,
    ticket_reference                VARCHAR(64) NOT NULL,
    company_id                      VARCHAR(128) NOT NULL DEFAULT 'GLOBAL',
    channel_id                      VARCHAR(64) NOT NULL, -- IN_APP, EMAIL, LIVE_CHAT
    direction                       VARCHAR(16) NOT NULL, -- INBOUND, OUTBOUND
    visibility                      VARCHAR(32) NOT NULL DEFAULT 'PUBLIC', -- PUBLIC, INTERNAL
    sender_user_id                  BIGINT,
    sender_identity                 VARCHAR(256) NOT NULL,
    sender_name                     VARCHAR(128),
    sender_role                     VARCHAR(64) NOT NULL,
    recipient_identity              VARCHAR(256) NOT NULL,
    sanitized_content               TEXT NOT NULL,
    content_type                    VARCHAR(64) NOT NULL DEFAULT 'TEXT_PLAIN',
    external_message_id             VARCHAR(192),
    idempotency_key                 VARCHAR(128) NOT NULL UNIQUE,
    reply_to_message_id             VARCHAR(192),
    correlation_id                  VARCHAR(128) NOT NULL,
    attachment_refs_csv             VARCHAR(512),
    delivery_status                 VARCHAR(32) NOT NULL, -- RECEIVED, ACCEPTED, QUEUED, SENDING, SENT, DELIVERED, READ, FAILED, RETRY_PENDING, CANCELLED
    failure_category                VARCHAR(64), -- TEMPORARY_PROVIDER_OUTAGE, RATE_LIMIT, INVALID_DESTINATION, INVALID_CREDENTIALS, RECIPIENT_UNAVAILABLE, INVALID_MESSAGE_CONTENT, PERMANENT_REJECTION, AMBIGUOUS_TIMEOUT
    failure_reason                  TEXT,
    attempt_count                   INTEGER NOT NULL DEFAULT 1,
    max_attempts                    INTEGER NOT NULL DEFAULT 3,
    retry_eligible                  BOOLEAN NOT NULL DEFAULT FALSE,
    reconciliation_required         BOOLEAN NOT NULL DEFAULT FALSE,
    received_at                     TIMESTAMP WITH TIME ZONE,
    queued_at                       TIMESTAMP WITH TIME ZONE,
    sent_at                         TIMESTAMP WITH TIME ZONE,
    delivered_at                    TIMESTAMP WITH TIME ZONE,
    read_at                         TIMESTAMP WITH TIME ZONE,
    failed_at                       TIMESTAMP WITH TIME ZONE,
    created_at                      TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at                      TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_omn_msg_ticket ON app_omnichannel_messages(ticket_reference, created_at);
CREATE INDEX IF NOT EXISTS idx_omn_msg_conv ON app_omnichannel_messages(conversation_id, created_at);
CREATE INDEX IF NOT EXISTS idx_omn_msg_ext ON app_omnichannel_messages(channel_id, external_message_id);
CREATE INDEX IF NOT EXISTS idx_omn_msg_status ON app_omnichannel_messages(delivery_status);

-- 5. Controlled Cross-Channel Conversation Handoffs (INV-OMN-07)
CREATE TABLE IF NOT EXISTS app_omnichannel_handoffs (
    id                              BIGSERIAL PRIMARY KEY,
    handoff_id                      VARCHAR(64) NOT NULL UNIQUE,
    conversation_id                 VARCHAR(64) NOT NULL,
    ticket_reference                VARCHAR(64) NOT NULL,
    company_id                      VARCHAR(128) NOT NULL DEFAULT 'GLOBAL',
    source_channel                  VARCHAR(64) NOT NULL,
    target_channel                  VARCHAR(64) NOT NULL,
    target_endpoint                 VARCHAR(256) NOT NULL,
    initiated_by_user_id            BIGINT NOT NULL,
    initiated_by_email              VARCHAR(256) NOT NULL,
    assigned_agent_id               BIGINT,
    assigned_agent_email            VARCHAR(256),
    handoff_reason                  TEXT NOT NULL,
    identity_verified               BOOLEAN NOT NULL DEFAULT TRUE,
    consent_verified                BOOLEAN NOT NULL DEFAULT TRUE,
    created_at                      TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_omn_handoff_ticket ON app_omnichannel_handoffs(ticket_reference, created_at);

-- 6. Inbound Webhook Deduplication & Replay Protection Ledger (INV-OMN-04)
CREATE TABLE IF NOT EXISTS app_omnichannel_webhook_events (
    id                              BIGSERIAL PRIMARY KEY,
    webhook_event_id                VARCHAR(128) NOT NULL,
    provider_code                   VARCHAR(64) NOT NULL,
    channel_id                      VARCHAR(64) NOT NULL,
    event_type                      VARCHAR(64) NOT NULL, -- INBOUND_MESSAGE, DELIVERY_STATUS
    external_message_id             VARCHAR(192),
    signature_verified              BOOLEAN NOT NULL DEFAULT TRUE,
    processing_outcome              VARCHAR(64) NOT NULL, -- PROCESSED, DUPLICATE_IGNORED, QUARANTINED_UNVERIFIED, REJECTED
    correlation_id                  VARCHAR(128),
    received_at                     TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_omn_webhook_provider_event UNIQUE (provider_code, webhook_event_id)
);

CREATE INDEX IF NOT EXISTS idx_omn_webhook_ext_msg ON app_omnichannel_webhook_events(channel_id, external_message_id);

-- ============================================================================
-- Baseline Channel Registry Seed Data
-- ============================================================================
INSERT INTO app_omnichannel_channel_configs (
    channel_id, display_name, supported_direction, provider_code,
    provider_configured, operational_status, identity_verification_method,
    supports_read_receipts, supports_attachments, max_message_length,
    max_attachment_size_bytes, allowed_mime_types_csv, max_retry_attempts,
    retry_backoff_seconds, requires_explicit_consent
) VALUES
(
    'IN_APP', 'HirrApp Authenticated In-App Support', 'BIDIRECTIONAL', 'HIRRAPP_INTERNAL_PORTAL',
    TRUE, 'OPERATIONAL', 'AUTHENTICATED_JWT_SESSION',
    TRUE, TRUE, 5000,
    10485760, 'application/pdf,image/png,image/jpeg,text/plain', 3,
    10, FALSE
),
(
    'EMAIL', 'Enterprise Support Email Relay', 'BIDIRECTIONAL', 'HIRRAPP_SMTP_RELAY',
    TRUE, 'OPERATIONAL', 'VERIFIED_EMAIL_AND_THREAD_TOKEN',
    FALSE, TRUE, 10000,
    10485760, 'application/pdf,image/png,image/jpeg,text/plain', 3,
    30, TRUE
),
(
    'LIVE_CHAT', 'HirrApp Web Live Chat', 'BIDIRECTIONAL', 'HIRRAPP_WEBSOCKET_CHAT',
    TRUE, 'OPERATIONAL', 'AUTHENTICATED_SESSION_OR_HANDSHAKE',
    TRUE, TRUE, 4000,
    5242880, 'application/pdf,image/png,image/jpeg,text/plain', 2,
    15, TRUE
),
(
    'SMS_GATEWAY', 'External SMS Gateway (Unconfigured)', 'BIDIRECTIONAL', 'EXTERNAL_SMS_ADAPTER',
    FALSE, 'UNCONFIGURED', 'VERIFIED_PHONE_OTP',
    FALSE, FALSE, 1600,
    0, '', 3,
    60, TRUE
),
(
    'WHATSAPP_BUSINESS', 'WhatsApp Business Cloud API (Unconfigured)', 'BIDIRECTIONAL', 'EXTERNAL_WHATSAPP_ADAPTER',
    FALSE, 'UNCONFIGURED', 'VERIFIED_PHONE_OPT_IN',
    TRUE, TRUE, 4096,
    0, '', 3,
    60, TRUE
)
ON CONFLICT (channel_id) DO NOTHING;


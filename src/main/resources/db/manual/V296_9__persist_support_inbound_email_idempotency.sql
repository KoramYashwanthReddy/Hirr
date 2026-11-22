-- Persist inbound support email claims and ticket correlation across restarts and instances.
CREATE TABLE IF NOT EXISTS support_inbound_email_events (
    id BIGSERIAL PRIMARY KEY,
    message_id VARCHAR(998) NOT NULL,
    provider_event_id VARCHAR(255),
    ticket_reference VARCHAR(40),
    processing_status VARCHAR(20) NOT NULL DEFAULT 'PROCESSING',
    received_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    processed_at TIMESTAMP WITH TIME ZONE,
    CONSTRAINT uk_support_inbound_email_message_id UNIQUE (message_id),
    CONSTRAINT uk_support_inbound_email_provider_event UNIQUE (provider_event_id),
    CONSTRAINT chk_support_inbound_email_status CHECK (processing_status IN ('PROCESSING', 'COMPLETED'))
);

CREATE INDEX IF NOT EXISTS idx_support_inbound_email_ticket_received
    ON support_inbound_email_events(ticket_reference, received_at, id);

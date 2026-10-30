-- ==============================================================================
-- MODULE 22: CALENDAR INTEGRATION, SYNCHRONIZATION & WEBHOOK RELIABILITY
-- MANUAL DATABASE MIGRATION SCRIPT (V96_1)
-- ==============================================================================

CREATE TABLE IF NOT EXISTS calendar_webhook_deliveries (
    id BIGSERIAL PRIMARY KEY,
    provider VARCHAR(30) NOT NULL,
    delivery_id VARCHAR(255) NOT NULL,
    event_type VARCHAR(100),
    status VARCHAR(30) NOT NULL DEFAULT 'PROCESSED',
    signature_verified BOOLEAN NOT NULL DEFAULT FALSE,
    payload_summary VARCHAR(1000),
    error_message VARCHAR(1000),
    received_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    processed_at TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_cal_webhook_provider_delivery UNIQUE (provider, delivery_id)
);

CREATE INDEX IF NOT EXISTS idx_cal_webhook_status ON calendar_webhook_deliveries(status);
CREATE INDEX IF NOT EXISTS idx_cal_webhook_received_at ON calendar_webhook_deliveries(received_at);


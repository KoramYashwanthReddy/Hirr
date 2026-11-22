-- Supports deterministic global ticket audit pagination by newest event.
CREATE INDEX IF NOT EXISTS idx_sta_timestamp_id
    ON support_ticket_audits(timestamp DESC, id DESC);

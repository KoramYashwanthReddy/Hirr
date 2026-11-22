-- Add durable idempotency support and enforce one customer feedback record per ticket.
-- Existing duplicates are preserved and must be reviewed before this migration is applied.
DO $$
BEGIN
    IF EXISTS (
        SELECT 1
        FROM support_ticket_feedback
        GROUP BY LOWER(public_reference)
        HAVING COUNT(*) > 1
    ) THEN
        RAISE EXCEPTION 'Duplicate support feedback exists by public_reference; review records before applying V243.2';
    END IF;
END $$;

ALTER TABLE support_ticket_feedback
    ADD COLUMN IF NOT EXISTS idempotency_key VARCHAR(128);

CREATE UNIQUE INDEX IF NOT EXISTS uk_stf_public_reference
    ON support_ticket_feedback (LOWER(public_reference));

CREATE UNIQUE INDEX IF NOT EXISTS uk_stf_reference_idempotency
    ON support_ticket_feedback (LOWER(public_reference), idempotency_key)
    WHERE idempotency_key IS NOT NULL;

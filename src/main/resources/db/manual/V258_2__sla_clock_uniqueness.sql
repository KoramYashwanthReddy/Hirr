-- One clock per ticket commitment is required for restart-safe idempotency.
DO $$
BEGIN
    IF EXISTS (
        SELECT 1
        FROM support_ticket_sla_clocks
        GROUP BY LOWER(ticket_reference), commitment_type
        HAVING COUNT(*) > 1
    ) THEN
        RAISE EXCEPTION 'Duplicate support SLA clocks exist; reconcile them before applying V258_2';
    END IF;
END $$;

CREATE UNIQUE INDEX IF NOT EXISTS uk_sla_clock_ticket_commitment
    ON support_ticket_sla_clocks (LOWER(ticket_reference), commitment_type);

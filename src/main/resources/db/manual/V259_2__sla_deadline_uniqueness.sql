-- Enforce one active deadline row per ticket commitment across application instances.
-- Fail before adding the index if historical data already violates the invariant.
DO $$
BEGIN
    IF EXISTS (
        SELECT 1
        FROM support_ticket_sla_deadlines
        GROUP BY LOWER(ticket_reference), commitment_type
        HAVING COUNT(*) > 1
    ) THEN
        RAISE EXCEPTION 'Duplicate support SLA deadlines exist; reconcile them before applying V259_2';
    END IF;
END $$;

CREATE UNIQUE INDEX IF NOT EXISTS uk_sla_deadline_ticket_commitment
    ON support_ticket_sla_deadlines (LOWER(ticket_reference), commitment_type);

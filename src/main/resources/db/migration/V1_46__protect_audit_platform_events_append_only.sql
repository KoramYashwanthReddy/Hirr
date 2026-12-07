-- Prevent application-role updates and deletes of the canonical audit event ledger.
-- Chain partition heads remain mutable so new events can advance the sequence.
CREATE OR REPLACE FUNCTION reject_audit_platform_event_mutation()
RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'Audit platform events are append-only';
END;
$$;

DROP TRIGGER IF EXISTS trg_audit_platform_events_append_only ON app_audit_platform_events;
CREATE TRIGGER trg_audit_platform_events_append_only
BEFORE UPDATE OR DELETE ON app_audit_platform_events
FOR EACH ROW EXECUTE FUNCTION reject_audit_platform_event_mutation();

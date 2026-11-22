-- Forward-only protection: ticket audit evidence cannot be edited or deleted by application SQL.
CREATE OR REPLACE FUNCTION prevent_support_ticket_audit_mutation() RETURNS trigger AS $$
BEGIN
    RAISE EXCEPTION 'support_ticket_audits is append-only';
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS trg_support_ticket_audit_append_only ON support_ticket_audits;
CREATE TRIGGER trg_support_ticket_audit_append_only
    BEFORE UPDATE OR DELETE ON support_ticket_audits
    FOR EACH ROW EXECUTE FUNCTION prevent_support_ticket_audit_mutation();

DROP TRIGGER IF EXISTS trg_support_ticket_audit_no_truncate ON support_ticket_audits;
CREATE TRIGGER trg_support_ticket_audit_no_truncate
    BEFORE TRUNCATE ON support_ticket_audits
    FOR EACH STATEMENT EXECUTE FUNCTION prevent_support_ticket_audit_mutation();

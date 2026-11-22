-- Initial clock creation has no prior state; preserve it as a legitimate audit event.
ALTER TABLE support_sla_clock_transitions
    ALTER COLUMN from_state DROP NOT NULL;

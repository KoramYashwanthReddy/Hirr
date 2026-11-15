-- =========================================================================
-- V258_1__business_hours_holiday_calendars_and_sla_clocks.sql
-- Module 47: Business Hours, Holiday Calendars & SLA Clock Management
-- Phase 10: SLA & Escalation Services
-- =========================================================================

CREATE TABLE IF NOT EXISTS support_holiday_calendars (
    id VARCHAR(64) PRIMARY KEY,
    name VARCHAR(128) NOT NULL,
    description VARCHAR(512),
    timezone VARCHAR(64) NOT NULL DEFAULT 'UTC',
    tenant_id VARCHAR(64),
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(128),
    last_updated_by VARCHAR(128)
);

CREATE TABLE IF NOT EXISTS support_calendar_holidays (
    id VARCHAR(64) PRIMARY KEY,
    calendar_id VARCHAR(64) NOT NULL REFERENCES support_holiday_calendars(id) ON DELETE CASCADE,
    holiday_date DATE NOT NULL,
    name VARCHAR(128) NOT NULL,
    recurring_annual BOOLEAN NOT NULL DEFAULT false
);

CREATE TABLE IF NOT EXISTS support_business_schedules (
    id VARCHAR(64) PRIMARY KEY,
    name VARCHAR(128) NOT NULL,
    description VARCHAR(512),
    timezone VARCHAR(64) NOT NULL DEFAULT 'UTC',
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    scope VARCHAR(32) NOT NULL DEFAULT 'GLOBAL',
    tenant_id VARCHAR(64),
    is_default BOOLEAN NOT NULL DEFAULT false,
    holiday_calendar_id VARCHAR(64) REFERENCES support_holiday_calendars(id) ON DELETE SET NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    activated_at TIMESTAMP WITH TIME ZONE,
    deactivated_at TIMESTAMP WITH TIME ZONE,
    created_by VARCHAR(128),
    last_updated_by VARCHAR(128)
);

CREATE TABLE IF NOT EXISTS support_schedule_operating_periods (
    id VARCHAR(64) PRIMARY KEY,
    schedule_id VARCHAR(64) NOT NULL REFERENCES support_business_schedules(id) ON DELETE CASCADE,
    day_of_week VARCHAR(16) NOT NULL,
    start_time TIME NOT NULL,
    end_time TIME NOT NULL
);

CREATE TABLE IF NOT EXISTS support_ticket_sla_clocks (
    id VARCHAR(64) PRIMARY KEY,
    ticket_reference VARCHAR(64) NOT NULL,
    commitment_type VARCHAR(32) NOT NULL,
    target_minutes BIGINT NOT NULL,
    business_hours_only BOOLEAN NOT NULL DEFAULT true,
    clock_state VARCHAR(32) NOT NULL DEFAULT 'RUNNING',
    schedule_id VARCHAR(64) REFERENCES support_business_schedules(id) ON DELETE SET NULL,
    policy_id VARCHAR(64),
    policy_version INT NOT NULL DEFAULT 1,
    started_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_transition_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    paused_at TIMESTAMP WITH TIME ZONE,
    completed_at TIMESTAMP WITH TIME ZONE,
    accumulated_business_minutes BIGINT NOT NULL DEFAULT 0,
    accumulated_calendar_minutes BIGINT NOT NULL DEFAULT 0,
    deadline TIMESTAMP WITH TIME ZONE
);

CREATE TABLE IF NOT EXISTS support_sla_clock_transitions (
    id VARCHAR(64) PRIMARY KEY,
    clock_id VARCHAR(64) NOT NULL REFERENCES support_ticket_sla_clocks(id) ON DELETE CASCADE,
    from_state VARCHAR(32) NOT NULL,
    to_state VARCHAR(32) NOT NULL,
    reason VARCHAR(256),
    transitioned_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    actor VARCHAR(128),
    accumulated_business_minutes BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_bh_cal_status ON support_holiday_calendars(status);
CREATE INDEX IF NOT EXISTS idx_bh_cal_tenant ON support_holiday_calendars(tenant_id);
CREATE INDEX IF NOT EXISTS idx_bh_hol_cal ON support_calendar_holidays(calendar_id);
CREATE INDEX IF NOT EXISTS idx_bh_hol_date ON support_calendar_holidays(holiday_date);

CREATE INDEX IF NOT EXISTS idx_bh_sched_status ON support_business_schedules(status);
CREATE INDEX IF NOT EXISTS idx_bh_sched_scope ON support_business_schedules(scope);
CREATE INDEX IF NOT EXISTS idx_bh_sched_tenant ON support_business_schedules(tenant_id);
CREATE INDEX IF NOT EXISTS idx_bh_sched_default ON support_business_schedules(is_default);
CREATE INDEX IF NOT EXISTS idx_bh_sched_cal ON support_business_schedules(holiday_calendar_id);
CREATE INDEX IF NOT EXISTS idx_bh_period_sched ON support_schedule_operating_periods(schedule_id);

CREATE INDEX IF NOT EXISTS idx_sla_clock_ticket ON support_ticket_sla_clocks(ticket_reference);
CREATE INDEX IF NOT EXISTS idx_sla_clock_state ON support_ticket_sla_clocks(clock_state);
CREATE INDEX IF NOT EXISTS idx_sla_clock_type ON support_ticket_sla_clocks(commitment_type);
CREATE INDEX IF NOT EXISTS idx_sla_clock_sched ON support_ticket_sla_clocks(schedule_id);
CREATE INDEX IF NOT EXISTS idx_sla_clock_trans_clock ON support_sla_clock_transitions(clock_id);

-- Seed Seed Calendars
INSERT INTO support_holiday_calendars (id, name, description, timezone, tenant_id, status, created_by, last_updated_by)
VALUES 
('CAL-GLOBAL-2026', 'Global Standard Holidays 2026', 'Universal holiday calendar for 2026', 'UTC', NULL, 'ACTIVE', 'SYSTEM', 'SYSTEM'),
('CAL-US-2026', 'US Corporate Holidays 2026', 'US corporate holidays for 2026', 'America/New_York', NULL, 'ACTIVE', 'SYSTEM', 'SYSTEM')
ON CONFLICT (id) DO NOTHING;

INSERT INTO support_calendar_holidays (id, calendar_id, holiday_date, name, recurring_annual)
VALUES
('HOL-GLOBAL-NEWYEAR', 'CAL-GLOBAL-2026', '2026-01-01', 'New Year''s Day', true),
('HOL-GLOBAL-XMAS', 'CAL-GLOBAL-2026', '2026-12-25', 'Christmas Day', true),
('HOL-US-IND', 'CAL-US-2026', '2026-07-04', 'Independence Day', true),
('HOL-US-TG', 'CAL-US-2026', '2026-11-26', 'Thanksgiving Day', false)
ON CONFLICT (id) DO NOTHING;

-- Seed Standard Schedules
INSERT INTO support_business_schedules (id, name, description, timezone, status, scope, tenant_id, is_default, holiday_calendar_id, created_by, last_updated_by)
VALUES
('SCHED-GLOBAL-STANDARD', 'Global Standard Business Hours (Mon-Fri 09:00-18:00 IST)', 'Default standard operating hours for enterprise support', 'Asia/Kolkata', 'ACTIVE', 'GLOBAL', NULL, true, 'CAL-GLOBAL-2026', 'SYSTEM', 'SYSTEM'),
('SCHED-24X7', 'Continuous 24x7 Coverage', 'Continuous round-the-clock support', 'UTC', 'ACTIVE', 'GLOBAL', NULL, false, NULL, 'SYSTEM', 'SYSTEM'),
('SCHED-US-STANDARD', 'US Eastern Business Hours (Mon-Fri 09:00-17:00 EST)', 'Standard business hours for US operations', 'America/New_York', 'ACTIVE', 'GLOBAL', NULL, false, 'CAL-US-2026', 'SYSTEM', 'SYSTEM')
ON CONFLICT (id) DO NOTHING;

-- Seed Operating Periods for SCHED-GLOBAL-STANDARD (Mon-Fri 09:00 to 18:00)
INSERT INTO support_schedule_operating_periods (id, schedule_id, day_of_week, start_time, end_time)
VALUES
('OP-GLB-MON', 'SCHED-GLOBAL-STANDARD', 'MONDAY', '09:00:00', '18:00:00'),
('OP-GLB-TUE', 'SCHED-GLOBAL-STANDARD', 'TUESDAY', '09:00:00', '18:00:00'),
('OP-GLB-WED', 'SCHED-GLOBAL-STANDARD', 'WEDNESDAY', '09:00:00', '18:00:00'),
('OP-GLB-THU', 'SCHED-GLOBAL-STANDARD', 'THURSDAY', '09:00:00', '18:00:00'),
('OP-GLB-FRI', 'SCHED-GLOBAL-STANDARD', 'FRIDAY', '09:00:00', '18:00:00')
ON CONFLICT (id) DO NOTHING;

-- Seed Operating Periods for SCHED-24X7 (Mon-Sun 00:00 to 24:00/23:59:59)
INSERT INTO support_schedule_operating_periods (id, schedule_id, day_of_week, start_time, end_time)
VALUES
('OP-247-MON', 'SCHED-24X7', 'MONDAY', '00:00:00', '23:59:59'),
('OP-247-TUE', 'SCHED-24X7', 'TUESDAY', '00:00:00', '23:59:59'),
('OP-247-WED', 'SCHED-24X7', 'WEDNESDAY', '00:00:00', '23:59:59'),
('OP-247-THU', 'SCHED-24X7', 'THURSDAY', '00:00:00', '23:59:59'),
('OP-247-FRI', 'SCHED-24X7', 'FRIDAY', '00:00:00', '23:59:59'),
('OP-247-SAT', 'SCHED-24X7', 'SATURDAY', '00:00:00', '23:59:59'),
('OP-247-SUN', 'SCHED-24X7', 'SUNDAY', '00:00:00', '23:59:59')
ON CONFLICT (id) DO NOTHING;

-- Seed Operating Periods for SCHED-US-STANDARD (Mon-Fri 09:00 to 17:00)
INSERT INTO support_schedule_operating_periods (id, schedule_id, day_of_week, start_time, end_time)
VALUES
('OP-US-MON', 'SCHED-US-STANDARD', 'MONDAY', '09:00:00', '17:00:00'),
('OP-US-TUE', 'SCHED-US-STANDARD', 'TUESDAY', '09:00:00', '17:00:00'),
('OP-US-WED', 'SCHED-US-STANDARD', 'WEDNESDAY', '09:00:00', '17:00:00'),
('OP-US-THU', 'SCHED-US-STANDARD', 'THURSDAY', '09:00:00', '17:00:00'),
('OP-US-FRI', 'SCHED-US-STANDARD', 'FRIDAY', '09:00:00', '17:00:00')
ON CONFLICT (id) DO NOTHING;


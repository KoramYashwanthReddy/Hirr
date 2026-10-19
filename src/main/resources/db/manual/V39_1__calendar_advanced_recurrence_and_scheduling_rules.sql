-- ============================================================
-- Module 39 / Calendar Module 20: Advanced Recurrence & Scheduling Rules
-- ============================================================

ALTER TABLE calendar_events ADD COLUMN IF NOT EXISTS monthly_pattern_type VARCHAR(30) DEFAULT 'DAY_OF_MONTH';
ALTER TABLE calendar_events ADD COLUMN IF NOT EXISTS monthly_ordinal INT;
ALTER TABLE calendar_events ADD COLUMN IF NOT EXISTS monthly_day_of_week VARCHAR(20);
ALTER TABLE calendar_events ADD COLUMN IF NOT EXISTS holiday_policy VARCHAR(30) DEFAULT 'SKIP_OCCURRENCE';
ALTER TABLE calendar_events ADD COLUMN IF NOT EXISTS is_exception BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE calendar_events ADD COLUMN IF NOT EXISTS original_start_time TIMESTAMP WITHOUT TIME ZONE;
ALTER TABLE calendar_events ADD COLUMN IF NOT EXISTS series_id VARCHAR(100);

CREATE INDEX IF NOT EXISTS idx_cal_events_series_id ON calendar_events (series_id);
CREATE INDEX IF NOT EXISTS idx_cal_events_is_exception ON calendar_events (is_exception);

-- Company Holidays Table
CREATE TABLE IF NOT EXISTS company_holidays (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    name VARCHAR(100) NOT NULL,
    holiday_date DATE NOT NULL,
    is_recurring_yearly BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_company_holidays_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_company_holidays_comp_date ON company_holidays (company_id, holiday_date);

-- Company Scheduling Policies Table
CREATE TABLE IF NOT EXISTS company_scheduling_policies (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL UNIQUE,
    working_days VARCHAR(100) NOT NULL DEFAULT 'MONDAY,TUESDAY,WEDNESDAY,THURSDAY,FRIDAY',
    daily_start_time TIME WITHOUT TIME ZONE NOT NULL DEFAULT '09:00:00',
    daily_end_time TIME WITHOUT TIME ZONE NOT NULL DEFAULT '17:00:00',
    default_holiday_policy VARCHAR(30) NOT NULL DEFAULT 'SKIP_OCCURRENCE',
    min_notice_hours INT NOT NULL DEFAULT 2,
    max_scheduling_horizon_days INT NOT NULL DEFAULT 90,
    buffer_between_interviews_minutes INT NOT NULL DEFAULT 15,
    allow_holiday_scheduling BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_company_sched_policy_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_company_sched_policy_comp ON company_scheduling_policies (company_id);

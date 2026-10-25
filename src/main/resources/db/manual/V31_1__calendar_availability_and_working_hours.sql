-- ============================================================
-- Module 31 / Calendar Module 09: Availability, Working Hours & Exceptions
-- ============================================================

CREATE TABLE IF NOT EXISTS user_working_hours (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    day_of_week VARCHAR(20) NOT NULL,
    start_time TIME WITHOUT TIME ZONE NOT NULL,
    end_time TIME WITHOUT TIME ZONE NOT NULL,
    timezone VARCHAR(50) NOT NULL DEFAULT 'UTC',
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    is_overnight BOOLEAN NOT NULL DEFAULT FALSE,
    buffer_before_minutes INT DEFAULT 0,
    buffer_after_minutes INT DEFAULT 0,
    version BIGINT DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_uwh_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

ALTER TABLE user_working_hours ADD COLUMN IF NOT EXISTS is_overnight BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE user_working_hours ADD COLUMN IF NOT EXISTS version BIGINT DEFAULT 0;

CREATE INDEX IF NOT EXISTS idx_uwh_user_id ON user_working_hours (user_id);
CREATE INDEX IF NOT EXISTS idx_uwh_user_day ON user_working_hours (user_id, day_of_week);
CREATE INDEX IF NOT EXISTS idx_uwh_active ON user_working_hours (is_active);

CREATE TABLE IF NOT EXISTS user_availability_exceptions (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    exception_date DATE NOT NULL,
    start_time TIME WITHOUT TIME ZONE,
    end_time TIME WITHOUT TIME ZONE,
    is_available BOOLEAN NOT NULL DEFAULT FALSE,
    is_all_day BOOLEAN NOT NULL DEFAULT TRUE,
    reason VARCHAR(500),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_uae_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_uae_user_id ON user_availability_exceptions (user_id);
CREATE INDEX IF NOT EXISTS idx_uae_user_date ON user_availability_exceptions (user_id, exception_date);
CREATE INDEX IF NOT EXISTS idx_uae_date ON user_availability_exceptions (exception_date);

CREATE TABLE IF NOT EXISTS availability_slots (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    source VARCHAR(30) NOT NULL DEFAULT 'WORKING_HOURS',
    status VARCHAR(30) NOT NULL DEFAULT 'AVAILABLE',
    start_time TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    end_time TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    timezone VARCHAR(50) NOT NULL DEFAULT 'UTC',
    is_recurring BOOLEAN NOT NULL DEFAULT FALSE,
    recurrence_rule VARCHAR(255),
    external_event_id VARCHAR(255),
    provider VARCHAR(30),
    notes VARCHAR(1000),
    version BIGINT DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_avail_slots_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_avail_slot_user_time ON availability_slots (user_id, start_time, end_time);
CREATE INDEX IF NOT EXISTS idx_avail_slot_user_status ON availability_slots (user_id, status);
CREATE INDEX IF NOT EXISTS idx_avail_slot_source ON availability_slots (source);
